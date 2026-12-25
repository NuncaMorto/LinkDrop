package com.linkdrop.app.data.downloader

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.linkdrop.app.MainActivity
import com.linkdrop.app.R
import com.linkdrop.app.core.network.SessionCookieStore
import com.linkdrop.app.core.storage.MediaStoreSaver
import com.linkdrop.app.data.extractor.YtDlpExtractor
import com.linkdrop.app.data.local.DownloadDao
import com.linkdrop.app.data.local.DownloadEntity
import com.linkdrop.app.domain.model.DownloadRecord
import com.linkdrop.app.domain.model.MediaType
import com.linkdrop.app.domain.model.SocialPlatform
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

@HiltWorker
class MediaDownloadWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val okHttpClient: OkHttpClient,
    private val ytDlpExtractor: YtDlpExtractor,
    private val sessionCookieStore: SessionCookieStore,
    private val gifConverter: GifConverter,
    private val mediaStoreSaver: MediaStoreSaver,
    private val downloadDao: DownloadDao
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val sourceUrl = inputData.getString(KEY_SOURCE_URL) ?: return@withContext Result.failure()
        val mediaUrl = inputData.getString(KEY_MEDIA_URL) ?: return@withContext Result.failure()
        val platform = runCatching {
            SocialPlatform.valueOf(inputData.getString(KEY_PLATFORM).orEmpty())
        }.getOrDefault(SocialPlatform.OTHER)
        val mediaType = runCatching {
            MediaType.valueOf(inputData.getString(KEY_MEDIA_TYPE).orEmpty())
        }.getOrDefault(MediaType.VIDEO)
        val extension = inputData.getString(KEY_EXTENSION)?.ifBlank { "mp4" } ?: "mp4"
        val requiresYtDlp = inputData.getBoolean(KEY_REQUIRES_YTDLP, false)
        val ytDlpFormat = inputData.getString(KEY_YTDLP_FORMAT)
        val convertToGif = inputData.getBoolean(KEY_CONVERT_TO_GIF, false)
        val authorName = inputData.getString(KEY_AUTHOR_NAME)
        val authorHandle = inputData.getString(KEY_AUTHOR_HANDLE)
        val caption = inputData.getString(KEY_CAPTION)
        val thumbnailUrl = inputData.getString(KEY_THUMBNAIL_URL)
        val width = inputData.getInt(KEY_WIDTH, -1).takeIf { it > 0 }
        val height = inputData.getInt(KEY_HEIGHT, -1).takeIf { it > 0 }
        val duration = inputData.getDouble(KEY_DURATION, -1.0).takeIf { it > 0.0 }
        val itemIndex = inputData.getInt(KEY_ITEM_INDEX, 0)

        val title = buildString {
            append(platform.displayName)
            authorHandle?.let { append(" • ").append(it) }
        }

        val notifId = id.hashCode().and(0x7FFFFFFF).coerceAtLeast(1001)
        runCatching { setForeground(createForegroundInfo(notifId, title, "Iniciando download...", 0, true)) }
        setProgress(workDataOf(OUT_PROGRESS to 0f, OUT_STATUS to "Iniciando download..."))

        val workDir = File(applicationContext.cacheDir, "temp_media/${id}").apply { mkdirs() }
        try {
            val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date())
            val safeHandle = (authorHandle ?: platform.name.lowercase())
                .replace(Regex("[^A-Za-z0-9_-]"), "")
                .take(24)
                .ifBlank { "media" }
            val baseName = "LinkDrop_${safeHandle}_${timestamp}_${itemIndex + 1}"

            val downloadedFile: File = if (requiresYtDlp) {
                downloadViaYtDlp(
                    sourceUrl = sourceUrl,
                    formatSelector = ytDlpFormat,
                    platform = platform,
                    workDir = workDir,
                    baseName = baseName,
                    notifId = notifId,
                    title = title
                )
            } else {
                downloadViaOkHttp(
                    mediaUrl = mediaUrl,
                    destFile = File(workDir, "$baseName.$extension"),
                    notifId = notifId,
                    title = title
                )
            }

            var finalFile = downloadedFile
            var finalExt = downloadedFile.extension.lowercase().ifBlank { extension }
            var finalMediaType = mediaType

            if (convertToGif && finalExt in setOf("mp4", "webm", "mkv")) {
                setProgress(workDataOf(OUT_PROGRESS to 0.85f, OUT_STATUS to "Convertendo para .GIF..."))
                runCatching { setForeground(createForegroundInfo(notifId, title, "Convertendo para .GIF...", 85, true)) }
                val gifFile = File(workDir, "$baseName.gif")
                finalFile = gifConverter.convertMp4ToGif(downloadedFile, gifFile)
                finalExt = "gif"
                finalMediaType = MediaType.GIF
            }

            setProgress(workDataOf(OUT_PROGRESS to 0.95f, OUT_STATUS to "Salvando na Galeria..."))
            val mimeType = mimeTypeFor(finalExt, finalMediaType)
            val saved = mediaStoreSaver.saveToGallery(
                sourceFile = finalFile,
                displayName = "$baseName.$finalExt",
                mimeType = mimeType
            )

            val record = DownloadRecord(
                sourceUrl = sourceUrl,
                platform = platform,
                mediaType = finalMediaType,
                authorName = authorName,
                authorHandle = authorHandle,
                caption = caption,
                fileName = saved.fileName,
                mimeType = saved.mimeType,
                mediaStoreUri = saved.uri.toString(),
                thumbnailUrl = thumbnailUrl,
                fileSizeBytes = saved.sizeBytes,
                width = width,
                height = height,
                durationSeconds = duration,
                downloadedAtMillis = System.currentTimeMillis()
            )
            val recordId = downloadDao.insert(DownloadEntity.fromDomain(record))

            setProgress(workDataOf(OUT_PROGRESS to 1f, OUT_STATUS to "Salvo na Galeria!"))
            Result.success(
                workDataOf(
                    OUT_RECORD_ID to recordId,
                    OUT_MEDIA_URI to saved.uri.toString(),
                    OUT_FILE_NAME to saved.fileName
                )
            )
        } catch (e: CancellationException) {
            runCatching { YoutubeDL.getInstance().destroyProcessById(id.toString()) }
            throw e
        } catch (e: Exception) {
            Result.failure(
                workDataOf(OUT_ERROR to (e.localizedMessage ?: "Falha ao baixar mídia"))
            )
        } finally {
            workDir.deleteRecursively()
        }
    }

    private suspend fun downloadViaOkHttp(
        mediaUrl: String,
        destFile: File,
        notifId: Int,
        title: String
    ): File {
        val request = Request.Builder().url(mediaUrl).get().build()
        okHttpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("Erro HTTP ${response.code} ao baixar mídia")
            }
            val body = response.body
            val total = body.contentLength()
            var downloaded = 0L
            var lastEmit = 0L

            body.byteStream().use { input ->
                destFile.outputStream().use { output ->
                    val buffer = ByteArray(32 * 1024)
                    while (true) {
                        if (isStopped) throw CancellationException("Download cancelado")
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloaded += read

                        val now = System.currentTimeMillis()
                        if (now - lastEmit >= 250L) {
                            lastEmit = now
                            val fraction = if (total > 0L) {
                                (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 0.9f)
                            } else {
                                -1f
                            }
                            val pct = if (fraction >= 0f) (fraction * 100).toInt() else 0
                            val status = if (fraction >= 0f) "Baixando $pct%" else "Baixando..."
                            setProgress(workDataOf(OUT_PROGRESS to fraction, OUT_STATUS to status))
                            runCatching {
                                setForeground(createForegroundInfo(notifId, title, status, pct, fraction < 0f))
                            }
                        }
                    }
                }
            }
        }
        return destFile
    }

    private suspend fun downloadViaYtDlp(
        sourceUrl: String,
        formatSelector: String?,
        platform: SocialPlatform,
        workDir: File,
        baseName: String,
        notifId: Int,
        title: String
    ): File {
        ytDlpExtractor.ensureInitialized().getOrThrow()
        val outputTemplate = File(workDir, "$baseName.%(ext)s").absolutePath
        val request = YoutubeDLRequest(sourceUrl).apply {
            addOption("-o", outputTemplate)
            addOption("--no-playlist")
            addOption("--merge-output-format", "mp4")
            if (!formatSelector.isNullOrBlank()) {
                addOption("-f", formatSelector)
            } else {
                addOption("-f", "bestvideo[ext=mp4]+bestaudio[ext=m4a]/best[ext=mp4]/best")
            }
            sessionCookieStore.existingCookieFile(platform)?.let { cookieFile ->
                addOption("--cookies", cookieFile.absolutePath)
            }
        }

        val lastEmit = AtomicLong(0L)
        YoutubeDL.getInstance().execute(request, id.toString()) { progress, eta, _ ->
            if (isStopped) {
                runCatching { YoutubeDL.getInstance().destroyProcessById(id.toString()) }
                return@execute
            }
            val now = System.currentTimeMillis()
            if (now - lastEmit.get() < 250L && progress < 100f) return@execute
            lastEmit.set(now)

            val fraction = (progress / 100f).coerceIn(0f, 0.9f)
            val pct = progress.toInt().coerceIn(0, 100)
            val etaStr = if (eta > 0) " • ${eta}s" else ""
            val status = "Baixando $pct%$etaStr"
            setProgressAsync(workDataOf(OUT_PROGRESS to fraction, OUT_STATUS to status))
            runCatching {
                setForegroundAsync(createForegroundInfo(notifId, title, status, pct, progress < 0f))
            }
        }

        return workDir.listFiles()
            ?.filter { it.isFile && !it.name.endsWith(".part") && !it.name.endsWith(".ytdl") }
            ?.maxByOrNull { it.length() }
            ?: throw IOException("yt-dlp concluiu mas nenhum arquivo foi gerado.")
    }

    private fun mimeTypeFor(ext: String, mediaType: MediaType): String = when (ext.lowercase()) {
        "jpg", "jpeg" -> "image/jpeg"
        "png" -> "image/png"
        "webp" -> "image/webp"
        "gif" -> "image/gif"
        "webm" -> "video/webm"
        "mkv" -> "video/x-matroska"
        else -> if (mediaType == MediaType.IMAGE) "image/jpeg" else "video/mp4"
    }

    private fun createForegroundInfo(
        notificationId: Int,
        title: String,
        status: String,
        progressPct: Int,
        indeterminate: Boolean
    ): ForegroundInfo {
        ensureNotificationChannel()
        val openIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            applicationContext,
            notificationId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_download)
            .setContentTitle(title)
            .setContentText(status)
            .setContentIntent(contentPendingIntent)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setProgress(100, progressPct, indeterminate)
            .build()

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(
                notificationId,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            ForegroundInfo(notificationId, notification)
        }
    }

    private fun ensureNotificationChannel() {
        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Downloads de Mídia",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Progresso dos downloads do LinkDrop"
        }
        manager.createNotificationChannel(channel)
    }

    companion object {
        const val CHANNEL_ID = "linkdrop_downloads"
        const val TAG_MEDIA_DOWNLOAD = "linkdrop_media_download"

        const val KEY_SOURCE_URL = "source_url"
        const val KEY_MEDIA_URL = "media_url"
        const val KEY_PLATFORM = "platform"
        const val KEY_MEDIA_TYPE = "media_type"
        const val KEY_EXTENSION = "extension"
        const val KEY_REQUIRES_YTDLP = "requires_ytdlp"
        const val KEY_YTDLP_FORMAT = "ytdlp_format"
        const val KEY_CONVERT_TO_GIF = "convert_to_gif"
        const val KEY_AUTHOR_NAME = "author_name"
        const val KEY_AUTHOR_HANDLE = "author_handle"
        const val KEY_CAPTION = "caption"
        const val KEY_THUMBNAIL_URL = "thumbnail_url"
        const val KEY_WIDTH = "width"
        const val KEY_HEIGHT = "height"
        const val KEY_DURATION = "duration"
        const val KEY_ITEM_INDEX = "item_index"
        const val KEY_TITLE = "display_title"

        const val OUT_PROGRESS = "progress"
        const val OUT_STATUS = "status"
        const val OUT_RECORD_ID = "record_id"
        const val OUT_MEDIA_URI = "media_uri"
        const val OUT_FILE_NAME = "file_name"
        const val OUT_ERROR = "error"
    }
}
