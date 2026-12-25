package com.linkdrop.app.data.extractor

import com.linkdrop.app.domain.model.ExtractionResult
import com.linkdrop.app.domain.model.MediaType
import com.linkdrop.app.domain.model.SocialPlatform
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class XMediaExtractorTest {

    private lateinit var server: MockWebServer
    private lateinit var extractor: XMediaExtractor
    private val ytDlpMock: YtDlpExtractor = mockk()

    @Before
    fun setup() {
        server = MockWebServer()
        server.start()
        extractor = XMediaExtractor(
            okHttpClient = OkHttpClient(),
            json = Json { ignoreUnknownKeys = true; isLenient = true },
            ytDlpExtractor = ytDlpMock
        ).apply {
            val base = server.url("/").toString().trimEnd('/')
            fxApiBaseUrl = base
            vxApiBaseUrl = base
            syndicationBaseUrl = base
        }
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `extracts mixed carousel with photo, gif, and multi-resolution video from FxTwitter`() = runTest {
        val fxJson = """
        {
          "code": 200,
          "tweet": {
            "text": "Post misto de teste!",
            "author": {
              "name": "NASA",
              "screen_name": "NASA",
              "avatar_url": "https://pbs.twimg.com/avatar.jpg"
            },
            "media": {
              "all": [
                {
                  "type": "photo",
                  "url": "https://pbs.twimg.com/media/ABC123.jpg",
                  "width": 2048,
                  "height": 1365
                },
                {
                  "type": "gif",
                  "thumbnail_url": "https://pbs.twimg.com/gif_thumb.jpg",
                  "url": "https://video.twimg.com/tweet_video/demo.mp4",
                  "width": 480,
                  "height": 270
                },
                {
                  "type": "video",
                  "thumbnail_url": "https://pbs.twimg.com/vid_thumb.jpg",
                  "duration": 18.5,
                  "variants": [
                    {"content_type": "video/mp4", "bitrate": 832000, "url": "https://video.twimg.com/ext_tw_video/1/pu/vid/avc1/640x360/a.mp4"},
                    {"content_type": "video/mp4", "bitrate": 2176000, "url": "https://video.twimg.com/ext_tw_video/1/pu/vid/avc1/1280x720/b.mp4"},
                    {"content_type": "application/x-mpegURL", "url": "https://video.twimg.com/ext_tw_video/1/pl/m3u8"}
                  ]
                }
              ]
            }
          }
        }
        """.trimIndent()
        server.enqueue(MockResponse().setResponseCode(200).setBody(fxJson))

        val parsed = LinkParser.parse("https://x.com/NASA/status/123456789")!!
        val result = extractor.extract(parsed)

        assertTrue(result is ExtractionResult.Success)
        val post = (result as ExtractionResult.Success).post
        assertEquals(SocialPlatform.X, post.platform)
        assertEquals("@NASA", post.authorHandle)
        assertEquals(3, post.items.size)

        // Photo upgraded to orig
        val photo = post.items[0]
        assertEquals(MediaType.IMAGE, photo.type)
        assertTrue(photo.bestVariant.url.contains("name=orig"))

        // GIF flagged as isGifSourceMp4
        val gif = post.items[1]
        assertEquals(MediaType.GIF, gif.type)
        assertTrue(gif.isGifSourceMp4)

        // Video sorted highest resolution first
        val video = post.items[2]
        assertEquals(MediaType.VIDEO, video.type)
        assertEquals("720p", video.variants[0].label)
        assertEquals("360p", video.variants[1].label)
    }

    @Test
    fun `falls back to VxTwitter when FxTwitter returns 500`() = runTest {
        server.enqueue(MockResponse().setResponseCode(500))
        val vxJson = """
        {
          "text": "Fallback VX",
          "user_name": "Tester",
          "user_screen_name": "tester",
          "media_extended": [
            {
              "type": "image",
              "url": "https://pbs.twimg.com/media/FALLBACK.png",
              "thumbnail_url": "https://pbs.twimg.com/media/FALLBACK.png",
              "size": {"width": 1200, "height": 800}
            }
          ]
        }
        """.trimIndent()
        server.enqueue(MockResponse().setResponseCode(200).setBody(vxJson))
        coEvery { ytDlpMock.extract(any()) } returns ExtractionResult.Error("should not be called")

        val parsed = LinkParser.parse("https://x.com/tester/status/555")!!
        val result = extractor.extract(parsed)

        assertTrue(result is ExtractionResult.Success)
        val post = (result as ExtractionResult.Success).post
        assertEquals(1, post.items.size)
        assertTrue(post.items[0].bestVariant.url.contains("format=png&name=orig"))
    }

    @Test
    fun `falls back to quote tweet media when outer tweet has no media`() = runTest {
        val fxQuoteJson = """
        {
          "code": 200,
          "tweet": {
            "text": "Olha esse post citado!",
            "author": {
              "name": "Quoter",
              "screen_name": "quoter_dev",
              "avatar_url": "https://pbs.twimg.com/q_avatar.jpg"
            },
            "quote": {
              "text": "Original com foto",
              "media": {
                "all": [
                  {
                    "type": "photo",
                    "url": "https://pbs.twimg.com/media/QUOTED123.jpg",
                    "width": 1600,
                    "height": 900
                  }
                ]
              }
            }
          }
        }
        """.trimIndent()
        server.enqueue(MockResponse().setResponseCode(200).setBody(fxQuoteJson))

        val parsed = LinkParser.parse("https://x.com/quoter_dev/status/999888")!!
        val result = extractor.extract(parsed)

        assertTrue(result is ExtractionResult.Success)
        val post = (result as ExtractionResult.Success).post
        assertEquals("@quoter_dev", post.authorHandle)
        assertEquals("Olha esse post citado!", post.caption)
        assertEquals(1, post.items.size)
        assertEquals(MediaType.IMAGE, post.items[0].type)
        assertTrue(post.items[0].bestVariant.url.contains("QUOTED123.jpg"))
        assertTrue(post.items[0].bestVariant.url.contains("name=orig"))
    }
}
