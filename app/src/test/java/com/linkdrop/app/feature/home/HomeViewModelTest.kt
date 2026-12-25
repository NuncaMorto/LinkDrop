package com.linkdrop.app.feature.home

import app.cash.turbine.test
import com.linkdrop.app.core.clipboard.ClipboardMonitor
import com.linkdrop.app.data.downloader.DownloadRepository
import com.linkdrop.app.data.downloader.DownloadSelection
import com.linkdrop.app.data.extractor.HybridMediaExtractor
import com.linkdrop.app.data.extractor.LinkParser
import com.linkdrop.app.data.local.UserPreferences
import com.linkdrop.app.data.local.UserPreferencesRepository
import com.linkdrop.app.domain.model.ExtractedPost
import com.linkdrop.app.domain.model.ExtractionResult
import com.linkdrop.app.domain.model.GifExportMode
import com.linkdrop.app.domain.model.MediaItem
import com.linkdrop.app.domain.model.MediaType
import com.linkdrop.app.domain.model.MediaVariant
import com.linkdrop.app.domain.model.PreferredVideoQuality
import com.linkdrop.app.domain.model.SocialPlatform
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private val hybridExtractor: HybridMediaExtractor = mockk()
    private val downloadRepository: DownloadRepository = mockk(relaxed = true)
    private val clipboardMonitor: ClipboardMonitor = mockk()
    private val preferencesRepository: UserPreferencesRepository = mockk()
    private val prefsFlow = MutableStateFlow(UserPreferences())

    private lateinit var viewModel: HomeViewModel

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        every { downloadRepository.observeActiveDownloads() } returns flowOf(emptyList())
        every { preferencesRepository.preferences } returns prefsFlow
        every { clipboardMonitor.detectSupportedLink() } returns null
        every { clipboardMonitor.readRawText() } returns null

        viewModel = HomeViewModel(
            hybridMediaExtractor = hybridExtractor,
            downloadRepository = downloadRepository,
            clipboardMonitor = clipboardMonitor,
            preferencesRepository = preferencesRepository
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun sampleCarouselPost(): ExtractedPost = ExtractedPost(
        originalUrl = "https://x.com/NASA/status/12345",
        canonicalUrl = "https://x.com/NASA/status/12345",
        platform = SocialPlatform.X,
        authorName = "NASA",
        authorHandle = "@NASA",
        caption = "Mixed carousel",
        items = listOf(
            MediaItem(
                index = 0,
                type = MediaType.IMAGE,
                thumbnailUrl = "https://pbs.twimg.com/thumb0.jpg",
                variants = listOf(
                    MediaVariant("img_orig", "Original", "https://pbs.twimg.com/0.jpg?name=orig", 2048, 1365, extension = "jpg")
                )
            ),
            MediaItem(
                index = 1,
                type = MediaType.GIF,
                thumbnailUrl = "https://pbs.twimg.com/thumb1.jpg",
                variants = listOf(
                    MediaVariant("gif_mp4", "MP4 (Original)", "https://video.twimg.com/g.mp4", 480, 270, extension = "mp4")
                ),
                isGifSourceMp4 = true
            ),
            MediaItem(
                index = 2,
                type = MediaType.VIDEO,
                thumbnailUrl = "https://pbs.twimg.com/thumb2.jpg",
                variants = listOf(
                    MediaVariant("v_1080", "1080p", "https://video.twimg.com/1080.mp4", 1920, 1080, extension = "mp4"),
                    MediaVariant("v_720", "720p", "https://video.twimg.com/720.mp4", 1280, 720, extension = "mp4")
                ),
                durationSeconds = 15.0
            )
        )
    )

    @Test
    fun `checkClipboard detects supported link and ignores dismissed URL`() {
        val parsed = LinkParser.parse("https://x.com/NASA/status/999")!!
        every { clipboardMonitor.detectSupportedLink() } returns parsed

        viewModel.checkClipboard()
        assertEquals(parsed, viewModel.uiState.value.clipboardSuggestion)

        viewModel.dismissClipboardSuggestion()
        assertNull(viewModel.uiState.value.clipboardSuggestion)

        // Same URL should not re-appear after dismissal
        viewModel.checkClipboard()
        assertNull(viewModel.uiState.value.clipboardSuggestion)
    }

    @Test
    fun `checkClipboard respects disabled autoDetectClipboard preference`() {
        prefsFlow.value = UserPreferences(autoDetectClipboard = false)
        val parsed = LinkParser.parse("https://www.instagram.com/p/ABC123/")!!
        every { clipboardMonitor.detectSupportedLink() } returns parsed

        viewModel.checkClipboard()
        assertNull(viewModel.uiState.value.clipboardSuggestion)
    }

    @Test
    fun `acceptClipboardSuggestion populates URL and triggers extraction`() = runTest {
        val parsed = LinkParser.parse("https://x.com/NASA/status/12345")!!
        val post = sampleCarouselPost()
        every { clipboardMonitor.detectSupportedLink() } returns parsed
        coEvery { hybridExtractor.extractFromRawInput(parsed.rawUrl) } returns ExtractionResult.Success(post)

        viewModel.checkClipboard()
        viewModel.acceptClipboardSuggestion()

        val state = viewModel.uiState.value
        assertNull(state.clipboardSuggestion)
        assertEquals(parsed.rawUrl, state.urlInput)
        assertEquals(SocialPlatform.X, state.detectedPlatform)
        assertEquals(post, state.extractedPost)
        assertEquals(setOf(0, 1, 2), state.selectedItemIndices)
    }

    @Test
    fun `pasteFromClipboard emits snackbar when clipboard is empty`() = runTest {
        every { clipboardMonitor.readRawText() } returns "   "

        viewModel.snackbarEvents.test {
            viewModel.pasteFromClipboard()
            assertEquals("Área de transferência vazia", awaitItem())
        }
    }

    @Test
    fun `extractCurrentLink success applies preferred video quality and GIF export mode`() = runTest {
        prefsFlow.value = UserPreferences(
            preferredVideoQuality = PreferredVideoQuality.P720,
            gifExportMode = GifExportMode.REAL_GIF
        )
        val post = sampleCarouselPost()
        coEvery { hybridExtractor.extractFromRawInput(post.originalUrl) } returns ExtractionResult.Success(post)

        viewModel.onUrlInputChange(post.originalUrl)
        viewModel.extractCurrentLink()

        val state = viewModel.uiState.value
        assertFalse(state.isExtracting)
        assertEquals(post, state.extractedPost)
        assertEquals(setOf(0, 1, 2), state.selectedItemIndices)
        assertTrue(state.convertGifToRealGif)
        assertEquals("720p", state.selectedVariantsByIndex[2]?.label)
        assertNull(state.errorMessage)
    }

    @Test
    fun `extractCurrentLink error sets errorMessage and clears extracting state`() = runTest {
        val url = "https://x.com/broken/status/1"
        coEvery { hybridExtractor.extractFromRawInput(url) } returns ExtractionResult.Error("Post não encontrado")

        viewModel.onUrlInputChange(url)
        viewModel.extractCurrentLink()

        val state = viewModel.uiState.value
        assertFalse(state.isExtracting)
        assertNull(state.extractedPost)
        assertEquals("Post não encontrado", state.errorMessage)
    }

    @Test
    fun `extractCurrentLink login required sets platform and reason`() = runTest {
        val url = "https://www.instagram.com/reel/PRIV123/"
        coEvery { hybridExtractor.extractFromRawInput(url) } returns ExtractionResult.LoginRequired(
            platform = SocialPlatform.INSTAGRAM,
            reason = "Conta privada"
        )

        viewModel.onUrlInputChange(url)
        viewModel.extractCurrentLink()

        val state = viewModel.uiState.value
        assertFalse(state.isExtracting)
        assertNull(state.extractedPost)
        assertEquals(SocialPlatform.INSTAGRAM, state.loginRequiredPlatform)
        assertEquals("Conta privada", state.loginRequiredReason)
    }

    @Test
    fun `extractCurrentLink on empty input shows validation error without calling extractor`() {
        viewModel.onUrlInputChange("   ")
        viewModel.extractCurrentLink()

        assertNotNull(viewModel.uiState.value.errorMessage)
        assertFalse(viewModel.uiState.value.isExtracting)
    }

    @Test
    fun `partial carousel selection and GIF toggle enqueue only chosen items with correct flags`() = runTest {
        val post = sampleCarouselPost()
        coEvery { hybridExtractor.extractFromRawInput(post.originalUrl) } returns ExtractionResult.Success(post)

        viewModel.onUrlInputChange(post.originalUrl)
        viewModel.extractCurrentLink()

        // Deselect video (index 2), keep image (0) and GIF (1)
        viewModel.toggleItemSelection(2)
        assertEquals(setOf(0, 1), viewModel.uiState.value.selectedItemIndices)

        // Enable real GIF conversion
        viewModel.setConvertGifToRealGif(true)
        assertTrue(viewModel.uiState.value.convertGifToRealGif)

        val selectionsSlot = slot<List<DownloadSelection>>()
        every { downloadRepository.enqueueDownloads(post, capture(selectionsSlot)) } returns Unit

        viewModel.snackbarEvents.test {
            viewModel.downloadSelected()
            assertEquals("Download iniciado (2 mídias)", awaitItem())
        }

        val enqueued = selectionsSlot.captured
        assertEquals(2, enqueued.size)
        assertEquals(0, enqueued[0].item.index)
        assertFalse(enqueued[0].convertToRealGif) // Image should never convert to GIF
        assertEquals(1, enqueued[1].item.index)
        assertTrue(enqueued[1].convertToRealGif) // GIF MP4 should convert to real GIF

        // Verify clearItemSelection prevents enqueue and emits snackbar
        viewModel.clearItemSelection()
        viewModel.snackbarEvents.test {
            viewModel.downloadSelected()
            assertEquals("Selecione pelo menos uma mídia para baixar", awaitItem())
        }
        verify(exactly = 1) { downloadRepository.enqueueDownloads(any(), any()) }

        // selectAllItems restores all indices
        viewModel.selectAllItems()
        assertEquals(setOf(0, 1, 2), viewModel.uiState.value.selectedItemIndices)
    }

    @Test
    fun `downloadSelected respects custom variant selection and forceMaxQuality override`() = runTest {
        val post = sampleCarouselPost()
        coEvery { hybridExtractor.extractFromRawInput(post.originalUrl) } returns ExtractionResult.Success(post)

        viewModel.onUrlInputChange(post.originalUrl)
        viewModel.extractCurrentLink()

        // Only keep video item (index 2) and pick 720p
        viewModel.clearItemSelection()
        viewModel.toggleItemSelection(2)
        val v720 = post.items[2].variants[1]
        viewModel.selectVariant(2, v720)

        val captured = mutableListOf<List<DownloadSelection>>()
        every { downloadRepository.enqueueDownloads(post, capture(captured)) } returns Unit

        viewModel.downloadSelected(forceMaxQuality = false)
        assertEquals("720p", captured[0].single().variant.label)

        viewModel.downloadSelected(forceMaxQuality = true)
        assertEquals("1080p", captured[1].single().variant.label)
    }

    @Test
    fun `downloadSelected forceRealGif overrides state toggle`() = runTest {
        val post = sampleCarouselPost()
        coEvery { hybridExtractor.extractFromRawInput(post.originalUrl) } returns ExtractionResult.Success(post)

        viewModel.onUrlInputChange(post.originalUrl)
        viewModel.extractCurrentLink()

        viewModel.clearItemSelection()
        viewModel.toggleItemSelection(1) // GIF
        viewModel.setConvertGifToRealGif(false)

        val slot = slot<List<DownloadSelection>>()
        every { downloadRepository.enqueueDownloads(post, capture(slot)) } returns Unit

        viewModel.downloadSelected(forceRealGif = true)
        assertTrue(slot.captured.single().convertToRealGif)
    }
}
