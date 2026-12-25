package com.linkdrop.app.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class MediaVariant(
    val id: String,
    val label: String,
    val url: String,
    val width: Int? = null,
    val height: Int? = null,
    val bitrateKbps: Int? = null,
    val estimatedBytes: Long? = null,
    val extension: String,
    val requiresYtDlp: Boolean = false,
    val ytDlpFormatId: String? = null
)

@Serializable
data class MediaItem(
    val index: Int,
    val type: MediaType,
    val thumbnailUrl: String,
    val variants: List<MediaVariant>,
    val durationSeconds: Double? = null,
    val isGifSourceMp4: Boolean = false
) {
    val bestVariant: MediaVariant
        get() = variants.first()
}

@Serializable
data class ExtractedPost(
    val originalUrl: String,
    val canonicalUrl: String,
    val platform: SocialPlatform,
    val authorName: String? = null,
    val authorHandle: String? = null,
    val authorAvatarUrl: String? = null,
    val caption: String? = null,
    val items: List<MediaItem>
)

sealed interface ExtractionResult {
    data class Success(val post: ExtractedPost) : ExtractionResult
    data class LoginRequired(
        val platform: SocialPlatform,
        val reason: String
    ) : ExtractionResult
    data class Error(
        val message: String,
        val cause: Throwable? = null
    ) : ExtractionResult
}
