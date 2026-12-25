package com.linkdrop.app.data.extractor

import com.linkdrop.app.domain.model.ExtractionResult
import com.linkdrop.app.domain.model.SocialPlatform
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class HybridMediaExtractor @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val xMediaExtractor: XMediaExtractor,
    private val instagramMediaExtractor: InstagramMediaExtractor,
    private val ytDlpExtractor: YtDlpExtractor
) {
    suspend fun extractFromRawInput(rawInput: String): ExtractionResult {
        var parsed = LinkParser.parse(rawInput)
            ?: return ExtractionResult.Error("Cole um link válido (ex.: X, Instagram, TikTok, Reddit).")

        if (parsed.needsRedirectResolution) {
            val resolvedUrl = resolveRedirect(parsed.rawUrl)
            if (resolvedUrl != null && !isLoginWallRedirect(resolvedUrl)) {
                val reparsed = LinkParser.parse(resolvedUrl)
                if (reparsed != null) {
                    parsed = reparsed
                }
            }
        }

        return when (parsed.platform) {
            SocialPlatform.X -> xMediaExtractor.extract(parsed)
            SocialPlatform.INSTAGRAM -> instagramMediaExtractor.extract(parsed)
            SocialPlatform.OTHER -> ytDlpExtractor.extract(parsed)
        }
    }

    private fun isLoginWallRedirect(url: String): Boolean {
        val lower = url.lowercase()
        return lower.contains("/accounts/login") || lower.contains("/i/flow/login")
    }

    private suspend fun resolveRedirect(url: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder().url(url).get().build()
            okHttpClient.newCall(req).execute().use { resp ->
                resp.request.url.toString()
            }
        }.getOrNull()
    }
}
