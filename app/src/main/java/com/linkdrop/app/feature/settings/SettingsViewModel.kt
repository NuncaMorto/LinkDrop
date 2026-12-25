package com.linkdrop.app.feature.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.linkdrop.app.core.network.SessionCookieStore
import com.linkdrop.app.core.network.SessionStatus
import com.linkdrop.app.data.extractor.YtDlpExtractor
import com.linkdrop.app.data.local.SecureTokenStore
import com.linkdrop.app.data.local.UserPreferences
import com.linkdrop.app.data.local.UserPreferencesRepository
import com.linkdrop.app.data.updater.ApkDownloadState
import com.linkdrop.app.data.updater.AppReleaseInfo
import com.linkdrop.app.data.updater.AppUpdateRepository
import com.linkdrop.app.data.updater.UpdateCheckResult
import com.linkdrop.app.domain.model.AppThemeMode
import com.linkdrop.app.domain.model.GifExportMode
import com.linkdrop.app.domain.model.PreferredVideoQuality
import com.linkdrop.app.domain.model.SocialPlatform
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val ytDlpVersion: String = "Carregando...",
    val isUpdatingYtDlp: Boolean = false,
    val ytDlpStatusMessage: String? = null,
    val isCheckingAppUpdate: Boolean = false,
    val appUpdateResult: UpdateCheckResult? = null,
    val availableRelease: AppReleaseInfo? = null,
    val apkDownloadProgress: Float? = null,
    val readyApkUri: Uri? = null,
    val appUpdateMessage: String? = null,
    val tokenInput: String = ""
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val preferencesRepository: UserPreferencesRepository,
    private val secureTokenStore: SecureTokenStore,
    private val sessionCookieStore: SessionCookieStore,
    private val ytDlpExtractor: YtDlpExtractor,
    val appUpdateRepository: AppUpdateRepository
) : ViewModel() {

    val preferences: StateFlow<UserPreferences> = preferencesRepository.preferences
        .stateIn(viewModelScope, SharingStarted.Eagerly, UserPreferences())

    val sessionStatus: StateFlow<SessionStatus> = sessionCookieStore.status

    val hasGithubToken: StateFlow<Boolean> = secureTokenStore.hasGithubToken

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val ver = ytDlpExtractor.getEngineVersion()
            _uiState.update { it.copy(ytDlpVersion = ver) }
        }
    }

    fun setGifExportMode(mode: GifExportMode) = viewModelScope.launch {
        preferencesRepository.setGifExportMode(mode)
    }

    fun setPreferredVideoQuality(quality: PreferredVideoQuality) = viewModelScope.launch {
        preferencesRepository.setPreferredVideoQuality(quality)
    }

    fun setAutoDetectClipboard(enabled: Boolean) = viewModelScope.launch {
        preferencesRepository.setAutoDetectClipboard(enabled)
    }

    fun setDynamicColor(enabled: Boolean) = viewModelScope.launch {
        preferencesRepository.setDynamicColor(enabled)
    }

    fun setThemeMode(mode: AppThemeMode) = viewModelScope.launch {
        preferencesRepository.setThemeMode(mode)
    }

    fun setAutoCheckUpdates(enabled: Boolean) = viewModelScope.launch {
        preferencesRepository.setAutoCheckUpdates(enabled)
    }

    fun onTokenInputChange(value: String) {
        _uiState.update { it.copy(tokenInput = value) }
    }

    fun saveGithubToken() {
        val token = _uiState.value.tokenInput.trim()
        if (token.isNotBlank()) {
            val saved = secureTokenStore.saveGithubToken(token)
            _uiState.update {
                it.copy(
                    tokenInput = if (saved) "" else it.tokenInput,
                    appUpdateMessage = if (saved) {
                        "Token criptografado com segurança no Android Keystore."
                    } else {
                        "Falha ao criptografar token no Android Keystore."
                    }
                )
            }
        }
    }

    fun clearGithubToken() {
        secureTokenStore.clearGithubToken()
        _uiState.update { it.copy(appUpdateMessage = "Token removido.") }
    }

    fun disconnectPlatform(platform: SocialPlatform) {
        sessionCookieStore.clearSession(platform)
    }

    fun updateYtDlpEngine() {
        if (_uiState.value.isUpdatingYtDlp) return
        viewModelScope.launch {
            _uiState.update { it.copy(isUpdatingYtDlp = true, ytDlpStatusMessage = "Verificando atualização do yt-dlp...") }
            val result = ytDlpExtractor.updateEngine()
            val newVersion = ytDlpExtractor.getEngineVersion()
            _uiState.update {
                it.copy(
                    isUpdatingYtDlp = false,
                    ytDlpVersion = newVersion,
                    ytDlpStatusMessage = result.getOrElse { e -> "Falha: ${e.localizedMessage}" }
                )
            }
        }
    }

    fun checkForAppUpdate(silent: Boolean = false) {
        if (_uiState.value.isCheckingAppUpdate) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isCheckingAppUpdate = true,
                    appUpdateMessage = if (silent) it.appUpdateMessage else "Consultando GitHub Releases..."
                )
            }
            val result = appUpdateRepository.checkForUpdate()
            _uiState.update {
                when (result) {
                    is UpdateCheckResult.UpdateAvailable -> it.copy(
                        isCheckingAppUpdate = false,
                        appUpdateResult = result,
                        availableRelease = result.release,
                        appUpdateMessage = "Nova versão disponível: v${result.release.versionName}"
                    )
                    is UpdateCheckResult.UpToDate -> it.copy(
                        isCheckingAppUpdate = false,
                        appUpdateResult = result,
                        availableRelease = null,
                        appUpdateMessage = if (silent) null else "Você já está na versão mais recente (v${result.currentVersion})."
                    )
                    is UpdateCheckResult.AuthRequired -> it.copy(
                        isCheckingAppUpdate = false,
                        appUpdateResult = result,
                        appUpdateMessage = if (silent) null else result.message
                    )
                    is UpdateCheckResult.Error -> it.copy(
                        isCheckingAppUpdate = false,
                        appUpdateResult = result,
                        appUpdateMessage = if (silent) null else result.message
                    )
                }
            }
        }
    }

    fun downloadAvailableUpdate() {
        if (_uiState.value.apkDownloadProgress != null) return
        val release = _uiState.value.availableRelease ?: return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    apkDownloadProgress = 0f,
                    readyApkUri = null,
                    appUpdateMessage = "Baixando ${release.assetName}..."
                )
            }
            appUpdateRepository.downloadReleaseApk(release).collect { state ->
                when (state) {
                    is ApkDownloadState.Downloading -> {
                        _uiState.update {
                            it.copy(
                                apkDownloadProgress = state.progress,
                                appUpdateMessage = "Baixando atualização ${(state.progress * 100).toInt()}%"
                            )
                        }
                    }
                    is ApkDownloadState.ReadyToInstall -> {
                        _uiState.update {
                            it.copy(
                                apkDownloadProgress = null,
                                readyApkUri = state.contentUri,
                                appUpdateMessage = "APK v${release.versionName} pronto para instalar!"
                            )
                        }
                    }
                    is ApkDownloadState.Failed -> {
                        _uiState.update {
                            it.copy(
                                apkDownloadProgress = null,
                                appUpdateMessage = "Falha no download: ${state.message}"
                            )
                        }
                    }
                }
            }
        }
    }
}
