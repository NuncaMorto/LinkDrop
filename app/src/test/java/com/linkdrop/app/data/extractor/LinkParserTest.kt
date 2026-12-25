package com.linkdrop.app.data.extractor

import com.linkdrop.app.domain.model.SocialPlatform
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LinkParserTest {

    @Test
    fun `parses X status url with query params and surrounding shared text`() {
        val shared = "Olha esse vídeo absurdo! https://x.com/nasa/status/1890123456789012345?s=46&t=abc123"
        val parsed = LinkParser.parse(shared)

        assertNotNull(parsed)
        assertEquals(SocialPlatform.X, parsed!!.platform)
        assertEquals("1890123456789012345", parsed.xTweetId)
        assertEquals("https://x.com/i/status/1890123456789012345", parsed.normalizedUrl)
        assertFalse(parsed.needsRedirectResolution)
        assertTrue(parsed.isKnownSocialHost)
    }

    @Test
    fun `parses legacy twitter and tco links`() {
        val twitter = LinkParser.parse("https://mobile.twitter.com/user/status/999888777")
        assertEquals(SocialPlatform.X, twitter?.platform)
        assertEquals("999888777", twitter?.xTweetId)

        val tco = LinkParser.parse("https://t.co/xyz12345")
        assertEquals(SocialPlatform.X, tco?.platform)
        assertTrue(tco!!.needsRedirectResolution)
    }

    @Test
    fun `parses Instagram post, reel, story and share links`() {
        val post = LinkParser.parse("https://www.instagram.com/p/C8aBcDeFgHi/?igsh=123")
        assertEquals(SocialPlatform.INSTAGRAM, post?.platform)
        assertEquals("C8aBcDeFgHi", post?.instagramShortcode)
        assertEquals("https://www.instagram.com/p/C8aBcDeFgHi/", post?.normalizedUrl)

        val reel = LinkParser.parse("https://instagram.com/reels/D1xYz987654/")
        assertEquals(SocialPlatform.INSTAGRAM, reel?.platform)
        assertEquals("D1xYz987654", reel?.instagramShortcode)
        assertEquals("https://www.instagram.com/reel/D1xYz987654/", reel?.normalizedUrl)

        val story = LinkParser.parse("https://www.instagram.com/stories/someuser/345678901234/")
        assertEquals(SocialPlatform.INSTAGRAM, story?.platform)
        assertTrue(story!!.isInstagramStory)

        val share = LinkParser.parse("https://www.instagram.com/share/reel/AbCdEf123")
        assertEquals(SocialPlatform.INSTAGRAM, share?.platform)
        assertTrue(share!!.needsRedirectResolution)
    }

    @Test
    fun `parses other supported platforms and rejects invalid text`() {
        val tiktok = LinkParser.parse("https://www.tiktok.com/@creator/video/7321987654321")
        assertEquals(SocialPlatform.OTHER, tiktok?.platform)
        assertTrue(tiktok!!.isKnownSocialHost)

        val invalid = LinkParser.parse("texto qualquer sem link")
        assertNull(invalid)
    }
}
