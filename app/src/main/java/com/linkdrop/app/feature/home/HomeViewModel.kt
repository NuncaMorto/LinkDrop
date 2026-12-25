package com.linkdrop.app.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.linkdrop.app.core.clipboard.ClipboardMonitor
import com.linkdrop.app.data.downloader.DownloadRepository
import com.linkdrop.app.data.downloader.DownloadSelection
import com.linkdrop.app.data.extractor.HybridMediaExtractor
import com.linkdrop.app.data.extractor.LinkParser
import com.linkdrop.app.data.extractor.ParsedLink
import com.linkdrop.app.data.local.UserPreferences
import com.linkdrop.app.data.local.UserPreferencesRepository
import com.linkdrop.app.domain.model.ActiveDownload
import com.linkdrop.app.domain.model.ExtractedPost
import com.linkdrop.app.domain.model.ExtractionResult
import com.linkdrop.app.domain.model.GifExportMode
import com.linkdrop.app.domain.model.MediaItem
import com.linkdrop.app.domain.model.MediaType
import com.linkdrop.app.domain.model.MediaVariant
import com.linkdrop.app.domain.model.PreferredVideoQuality
import com.linkdrop.app.domain.model.SocialPlatform
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class HomeUiState(
    val urlInput: String = "",
    val detectedPlatform: SocialPlatform? = null,
    val clipboardSuggestion: ParsedLink? = null,
    val isExtracting: Boolean = false,
    val extractingMessage: String = "Analisando link...",
    val extractedPost: ExtractedPost? = null,
    val selectedItemIndices: Set<Int> = emptySet(),
    val selectedVariantsByIndex: Map<Int, MediaVariant> = emptyMap(),
    val convertGifToRealGif: Boolean = false,
    val loginRequiredPlatform: SocialPlatform? = null,
    val loginRequiredReason: String? = null,
    val errorMessage: String? = null
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val hybridMediaExtractor: HybridMediaExtractor,
    private val downloadRepository: DownloadRepository,
    private val clipboardMonitor: ClipboardMonitor,
    private val preferencesRepository: UserPreferencesRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    val activeDownloads: StateFlow<List<ActiveDownload>> = downloadRepository
        .observeActiveDownloads()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val preferences: StateFlow<UserPreferences> = preferencesRepository
        .preferences
        .stateIn(viewModelScope, SharingStarted.Eagerly, UserPreferences())

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    private var lastDismissedClipboardUrl: String? = null

    fun onUrlInputChange(value: String) {
        val parsed = LinkParser.parse(value)
        _uiState.update {
            it.copy(
                urlInput = value,
                detectedPlatform = parsed?.platform,
                errorMessage = null
            )
        }
    }

    fun clearInput() {
        _uiState.update {
            it.copy(
                urlInput = "",
                detectedPlatform = null,
                extractedPost = null,
                selectedItemIndices = emptySet(),
                selectedVariantsByIndex = emptyMap(),
                loginRequiredPlatform = null,
                loginRequiredReason = null,
                errorMessage = null
            )
        }
    }

    fun checkClipboard() {
        if (!preferences.value.autoDetectClipboard) return
        val detected = clipboardMonitor.detectSupportedLink() ?: return
        if (detected.normalizedUrl == lastDismissedClipboardUrl) return
        if (detected.rawUrl == _uiState.value.urlInput || detected.normalizedUrl == _uiState.value.urlInput) return
        _uiState.update { it.copy(clipboardSuggestion = detected) }
    }

    fun dismissClipboardSuggestion() {
        lastDismissedClipboardUrl = _uiState.value.clipboardSuggestion?.normalizedUrl
        _uiState.update { it.copy(clipboardSuggestion = null) }
    }

    fun acceptClipboardSuggestion() {
        val suggestion = _uiState.value.clipboardSuggestion ?: return
        lastDismissedClipboardUrl = suggestion.normalizedUrl
        _uiState.update {
            it.copy(
                urlInput = suggestion.rawUrl,
                detectedPlatform = suggestion.platform,
                clipboardSuggestion = null
            )
        }
        extractCurrentLink()
    }

    fun pasteFromClipboard() {
        val text = clipboardMonitor.readRawText()
        if (text.isNullOrBlank()) {
            _snackbarEvents.tryEmit("Área de transferência vazia")
            return
        }
        onUrlInputChange(text)
        if (LinkParser.parse(text) != null) {
            extractCurrentLink()
        }
    }

    fun handleIncomingSharedText(sharedText: String) {
        val extractedUrl = LinkParser.extractFirstUrl(sharedText) ?: sharedText
        onUrlInputChange(extractedUrl)
        extractCurrentLink()
    }

    fun extractCurrentLink() {
        val raw = _uiState.value.urlInput.trim()
        if (raw.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Cole um link do X, Instagram ou outra rede.") }
            return
        }

        val parsed = LinkParser.parse(raw)
        val loadingMsg = when (parsed?.platform) {
            SocialPlatform.X -> "Consultando post do X..."
            SocialPlatform.INSTAGRAM -> "Buscando mídia no Instagram..."
            else -> "Extraindo mídia do link..."
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isExtracting = true,
                    extractingMessage = loadingMsg,
                    errorMessage = null,
                    loginRequiredPlatform = null,
                    loginRequiredReason = null,
                    extractedPost = null
                )
            }

            when (val result = hybridMediaExtractor.extractFromRawInput(raw)) {
                is ExtractionResult.Success -> {
                    val post = result.post
                    val prefs = preferences.value
                    val defaultVariants = post.items.associate { item ->
                        item.index to pickDefaultVariant(item, prefs.preferredVideoQuality)
                    }
                    val defaultConvertGif = prefs.gifExportMode == GifExportMode.REAL_GIF
                    _uiState.update {
                        it.copy(
                            isExtracting = false,
                            detectedPlatform = post.platform,
                            extractedPost = post,
                            selectedItemIndices = post.items.map { item -> item.index }.toSet(),
                            selectedVariantsByIndex = defaultVariants,
                            convertGifToRealGif = defaultConvertGif,
                            errorMessage = null
                        )
                    }
                }
                is ExtractionResult.LoginRequired -> {
                    _uiState.update {
                        it.copy(
                            isExtracting = false,
                            loginRequiredPlatform = result.platform,
                            loginRequiredReason = result.reason
                        )
                    }
                }
                is ExtractionResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isExtracting = false,
                            errorMessage = result.message
                        )
                    }
                }
            }
        }
    }

    fun toggleItemSelection(index: Int) {
        _uiState.update { state ->
            val current = state.selectedItemIndices
            val updated = if (index in current) current - index else current + index
            state.copy(selectedItemIndices = updated)
        }
    }

    fun selectAllItems() {
        val post = _uiState.value.extractedPost ?: return
        _uiState.update {
            it.copy(selectedItemIndices = post.items.map { item -> item.index }.toSet())
        }
    }

    fun clearItemSelection() {
        _uiState.update { it.copy(selectedItemIndices = emptySet()) }
    }

    fun selectVariant(itemIndex: Int, variant: MediaVariant) {
        _uiState.update { state ->
            state.copy(
                selectedVariantsByIndex = state.selectedVariantsByIndex + (itemIndex to variant)
            )
        }
    }

    fun setConvertGifToRealGif(convert: Boolean) {
        _uiState.update { it.copy(convertGifToRealGif = convert) }
    }

    fun downloadSelected(forceMaxQuality: Boolean = false, forceRealGif: Boolean? = null) {
        val state = _uiState.value
        val post = state.extractedPost ?: return
        val chosenItems = post.items.filter { it.index in state.selectedItemIndices }
        if (chosenItems.isEmpty()) {
            _snackbarEvents.tryEmit("Selecione pelo menos uma mídia para baixar")
            return
        }

        val selections = chosenItems.map { item ->
            val variant = if (forceMaxQuality) {
                item.bestVariant
            } else {
                state.selectedVariantsByIndex[item.index] ?: item.bestVariant
            }
            val convertGif = if (item.type == MediaType.GIF && item.isGifSourceMp4) {
                forceRealGif ?: state.convertGifToRealGif
            } else {
                false
            }
            DownloadSelection(
                item = item,
                variant = variant,
                convertToRealGif = convertGif
            )
        }

        downloadRepository.enqueueDownloads(post, selections)
        val countLabel = if (selections.size == 1) "1 mídia" else "${selections.size} mídias"
        _snackbarEvents.tryEmit("Download iniciado ($countLabel)")
    }

    fun cancelDownload(workId: String) {
        downloadRepository.cancelDownload(workId)
    }

    fun clearFinishedOrFailed() {
        downloadRepository.pruneFinishedWork()
    }

    fun retryAfterLogin() {
        if (_uiState.value.urlInput.isNotBlank()) {
            extractCurrentLink()
        }
    }

    private fun pickDefaultVariant(item: MediaItem, quality: PreferredVideoQuality): MediaVariant {
        if (item.type != MediaType.VIDEO || quality == PreferredVideoQuality.BEST) {
            return item.bestVariant
        }
        return item.variants.firstOrNull { (it.height ?: Int.MAX_VALUE) <= quality.maxHeight }
            ?: item.bestVariant
    }
}
