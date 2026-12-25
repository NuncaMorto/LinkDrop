package com.linkdrop.app.data.updater

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import com.linkdrop.app.data.local.SecureTokenStore
import com.linkdrop.app.data.local.UserPreferences
import com.linkdrop.app.data.local.UserPreferencesRepository
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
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
    private lateinit var s3Server: MockWebServer
    private lateinit var repo: AppUpdateRepository
    private val context: Context = mockk(relaxed = true)
    private val prefsRepo: UserPreferencesRepository = mockk(relaxed = true)
    private val tokenStore: SecureTokenStore = mockk(relaxed = true)

    @Before
    fun setup() {
        server = MockWebServer()
        server.start()
        s3Server = MockWebServer()
        s3Server.start()
        every { context.cacheDir } returns tempFolder.root
        every { context.packageName } returns "com.linkdrop.app"
        every { prefsRepo.preferences } returns flowOf(
            UserPreferences(githubRepoOwner = "NuncaMorto", githubRepoName = "LinkDrop")
        )
        coEvery { prefsRepo.setLastUpdateCheck(any()) } returns Unit
        every { tokenStore.getGithubToken() } returns "github_pat_dummy"

        repo = AppUpdateRepository(
            context = context,
            okHttpClient = OkHttpClient(),
            json = Json { ignoreUnknownKeys = true; isLenient = true },
            preferencesRepository = prefsRepo,
            secureTokenStore = tokenStore
        ).apply {
            githubApiBaseUrl = server.url("/").toString().trimEnd('/')
        }
    }

    @After
    fun tearDown() {
        server.shutdown()
        s3Server.shutdown()
    }

    @Test
    fun `detects newer release and selects APK asset with Bearer token`() = runTest {
        val releaseJson = """
        {
          "tag_name": "v1.2.0",
          "name": "LinkDrop 1.2.0",
          "body": "Melhorias no extrator do Instagram",
          "assets": [
            {
              "id": 98765,
              "name": "app-arm64-v8a-release.apk",
              "size": 32500000,
              "url": "https://api.github.com/repos/NuncaMorto/LinkDrop/releases/assets/98765",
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
        assertEquals("Bearer github_pat_dummy", recorded.getHeader("Authorization"))
    }

    @Test
    fun `returns AuthRequired on 404 without token for private repo`() = runTest {
        every { tokenStore.getGithubToken() } returns ""
        server.enqueue(MockResponse().setResponseCode(404))

        val result = repo.checkForUpdate(currentVersionName = "1.0.0")
        assertTrue(result is UpdateCheckResult.AuthRequired)
    }

    @Test
    fun `compares semantic versions accurately`() {
        assertTrue(AppUpdateRepository.compareVersions("1.0.1", "1.0.0") > 0)
        assertTrue(AppUpdateRepository.compareVersions("v2.0.0", "1.9.9") > 0)
        assertEquals(0, AppUpdateRepository.compareVersions("v1.0.0", "1.0.0"))
        assertTrue(AppUpdateRepository.compareVersions("1.0.0", "1.1.0") < 0)
    }

    @Test
    fun `downloadReleaseApk sends Authorization to GitHub API and strips it on S3 302 redirect`() = runTest {
        val fakeApkBytes = "PK\u0003\u0004fake-apk-payload-1234567890".toByteArray()
        val apiUrl = server.url("/repos/NuncaMorto/LinkDrop/releases/assets/98765").toString()
        val s3Url = s3Server.url("/release-bucket/app-release.apk?sig=signed").toString()

        server.enqueue(
            MockResponse()
                .setResponseCode(302)
                .addHeader("Location", s3Url)
        )
        s3Server.enqueue(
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
                changelog = "Private repo test",
                assetId = 98765L,
                assetName = "LinkDrop-1.2.0.apk",
                assetApiUrl = apiUrl,
                assetBrowserUrl = "https://github.com/NuncaMorto/LinkDrop/releases/download/v1.2.0/LinkDrop-1.2.0.apk",
                assetSizeBytes = fakeApkBytes.size.toLong(),
                isNewerThanCurrent = true
            )

            val states = repo.downloadReleaseApk(release).toList()
            val ready = states.last()
            assertTrue("Expected ReadyToInstall but got $ready", ready is ApkDownloadState.ReadyToInstall)
            val readyState = ready as ApkDownloadState.ReadyToInstall
            assertEquals(fakeUri, readyState.contentUri)
            assertArrayEquals(fakeApkBytes, readyState.apkFile.readBytes())

            // GitHub API request MUST receive Authorization and Accept: application/octet-stream
            val githubReq = server.takeRequest()
            assertEquals("Bearer github_pat_dummy", githubReq.getHeader("Authorization"))
            assertEquals("application/octet-stream", githubReq.getHeader("Accept"))

            // Redirected S3 request MUST NOT leak Authorization header
            val s3Req = s3Server.takeRequest()
            assertNull(s3Req.getHeader("Authorization"))
        } finally {
            unmockkStatic(FileProvider::class)
        }
    }
}
