package com.linkdrop.app.data.extractor

import com.linkdrop.app.core.network.SessionCookieStore
import com.linkdrop.app.domain.model.ExtractedPost
import com.linkdrop.app.domain.model.ExtractionResult
import com.linkdrop.app.domain.model.MediaItem
import com.linkdrop.app.domain.model.MediaType
import com.linkdrop.app.domain.model.MediaVariant
import com.linkdrop.app.domain.model.SocialPlatform
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class InstagramMediaExtractor @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val json: Json,
    private val sessionCookieStore: SessionCookieStore,
    private val ytDlpExtractor: YtDlpExtractor
) : MediaExtractor {

    internal var igBaseUrl: String = "https://www.instagram.com"

    override suspend fun extract(parsedLink: ParsedLink): ExtractionResult = withContext(Dispatchers.IO) {
        val shortcode = parsedLink.instagramShortcode
        var sawLoginWall = false

        // Stories require authenticated yt-dlp or logged-in session
        if (parsedLink.isInstagramStory) {
            if (!sessionCookieStore.status.value.instagramConnected) {
                return@withContext ExtractionResult.LoginRequired(
                    platform = SocialPlatform.INSTAGRAM,
                    reason = "Stories do Instagram exigem uma conta conectada (cookies locais)."
                )
            }
            return@withContext ytDlpExtractor.extract(parsedLink)
        }

        if (shortcode != null) {
            // 1) Authenticated web JSON endpoint (?__a=1&__d=dis) when session is available
            if (sessionCookieStore.status.value.instagramConnected) {
                val authResult = runCatching { fetchWebJson(shortcode, parsedLink) }.getOrNull()
                if (authResult != null && authResult.items.isNotEmpty()) {
                    return@withContext ExtractionResult.Success(authResult)
                }
            }

            // 2) Public GraphQL query (supports photos, carousels, and Reels without login when allowed)
            val gqlAttempt = runCatching { fetchGraphQl(shortcode, parsedLink) }.getOrNull()
            if (gqlAttempt is IgInternalResult.Found && gqlAttempt.post.items.isNotEmpty()) {
                return@withContext ExtractionResult.Success(gqlAttempt.post)
            } else if (gqlAttempt is IgInternalResult.LoginWall) {
                sawLoginWall = true
            }

            // 3) Public Embed page parser (works well for public photos & carousels even under strict API blocks)
            val embedAttempt = runCatching { fetchFromEmbed(shortcode, parsedLink) }.getOrNull()
            if (embedAttempt is IgInternalResult.Found && embedAttempt.post.items.isNotEmpty()) {
                return@withContext ExtractionResult.Success(embedAttempt.post)
            } else if (embedAttempt is IgInternalResult.LoginWall) {
                sawLoginWall = true
            }
        }

        // 4) Fallback to yt-dlp (great for Reels & videos, uses local cookies if connected)
        val ytResult = ytDlpExtractor.extract(parsedLink)
        if (ytResult is ExtractionResult.Success) {
            return@withContext ytResult
        }

        if (sawLoginWall || !sessionCookieStore.status.value.instagramConnected) {
            return@withContext ExtractionResult.LoginRequired(
                platform = SocialPlatform.INSTAGRAM,
                reason = "O Instagram solicitou login para acessar esta mídia (ou é uma conta privada). Conecte sua conta localmente para continuar."
            )
        }

        ytResult
    }

    private sealed interface IgInternalResult {
        data class Found(val post: ExtractedPost) : IgInternalResult
        data object LoginWall : IgInternalResult
        data object Empty : IgInternalResult
    }

    private fun fetchWebJson(shortcode: String, parsedLink: ParsedLink): ExtractedPost? {
        val csrf = sessionCookieStore.getCsrfToken(SocialPlatform.INSTAGRAM).orEmpty()
        val request = Request.Builder()
            .url("${igBaseUrl.trimEnd('/')}/p/$shortcode/?__a=1&__d=dis")
            .header("X-IG-App-ID", IG_APP_ID)
            .header("X-CSRFToken", csrf)
            .header("X-Requested-With", "XMLHttpRequest")
            .header("Accept", "application/json")
            .build()

        okHttpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            val body = response.body.string()
            if (body.trimStart().startsWith("<")) return null
            val root = json.parseToJsonElement(body) as? JsonObject ?: return null

            // v1 items format
            val firstItem = (root["items"] as? JsonArray)?.firstOrNull() as? JsonObject
            if (firstItem != null) {
                return parseV1Item(firstItem, parsedLink)
            }

            // legacy graphql format
            val media = (root["graphql"] as? JsonObject)?.get("shortcode_media") as? JsonObject
            if (media != null) {
                return parseShortcodeMedia(media, parsedLink)
            }
            return null
        }
    }

    private fun fetchGraphQl(shortcode: String, parsedLink: ParsedLink): IgInternalResult {
        val variables = """{"shortcode":"$shortcode","fetch_comment_count":0,"fetch_related_profile_media_count":0}"""
        val form = FormBody.Builder()
            .add("variables", variables)
            .add("doc_id", IG_SHORTCODE_DOC_ID)
            .build()

        val csrf = sessionCookieStore.getCsrfToken(SocialPlatform.INSTAGRAM).orEmpty()
        val request = Request.Builder()
            .url("${igBaseUrl.trimEnd('/')}/graphql/query/")
            .post(form)
            .header("X-IG-App-ID", IG_APP_ID)
            .header("X-FB-LSD", "AVqbxe3J_YA")
            .header("X-CSRFToken", csrf)
            .header("Referer", "${igBaseUrl.trimEnd('/')}/p/$shortcode/")
            .header("Accept", "application/json")
            .build()

        okHttpClient.newCall(request).execute().use { response ->
            if (response.code == 401 || response.code == 403) return IgInternalResult.LoginWall
            if (!response.isSuccessful) return IgInternalResult.Empty
            val body = response.body.string()
            if (body.contains("login_required", ignoreCase = true) || body.trimStart().startsWith("<")) {
                return IgInternalResult.LoginWall
            }
            val root = json.parseToJsonElement(body) as? JsonObject ?: return IgInternalResult.Empty
            val dataObj = root["data"] as? JsonObject
            val media = dataObj?.get("xdt_shortcode_media") as? JsonObject
                ?: dataObj?.get("shortcode_media") as? JsonObject
                ?: return IgInternalResult.Empty

            val post = parseShortcodeMedia(media, parsedLink) ?: return IgInternalResult.Empty
            return IgInternalResult.Found(post)
        }
    }

    private fun fetchFromEmbed(shortcode: String, parsedLink: ParsedLink): IgInternalResult {
        val request = Request.Builder()
            .url("${igBaseUrl.trimEnd('/')}/p/$shortcode/embed/captioned/")
            .header("Accept", "text/html,application/xhtml+xml")
            .build()

        okHttpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return IgInternalResult.Empty
            val html = response.body.string()
            if (html.contains("/accounts/login/", ignoreCase = true) && !html.contains("EmbeddedMedia", ignoreCase = true)) {
                return IgInternalResult.LoginWall
            }

            // 1) Try to extract embedded JSON ("gql_data" or "shortcode_media") inside scripts
            extractJsonBlock(html, "\"shortcode_media\":")?.let { rawMediaJson ->
                runCatching {
                    val mediaObj = json.parseToJsonElement(rawMediaJson) as? JsonObject ?: return@runCatching null
                    parseShortcodeMedia(mediaObj, parsedLink)
                }.getOrNull()?.let { post ->
                    if (post.items.isNotEmpty()) return IgInternalResult.Found(post)
                }
            }

            // 2) Fallback: parse HTML DOM elements with Jsoup (single photo / video preview)
            val doc = Jsoup.parse(html)
            val username = doc.selectFirst(".UsernameText")?.text()?.trim()
            val caption = doc.selectFirst(".Caption")?.text()?.trim()
            val avatar = doc.selectFirst(".Avatar img")?.attr("src")?.takeIf { it.startsWith("http") }

            val videoSrc = doc.selectFirst("video source")?.attr("src")
                ?: doc.selectFirst("video")?.attr("src")
            val imgSrc = doc.selectFirst("img.EmbeddedMediaImage")?.attr("src")
                ?: doc.selectFirst(".Content img")?.attr("src")
            val isReelUrl = parsedLink.normalizedUrl.contains("/reel/", ignoreCase = true)

            val items = buildList {
                if (!videoSrc.isNullOrBlank() && videoSrc.startsWith("http")) {
                    add(
                        MediaItem(
                            index = 0,
                            type = MediaType.VIDEO,
                            thumbnailUrl = imgSrc.orEmpty(),
                            variants = listOf(
                                MediaVariant(
                                    id = "ig_embed_vid_0",
                                    label = "Original",
                                    url = videoSrc,
                                    extension = "mp4"
                                )
                            )
                        )
                    )
                } else if (!isReelUrl && !imgSrc.isNullOrBlank() && imgSrc.startsWith("http")) {
                    add(
                        MediaItem(
                            index = 0,
                            type = MediaType.IMAGE,
                            thumbnailUrl = imgSrc,
                            variants = listOf(
                                MediaVariant(
                                    id = "ig_embed_img_0",
                                    label = "Original",
                                    url = imgSrc,
                                    extension = "jpg"
                                )
                            )
                        )
                    )
                }
            }

            return if (items.isNotEmpty()) {
                IgInternalResult.Found(
                    ExtractedPost(
                        originalUrl = parsedLink.rawUrl,
                        canonicalUrl = parsedLink.normalizedUrl,
                        platform = SocialPlatform.INSTAGRAM,
                        authorName = username,
                        authorHandle = username?.let { "@$it" },
                        authorAvatarUrl = avatar,
                        caption = caption,
                        items = items
                    )
                )
            } else {
                IgInternalResult.Empty
            }
        }
    }

    internal fun parseShortcodeMedia(media: JsonObject, parsedLink: ParsedLink): ExtractedPost? {
        val owner = media["owner"] as? JsonObject
        val username = owner?.str("username")
        val fullName = owner?.str("full_name") ?: username
        val avatar = owner?.str("profile_pic_url")
        val caption = (((media["edge_media_to_caption"] as? JsonObject)
            ?.get("edges") as? JsonArray)
            ?.firstOrNull() as? JsonObject)
            ?.get("node")
            ?.let { it as? JsonObject }
            ?.str("text")

        val sidecarEdges = (media["edge_sidecar_to_children"] as? JsonObject)
            ?.get("edges") as? JsonArray

        val items = if (sidecarEdges != null && sidecarEdges.isNotEmpty()) {
            sidecarEdges.mapIndexedNotNull { idx, elem ->
                val node = (elem as? JsonObject)?.get("node") as? JsonObject ?: return@mapIndexedNotNull null
                parseGraphNode(idx, node)
            }
        } else {
            listOfNotNull(parseGraphNode(0, media))
        }

        if (items.isEmpty()) return null
        return ExtractedPost(
            originalUrl = parsedLink.rawUrl,
            canonicalUrl = parsedLink.normalizedUrl,
            platform = SocialPlatform.INSTAGRAM,
            authorName = fullName,
            authorHandle = username?.let { "@$it" },
            authorAvatarUrl = avatar,
            caption = caption,
            items = items
        )
    }

    private fun parseGraphNode(index: Int, node: JsonObject): MediaItem? {
        val isVideo = (node["is_video"] as? JsonPrimitive)?.booleanOrNull == true
        val dims = node["dimensions"] as? JsonObject
        val w = dims?.int("width")
        val h = dims?.int("height")
        val displayUrl = node.str("display_url").orEmpty()

        return if (isVideo) {
            val videoUrl = node.str("video_url") ?: return null
            val duration = (node["video_duration"] as? JsonPrimitive)?.doubleOrNull
            MediaItem(
                index = index,
                type = MediaType.VIDEO,
                thumbnailUrl = displayUrl,
                variants = listOf(
                    MediaVariant(
                        id = "ig_gql_vid_$index",
                        label = h?.let { "${it}p" } ?: "Original",
                        url = videoUrl,
                        width = w,
                        height = h,
                        extension = "mp4"
                    )
                ),
                durationSeconds = duration
            )
        } else {
            val resources = (node["display_resources"] as? JsonArray)
                ?.mapIndexedNotNull { rIdx, rElem ->
                    val rObj = rElem as? JsonObject ?: return@mapIndexedNotNull null
                    val src = rObj.str("src") ?: return@mapIndexedNotNull null
                    val rw = rObj.int("config_width")
                    val rh = rObj.int("config_height")
                    MediaVariant(
                        id = "ig_gql_img_${index}_$rIdx",
                        label = if (rw != null && rh != null) "${rw}x${rh}" else "Original",
                        url = src,
                        width = rw,
                        height = rh,
                        extension = "jpg"
                    )
                }.orEmpty()
                .sortedByDescending { it.width ?: 0 }

            val variants = if (resources.isNotEmpty()) {
                resources.mapIndexed { i, v ->
                    if (i == 0) v.copy(label = "Original (${v.label})") else v
                }
            } else if (displayUrl.isNotBlank()) {
                listOf(
                    MediaVariant(
                        id = "ig_gql_img_${index}_0",
                        label = "Original",
                        url = displayUrl,
                        width = w,
                        height = h,
                        extension = "jpg"
                    )
                )
            } else {
                emptyList()
            }

            if (variants.isEmpty()) return null
            MediaItem(
                index = index,
                type = MediaType.IMAGE,
                thumbnailUrl = displayUrl.ifBlank { variants.first().url },
                variants = variants
            )
        }
    }

    internal fun parseV1Item(item: JsonObject, parsedLink: ParsedLink): ExtractedPost? {
        val user = item["user"] as? JsonObject
        val username = user?.str("username")
        val fullName = user?.str("full_name") ?: username
        val avatar = user?.str("profile_pic_url")
        val caption = (item["caption"] as? JsonObject)?.str("text")

        val carousel = item["carousel_media"] as? JsonArray
        val mediaItems = if (carousel != null && carousel.isNotEmpty()) {
            carousel.mapIndexedNotNull { idx, elem -> (elem as? JsonObject)?.let { parseV1MediaNode(idx, it) } }
        } else {
            listOfNotNull(parseV1MediaNode(0, item))
        }

        if (mediaItems.isEmpty()) return null
        return ExtractedPost(
            originalUrl = parsedLink.rawUrl,
            canonicalUrl = parsedLink.normalizedUrl,
            platform = SocialPlatform.INSTAGRAM,
            authorName = fullName,
            authorHandle = username?.let { "@$it" },
            authorAvatarUrl = avatar,
            caption = caption,
            items = mediaItems
        )
    }

    private fun parseV1MediaNode(index: Int, node: JsonObject): MediaItem? {
        val imageCandidates = (node["image_versions2"] as? JsonObject)
            ?.get("candidates") as? JsonArray
        val thumb = (imageCandidates?.firstOrNull() as? JsonObject)?.str("url").orEmpty()

        val videoVersions = node["video_versions"] as? JsonArray
        if (videoVersions != null && videoVersions.isNotEmpty()) {
            val variants = videoVersions.mapIndexedNotNull { vIdx, vElem ->
                val vObj = vElem as? JsonObject ?: return@mapIndexedNotNull null
                val url = vObj.str("url") ?: return@mapIndexedNotNull null
                val w = vObj.int("width")
                val h = vObj.int("height")
                MediaVariant(
                    id = "ig_v1_vid_${index}_$vIdx",
                    label = h?.let { "${it}p" } ?: "Original",
                    url = url,
                    width = w,
                    height = h,
                    extension = "mp4"
                )
            }.sortedByDescending { it.height ?: 0 }.distinctBy { it.label }

            if (variants.isEmpty()) return null
            return MediaItem(
                index = index,
                type = MediaType.VIDEO,
                thumbnailUrl = thumb,
                variants = variants,
                durationSeconds = (node["video_duration"] as? JsonPrimitive)?.doubleOrNull
            )
        }

        val imgVariants = imageCandidates?.mapIndexedNotNull { iIdx, iElem ->
            val iObj = iElem as? JsonObject ?: return@mapIndexedNotNull null
            val url = iObj.str("url") ?: return@mapIndexedNotNull null
            val w = iObj.int("width")
            val h = iObj.int("height")
            MediaVariant(
                id = "ig_v1_img_${index}_$iIdx",
                label = if (w != null && h != null) "${w}x${h}" else "Original",
                url = url,
                width = w,
                height = h,
                extension = "jpg"
            )
        }.orEmpty()
            .sortedByDescending { (it.width ?: 0) * (it.height ?: 0) }
            .distinctBy { it.label }

        if (imgVariants.isEmpty()) return null
        return MediaItem(
            index = index,
            type = MediaType.IMAGE,
            thumbnailUrl = thumb.ifBlank { imgVariants.first().url },
            variants = imgVariants
        )
    }

    companion object {
        private const val IG_APP_ID = "936619743392459"
        private const val IG_SHORTCODE_DOC_ID = "8845758582119845"

        fun extractJsonBlock(source: String, marker: String): String? {
            val markerIdx = source.indexOf(marker)
            if (markerIdx < 0) return null
            val startIdx = source.indexOf('{', markerIdx + marker.length)
            if (startIdx < 0) return null
            var depth = 0
            var inString = false
            var escape = false
            for (i in startIdx until source.length) {
                val ch = source[i]
                if (escape) {
                    escape = false
                    continue
                }
                if (ch == '\\' && inString) {
                    escape = true
                    continue
                }
                if (ch == '"') {
                    inString = !inString
                } else if (!inString) {
                    if (ch == '{') depth++
                    else if (ch == '}') {
                        depth--
                        if (depth == 0) {
                            return source.substring(startIdx, i + 1)
                        }
                    }
                }
            }
            return null
        }
    }
}

private fun JsonObject.str(key: String): String? =
    (this[key] as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() && it != "null" }

private fun JsonObject.int(key: String): Int? =
    (this[key] as? JsonPrimitive)?.intOrNull
