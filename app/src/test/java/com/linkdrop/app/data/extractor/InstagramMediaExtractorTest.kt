package com.linkdrop.app.data.extractor

import com.linkdrop.app.core.network.SessionCookieStore
import com.linkdrop.app.core.network.SessionStatus
import com.linkdrop.app.domain.model.ExtractionResult
import com.linkdrop.app.domain.model.MediaType
import com.linkdrop.app.domain.model.SocialPlatform
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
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

class InstagramMediaExtractorTest {

    private lateinit var server: MockWebServer
    private lateinit var extractor: InstagramMediaExtractor
    private val cookieStore: SessionCookieStore = mockk(relaxed = true)
    private val ytDlpMock: YtDlpExtractor = mockk()

    @Before
    fun setup() {
        server = MockWebServer()
        server.start()
        every { cookieStore.status } returns MutableStateFlow(SessionStatus(instagramConnected = false))
        every { cookieStore.getCsrfToken(any()) } returns null

        extractor = InstagramMediaExtractor(
            okHttpClient = OkHttpClient(),
            json = Json { ignoreUnknownKeys = true; isLenient = true },
            sessionCookieStore = cookieStore,
            ytDlpExtractor = ytDlpMock
        ).apply {
            igBaseUrl = server.url("/").toString().trimEnd('/')
        }
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `extracts Instagram mixed carousel from GraphQL response`() = runTest {
        val gqlJson = """
        {
          "data": {
            "xdt_shortcode_media": {
              "owner": {"username": "design_ig", "full_name": "Design Studio"},
              "edge_media_to_caption": {"edges": [{"node": {"text": "Carrossel lindo"}}]},
              "edge_sidecar_to_children": {
                "edges": [
                  {
                    "node": {
                      "is_video": false,
                      "display_url": "https://cdn.ig/photo1.jpg",
                      "dimensions": {"width": 1080, "height": 1350}
                    }
                  },
                  {
                    "node": {
                      "is_video": true,
                      "display_url": "https://cdn.ig/vid_thumb.jpg",
                      "video_url": "https://cdn.ig/reel_slide.mp4",
                      "video_duration": 12.4,
                      "dimensions": {"width": 1080, "height": 1920}
                    }
                  }
                ]
              }
            }
          }
        }
        """.trimIndent()
        server.enqueue(MockResponse().setResponseCode(200).setBody(gqlJson))

        val parsed = LinkParser.parse("https://www.instagram.com/p/ABC123xyz/")!!
        val result = extractor.extract(parsed)

        assertTrue(result is ExtractionResult.Success)
        val post = (result as ExtractionResult.Success).post
        assertEquals(SocialPlatform.INSTAGRAM, post.platform)
        assertEquals("@design_ig", post.authorHandle)
        assertEquals(2, post.items.size)
        assertEquals(MediaType.IMAGE, post.items[0].type)
        assertEquals(MediaType.VIDEO, post.items[1].type)
        assertEquals("https://cdn.ig/reel_slide.mp4", post.items[1].bestVariant.url)
    }

    @Test
    fun `returns LoginRequired when Instagram enforces login wall and yt-dlp fails`() = runTest {
        server.enqueue(MockResponse().setResponseCode(401).setBody("""{"message":"login_required"}"""))
        server.enqueue(MockResponse().setResponseCode(200).setBody("<html><a href='/accounts/login/'>Login</a></html>"))
        coEvery { ytDlpMock.extract(any()) } returns ExtractionResult.Error("login required")

        val parsed = LinkParser.parse("https://www.instagram.com/reel/PRIVATE99/")!!
        val result = extractor.extract(parsed)

        assertTrue(result is ExtractionResult.LoginRequired)
        assertEquals(SocialPlatform.INSTAGRAM, (result as ExtractionResult.LoginRequired).platform)
    }

    @Test
    fun `extracts Instagram v1 items carousel format when authenticated`() = runTest {
        every { cookieStore.status } returns MutableStateFlow(SessionStatus(instagramConnected = true))
        val v1Json = """
        {
          "items": [
            {
              "user": {
                "username": "studio_v1",
                "full_name": "Studio V1",
                "profile_pic_url": "https://cdn.ig/avatar_v1.jpg"
              },
              "caption": {
                "text": "Carrossel v1 autenticado"
              },
              "carousel_media": [
                {
                  "image_versions2": {
                    "candidates": [
                      {"url": "https://cdn.ig/low.jpg", "width": 640, "height": 800},
                      {"url": "https://cdn.ig/high.jpg", "width": 1080, "height": 1350}
                    ]
                  }
                },
                {
                  "image_versions2": {
                    "candidates": [
                      {"url": "https://cdn.ig/v_thumb.jpg", "width": 720, "height": 1280}
                    ]
                  },
                  "video_versions": [
                    {"url": "https://cdn.ig/v_720.mp4", "width": 720, "height": 1280},
                    {"url": "https://cdn.ig/v_1080.mp4", "width": 1080, "height": 1920}
                  ],
                  "video_duration": 9.5
                }
              ]
            }
          ]
        }
        """.trimIndent()
        server.enqueue(MockResponse().setResponseCode(200).setBody(v1Json))

        val parsed = LinkParser.parse("https://www.instagram.com/p/V1CAROUSEL/")!!
        val result = extractor.extract(parsed)

        assertTrue(result is ExtractionResult.Success)
        val post = (result as ExtractionResult.Success).post
        assertEquals(SocialPlatform.INSTAGRAM, post.platform)
        assertEquals("@studio_v1", post.authorHandle)
        assertEquals("Carrossel v1 autenticado", post.caption)
        assertEquals(2, post.items.size)

        // Photo sorted highest resolution first
        assertEquals(MediaType.IMAGE, post.items[0].type)
        assertEquals("https://cdn.ig/high.jpg", post.items[0].bestVariant.url)

        // Video sorted highest resolution first
        assertEquals(MediaType.VIDEO, post.items[1].type)
        assertEquals("https://cdn.ig/v_1080.mp4", post.items[1].bestVariant.url)
        assertEquals("1920p", post.items[1].variants[0].label)
        assertEquals("1280p", post.items[1].variants[1].label)
        assertEquals(9.5, post.items[1].durationSeconds)
    }

    @Test
    fun `falls back to embed HTML DOM when GraphQL fails`() = runTest {
        // 1) GraphQL fails with 500
        server.enqueue(MockResponse().setResponseCode(500))
        // 2) Embed HTML returns classic DOM markup without embedded shortcode_media JSON
        val embedHtml = """
        <!DOCTYPE html>
        <html>
          <body>
            <div class="EmbeddedMedia">
              <div class="Header">
                <a class="Avatar"><img src="https://cdn.ig/embed_avatar.jpg" /></a>
                <span class="UsernameText">embed_author</span>
              </div>
              <div class="Content">
                <img class="EmbeddedMediaImage" src="https://cdn.ig/embed_photo.jpg" />
              </div>
              <div class="Caption">Foto pública via embed</div>
            </div>
          </body>
        </html>
        """.trimIndent()
        server.enqueue(MockResponse().setResponseCode(200).setBody(embedHtml))

        val parsed = LinkParser.parse("https://www.instagram.com/p/EMBEDHTML1/")!!
        val result = extractor.extract(parsed)

        assertTrue(result is ExtractionResult.Success)
        val post = (result as ExtractionResult.Success).post
        assertEquals(SocialPlatform.INSTAGRAM, post.platform)
        assertEquals("@embed_author", post.authorHandle)
        assertEquals("Foto pública via embed", post.caption)
        assertEquals(1, post.items.size)
        assertEquals(MediaType.IMAGE, post.items[0].type)
        assertEquals("https://cdn.ig/embed_photo.jpg", post.items[0].bestVariant.url)
    }
}
