package com.linkdrop.app.data.extractor

import com.linkdrop.app.domain.model.SocialPlatform
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.net.URI

data class ParsedLink(
    val rawUrl: String,
    val normalizedUrl: String,
    val platform: SocialPlatform,
    val xTweetId: String? = null,
    val instagramShortcode: String? = null,
    val isInstagramStory: Boolean = false,
    val needsRedirectResolution: Boolean = false,
    val isKnownSocialHost: Boolean = false
)

object LinkParser {

    private val urlRegex = Regex("""https?://[^\s<>"]+""", RegexOption.IGNORE_CASE)
    private val xStatusRegex = Regex("""/(?:status|statuses)/(\d+)""", RegexOption.IGNORE_CASE)
    private val igShortcodeRegex = Regex("""/(?:p|reel|reels|tv)/([A-Za-z0-9_-]+)""", RegexOption.IGNORE_CASE)
    private val igStoryRegex = Regex("""/stories/([^/]+)/(\d+)""", RegexOption.IGNORE_CASE)
    private val igShareRegex = Regex("""/share/(?:reel|p|s)/([A-Za-z0-9_-]+)""", RegexOption.IGNORE_CASE)

    private val xHosts = setOf(
        "x.com", "www.x.com", "mobile.x.com",
        "twitter.com", "www.twitter.com", "mobile.twitter.com",
        "fxtwitter.com", "vxtwitter.com", "fixupx.com", "fixvx.com", "t.co"
    )

    private val instagramHosts = setOf(
        "instagram.com", "www.instagram.com", "m.instagram.com",
        "instagr.am", "ddinstagram.com", "kkinstagram.com"
    )

    private val otherSocialHosts = setOf(
        "tiktok.com", "www.tiktok.com", "vm.tiktok.com", "vt.tiktok.com",
        "reddit.com", "www.reddit.com", "old.reddit.com", "redd.it",
        "threads.net", "www.threads.net", "threads.com", "www.threads.com",
        "bsky.app", "youtube.com", "www.youtube.com", "m.youtube.com", "youtu.be",
        "pinterest.com", "pin.it", "vimeo.com", "facebook.com", "fb.watch"
    )

    fun extractFirstUrl(input: String): String? {
        val trimmed = input.trim()
        val match = urlRegex.find(trimmed)?.value ?: return null
        return match.trimEnd('.', ',', ')', ']', '>', ';', '!', '?')
    }

    fun parse(input: String): ParsedLink? {
        val raw = extractFirstUrl(input) ?: return null
        val parsedHttp = raw.toHttpUrlOrNull()
        val host: String
        val path: String
        if (parsedHttp != null) {
            host = parsedHttp.host.lowercase()
            path = parsedHttp.encodedPath
        } else {
            val uri = runCatching { URI(raw) }.getOrNull() ?: return null
            host = uri.host?.lowercase() ?: return null
            path = uri.path.orEmpty()
        }

        if (host in xHosts || host.endsWith(".x.com") || host.endsWith(".twitter.com")) {
            val isShort = host == "t.co"
            val tweetId = xStatusRegex.find(path)?.groupValues?.getOrNull(1)
            val canonical = if (tweetId != null) {
                "https://x.com/i/status/$tweetId"
            } else {
                raw
            }
            return ParsedLink(
                rawUrl = raw,
                normalizedUrl = canonical,
                platform = SocialPlatform.X,
                xTweetId = tweetId,
                needsRedirectResolution = isShort || tweetId == null,
                isKnownSocialHost = true
            )
        }

        if (host in instagramHosts || host.endsWith(".instagram.com")) {
            val isShare = igShareRegex.containsMatchIn(path)
            val storyMatch = igStoryRegex.find(path)
            val shortcode = igShortcodeRegex.find(path)?.groupValues?.getOrNull(1)
            val canonical = when {
                shortcode != null -> {
                    val segment = if (path.contains("/reel", ignoreCase = true)) "reel" else "p"
                    "https://www.instagram.com/$segment/$shortcode/"
                }
                storyMatch != null -> "https://www.instagram.com${storyMatch.value}/"
                else -> raw
            }
            return ParsedLink(
                rawUrl = raw,
                normalizedUrl = canonical,
                platform = SocialPlatform.INSTAGRAM,
                instagramShortcode = shortcode,
                isInstagramStory = storyMatch != null,
                needsRedirectResolution = isShare || (shortcode == null && storyMatch == null),
                isKnownSocialHost = true
            )
        }

        val isKnownOther = host in otherSocialHosts || otherSocialHosts.any { host.endsWith(".$it") }
        return ParsedLink(
            rawUrl = raw,
            normalizedUrl = raw,
            platform = SocialPlatform.OTHER,
            needsRedirectResolution = host in setOf("vm.tiktok.com", "vt.tiktok.com", "pin.it", "fb.watch"),
            isKnownSocialHost = isKnownOther
        )
    }
}
