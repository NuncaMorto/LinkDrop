package com.linkdrop.app.core.network

import com.linkdrop.app.domain.model.SocialPlatform
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NetscapeCookieFormatterTest {

    @Test
    fun `converts WebView cookie string to Netscape format and parses back`() {
        val raw = "csrftoken=abc123; sessionid=99999%3Asecret; ds_user_id=42"
        val cookies = NetscapeCookieFormatter.parseWebViewCookieHeader(raw, "instagram.com")

        assertEquals(3, cookies.size)
        assertTrue(NetscapeCookieFormatter.hasRequiredAuthCookies(SocialPlatform.INSTAGRAM, cookies))
        assertFalse(NetscapeCookieFormatter.hasRequiredAuthCookies(SocialPlatform.X, cookies))

        val netscape = NetscapeCookieFormatter.toNetscapeFormat(cookies)
        assertTrue(netscape.startsWith("# Netscape HTTP Cookie File"))
        assertTrue(netscape.contains(".instagram.com\tTRUE\t/\tTRUE\t"))

        val roundTrip = NetscapeCookieFormatter.parseNetscapeFormat(netscape)
        assertEquals(3, roundTrip.size)
        assertEquals("99999%3Asecret", roundTrip.first { it.name == "sessionid" }.value)
    }

    @Test
    fun `validates X auth_token presence`() {
        val xCookies = NetscapeCookieFormatter.parseWebViewCookieHeader("auth_token=tok123; ct0=csrf456", ".x.com")
        assertTrue(NetscapeCookieFormatter.hasRequiredAuthCookies(SocialPlatform.X, xCookies))
    }
}
