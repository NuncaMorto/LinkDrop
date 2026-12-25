package com.linkdrop.app.core.network

import android.content.Context
import android.webkit.CookieManager
import android.webkit.WebStorage
import com.linkdrop.app.domain.model.SocialPlatform
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

data class SessionStatus(
    val instagramConnected: Boolean = false,
    val xConnected: Boolean = false
)

@Singleton
class SessionCookieStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val sessionsDir: File
        get() = File(context.filesDir, "sessions").apply { if (!exists()) mkdirs() }

    private val cookieCache = ConcurrentHashMap<SocialPlatform, List<StoredCookie>>()

    private val _status = MutableStateFlow(computeStatus())
    val status: StateFlow<SessionStatus> = _status.asStateFlow()

    fun cookieFileFor(platform: SocialPlatform): File? {
        val name = when (platform) {
            SocialPlatform.INSTAGRAM -> "cookies_instagram.txt"
            SocialPlatform.X -> "cookies_x.txt"
            SocialPlatform.OTHER -> return null
        }
        return File(sessionsDir, name)
    }

    fun existingCookieFile(platform: SocialPlatform): File? {
        val file = cookieFileFor(platform) ?: return null
        return if (file.exists() && file.length() > 0L) file else null
    }

    fun readCookies(platform: SocialPlatform): List<StoredCookie> {
        cookieCache[platform]?.let { return it }
        val file = existingCookieFile(platform) ?: return emptyList()
        val parsed = runCatching {
            NetscapeCookieFormatter.parseNetscapeFormat(file.readText())
        }.getOrDefault(emptyList())
        cookieCache[platform] = parsed
        return parsed
    }

    fun saveCookies(platform: SocialPlatform, cookies: List<StoredCookie>): Boolean {
        val file = cookieFileFor(platform) ?: return false
        if (!NetscapeCookieFormatter.hasRequiredAuthCookies(platform, cookies)) {
            return false
        }
        file.writeText(NetscapeCookieFormatter.toNetscapeFormat(cookies))
        // Tighten permissions to owner-only (0600)
        file.setReadable(false, false)
        file.setReadable(true, true)
        file.setWritable(false, false)
        file.setWritable(true, true)
        cookieCache[platform] = cookies
        refreshStatus()
        return true
    }

    fun captureFromWebView(platform: SocialPlatform): Boolean {
        val cookieManager = CookieManager.getInstance()
        cookieManager.flush()
        val domains = when (platform) {
            SocialPlatform.INSTAGRAM -> listOf(
                "https://www.instagram.com" to ".instagram.com",
                "https://i.instagram.com" to ".instagram.com"
            )
            SocialPlatform.X -> listOf(
                "https://x.com" to ".x.com",
                "https://twitter.com" to ".twitter.com"
            )
            SocialPlatform.OTHER -> emptyList()
        }
        val collected = domains.flatMap { (url, domain) ->
            val raw = cookieManager.getCookie(url).orEmpty()
            NetscapeCookieFormatter.parseWebViewCookieHeader(raw, domain)
        }
        return saveCookies(platform, collected)
    }

    fun clearSession(platform: SocialPlatform) {
        cookieFileFor(platform)?.delete()
        cookieCache.remove(platform)
        runCatching {
            val cm = CookieManager.getInstance()
            val domainEntries = when (platform) {
                SocialPlatform.INSTAGRAM -> listOf(
                    "https://www.instagram.com" to ".instagram.com",
                    "https://i.instagram.com" to ".instagram.com"
                )
                SocialPlatform.X -> listOf(
                    "https://x.com" to ".x.com",
                    "https://twitter.com" to ".twitter.com"
                )
                SocialPlatform.OTHER -> emptyList()
            }
            domainEntries.forEach { (url, domain) ->
                val raw = cm.getCookie(url).orEmpty()
                raw.split(";").forEach { pair ->
                    val key = pair.substringBefore("=").trim()
                    if (key.isNotEmpty()) {
                        cm.setCookie(url, "$key=; Max-Age=0; path=/; Domain=$domain; Secure")
                        cm.setCookie(url, "$key=; Max-Age=0; path=/; Secure")
                    }
                }
            }
            cm.flush()
            WebStorage.getInstance().deleteAllData()
        }
        refreshStatus()
    }

    fun getCsrfToken(platform: SocialPlatform): String? {
        val target = when (platform) {
            SocialPlatform.INSTAGRAM -> "csrftoken"
            SocialPlatform.X -> "ct0"
            SocialPlatform.OTHER -> return null
        }
        return readCookies(platform).firstOrNull { it.name.equals(target, ignoreCase = true) }?.value
    }

    fun refreshStatus() {
        _status.value = computeStatus()
    }

    private fun computeStatus(): SessionStatus = SessionStatus(
        instagramConnected = NetscapeCookieFormatter.hasRequiredAuthCookies(
            SocialPlatform.INSTAGRAM,
            readCookies(SocialPlatform.INSTAGRAM)
        ),
        xConnected = NetscapeCookieFormatter.hasRequiredAuthCookies(
            SocialPlatform.X,
            readCookies(SocialPlatform.X)
        )
    )

    fun createCookieJar(): CookieJar = object : CookieJar {
        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            // Managed explicitly via WebView login flow
        }

        override fun loadForRequest(url: HttpUrl): List<Cookie> {
            val host = url.host.lowercase()
            val platform = when {
                matchesDomain(host, "instagram.com") -> SocialPlatform.INSTAGRAM
                matchesDomain(host, "x.com") || matchesDomain(host, "twitter.com") -> SocialPlatform.X
                else -> return emptyList()
            }
            val nowSec = System.currentTimeMillis() / 1000L
            return readCookies(platform)
                .filter { it.expiresEpochSeconds == 0L || it.expiresEpochSeconds > nowSec }
                .mapNotNull { stored ->
                    runCatching {
                        val domainClean = stored.domain.trimStart('.')
                        Cookie.Builder()
                            .domain(domainClean)
                            .path(stored.path)
                            .name(stored.name)
                            .value(stored.value)
                            .apply { if (stored.secure) secure() }
                            .build()
                    }.getOrNull()
                }
        }
    }

    companion object {
        fun matchesDomain(host: String, domain: String): Boolean {
            val h = host.lowercase()
            val d = domain.lowercase()
            return h == d || h.endsWith(".$d")
        }
    }
}
