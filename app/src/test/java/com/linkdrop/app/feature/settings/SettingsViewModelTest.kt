package com.linkdrop.app.feature.settings

import com.linkdrop.app.core.network.SessionCookieStore
import com.linkdrop.app.core.network.SessionStatus
import com.linkdrop.app.data.extractor.YtDlpExtractor
import com.linkdrop.app.data.local.UserPreferences
import com.linkdrop.app.data.local.UserPreferencesRepository
import com.linkdrop.app.data.updater.AppReleaseInfo
import com.linkdrop.app.data.updater.AppUpdateRepository
import com.linkdrop.app.data.updater.UpdateCheckResult
import com.linkdrop.app.domain.model.AppColorPalette
import com.linkdrop.app.domain.model.AppThemeMode
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val prefsFlow = MutableStateFlow(UserPreferences())
    private val prefsRepo: UserPreferencesRepository = mockk(relaxed = true)
    private val sessionStore: SessionCookieStore = mockk(relaxed = true)
    private val ytDlpExtractor: YtDlpExtractor = mockk(relaxed = true)
    private val updateRepo: AppUpdateRepository = mockk(relaxed = true)

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        every { prefsRepo.preferences } returns prefsFlow
        every { sessionStore.status } returns MutableStateFlow(SessionStatus())
        coEvery { ytDlpExtractor.getEngineVersion() } returns "2026.12.01"
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel() = SettingsViewModel(
        preferencesRepository = prefsRepo,
        sessionCookieStore = sessionStore,
        ytDlpExtractor = ytDlpExtractor,
        appUpdateRepository = updateRepo
    )

    @Test
    fun `delegates color palette and theme mode updates to preferences repository`() = runTest {
        val vm = createViewModel()
        advanceUntilIdle()

        vm.setColorPalette(AppColorPalette.OCEAN)
        vm.setThemeMode(AppThemeMode.DARK)
        advanceUntilIdle()

        coVerify { prefsRepo.setColorPalette(AppColorPalette.OCEAN) }
        coVerify { prefsRepo.setThemeMode(AppThemeMode.DARK) }
    }

    @Test
    fun `checkForAppUpdate populates availableRelease on public update`() = runTest {
        val release = AppReleaseInfo(
            tagName = "v1.1.0",
            versionName = "1.1.0",
            releaseName = "LinkDrop v1.1.0",
            changelog = "9 temas Material 3",
            assetId = 42L,
            assetName = "app-arm64-v8a-release.apk",
            assetBrowserUrl = "https://github.com/NuncaMorto/LinkDrop/releases/download/v1.1.0/app-arm64-v8a-release.apk",
            assetSizeBytes = 31_000_000L,
            isNewerThanCurrent = true
        )
        coEvery { updateRepo.checkForUpdate(any()) } returns UpdateCheckResult.UpdateAvailable(release)

        val vm = createViewModel()
        advanceUntilIdle()

        vm.checkForAppUpdate(silent = false)
        advanceUntilIdle()

        assertFalse(vm.uiState.value.isCheckingAppUpdate)
        assertEquals(release, vm.uiState.value.availableRelease)
        assertTrue(vm.uiState.value.appUpdateMessage?.contains("1.1.0") == true)
    }

    @Test
    fun `checkForAppUpdate clears availableRelease when already up to date`() = runTest {
        coEvery { updateRepo.checkForUpdate(any()) } returns UpdateCheckResult.UpToDate("1.1.0")

        val vm = createViewModel()
        advanceUntilIdle()

        vm.checkForAppUpdate(silent = false)
        advanceUntilIdle()

        assertFalse(vm.uiState.value.isCheckingAppUpdate)
        assertNull(vm.uiState.value.availableRelease)
        assertTrue(vm.uiState.value.appUpdateMessage?.contains("mais recente") == true)
    }
}
