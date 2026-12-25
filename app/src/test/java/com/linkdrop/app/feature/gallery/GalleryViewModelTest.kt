package com.linkdrop.app.feature.gallery

import com.linkdrop.app.data.downloader.DownloadRepository
import com.linkdrop.app.domain.model.DownloadRecord
import com.linkdrop.app.domain.model.MediaType
import com.linkdrop.app.domain.model.SocialPlatform
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class GalleryViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private val downloadRepository: DownloadRepository = mockk(relaxed = true)
    private val historyFlow = MutableStateFlow<List<DownloadRecord>>(emptyList())

    private lateinit var viewModel: GalleryViewModel

    private val recordXImage = DownloadRecord(
        id = 1L,
        sourceUrl = "https://x.com/NASA/status/1",
        platform = SocialPlatform.X,
        mediaType = MediaType.IMAGE,
        authorName = "NASA",
        authorHandle = "@NASA",
        caption = "Webb telescope deep field",
        fileName = "nasa_webb.jpg",
        mimeType = "image/jpeg",
        mediaStoreUri = "content://media/external/images/media/1",
        thumbnailUrl = null,
        fileSizeBytes = 250_000L,
        width = 2048,
        height = 1365,
        durationSeconds = null,
        downloadedAtMillis = 1_700_000_001_000L
    )

    private val recordXGif = DownloadRecord(
        id = 2L,
        sourceUrl = "https://x.com/kotlin/status/2",
        platform = SocialPlatform.X,
        mediaType = MediaType.GIF,
        authorName = "Kotlin",
        authorHandle = "@kotlin",
        caption = "Coroutines in action",
        fileName = "kotlin_anim.gif",
        mimeType = "image/gif",
        mediaStoreUri = "content://media/external/images/media/2",
        thumbnailUrl = null,
        fileSizeBytes = 1_200_000L,
        width = 480,
        height = 270,
        durationSeconds = 3.0,
        downloadedAtMillis = 1_700_000_002_000L
    )

    private val recordIgVideo = DownloadRecord(
        id = 3L,
        sourceUrl = "https://www.instagram.com/reel/XYZ/",
        platform = SocialPlatform.INSTAGRAM,
        mediaType = MediaType.VIDEO,
        authorName = "Design Studio",
        authorHandle = "@design_ig",
        caption = "Minimalist UI motion reel",
        fileName = "studio_reel_1080p.mp4",
        mimeType = "video/mp4",
        mediaStoreUri = "content://media/external/video/media/3",
        thumbnailUrl = null,
        fileSizeBytes = 8_500_000L,
        width = 1080,
        height = 1920,
        durationSeconds = 15.5,
        downloadedAtMillis = 1_700_000_003_000L
    )

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        historyFlow.value = listOf(recordXImage, recordXGif, recordIgVideo)
        every { downloadRepository.observeHistory() } returns historyFlow
        viewModel = GalleryViewModel(downloadRepository)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `exposes all records and totalCount initially`() = runTest {
        val job = backgroundScope.launch(testDispatcher) { viewModel.uiState.collect {} }

        val state = viewModel.uiState.value
        assertEquals(3, state.totalCount)
        assertEquals(3, state.records.size)
        assertNull(state.selectedPlatform)
        assertNull(state.selectedMediaType)
        assertEquals("", state.searchQuery)

        job.cancel()
    }

    @Test
    fun `filters by platform correctly`() = runTest {
        val job = backgroundScope.launch(testDispatcher) { viewModel.uiState.collect {} }

        viewModel.selectPlatform(SocialPlatform.X)
        assertEquals(SocialPlatform.X, viewModel.uiState.value.selectedPlatform)
        assertEquals(listOf(1L, 2L), viewModel.uiState.value.records.map { it.id })
        assertEquals(3, viewModel.uiState.value.totalCount)

        viewModel.selectPlatform(SocialPlatform.INSTAGRAM)
        assertEquals(listOf(3L), viewModel.uiState.value.records.map { it.id })

        viewModel.selectPlatform(null)
        assertEquals(3, viewModel.uiState.value.records.size)

        job.cancel()
    }

    @Test
    fun `media type filter toggles on and off when tapped twice`() = runTest {
        val job = backgroundScope.launch(testDispatcher) { viewModel.uiState.collect {} }

        viewModel.selectMediaType(MediaType.GIF)
        assertEquals(MediaType.GIF, viewModel.uiState.value.selectedMediaType)
        assertEquals(listOf(2L), viewModel.uiState.value.records.map { it.id })

        // Tapping same media type again clears filter
        viewModel.selectMediaType(MediaType.GIF)
        assertNull(viewModel.uiState.value.selectedMediaType)
        assertEquals(3, viewModel.uiState.value.records.size)

        job.cancel()
    }

    @Test
    fun `search query filters across authorName, handle, caption, and fileName`() = runTest {
        val job = backgroundScope.launch(testDispatcher) { viewModel.uiState.collect {} }

        // Matches authorName (case-insensitive + trimmed)
        viewModel.onSearchQueryChange("  nasa  ")
        assertEquals(listOf(1L), viewModel.uiState.value.records.map { it.id })

        // Matches authorHandle
        viewModel.onSearchQueryChange("@design_ig")
        assertEquals(listOf(3L), viewModel.uiState.value.records.map { it.id })

        // Matches caption
        viewModel.onSearchQueryChange("coroutines")
        assertEquals(listOf(2L), viewModel.uiState.value.records.map { it.id })

        // Matches fileName
        viewModel.onSearchQueryChange("reel_1080p")
        assertEquals(listOf(3L), viewModel.uiState.value.records.map { it.id })

        // No match
        viewModel.onSearchQueryChange("nonexistent_token")
        assertEquals(emptyList<DownloadRecord>(), viewModel.uiState.value.records)

        job.cancel()
    }

    @Test
    fun `combines platform, media type, and search query filters`() = runTest {
        val job = backgroundScope.launch(testDispatcher) { viewModel.uiState.collect {} }

        viewModel.selectPlatform(SocialPlatform.X)
        viewModel.selectMediaType(MediaType.IMAGE)
        viewModel.onSearchQueryChange("webb")

        assertEquals(listOf(1L), viewModel.uiState.value.records.map { it.id })
        assertEquals(3, viewModel.uiState.value.totalCount)

        // Switching media type to VIDEO leaves zero matches on X
        viewModel.selectMediaType(MediaType.VIDEO)
        assertEquals(emptyList<DownloadRecord>(), viewModel.uiState.value.records)

        job.cancel()
    }

    @Test
    fun `deleteRecord delegates to repository with alsoDeleteFile flag`() = runTest {
        viewModel.deleteRecord(recordXImage, alsoDeleteFile = true)
        viewModel.deleteRecord(recordXGif, alsoDeleteFile = false)

        coVerify(exactly = 1) { downloadRepository.deleteRecord(recordXImage, true) }
        coVerify(exactly = 1) { downloadRepository.deleteRecord(recordXGif, false) }
    }
}
