package io.legado.app.ui.book.read.compose

import android.content.Context
import android.view.View
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.LifecycleCoroutineScope
import io.legado.app.constant.EventBus
import io.legado.app.constant.PreferKey
import io.legado.app.data.appDb
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.ReadBookConfig
import io.legado.app.help.config.ThemeConfig
import io.legado.app.model.ReadAloud
import io.legado.app.model.ReadBook
import io.legado.app.service.BaseReadAloudService
import io.legado.app.ui.book.read.ReaderMenuItem
import io.legado.app.ui.book.read.ReaderStyleCoordinator
import io.legado.app.ui.book.read.loadReaderMenuConfig
import io.legado.app.utils.getPrefBoolean
import io.legado.app.utils.postEvent
import io.legado.app.utils.putPrefBoolean
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val PREF_THUMB_FIRST_LEFT_HANDED = "thumbFirstLeftHanded"

interface ReaderOverlayCallbacks {
    fun onOverlayVisibilityChanged(visible: Boolean)
    fun onUpdatePageAnim(upRecorder: Boolean)
    fun onHideLegacyReadMenuHud()
    fun onBackFromHud()
    fun onOpenBookInfo()
    fun onChangeSource()
    fun onOpenSearch(searchWord: String?)
    fun onToggleAutoPage()
    fun onOpenReplaceRule()
    fun onSetScreenBrightness(value: Float)
    fun onUpdateBrightnessState()
    fun onSkipToChapter(index: Int)
    fun onClickReadAloud()
    fun onOpenMoreSettings()
    fun onOpenBookMemo()
    fun onOverflowAction(key: String)
    fun onCustomizeMenu()
    fun onOpenFontSelect()
    fun onOpenBgTextConfig()
    fun onOpenTipConfig()
    fun onOpenLegacyStyleDialog()
    fun onOpenLegacyToc()
    fun onJumpToChapter(chapterIndex: Int)
    fun onNavigateSearchDelta(delta: Int)
    fun onExitSearchMenu()
    fun onOpenSleepTimerDialog()
    fun onOpenSpeakEngineDialog()
    fun onOpenReadAloudConfigDialog()
    fun onToBackstage()
    fun onOpenPageAnimConfig()
    fun onAutoPageStop()
    fun isAutoPageActive(): Boolean
    fun getSearchHudSnapshot(): ReaderSearchHudUiState
    fun getSpeakEngineDisplayName(): String
}

/**
 * Lightweight lazy controller bridging `ReadBookActivity` with the decoupled Compose
 * Reader overlays (Main HUD, Typography/Appearance/Margins, TOC, Search HUD,
 * Read-Aloud, and Auto-Read).
 *
 * Zero Background Tax: does not compose or query chapters until the user actually
 * opens an overlay.
 */
