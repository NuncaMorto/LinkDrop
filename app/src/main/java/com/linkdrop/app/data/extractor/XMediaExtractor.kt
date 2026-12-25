package com.linkdrop.app.data.extractor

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
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class XMediaExtractor @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val json: Json,
    private val ytDlpExtractor: YtDlpExtractor
) : MediaExtractor {

    internal var fxApiBaseUrl: String = "https://api.fxtwitter.com"
    internal var vxApiBaseUrl: String = "https://api.vxtwitter.com"
    internal var syndicationBaseUrl: String = "https://cdn.syndication.twimg.com"

    override suspend fun extract(parsedLink: ParsedLink): ExtractionResult = withContext(Dispatchers.IO) {
        val tweetId = parsedLink.xTweetId
            ?: return@withContext ytDlpExtractor.extract(parsedLink)

        // 1) Primary: FxTwitter API (supports photos, carousels, videos with variants, GIFs, quote tweets)
        val fxResult = runCatching { fetchFromFxTwitter(tweetId, parsedLink) }.getOrNull()
        if (fxResult != null && fxResult.items.isNotEmpty()) {
            return@withContext ExtractionResult.Success(fxResult)
        }

        // 2) Fallback 1: VxTwitter API
        val vxResult = runCatching { fetchFromVxTwitter(tweetId, parsedLink) }.getOrNull()
        if (vxResult != null && vxResult.items.isNotEmpty()) {
            return@withContext ExtractionResult.Success(vxResult)
        }

        // 3) Fallback 2: Official Twitter Syndication Embed JSON
        val synResult = runCatching { fetchFromSyndication(tweetId, parsedLink) }.getOrNull()
        if (synResult != null && synResult.items.isNotEmpty()) {
            return@withContext ExtractionResult.Success(synResult)
        }

        // 4) Fallback 3: yt-dlp (supports authenticated / age-restricted tweets via local X cookies)
        ytDlpExtractor.extract(parsedLink)
    }

    private fun fetchFromFxTwitter(tweetId: String, parsedLink: ParsedLink): ExtractedPost? {
        val request = Request.Builder()
            .url("${fxApiBaseUrl.trimEnd('/')}/status/$tweetId")
            .header("Accept", "application/json")
            .build()
        okHttpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            val body = response.body.string()
            val root = json.parseToJsonElement(body) as? JsonObject ?: return null
            val tweet = root["tweet"] as? JsonObject ?: return null

            val author = tweet["author"] as? JsonObject
            val authorName = author?.str("name")
            val authorHandle = author?.str("screen_name")?.let { "@$it" }
            val avatar = author?.str("avatar_url")
            val caption = tweet.str("text")

            val mediaObj = tweet["media"] as? JsonObject
                ?: (tweet["quote"] as? JsonObject)?.get("media") as? JsonObject
                ?: return null

            val items = parseFxMediaObject(mediaObj)
            if (items.isEmpty()) return null

            return ExtractedPost(
                originalUrl = parsedLink.rawUrl,
                canonicalUrl = parsedLink.normalizedUrl,
                platform = SocialPlatform.X,
                authorName = authorName,
                authorHandle = authorHandle,
                authorAvatarUrl = avatar,
                caption = caption,
                items = items
            )
        }
    }

    private fun parseFxMediaObject(mediaObj: JsonObject): List<MediaItem> {
        val result = mutableListOf<MediaItem>()
        val allArray = mediaObj["all"] as? JsonArray
        if (allArray != null && allArray.isNotEmpty()) {
            allArray.forEachIndexed { idx, elem ->
                val obj = elem as? JsonObject ?: return@forEachIndexed
                parseFxMediaItem(idx, obj)?.let { result += it }
            }
            return result
        }

        val photos = mediaObj["photos"] as? JsonArray
        photos?.forEach { elem ->
            (elem as? JsonObject)?.let { parseFxPhoto(result.size, it) }?.let { result += it }
        }
        val videos = mediaObj["videos"] as? JsonArray
        videos?.forEach { elem ->
            (elem as? JsonObject)?.let { parseFxVideo(result.size, it) }?.let { result += it }
        }
        return result
    }

    private fun parseFxMediaItem(index: Int, obj: JsonObject): MediaItem? {
        return when (obj.str("type")?.lowercase()) {
            "photo" -> parseFxPhoto(index, obj)
            "gif", "video" -> parseFxVideo(index, obj)
            else -> null
        }
    }

    private fun parseFxPhoto(index: Int, obj: JsonObject): MediaItem? {
        val rawUrl = obj.str("url") ?: return null
        val origUrl = upgradeTwitterImageToOrig(rawUrl)
        val width = obj.int("width")
        val height = obj.int("height")
        val ext = guessImageExtension(origUrl)
        val variants = buildList {
            add(
                MediaVariant(
                    id = "orig_$index",
                    label = if (width != null && height != null) "Original (${width}x${height})" else "Original",
                    url = origUrl,
                    width = width,
                    height = height,
                    extension = ext
                )
            )
            if (origUrl != rawUrl) {
                add(
                    MediaVariant(
                        id = "std_$index",
                        label = "Padrão",
                        url = rawUrl,
                        width = width,
                        height = height,
                        extension = ext
                    )
                )
            }
        }
        return MediaItem(
            index = index,
            type = MediaType.IMAGE,
            thumbnailUrl = rawUrl,
            variants = variants
        )
    }

    private fun parseFxVideo(index: Int, obj: JsonObject): MediaItem? {
        val isGif = obj.str("type").equals("gif", ignoreCase = true)
        val thumb = obj.str("thumbnail_url") ?: ""
        val duration = (obj["duration"] as? JsonPrimitive)?.doubleOrNull
        val baseWidth = obj.int("width")
        val baseHeight = obj.int("height")

        val mp4Variants = mutableListOf<MediaVariant>()
        val rawVariants = obj["variants"] as? JsonArray
        rawVariants?.forEachIndexed { vIdx, elem ->
            val vObj = elem as? JsonObject ?: return@forEachIndexed
            val contentType = vObj.str("content_type").orEmpty()
            val vUrl = vObj.str("url") ?: return@forEachIndexed
            if (contentType.contains("mp4", ignoreCase = true) || vUrl.contains(".mp4", ignoreCase = true)) {
                val bitrate = (vObj["bitrate"] as? JsonPrimitive)?.longOrNull?.div(1000)?.toInt()
                val dims = extractDimensionsFromTwitterUrl(vUrl)
                val w = dims?.first ?: baseWidth
                val h = dims?.second ?: baseHeight
                val label = when {
                    isGif -> "MP4 (Original)"
                    h != null -> "${h}p"
                    bitrate != null -> "${bitrate} kbps"
                    else -> "MP4 #${vIdx + 1}"
                }
                mp4Variants += MediaVariant(
                    id = "x_v_${index}_$vIdx",
                    label = label,
                    url = vUrl,
                    width = w,
                    height = h,
                    bitrateKbps = bitrate,
                    extension = "mp4"
                )
            }
        }

        if (mp4Variants.isEmpty()) {
            val directUrl = obj.str("url") ?: return null
            mp4Variants += MediaVariant(
                id = "x_v_${index}_0",
                label = if (isGif) "MP4 (Original)" else (baseHeight?.let { "${it}p" } ?: "Original"),
                url = directUrl,
                width = baseWidth,
                height = baseHeight,
                extension = "mp4"
            )
        }

        val sorted = mp4Variants
            .sortedWith(compareByDescending<MediaVariant> { it.height ?: 0 }.thenByDescending { it.bitrateKbps ?: 0 })
            .distinctBy { it.label }

        return MediaItem(
            index = index,
            type = if (isGif) MediaType.GIF else MediaType.VIDEO,
            thumbnailUrl = thumb,
            variants = sorted,
            durationSeconds = duration,
            isGifSourceMp4 = isGif
        )
    }

    private fun fetchFromVxTwitter(tweetId: String, parsedLink: ParsedLink): ExtractedPost? {
        val request = Request.Builder()
            .url("${vxApiBaseUrl.trimEnd('/')}/Twitter/status/$tweetId")
            .header("Accept", "application/json")
            .build()
        okHttpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            val body = response.body.string()
            val root = json.parseToJsonElement(body) as? JsonObject ?: return null
            val mediaExtended = root["media_extended"] as? JsonArray ?: return null

            val items = mediaExtended.mapIndexedNotNull { idx, elem ->
                val obj = elem as? JsonObject ?: return@mapIndexedNotNull null
                val typeStr = obj.str("type")?.lowercase()
                val url = obj.str("url") ?: return@mapIndexedNotNull null
                val thumb = obj.str("thumbnail_url") ?: url
                val size = obj["size"] as? JsonObject
                val w = size?.int("width")
                val h = size?.int("height")
                when (typeStr) {
                    "image" -> {
                        val orig = upgradeTwitterImageToOrig(url)
                        MediaItem(
                            index = idx,
                            type = MediaType.IMAGE,
                            thumbnailUrl = thumb,
                            variants = listOf(
                                MediaVariant(
                                    id = "vx_img_$idx",
                                    label = if (w != null && h != null) "Original (${w}x${h})" else "Original",
                                    url = orig,
                                    width = w,
                                    height = h,
                                    extension = guessImageExtension(orig)
                                )
                            )
                        )
                    }
                    "gif", "video" -> {
                        val isGif = typeStr == "gif"
                        MediaItem(
                            index = idx,
                            type = if (isGif) MediaType.GIF else MediaType.VIDEO,
                            thumbnailUrl = thumb,
                            variants = listOf(
                                MediaVariant(
                                    id = "vx_vid_$idx",
                                    label = if (isGif) "MP4 (Original)" else (h?.let { "${it}p" } ?: "Original"),
                                    url = url,
                                    width = w,
                                    height = h,
                                    extension = "mp4"
                                )
                            ),
                            durationSeconds = (obj["duration_millis"] as? JsonPrimitive)?.doubleOrNull?.div(1000.0),
                            isGifSourceMp4 = isGif
                        )
                    }
                    else -> null
                }
            }

            if (items.isEmpty()) return null
            return ExtractedPost(
                originalUrl = parsedLink.rawUrl,
                canonicalUrl = parsedLink.normalizedUrl,
                platform = SocialPlatform.X,
                authorName = root.str("user_name"),
                authorHandle = root.str("user_screen_name")?.let { "@$it" },
                authorAvatarUrl = root.str("user_profile_image_url"),
                caption = root.str("text"),
                items = items
            )
        }
    }

    private fun fetchFromSyndication(tweetId: String, parsedLink: ParsedLink): ExtractedPost? {
        val token = computeSyndicationToken(tweetId)
        val request = Request.Builder()
            .url("${syndicationBaseUrl.trimEnd('/')}/tweet-result?id=$tweetId&lang=en&token=$token")
            .header("Accept", "application/json")
            .build()
        okHttpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            val body = response.body.string()
            val root = json.parseToJsonElement(body) as? JsonObject ?: return null
            val mediaDetails = root["mediaDetails"] as? JsonArray ?: return null

            val items = mediaDetails.mapIndexedNotNull { idx, elem ->
                val obj = elem as? JsonObject ?: return@mapIndexedNotNull null
                val typeStr = obj.str("type")?.lowercase()
                val mediaUrl = obj.str("media_url_https") ?: return@mapIndexedNotNull null
                when (typeStr) {
                    "photo" -> {
                        val orig = upgradeTwitterImageToOrig(mediaUrl)
                        MediaItem(
                            index = idx,
                            type = MediaType.IMAGE,
                            thumbnailUrl = mediaUrl,
                            variants = listOf(
                                MediaVariant(
                                    id = "syn_img_$idx",
                                    label = "Original",
                                    url = orig,
                                    extension = guessImageExtension(orig)
                                )
                            )
                        )
                    }
                    "animated_gif", "video" -> {
                        val isGif = typeStr == "animated_gif"
                        val videoInfo = obj["video_info"] as? JsonObject
                        val duration = (videoInfo?.get("duration_millis") as? JsonPrimitive)?.doubleOrNull?.div(1000.0)
                        val variantsArr = videoInfo?.get("variants") as? JsonArray
                        val mp4s = variantsArr?.mapIndexedNotNull { vIdx, vElem ->
                            val vObj = vElem as? JsonObject ?: return@mapIndexedNotNull null
                            if (!vObj.str("content_type").orEmpty().contains("mp4")) return@mapIndexedNotNull null
                            val vUrl = vObj.str("url") ?: return@mapIndexedNotNull null
                            val dims = extractDimensionsFromTwitterUrl(vUrl)
                            val bitrate = (vObj["bitrate"] as? JsonPrimitive)?.longOrNull?.div(1000)?.toInt()
                            MediaVariant(
                                id = "syn_v_${idx}_$vIdx",
                                label = if (isGif) "MP4 (Original)" else (dims?.second?.let { "${it}p" } ?: "MP4"),
                                url = vUrl,
                                width = dims?.first,
                                height = dims?.second,
                                bitrateKbps = bitrate,
                                extension = "mp4"
                            )
                        }.orEmpty()
                            .sortedWith(compareByDescending<MediaVariant> { it.height ?: 0 }.thenByDescending { it.bitrateKbps ?: 0 })
                            .distinctBy { it.label }

                        if (mp4s.isEmpty()) return@mapIndexedNotNull null
                        MediaItem(
                            index = idx,
                            type = if (isGif) MediaType.GIF else MediaType.VIDEO,
                            thumbnailUrl = mediaUrl,
                            variants = mp4s,
                            durationSeconds = duration,
                            isGifSourceMp4 = isGif
                        )
                    }
                    else -> null
                }
            }
            if (items.isEmpty()) return null
            val user = root["user"] as? JsonObject
            return ExtractedPost(
                originalUrl = parsedLink.rawUrl,
                canonicalUrl = parsedLink.normalizedUrl,
                platform = SocialPlatform.X,
                authorName = user?.str("name"),
                authorHandle = user?.str("screen_name")?.let { "@$it" },
                authorAvatarUrl = user?.str("profile_image_url_https"),
                caption = root.str("text"),
                items = items
            )
        }
    }

    companion object {
        private val twitterDimsRegex = Regex("""/(\d{2,4})x(\d{2,4})/""")

        fun computeSyndicationToken(tweetId: String): String {
            val numeric = tweetId.toDoubleOrNull() ?: return "4c2mmul6mnh"
            val value = (numeric / 1e15) * Math.PI
            val intPart = value.toLong()
            var frac = value - intPart
            val digits = StringBuilder(intPart.toString(36))
            repeat(12) {
                frac *= 36.0
                val d = frac.toInt().coerceIn(0, 35)
                digits.append(d.toString(36))
                frac -= d
            }
            return digits.toString().replace("0", "").take(11).ifEmpty { "4c2mmul6mnh" }
        }

        fun upgradeTwitterImageToOrig(url: String): String {
            if (!url.contains("pbs.twimg.com", ignoreCase = true)) return url
            val queryFormat = url.toHttpUrlOrNull()?.queryParameter("format")?.lowercase()
            val base = url.substringBefore("?")
            val ext = when {
                queryFormat in setOf("png", "webp", "jpg", "jpeg") -> if (queryFormat == "jpeg") "jpg" else queryFormat!!
                base.endsWith(".png", ignoreCase = true) -> "png"
                base.endsWith(".webp", ignoreCase = true) -> "webp"
                else -> "jpg"
            }
            return "$base?format=$ext&name=orig"
        }

        fun extractDimensionsFromTwitterUrl(url: String): Pair<Int, Int>? {
            val match = twitterDimsRegex.find(url) ?: return null
            val w = match.groupValues[1].toIntOrNull() ?: return null
            val h = match.groupValues[2].toIntOrNull() ?: return null
            return w to h
        }

        fun guessImageExtension(url: String): String {
            val lower = url.lowercase()
            return when {
                lower.contains("format=png") || lower.substringBefore("?").endsWith(".png") -> "png"
                lower.contains("format=webp") || lower.substringBefore("?").endsWith(".webp") -> "webp"
                else -> "jpg"
            }
        }
    }
}

private fun JsonObject.str(key: String): String? =
    (this[key] as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() && it != "null" }

private fun JsonObject.int(key: String): Int? =
    (this[key] as? JsonPrimitive)?.intOrNull
