package com.linkdrop.app.domain.model

data class DownloadRecord(
    val id: Long = 0,
    val sourceUrl: String,
    val platform: SocialPlatform,
    val mediaType: MediaType,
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
)

data class ActiveDownload(
    val workId: String,
    val title: String,
    val platform: SocialPlatform,
    val mediaType: MediaType,
    val progress: Float,
    val statusText: String,
    val isIndeterminate: Boolean = false,
    val isFailed: Boolean = false,
    val errorMessage: String? = null
)
