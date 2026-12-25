package com.linkdrop.app.feature.gallery

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.linkdrop.app.data.downloader.DownloadRepository
import com.linkdrop.app.domain.model.DownloadRecord
import com.linkdrop.app.domain.model.MediaType
import com.linkdrop.app.domain.model.SocialPlatform
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class GalleryUiState(
    val records: List<DownloadRecord> = emptyList(),
    val selectedPlatform: SocialPlatform? = null,
    val selectedMediaType: MediaType? = null,
    val searchQuery: String = "",
    val totalCount: Int = 0
)

@HiltViewModel
class GalleryViewModel @Inject constructor(
    private val downloadRepository: DownloadRepository
) : ViewModel() {

    private val platformFilter = MutableStateFlow<SocialPlatform?>(null)
    private val mediaTypeFilter = MutableStateFlow<MediaType?>(null)
    private val searchQuery = MutableStateFlow("")

    val uiState: StateFlow<GalleryUiState> = combine(
        downloadRepository.observeHistory(),
        platformFilter,
        mediaTypeFilter,
        searchQuery
    ) { all, platform, type, query ->
        val q = query.trim().lowercase()
        val filtered = all.filter { item ->
            val matchPlatform = platform == null || item.platform == platform
            val matchType = type == null || item.mediaType == type
            val matchQuery = q.isEmpty() ||
                item.authorName?.lowercase()?.contains(q) == true ||
                item.authorHandle?.lowercase()?.contains(q) == true ||
                item.caption?.lowercase()?.contains(q) == true ||
                item.fileName.lowercase().contains(q)
            matchPlatform && matchType && matchQuery
        }
        GalleryUiState(
            records = filtered,
            selectedPlatform = platform,
            selectedMediaType = type,
            searchQuery = query,
            totalCount = all.size
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GalleryUiState())

    fun selectPlatform(platform: SocialPlatform?) {
        platformFilter.value = platform
    }

    fun selectMediaType(mediaType: MediaType?) {
        mediaTypeFilter.value = if (mediaTypeFilter.value == mediaType) null else mediaType
    }

    fun onSearchQueryChange(query: String) {
        searchQuery.value = query
    }

    fun deleteRecord(record: DownloadRecord, alsoDeleteFile: Boolean) {
        viewModelScope.launch {
            downloadRepository.deleteRecord(record, alsoDeleteFile)
        }
    }
}
