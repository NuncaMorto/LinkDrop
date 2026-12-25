package com.linkdrop.app.data.extractor

import android.content.Context
import com.linkdrop.app.core.network.SessionCookieStore
import com.linkdrop.app.domain.model.ExtractedPost
import com.linkdrop.app.domain.model.ExtractionResult
import com.linkdrop.app.domain.model.MediaItem
import com.linkdrop.app.domain.model.MediaType
import com.linkdrop.app.domain.model.MediaVariant
import com.linkdrop.app.domain.model.SocialPlatform
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class YtDlpExtractor @Inject constructor(
    @ApplicationContext private val context: Context,
    private val json: Json,
    private val sessionCookieStore: SessionCookieStore
) : MediaExtractor {

    private val initMutex = Mutex()
    @Volatile
    private var ytDlpInitialized = false
    @Volatile
    private var ffmpegInitialized = false

    suspend fun ensureInitialized(): Result<Unit> = withContext(Dispatchers.IO) {
        if (ytDlpInitialized) return@withContext Result.success(Unit)
        initMutex.withLock {
            if (!ytDlpInitialized) {
                val res = runCatching {
                    YoutubeDL.getInstance().init(context)
                    ytDlpInitialized = true
                }
                if (res.isFailure) return@withContext res
            }
            if (!ffmpegInitialized) {
                runCatching {
                    FFmpeg.getInstance().init(context)
                    ffmpegInitialized = true
                }
            }
            Result.success(Unit)
        }
    }

    suspend fun ensureFfmpegInitialized(): Result<Unit> = withContext(Dispatchers.IO) {
        if (ffmpegInitialized) return@withContext Result.success(Unit)
        initMutex.withLock {
            if (ffmpegInitialized) return@withContext Result.success(Unit)
            runCatching {
                FFmpeg.getInstance().init(context)
                ffmpegInitialized = true
            }
        }
    }

    suspend fun getEngineVersion(): String = withContext(Dispatchers.IO) {
        ensureInitialized().onFailure { return@withContext "Não inicializado" }
        runCatching { YoutubeDL.getInstance().version(context) ?: "Desconhecida" }
            .getOrDefault("Desconhecida")
    }

    suspend fun updateEngine(): Result<String> = withContext(Dispatchers.IO) {
        ensureInitialized().onFailure { return@withContext Result.failure(it) }
        runCatching {
            val status = YoutubeDL.getInstance().updateYoutubeDL(context, YoutubeDL.UpdateChannel.STABLE)
            val version = YoutubeDL.getInstance().version(context).orEmpty()
            when (status) {
                YoutubeDL.UpdateStatus.DONE -> "Atualizado para $version"
                YoutubeDL.UpdateStatus.ALREADY_UP_TO_DATE -> "Já está na versão mais recente ($version)"
                else -> "Verificação concluída ($version)"
            }
        }
    }

    override suspend fun extract(parsedLink: ParsedLink): ExtractionResult = withContext(Dispatchers.IO) {
        val initResult = ensureInitialized()
        if (initResult.isFailure) {
            return@withContext ExtractionResult.Error(
                message = "Falha ao inicializar motor yt-dlp local: ${initResult.exceptionOrNull()?.localizedMessage}",
                cause = initResult.exceptionOrNull()
            )
        }

        val request = YoutubeDLRequest(parsedLink.normalizedUrl).apply {
            addOption("--dump-single-json")
            addOption("--no-warnings")
            sessionCookieStore.existingCookieFile(parsedLink.platform)?.let { cookieFile ->
                addOption("--cookies", cookieFile.absolutePath)
            }
        }

        val response = runCatching { YoutubeDL.getInstance().execute(request) }
        if (response.isFailure) {
            val err = response.exceptionOrNull()
            val msg = err?.message.orEmpty()
            if (msg.contains("login", ignoreCase = true) ||
                msg.contains("cookies", ignoreCase = true) ||
                msg.contains("private", ignoreCase = true) ||
                msg.contains("Sign in", ignoreCase = true)
            ) {
                if (parsedLink.platform != SocialPlatform.OTHER) {
                    return@withContext ExtractionResult.LoginRequired(
                        platform = parsedLink.platform,
                        reason = "Este conteúdo requer autenticação. Conecte sua conta ${parsedLink.platform.displayName} localmente para baixar."
                    )
                }
            }
            return@withContext ExtractionResult.Error(
                message = "Não foi possível extrair a mídia deste link. Verifique se o post é público ou conecte sua conta.",
                cause = err
            )
        }

        val rawOut = response.getOrThrow().out.trim()
        val jsonStart = rawOut.indexOf('{')
        if (jsonStart < 0) {
            return@withContext ExtractionResult.Error("Resposta vazia do motor de extração.")
        }

        return@withContext runCatching {
            val root = json.parseToJsonElement(rawOut.substring(jsonStart)) as? JsonObject
                ?: throw IllegalArgumentException("JSON raiz inválido")
            parseYtDlpJson(root, parsedLink)
        }.fold(
            onSuccess = { post ->
                if (post.items.isEmpty()) {
                    ExtractionResult.Error("Nenhuma mídia baixável encontrada neste link.")
                } else {
                    ExtractionResult.Success(post)
                }
            },
            onFailure = { e ->
                ExtractionResult.Error("Erro ao interpretar metadados da mídia: ${e.localizedMessage}", e)
            }
        )
    }

    internal fun parseYtDlpJson(root: JsonObject, parsedLink: ParsedLink): ExtractedPost {
        val entries = root["entries"] as? JsonArray
        val nodes = if (entries != null && entries.isNotEmpty()) {
            entries.mapNotNull { it as? JsonObject }
        } else {
            listOf(root)
        }

        val items = nodes.mapIndexedNotNull { idx, node -> parseSingleEntry(idx, node) }
        val uploader = root.safeStr("uploader") ?: root.safeStr("channel")
        val handle = root.safeStr("uploader_id")?.let { if (it.startsWith("@")) it else "@$it" }
        val title = root.safeStr("description")?.takeIf { it.isNotBlank() } ?: root.safeStr("title")

        return ExtractedPost(
            originalUrl = parsedLink.rawUrl,
            canonicalUrl = parsedLink.normalizedUrl,
            platform = parsedLink.platform,
            authorName = uploader,
            authorHandle = handle,
            caption = title,
            items = items
        )
    }

    private fun parseSingleEntry(index: Int, node: JsonObject): MediaItem? {
        val thumb = node.safeStr("thumbnail").orEmpty()
        val duration = (node["duration"] as? JsonPrimitive)?.doubleOrNull
        val formats = node["formats"] as? JsonArray

        val variants = mutableListOf<MediaVariant>()
        formats?.forEach { elem ->
            val fObj = elem as? JsonObject ?: return@forEach
            val vcodec = fObj.safeStr("vcodec").orEmpty()
            val acodec = fObj.safeStr("acodec").orEmpty()
            val ext = fObj.safeStr("ext").orEmpty()
            val formatId = fObj.safeStr("format_id") ?: return@forEach
            val height = fObj.safeInt("height")
            val width = fObj.safeInt("width")
            val filesize = (fObj["filesize"] as? JsonPrimitive)?.longOrNull
                ?: (fObj["filesize_approx"] as? JsonPrimitive)?.longOrNull
            val url = fObj.safeStr("url") ?: return@forEach

            if (vcodec != "none" && height != null && height >= 144) {
                val needsMerge = acodec == "none" || acodec.isBlank()
                val ytSelector = if (needsMerge) "$formatId+bestaudio/best" else formatId
                variants += MediaVariant(
                    id = "yt_${index}_$formatId",
                    label = "${height}p",
                    url = url,
                    width = width,
                    height = height,
                    estimatedBytes = filesize,
                    extension = if (ext in setOf("mp4", "webm", "mkv")) "mp4" else ext.ifBlank { "mp4" },
                    requiresYtDlp = true,
                    ytDlpFormatId = ytSelector
                )
            }
        }

        val curated = variants
            .sortedWith(compareByDescending<MediaVariant> { it.height ?: 0 }.thenByDescending { it.estimatedBytes ?: 0L })
            .distinctBy { it.label }
            .take(4)
            .toMutableList()

        if (curated.isEmpty()) {
            val directUrl = node.safeStr("url") ?: return null
            val ext = node.safeStr("ext").orEmpty().ifBlank { "mp4" }
            val isImage = ext.lowercase() in setOf("jpg", "jpeg", "png", "webp")
            curated += MediaVariant(
                id = "yt_best_$index",
                label = "Melhor disponível",
                url = directUrl,
                width = node.safeInt("width"),
                height = node.safeInt("height"),
                extension = ext,
                requiresYtDlp = !isImage,
                ytDlpFormatId = "bestvideo+bestaudio/best"
            )
            return MediaItem(
                index = index,
                type = if (isImage) MediaType.IMAGE else MediaType.VIDEO,
                thumbnailUrl = thumb.ifBlank { directUrl },
                variants = curated,
                durationSeconds = duration
            )
        }

        return MediaItem(
            index = index,
            type = MediaType.VIDEO,
            thumbnailUrl = thumb,
            variants = curated,
            durationSeconds = duration
        )
    }
}

private fun JsonObject.safeStr(key: String): String? =
    (this[key] as? JsonPrimitive)?.takeIf { it.isString || it.content != "null" }?.content?.takeIf { it.isNotBlank() && it != "null" }

private fun JsonObject.safeInt(key: String): Int? =
    (this[key] as? JsonPrimitive)?.intOrNull