class ReaderOverlayController(
    private val composeView: ComposeView,
    private val lifecycleScope: LifecycleCoroutineScope,
    private val callbacks: ReaderOverlayCallbacks,
) {
    private val context: Context get() = composeView.context
    private var isInitialized = false
    private var hideJob: Job? = null
    private var tocLoadJob: Job? = null
    private var loadedTocBookUrl: String? = null

    private var previewJob: Job? = null
    private var pendingTypography = false
    private var pendingPadding = false
    private var slidersDirty = false

    private var activeOverlay by mutableStateOf<ReaderOverlay>(ReaderOverlay.None)
    private var isDarkTheme by mutableStateOf(AppConfig.isReaderNightTheme)
    private var hudState by mutableStateOf(ReaderHudUiState())
    private var typographyState by mutableStateOf(ReaderTypographyUiState())
    private var tocChapters by mutableStateOf<ImmutableList<ReaderTocItemUi>>(persistentListOf())
    private var currentChapterIndex by mutableIntStateOf(0)
    private var searchHudState by mutableStateOf(ReaderSearchHudUiState())
    private var readAloudState by mutableStateOf(ReaderReadAloudUiState())
    private var autoReadState by mutableStateOf(ReaderAutoReadUiState())

    val isOverlayOpen: Boolean
        get() = activeOverlay !is ReaderOverlay.None

    val isHudOpen: Boolean
        get() = activeOverlay is ReaderOverlay.Hud

    private fun showOverlay(overlay: ReaderOverlay) {
        hideJob?.cancel()
        hideJob = null
        tocLoadJob?.cancel()
        tocLoadJob = null
        isDarkTheme = AppConfig.isReaderNightTheme
        ensureInitialized()
        callbacks.onHideLegacyReadMenuHud()
        val wasOpen = isOverlayOpen
        activeOverlay = overlay
        composeView.visibility = View.VISIBLE
        if (!wasOpen) {
            callbacks.onOverlayVisibilityChanged(true)
        }
    }

    fun openHud() {
        hudState = captureHudState()
        showOverlay(ReaderOverlay.Hud)
    }

    fun refreshHudState() {
        if (!isInitialized) return
        isDarkTheme = AppConfig.isReaderNightTheme
        if (activeOverlay is ReaderOverlay.Hud) {
            hudState = captureHudState()
        } else if (activeOverlay is ReaderOverlay.SearchHud) {
            searchHudState = callbacks.getSearchHudSnapshot()
        } else if (activeOverlay is ReaderOverlay.ReadAloud) {
            readAloudState = captureReadAloudState()
        } else if (activeOverlay is ReaderOverlay.AutoRead) {
            autoReadState = captureAutoReadState()
        }
    }

    fun openTypography(initialTab: ReaderTypographyTab = ReaderTypographyTab.TYPOGRAPHY) {
        typographyState = captureTypographyState(selectedTab = initialTab)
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

    fun openSearchHud() {
        searchHudState = callbacks.getSearchHudSnapshot()
        showOverlay(ReaderOverlay.SearchHud)
    }

    fun refreshSearchHud() {
        if (activeOverlay is ReaderOverlay.SearchHud) {
            searchHudState = callbacks.getSearchHudSnapshot()
        }
    }

    fun openReadAloud() {
        readAloudState = captureReadAloudState()
        showOverlay(ReaderOverlay.ReadAloud)
    }

    fun refreshReadAloud() {
        if (activeOverlay is ReaderOverlay.ReadAloud) {
            readAloudState = captureReadAloudState()
        }
    }

    fun openAutoRead() {
        autoReadState = captureAutoReadState()
        showOverlay(ReaderOverlay.AutoRead)
    }

    fun dismissAutoReadIfOpen() {
        if (activeOverlay is ReaderOverlay.AutoRead) {
            dismiss()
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
        callbacks.onOverlayVisibilityChanged(false)
        // Keep the ComposeView attached and visible through the host's 180 ms exit.
        hideJob = lifecycleScope.launch {
            delay(200L)
            if (!isOverlayOpen) composeView.visibility = View.GONE
            hideJob = null
        }
    }

    fun handleBack(isLegacyHudVisible: Boolean, hideLegacyHud: () -> Unit): Boolean {
        return when (computeNextReaderStateOnBack(activeOverlay, isLegacyHudVisible)) {
            ReaderBackAction.DISMISS_TYPOGRAPHY,
            ReaderBackAction.DISMISS_READ_ALOUD,
            ReaderBackAction.DISMISS_AUTO_READ,
            ReaderBackAction.DISMISS_TOC,
            ReaderBackAction.DISMISS_SEARCH_HUD,
            -> {
                dismiss()
                true
            }
            ReaderBackAction.HIDE_HUD -> {
                if (activeOverlay is ReaderOverlay.Hud) {
                    dismiss()
                } else {
                    hideLegacyHud()
                }
                true
            }
            ReaderBackAction.PASS_THROUGH -> false
        }
    }

    private fun captureHudState(): ReaderHudUiState {
        val isChapterMode = AppConfig.progressBarBehavior == "chapter"
        val maxVal = if (isChapterMode) {
            (ReadBook.simulatedChapterSize - 1).coerceAtLeast(0)
        } else {
            (ReadBook.curTextChapter?.pageSize?.minus(1) ?: 0).coerceAtLeast(0)
        }
        val curVal = if (isChapterMode) {
            ReadBook.durChapterIndex.coerceIn(0, maxVal.coerceAtLeast(0))
        } else {
            ReadBook.durPageIndex.coerceIn(0, maxVal.coerceAtLeast(0))
        }
        val showBrightness = context.getPrefBoolean(PreferKey.showBrightnessView, true)
        val brightnessAuto = context.getPrefBoolean("brightnessAuto", true) || !showBrightness
        val config = loadReaderMenuConfig(context).normalized()
        val orderedKeys = config.primary + config.more
        val overflowItems = orderedKeys.mapNotNull { key ->
            ReaderMenuItem.byKey[key]?.let { item ->
                ReaderHudMenuItemUi(key = item.key, title = context.getString(item.titleRes))
            }
        }.toImmutableList()

        return ReaderHudUiState(
            bookName = ReadBook.book?.name.orEmpty(),
            chapterTitle = ReadBook.curTextChapter?.title.orEmpty(),
            sourceName = ReadBook.bookSource?.bookSourceName.orEmpty(),
            isLocalBook = ReadBook.isLocalBook,
            progressValue = curVal,
            progressMax = maxVal,
            isChapterProgressMode = isChapterMode,
            canMovePrevChapter = ReadBook.durChapterIndex > 0,
            canMoveNextChapter = ReadBook.durChapterIndex < ReadBook.simulatedChapterSize - 1,
            brightness = AppConfig.readBrightness,
            brightnessAuto = brightnessAuto,
            showBrightnessControl = showBrightness,
            isNightTheme = AppConfig.isReaderNightTheme,
            isAutoPage = callbacks.isAutoPageActive(),
            isReadAloudRunning = BaseReadAloudService.isRun,
            showMemo = context.getPrefBoolean(PreferKey.showBookMemo, false),
            isLeftHanded = context.getPrefBoolean(PREF_THUMB_FIRST_LEFT_HANDED, false),
            overflowActions = overflowItems,
        )
    }

    private fun captureReadAloudState(): ReaderReadAloudUiState {
        val timerMin = when {
            BaseReadAloudService.timeMinute > 0 -> BaseReadAloudService.timeMinute
            BaseReadAloudService.chapterToStop > 0 -> 0
            else -> AppConfig.ttsTimer
        }
        return ReaderReadAloudUiState(
            isPaused = BaseReadAloudService.pause,
            speechRate = AppConfig.ttsSpeechRate,
            followSystemRate = context.getPrefBoolean("ttsFollowSys", true),
            timerMinutes = timerMin,
            chapterToStop = BaseReadAloudService.chapterToStop,
            engineName = callbacks.getSpeakEngineDisplayName(),
            isLeftHanded = context.getPrefBoolean(PREF_THUMB_FIRST_LEFT_HANDED, false),
        )
    }

    private fun captureAutoReadState(): ReaderAutoReadUiState {
        return ReaderAutoReadUiState(
            speedSeconds = coerceAutoReadSpeed(ReadBookConfig.autoReadSpeed),
            isLeftHanded = context.getPrefBoolean(PREF_THUMB_FIRST_LEFT_HANDED, false),
        )
    }

    private fun ensureInitialized() {
        if (isInitialized) return
        isInitialized = true
        composeView.setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        composeView.setContent {
            ReaderOverlayHost(
                activeOverlay = activeOverlay,
                isDarkTheme = isDarkTheme,
                hudState = hudState,
                typographyState = typographyState,
                tocChapters = tocChapters,
                currentChapterIndex = currentChapterIndex,
                searchHudState = searchHudState,
                readAloudState = readAloudState,
                autoReadState = autoReadState,
                // HUD callbacks
                onHudBack = {
                    dismiss()
                    callbacks.onBackFromHud()
                },
                onHudOpenBookInfo = {
                    dismiss()
                    callbacks.onOpenBookInfo()
                },
                onHudChangeSource = {
                    dismiss()
                    callbacks.onChangeSource()
                },
                onHudSearch = {
                    dismiss()
                    callbacks.onOpenSearch(null)
                },
                onHudToggleAutoPage = {
                    dismiss()
                    callbacks.onToggleAutoPage()
                },
                onHudOpenReplaceRule = {
                    callbacks.onOpenReplaceRule()
                },
                onHudToggleNightTheme = {
                    val nextNight = !AppConfig.isReaderNightTheme
                    AppConfig.isReaderNightTheme = nextNight
                    if (!nextNight && ReadBookConfig.durConfig.curBgType() == 0) {
                        val curBg = ReadBookConfig.durConfig.curBgStr()
                        if (curBg.equals("#1B1C1E", ignoreCase = true) || curBg.equals("#000000", ignoreCase = true)) {
                            ReadBookConfig.durConfig.setCurBg(0, "#F6F1E7")
                            ReadBookConfig.durConfig.setCurTextColor(0xFF2B2621.toInt())
                            ReadBookConfig.durConfig.setCurStatusIconDark(true)
                        }
                    }
                    isDarkTheme = nextNight
                    hudState = captureHudState()
                    commitChanges(arrayListOf(1, 2, 5, 6, 8, 9, 11))
                },
                onHudToggleBrightnessAuto = {
                    val nextAuto = !hudState.brightnessAuto
                    context.putPrefBoolean("brightnessAuto", nextAuto)
                    callbacks.onUpdateBrightnessState()
                    hudState = hudState.copy(brightnessAuto = nextAuto)
                },
                onHudBrightnessChange = { value ->
                    hudState = hudState.copy(brightness = value)
                    callbacks.onSetScreenBrightness(value.toFloat())
                },
                onHudBrightnessChangeFinished = { value ->
                    AppConfig.readBrightness = value
                    hudState = hudState.copy(brightness = value)
                },
                onHudPrevChapter = {
                    ReadBook.moveToPrevChapter(upContent = true, toLast = false)
                    hudState = captureHudState()
                },
                onHudNextChapter = {
                    ReadBook.moveToNextChapter(true)
                    hudState = captureHudState()
                },
                onHudProgressChangeFinished = { target ->
                    if (AppConfig.progressBarBehavior == "chapter") {
                        callbacks.onSkipToChapter(target)
                    } else {
                        ReadBook.skipToPage(target)
                    }
                    hudState = captureHudState()
                },
                onHudOpenToc = { openToc() },
                onHudClickReadAloud = {
                    if (BaseReadAloudService.isRun) {
                        openReadAloud()
                    } else {
                        dismiss()
                        callbacks.onClickReadAloud()
                    }
                },
                onHudOpenTypography = { openTypography() },
                onHudOpenSettings = {
                    dismiss()
                    callbacks.onOpenMoreSettings()
                },
                onHudOpenMemo = {
                    dismiss()
                    callbacks.onOpenBookMemo()
                },
                onHudOverflowAction = { key ->
                    dismiss()
                    callbacks.onOverflowAction(key)
                },
                onHudCustomizeMenu = {
                    dismiss()
                    callbacks.onCustomizeMenu()
                },
                // Typography / Appearance / Margins callbacks
                onSelectTypographyTab = { tab ->
                    typographyState = typographyState.copy(selectedTab = tab)
                },
                onSelectMarginRegion = { region ->
                    typographyState = typographyState.copy(marginRegion = region)
                },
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
                        typographyState.copy(
                            paddingHorizontal = padding,
                            paddingLeft = padding,
                            paddingRight = padding,
                        )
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
                        typographyState.copy(
                            paddingVertical = padding,
                            paddingTop = padding,
                            paddingBottom = padding,
                        )
                    }
                },
                onRegionPaddingChange = { region, top, bottom, left, right ->
                    updateSlider(
                        previous = when (region) {
                            ReaderMarginRegion.BODY -> listOf(
                                ReadBookConfig.paddingTop, ReadBookConfig.paddingBottom,
                                ReadBookConfig.paddingLeft, ReadBookConfig.paddingRight,
                            )
                            ReaderMarginRegion.HEADER -> listOf(
                                ReadBookConfig.headerPaddingTop, ReadBookConfig.headerPaddingBottom,
                                ReadBookConfig.headerPaddingLeft, ReadBookConfig.headerPaddingRight,
                            )
                            ReaderMarginRegion.FOOTER -> listOf(
                                ReadBookConfig.footerPaddingTop, ReadBookConfig.footerPaddingBottom,
                                ReadBookConfig.footerPaddingLeft, ReadBookConfig.footerPaddingRight,
                            )
                        },
                        next = listOf(top, bottom, left, right),
                        isPadding = true,
                    ) {
                        when (region) {
                            ReaderMarginRegion.BODY -> {
                                ReadBookConfig.paddingTop = top
                                ReadBookConfig.paddingBottom = bottom
                                ReadBookConfig.paddingLeft = left
                                ReadBookConfig.paddingRight = right
                                typographyState.copy(
                                    paddingHorizontal = left,
                                    paddingVertical = top,
                                    paddingTop = top,
                                    paddingBottom = bottom,
                                    paddingLeft = left,
                                    paddingRight = right,
                                )
                            }
                            ReaderMarginRegion.HEADER -> {
                                ReadBookConfig.headerPaddingTop = top
                                ReadBookConfig.headerPaddingBottom = bottom
                                ReadBookConfig.headerPaddingLeft = left
                                ReadBookConfig.headerPaddingRight = right
                                typographyState.copy(
                                    headerPaddingTop = top,
                                    headerPaddingBottom = bottom,
                                    headerPaddingLeft = left,
                                    headerPaddingRight = right,
                                )
                            }
                            ReaderMarginRegion.FOOTER -> {
                                ReadBookConfig.footerPaddingTop = top
                                ReadBookConfig.footerPaddingBottom = bottom
                                ReadBookConfig.footerPaddingLeft = left
                                ReadBookConfig.footerPaddingRight = right
                                typographyState.copy(
                                    footerPaddingTop = top,
                                    footerPaddingBottom = bottom,
                                    footerPaddingLeft = left,
                                    footerPaddingRight = right,
                                )
                            }
                        }
                    }
                },
                onValueChangeFinished = { commitChanges() },
                onToggleVerticalLayout = { vertical ->
                    if (ReadBookConfig.verticalLayout != vertical) {
                        applyStyleChange(isPreset = false) { ReadBookConfig.verticalLayout = vertical }
                    }
                },
                onToggleShareLayout = { share ->
                    if (ReadBookConfig.shareLayout != share) {
                        ReadBookConfig.shareLayout = share
                        typographyState = captureTypographyState(
                            selectedTab = typographyState.selectedTab,
                            marginRegion = typographyState.marginRegion,
                        )
                        commitChanges(arrayListOf(1, 2, 5, 6, 8, 9))
                    }
                },
                onSelectStylePreset = { index ->
                    if (index in ReadBookConfig.configList.indices && index != ReadBookConfig.styleSelect) {
                        applyStyleChange(isPreset = true) { ReadBookConfig.styleSelect = index }
                    }
                },
                onApplyEyeCareSwatch = { swatch ->
                    val bgColorInt = runCatching { android.graphics.Color.parseColor(swatch.bgHex) }
                        .getOrDefault(0xFFF6F1E7.toInt())
                    val isDarkSwatch = androidx.core.graphics.ColorUtils.calculateLuminance(bgColorInt) < 0.35
                    AppConfig.isReaderNightTheme = isDarkSwatch
                    ReadBookConfig.durConfig.setCurBg(0, swatch.bgHex)
                    ReadBookConfig.durConfig.setCurTextColor(swatch.textArgb.toInt())
                    ReadBookConfig.durConfig.setCurStatusIconDark(!isDarkSwatch)
                    isDarkTheme = isDarkSwatch
                    hudState = captureHudState()
                    commitChanges(arrayListOf(1, 2, 5, 6, 8, 9, 11))
                },
                onOpenFontSelect = {
                    callbacks.onOpenFontSelect()
                },
                onOpenBgTextConfig = {
                    dismiss()
                    callbacks.onOpenBgTextConfig()
                },
                onOpenTipConfig = {
                    dismiss()
                    callbacks.onOpenTipConfig()
                },
                onOpenLegacyStyleDialog = {
                    if (activeOverlay is ReaderOverlay.Typography) {
                        dismiss()
                        callbacks.onOpenLegacyStyleDialog()
                    }
                },
                // TOC callbacks
                onSelectChapter = { index ->
                    if (activeOverlay is ReaderOverlay.Toc && loadedTocBookUrl == ReadBook.book?.bookUrl) {
                        dismiss()
                        callbacks.onJumpToChapter(index)
                    }
                },
                onOpenLegacyToc = {
                    if (activeOverlay is ReaderOverlay.Toc) {
                        dismiss()
                        callbacks.onOpenLegacyToc()
                    }
                },
                // Search HUD callbacks
                onSearchPrev = {
                    callbacks.onNavigateSearchDelta(-1)
                    searchHudState = callbacks.getSearchHudSnapshot()
                },
                onSearchNext = {
                    callbacks.onNavigateSearchDelta(1)
                    searchHudState = callbacks.getSearchHudSnapshot()
                },
                onSearchOpenResults = {
                    val query = searchHudState.query.ifBlank { null }
                    dismiss()
                    callbacks.onOpenSearch(query)
                },
                onSearchOpenMainMenu = {
                    openHud()
                },
                onSearchExit = {
                    dismiss()
                    callbacks.onExitSearchMenu()
                },
                // Read-aloud callbacks
                onAloudPlayPause = {
                    callbacks.onClickReadAloud()
                    readAloudState = captureReadAloudState()
                },
                onAloudStop = {
                    ReadAloud.stop(context)
                    dismiss()
                },
                onAloudPrevParagraph = {
                    ReadAloud.prevParagraph(context)
                },
                onAloudNextParagraph = {
                    ReadAloud.nextParagraph(context)
                },
                onAloudPrevChapter = {
                    if (ReadAloud.followReadAloudPosition) {
                        ReadAloud.prevChapter(context)
                    } else {
                        ReadBook.moveToPrevChapter(upContent = true, toLast = false)
                    }
                },
                onAloudNextChapter = {
                    if (ReadAloud.followReadAloudPosition) {
                        ReadAloud.nextChapter(context)
                    } else {
                        ReadBook.moveToNextChapter(upContent = true)
                    }
                },
                onAloudToggleFollowSystem = { follow ->
                    AppConfig.ttsFlowSys = follow
                    ReadAloud.upTtsSpeechRate(context)
                    readAloudState = readAloudState.copy(followSystemRate = follow)
                },
                onAloudSpeechRateChange = { rate ->
                    AppConfig.ttsSpeechRate = rate
                    ReadAloud.upTtsSpeechRate(context)
                    if (!BaseReadAloudService.pause) {
                        ReadAloud.pause(context)
                        ReadAloud.resume(context)
                    }
                    readAloudState = readAloudState.copy(speechRate = rate)
                },
                onAloudTimerChange = { minutes ->
                    AppConfig.ttsTimer = minutes
                    ReadAloud.setTimer(context, minutes)
                    readAloudState = readAloudState.copy(timerMinutes = minutes, chapterToStop = 0)
                },
                onAloudOpenSleepTimer = {
                    callbacks.onOpenSleepTimerDialog()
                },
                onAloudOpenSpeakEngine = {
                    callbacks.onOpenSpeakEngineDialog()
                },
                onAloudOpenSettings = {
                    callbacks.onOpenReadAloudConfigDialog()
                },
                onAloudToBackstage = {
                    dismiss()
                    callbacks.onToBackstage()
                },
                // Auto-read callbacks
                onAutoReadSpeedChange = { speed ->
                    ReadBookConfig.autoReadSpeed = coerceAutoReadSpeed(speed)
                    ReadBookConfig.save()
                    autoReadState = autoReadState.copy(speedSeconds = ReadBookConfig.autoReadSpeed)
                },
                onAutoReadOpenPageAnim = {
                    dismiss()
                    callbacks.onOpenPageAnimConfig()
                },
                onAutoReadStop = {
                    dismiss()
                    callbacks.onAutoPageStop()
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
        typographyState = captureTypographyState(
            selectedTab = typographyState.selectedTab,
            marginRegion = typographyState.marginRegion,
        )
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
            callbacks.onUpdatePageAnim(true)
        }
        postEvent(EventBus.UP_CONFIG, codes)
    }
}
