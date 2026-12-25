package com.linkdrop.app.data.updater

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import com.linkdrop.app.data.local.UserPreferences
import com.linkdrop.app.data.local.UserPreferencesRepository
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AppUpdateRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var server: MockWebServer
    private lateinit var cdnServer: MockWebServer
    private lateinit var repo: AppUpdateRepository
    private val context: Context = mockk(relaxed = true)
    private val prefsRepo: UserPreferencesRepository = mockk(relaxed = true)
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    @Before
    fun setup() {
        server = MockWebServer()
        server.start()
        cdnServer = MockWebServer()
        cdnServer.start()
        every { context.cacheDir } returns tempFolder.root
        every { context.packageName } returns "com.linkdrop.app"
        every { prefsRepo.preferences } returns flowOf(
            UserPreferences(githubRepoOwner = "NuncaMorto", githubRepoName = "LinkDrop")
        )
        coEvery { prefsRepo.setLastUpdateCheck(any()) } returns Unit

        repo = AppUpdateRepository(
            context = context,
            okHttpClient = OkHttpClient(),
            json = json,
            preferencesRepository = prefsRepo
        ).apply {
            githubApiBaseUrl = server.url("/").toString().trimEnd('/')
        }
    }

    @After
    fun tearDown() {
        server.shutdown()
        cdnServer.shutdown()
    }

    @Test
    fun `detects newer public release without Authorization header`() = runTest {
        val releaseJson = """
        {
          "tag_name": "v1.2.0",
          "name": "LinkDrop 1.2.0",
          "body": "Novos temas Material 3",
          "assets": [
            {
              "id": 98765,
              "name": "app-arm64-v8a-release.apk",
              "size": 32500000,
              "browser_download_url": "https://github.com/NuncaMorto/LinkDrop/releases/download/v1.2.0/app-arm64-v8a-release.apk"
            }
          ]
        }
        """.trimIndent()
        server.enqueue(MockResponse().setResponseCode(200).setBody(releaseJson))

        val result = repo.checkForUpdate(currentVersionName = "1.0.0")
        assertTrue(result is UpdateCheckResult.UpdateAvailable)
        val rel = (result as UpdateCheckResult.UpdateAvailable).release
        assertEquals("1.2.0", rel.versionName)
        assertEquals(98765L, rel.assetId)
        assertEquals("app-arm64-v8a-release.apk", rel.assetName)

        val recorded = server.takeRequest()
        assertNull(recorded.getHeader("Authorization"))
        assertTrue(recorded.getHeader("User-Agent")?.startsWith("LinkDrop-Android/") == true)
    }

    @Test
    fun `returns UpToDate on 404 when no releases exist yet`() = runTest {
        server.enqueue(MockResponse().setResponseCode(404))

        val result = repo.checkForUpdate(currentVersionName = "1.1.0")
        assertTrue(result is UpdateCheckResult.UpToDate)
        assertEquals("1.1.0", (result as UpdateCheckResult.UpToDate).currentVersion)
    }

    @Test
    fun `returns friendly Error on GitHub API rate limit 403`() = runTest {
        server.enqueue(MockResponse().setResponseCode(403))

        val result = repo.checkForUpdate(currentVersionName = "1.1.0")
        assertTrue(result is UpdateCheckResult.Error)
        assertTrue((result as UpdateCheckResult.Error).message.contains("Limite temporário"))
    }

    @Test
    fun `picks arm64-v8a asset for Galaxy A36 and falls back to universal for unknown ABI`() {
        val assetsJson = """
        [
          {
            "id": 1,
            "name": "app-universal-release.apk",
            "size": 58000000,
            "browser_download_url": "https://github.com/NuncaMorto/LinkDrop/releases/download/v1.1.0/app-universal-release.apk"
          },
          {
            "id": 2,
            "name": "app-arm64-v8a-release.apk",
            "size": 31000000,
            "browser_download_url": "https://github.com/NuncaMorto/LinkDrop/releases/download/v1.1.0/app-arm64-v8a-release.apk"
          }
        ]
        """.trimIndent()
        val assets = json.parseToJsonElement(assetsJson) as JsonArray

        val galaxyA36Pick = repo.pickBestApkAsset(assets, listOf("arm64-v8a", "armeabi-v7a"))
        assertEquals("app-arm64-v8a-release.apk", galaxyA36Pick?.name)

        val fallbackPick = repo.pickBestApkAsset(assets, listOf("riscv64"))
        assertEquals("app-universal-release.apk", fallbackPick?.name)
    }

    @Test
    fun `compares semantic versions accurately`() {
        assertTrue(AppUpdateRepository.compareVersions("1.1.0", "1.0.0") > 0)
        assertTrue(AppUpdateRepository.compareVersions("v2.0.0", "1.9.9") > 0)
        assertEquals(0, AppUpdateRepository.compareVersions("v1.1.0", "1.1.0"))
        assertTrue(AppUpdateRepository.compareVersions("1.0.0", "1.1.0") < 0)
    }

    @Test
    fun `downloadReleaseApk downloads public browser url across redirect without auth headers`() = runTest {
        val fakeApkBytes = "PK\u0003\u0004fake-public-apk-payload-1234567890".toByteArray()
        val browserUrl = server.url("/NuncaMorto/LinkDrop/releases/download/v1.2.0/LinkDrop-1.2.0.apk").toString()
        val cdnUrl = cdnServer.url("/objects/app-release.apk?sig=public").toString()

        server.enqueue(
            MockResponse()
                .setResponseCode(302)
                .addHeader("Location", cdnUrl)
        )
        cdnServer.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(okio.Buffer().write(fakeApkBytes))
        )

        val fakeUri = mockk<Uri>(relaxed = true)
        mockkStatic(FileProvider::class)
        try {
            every {
                FileProvider.getUriForFile(context, "com.linkdrop.app.fileprovider", any())
            } returns fakeUri

            val release = AppReleaseInfo(
                tagName = "v1.2.0",
                versionName = "1.2.0",
                releaseName = "LinkDrop 1.2.0",
                changelog = "Public repo test",
                assetId = 98765L,
                assetName = "LinkDrop-1.2.0.apk",
                assetBrowserUrl = browserUrl,
                assetSizeBytes = fakeApkBytes.size.toLong(),
                isNewerThanCurrent = true
            )

            val states = repo.downloadReleaseApk(release).toList()
            val ready = states.last()
            assertTrue("Expected ReadyToInstall but got $ready", ready is ApkDownloadState.ReadyToInstall)
            val readyState = ready as ApkDownloadState.ReadyToInstall
            assertEquals(fakeUri, readyState.contentUri)
            assertArrayEquals(fakeApkBytes, readyState.apkFile.readBytes())

            val githubReq = server.takeRequest()
            assertNull(githubReq.getHeader("Authorization"))

            val cdnReq = cdnServer.takeRequest()
            assertNull(cdnReq.getHeader("Authorization"))
        } finally {
            unmockkStatic(FileProvider::class)
        }
    }

    @Test
    fun `downloadReleaseApk blocks insecure non-loopback http redirect`() = runTest {
        val browserUrl = server.url("/NuncaMorto/LinkDrop/releases/download/v1.2.0/app.apk").toString()
        server.enqueue(
            MockResponse()
                .setResponseCode(302)
                .addHeader("Location", "http://example.com/evil.apk")
        )

        val release = AppReleaseInfo(
            tagName = "v1.2.0",
            versionName = "1.2.0",
            releaseName = "LinkDrop 1.2.0",
            changelog = "",
            assetId = 1L,
            assetName = "app.apk",
            assetBrowserUrl = browserUrl,
            assetSizeBytes = 100L,
            isNewerThanCurrent = true
        )

        val states = repo.downloadReleaseApk(release).toList()
        val last = states.last()
        assertTrue(last is ApkDownloadState.Failed)
        assertTrue((last as ApkDownloadState.Failed).message.contains("HTTPS"))
    }
}
