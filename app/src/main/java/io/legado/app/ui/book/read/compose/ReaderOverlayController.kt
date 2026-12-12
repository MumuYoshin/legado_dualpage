package io.legado.app.ui.book.read.compose

import android.view.View
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.LifecycleCoroutineScope
import io.legado.app.constant.EventBus
import io.legado.app.data.appDb
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.ReadBookConfig
import io.legado.app.model.ReadBook
import io.legado.app.ui.book.read.ReaderStyleCoordinator
import io.legado.app.utils.postEvent
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Lightweight lazy controller bridging `ReadBookActivity` with the decoupled Compose
 * Reader overlays (non-modal typography live-preview + virtualized inverted TOC).
 *
 * Zero Background Tax: does not compose or query chapters until the user actually
 * opens an overlay.
 */
class ReaderOverlayController(
    private val composeView: ComposeView,
    private val lifecycleScope: LifecycleCoroutineScope,
    private val onUpdatePageAnim: (upRecorder: Boolean) -> Unit,
    private val onHideReadMenuHud: () -> Unit,
    private val onOpenLegacyStyleDialog: () -> Unit,
    private val onOpenLegacyToc: () -> Unit,
    private val onJumpToChapter: (Int) -> Unit,
) {
    private var isInitialized = false
    private var hideJob: Job? = null
    private var tocLoadJob: Job? = null
    private var loadedTocBookUrl: String? = null

    private var previewJob: Job? = null
    private var pendingTypography = false
    private var pendingPadding = false
    private var slidersDirty = false

    private var activeOverlay by mutableStateOf<ReaderOverlay>(ReaderOverlay.None)
    private var isDarkTheme by mutableStateOf(AppConfig.isNightTheme)
    private var typographyState by mutableStateOf(ReaderTypographyUiState())
    private var tocChapters by mutableStateOf<ImmutableList<ReaderTocItemUi>>(persistentListOf())
    private var currentChapterIndex by mutableIntStateOf(0)

    val isOverlayOpen: Boolean
        get() = activeOverlay !is ReaderOverlay.None

    private fun showOverlay(overlay: ReaderOverlay) {
        hideJob?.cancel()
        hideJob = null
        tocLoadJob?.cancel()
        tocLoadJob = null
        isDarkTheme = AppConfig.isNightTheme
        ensureInitialized()
        onHideReadMenuHud()
        activeOverlay = overlay
        composeView.visibility = View.VISIBLE
    }

    fun openTypography() {
        typographyState = captureTypographyState()
        showOverlay(ReaderOverlay.Typography)
    }

    fun openToc() {
        val bookUrl = ReadBook.book?.bookUrl ?: return
        commitChanges()
        if (loadedTocBookUrl != bookUrl) {
            tocChapters = persistentListOf()
            loadedTocBookUrl = null
        }
        val curIndex = ReadBook.durChapterIndex
        currentChapterIndex = curIndex
        showOverlay(ReaderOverlay.Toc)

        tocLoadJob = lifecycleScope.launch {
            val loaded = withContext(Dispatchers.IO) {
                appDb.bookChapterDao.getChapterList(bookUrl).map { chapter ->
                    ReaderTocItemUi(
                        index = chapter.index,
                        title = chapter.title,
                        isCurrent = chapter.index == curIndex,
                        isVolume = chapter.isVolume,
                    )
                }.toImmutableList()
            }
            if (activeOverlay is ReaderOverlay.Toc && ReadBook.book?.bookUrl == bookUrl) {
                loadedTocBookUrl = bookUrl
                tocChapters = loaded
            }
        }
    }

    fun onBookChanged() {
        tocLoadJob?.cancel()
        tocLoadJob = null
        tocChapters = persistentListOf()
        loadedTocBookUrl = null
        if (isOverlayOpen) dismiss()
    }

    fun dismiss() {
        if (!isOverlayOpen) return
        activeOverlay = ReaderOverlay.None
        tocLoadJob?.cancel()
        tocLoadJob = null
        commitChanges()
        // Keep the ComposeView attached and visible through the host's 180 ms exit.
        hideJob = lifecycleScope.launch {
            delay(200L)
            if (!isOverlayOpen) composeView.visibility = View.GONE
            hideJob = null
        }
    }

    fun handleBack(isHudVisible: Boolean, hideHud: () -> Unit): Boolean {
        return when (computeNextReaderStateOnBack(activeOverlay, isHudVisible)) {
            ReaderBackAction.DISMISS_TYPOGRAPHY,
            ReaderBackAction.DISMISS_TOC -> {
                dismiss()
                true
            }
            ReaderBackAction.HIDE_HUD -> {
                hideHud()
                true
            }
            ReaderBackAction.PASS_THROUGH -> false
        }
    }

    private fun ensureInitialized() {
        if (isInitialized) return
        isInitialized = true
        composeView.setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        composeView.setContent {
            ReaderOverlayHost(
                activeOverlay = activeOverlay,
                isDarkTheme = isDarkTheme,
                typographyState = typographyState,
                tocChapters = tocChapters,
                currentChapterIndex = currentChapterIndex,
                onTextSizeChange = { size ->
                    updateSlider(ReadBookConfig.textSize, size) {
                        ReadBookConfig.textSize = size
                        typographyState.copy(textSize = size)
                    }
                },
                onLetterSpacingChange = { spacing ->
                    updateSlider(ReadBookConfig.letterSpacing, spacing) {
                        ReadBookConfig.letterSpacing = spacing
                        typographyState.copy(letterSpacing = spacing)
                    }
                },
                onLineSpacingChange = { extra ->
                    updateSlider(ReadBookConfig.lineSpacingExtra, extra) {
                        ReadBookConfig.lineSpacingExtra = extra
                        typographyState.copy(lineSpacingExtra = extra)
                    }
                },
                onParagraphSpacingChange = { spacing ->
                    updateSlider(ReadBookConfig.paragraphSpacing, spacing) {
                        ReadBookConfig.paragraphSpacing = spacing
                        typographyState.copy(paragraphSpacing = spacing)
                    }
                },
                onPaddingHorizontalChange = { padding ->
                    updateSlider(
                        ReadBookConfig.paddingLeft to ReadBookConfig.paddingRight,
                        padding to padding,
                        isPadding = true,
                    ) {
                        ReadBookConfig.paddingLeft = padding
                        ReadBookConfig.paddingRight = padding
                        typographyState.copy(paddingHorizontal = padding)
                    }
                },
                onPaddingVerticalChange = { padding ->
                    updateSlider(
                        ReadBookConfig.paddingTop to ReadBookConfig.paddingBottom,
                        padding to padding,
                        isPadding = true,
                    ) {
                        ReadBookConfig.paddingTop = padding
                        ReadBookConfig.paddingBottom = padding
                        typographyState.copy(paddingVertical = padding)
                    }
                },
                onValueChangeFinished = { commitChanges() },
                onToggleVerticalLayout = { vertical ->
                    if (ReadBookConfig.verticalLayout != vertical) {
                        applyStyleChange(isPreset = false) { ReadBookConfig.verticalLayout = vertical }
                    }
                },
                onSelectStylePreset = { index ->
                    if (index in ReadBookConfig.configList.indices && index != ReadBookConfig.styleSelect) {
                        applyStyleChange(isPreset = true) { ReadBookConfig.styleSelect = index }
                    }
                },
                onOpenLegacyStyleDialog = {
                    if (activeOverlay is ReaderOverlay.Typography) {
                        dismiss()
                        onOpenLegacyStyleDialog()
                    }
                },
                onSelectChapter = { index ->
                    if (activeOverlay is ReaderOverlay.Toc && loadedTocBookUrl == ReadBook.book?.bookUrl) {
                        dismiss()
                        onJumpToChapter(index)
                    }
                },
                onOpenLegacyToc = {
                    if (activeOverlay is ReaderOverlay.Toc) {
                        dismiss()
                        onOpenLegacyToc()
                    }
                },
                onDismiss = ::dismiss,
            )
        }
    }

    private inline fun <T> updateSlider(
        previous: T,
        next: T,
        isPadding: Boolean = false,
        update: () -> ReaderTypographyUiState,
    ) {
        if (activeOverlay !is ReaderOverlay.Typography) return
        if (!ReaderStyleCoordinator.shouldDispatchValueChange(previous, next)) return
        typographyState = update()
        slidersDirty = true
        if (isPadding) pendingPadding = true else pendingTypography = true

        // Keep the first deadline so a continuous drag still gets periodic previews.
        if (previewJob != null) return
        previewJob = lifecycleScope.launch {
            delay(80L)
            previewJob = null
            dispatchChanges()
        }
    }

    private inline fun applyStyleChange(isPreset: Boolean, change: () -> Unit) {
        if (activeOverlay !is ReaderOverlay.Typography) return
        val oldPageAnim = ReadBook.pageAnim()
        val oldVertical = ReadBookConfig.verticalLayout
        change()
        val codes = if (isPreset) {
            ReaderStyleCoordinator.planStylePresetSelectCodes(
                oldPageAnim = oldPageAnim,
                newPageAnim = ReadBook.pageAnim(),
                oldVertical = oldVertical,
                newVertical = ReadBookConfig.verticalLayout,
            )
        } else {
            ReaderStyleCoordinator.planVerticalLayoutToggleCodes()
        }
        typographyState = captureTypographyState()
        commitChanges(codes)
    }

    private fun commitChanges(styleCodes: ArrayList<Int>? = null) {
        if (!slidersDirty && styleCodes == null) return
        previewJob?.cancel()
        previewJob = null
        dispatchChanges(styleCodes)
        ReadBookConfig.save()
        slidersDirty = false
    }

    private fun dispatchChanges(styleCodes: ArrayList<Int>? = null) {
        // Both immediate style plans already include all pending slider updates.
        val codes = styleCodes ?: when {
            pendingTypography && pendingPadding -> ReaderStyleCoordinator.planTypographyAndPaddingUpdateCodes()
            pendingTypography -> ReaderStyleCoordinator.planTypographyUpdateCodes()
            pendingPadding -> ReaderStyleCoordinator.planPaddingUpdateCodes()
            else -> return
        }
        pendingTypography = false
        pendingPadding = false
        if (ReaderStyleCoordinator.CODE_PAGE_ANIM in codes) {
            onUpdatePageAnim(true)
        }
        postEvent(EventBus.UP_CONFIG, codes)
    }
}
