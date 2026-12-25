package com.linkdrop.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.linkdrop.app.domain.model.DownloadRecord
import com.linkdrop.app.domain.model.MediaType
import com.linkdrop.app.domain.model.SocialPlatform

@Entity(tableName = "downloads")
data class DownloadEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val sourceUrl: String,
    val platform: String,
    val mediaType: String,
    val authorName: String?,
    val authorHandle: String?,
    val caption: String?,
    val fileName: String,
    val mimeType: String,
    val mediaStoreUri: String,
    val thumbnailUrl: String?,
    val fileSizeBytes: Long,
    val width: Int?,
    val height: Int?,
    val durationSeconds: Double?,
    val downloadedAtMillis: Long
) {
    fun toDomain(): DownloadRecord = DownloadRecord(
        id = id,
        sourceUrl = sourceUrl,
        platform = runCatching { SocialPlatform.valueOf(platform) }.getOrDefault(SocialPlatform.OTHER),
        mediaType = runCatching { MediaType.valueOf(mediaType) }.getOrDefault(MediaType.VIDEO),
        authorName = authorName,
        authorHandle = authorHandle,
        caption = caption,
        fileName = fileName,
        mimeType = mimeType,
        mediaStoreUri = mediaStoreUri,
        thumbnailUrl = thumbnailUrl,
        fileSizeBytes = fileSizeBytes,
        width = width,
        height = height,
        durationSeconds = durationSeconds,
        downloadedAtMillis = downloadedAtMillis
    )

    companion object {
        fun fromDomain(record: DownloadRecord): DownloadEntity = DownloadEntity(
            id = record.id,
            sourceUrl = record.sourceUrl,
            platform = record.platform.name,
            mediaType = record.mediaType.name,
            authorName = record.authorName,
            authorHandle = record.authorHandle,
            caption = record.caption,
            fileName = record.fileName,
            mimeType = record.mimeType,
            mediaStoreUri = record.mediaStoreUri,
            thumbnailUrl = record.thumbnailUrl,
            fileSizeBytes = record.fileSizeBytes,
            width = record.width,
            height = record.height,
            durationSeconds = record.durationSeconds,
            downloadedAtMillis = record.downloadedAtMillis
        )
    }
}
