package com.linkdrop.app.data.downloader

import android.content.Context
import androidx.work.Constraints
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.linkdrop.app.core.storage.MediaStoreSaver
import com.linkdrop.app.data.local.DownloadDao
import com.linkdrop.app.domain.model.ActiveDownload
import com.linkdrop.app.domain.model.DownloadRecord
import com.linkdrop.app.domain.model.ExtractedPost
import com.linkdrop.app.domain.model.MediaItem
import com.linkdrop.app.domain.model.MediaType
import com.linkdrop.app.domain.model.MediaVariant
import com.linkdrop.app.domain.model.SocialPlatform
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

data class DownloadSelection(
    val item: MediaItem,
    val variant: MediaVariant,
    val convertToRealGif: Boolean
)

@Singleton
class DownloadRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val downloadDao: DownloadDao,
    private val mediaStoreSaver: MediaStoreSaver
) {
    private val workManager: WorkManager
        get() = WorkManager.getInstance(context)

    fun observeHistory(): Flow<List<DownloadRecord>> =
        downloadDao.observeAll().map { list -> list.map { it.toDomain() } }

    suspend fun getRecord(id: Long): DownloadRecord? =
        downloadDao.getById(id)?.toDomain()

    suspend fun deleteRecord(record: DownloadRecord, alsoDeleteFile: Boolean) {
        if (alsoDeleteFile) {
            mediaStoreSaver.deleteFromGallery(record.mediaStoreUri)
        }
        downloadDao.deleteById(record.id)
    }

    fun observeActiveDownloads(): Flow<List<ActiveDownload>> =
        workManager.getWorkInfosByTagFlow(MediaDownloadWorker.TAG_MEDIA_DOWNLOAD).map { infos ->
            infos.filter {
                it.state == WorkInfo.State.ENQUEUED ||
                    it.state == WorkInfo.State.RUNNING ||
                    it.state == WorkInfo.State.FAILED
            }.map { info ->
                val rawProgress = info.progress.getFloat(MediaDownloadWorker.OUT_PROGRESS, -1f)
                val statusText = when (info.state) {
                    WorkInfo.State.ENQUEUED -> "Na fila..."
                    WorkInfo.State.FAILED -> info.outputData.getString(MediaDownloadWorker.OUT_ERROR) ?: "Falha no download"
                    else -> info.progress.getString(MediaDownloadWorker.OUT_STATUS) ?: "Baixando..."
                }
                val platformTag = info.tags.firstOrNull { it.startsWith("platform:") }
                    ?.removePrefix("platform:")
                    ?.let { runCatching { SocialPlatform.valueOf(it) }.getOrNull() }
                    ?: SocialPlatform.OTHER
                val typeTag = info.tags.firstOrNull { it.startsWith("type:") }
                    ?.removePrefix("type:")
                    ?.let { runCatching { MediaType.valueOf(it) }.getOrNull() }
                    ?: MediaType.VIDEO
                val titleTag = info.tags.firstOrNull { it.startsWith("title:") }
                    ?.removePrefix("title:")
                    ?: platformTag.displayName

                ActiveDownload(
                    workId = info.id.toString(),
                    title = titleTag,
                    platform = platformTag,
                    mediaType = typeTag,
                    progress = rawProgress.coerceIn(0f, 1f),
                    statusText = statusText,
                    isIndeterminate = rawProgress < 0f && info.state != WorkInfo.State.FAILED,
                    isFailed = info.state == WorkInfo.State.FAILED,
                    errorMessage = info.outputData.getString(MediaDownloadWorker.OUT_ERROR)
                )
            }
        }

    fun enqueueDownloads(post: ExtractedPost, selections: List<DownloadSelection>) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        selections.forEach { sel ->
            val title = buildString {
                append(post.platform.displayName)
                post.authorHandle?.let { append(" ").append(it) }
                if (selections.size > 1) append(" (#${sel.item.index + 1})")
            }

            val data = workDataOf(
                MediaDownloadWorker.KEY_SOURCE_URL to post.canonicalUrl,
                MediaDownloadWorker.KEY_MEDIA_URL to sel.variant.url,
                MediaDownloadWorker.KEY_PLATFORM to post.platform.name,
                MediaDownloadWorker.KEY_MEDIA_TYPE to sel.item.type.name,
                MediaDownloadWorker.KEY_EXTENSION to sel.variant.extension,
                MediaDownloadWorker.KEY_REQUIRES_YTDLP to sel.variant.requiresYtDlp,
                MediaDownloadWorker.KEY_YTDLP_FORMAT to sel.variant.ytDlpFormatId,
                MediaDownloadWorker.KEY_CONVERT_TO_GIF to sel.convertToRealGif,
                MediaDownloadWorker.KEY_AUTHOR_NAME to post.authorName,
                MediaDownloadWorker.KEY_AUTHOR_HANDLE to post.authorHandle,
                MediaDownloadWorker.KEY_CAPTION to post.caption?.take(500),
                MediaDownloadWorker.KEY_THUMBNAIL_URL to sel.item.thumbnailUrl,
                MediaDownloadWorker.KEY_WIDTH to (sel.variant.width ?: -1),
                MediaDownloadWorker.KEY_HEIGHT to (sel.variant.height ?: -1),
                MediaDownloadWorker.KEY_DURATION to (sel.item.durationSeconds ?: -1.0),
                MediaDownloadWorker.KEY_ITEM_INDEX to sel.item.index,
                MediaDownloadWorker.KEY_TITLE to title
            )

            val request = OneTimeWorkRequestBuilder<MediaDownloadWorker>()
                .setConstraints(constraints)
                .setInputData(data)
                .addTag(MediaDownloadWorker.TAG_MEDIA_DOWNLOAD)
                .addTag("platform:${post.platform.name}")
                .addTag("type:${sel.item.type.name}")
                .addTag("title:$title")
                .build()

            workManager.enqueue(request)
        }
    }

    fun cancelDownload(workId: String) {
        runCatching { workManager.cancelWorkById(UUID.fromString(workId)) }
    }

    fun pruneFinishedWork() {
        workManager.pruneWork()
    }
}
