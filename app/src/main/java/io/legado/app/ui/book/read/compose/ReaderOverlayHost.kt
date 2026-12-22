package io.legado.app.ui.book.read.compose

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.ImmutableList

/**
 * Calm, non-modal Compose overlay host for the Reader layer.
 *
 * - Uses smooth non-bouncy fade/slide transitions to prevent reading fatigue.
 * - Zero full-screen dark scrim so the exposed reading text remains live-previewable.
 * - Tapping the exposed reading region dismisses the active overlay without turning pages.
 * - Caps overlay width (`<= 560dp`) on wide screens so tablet/dual-page landscape layouts stay balanced.
 * - Strictly renders inside `ReaderEyeCareTheme`, decoupled from system Dynamic Color.
 */
@Composable
fun ReaderOverlayHost(
    activeOverlay: ReaderOverlay,
    isDarkTheme: Boolean,
    hudState: ReaderHudUiState,
    typographyState: ReaderTypographyUiState,
    tocChapters: ImmutableList<ReaderTocItemUi>,
    currentChapterIndex: Int,
    searchHudState: ReaderSearchHudUiState,
    readAloudState: ReaderReadAloudUiState,
    autoReadState: ReaderAutoReadUiState,
    // HUD callbacks
    onHudBack: () -> Unit,
    onHudOpenBookInfo: () -> Unit,
    onHudChangeSource: () -> Unit,
    onHudSearch: () -> Unit,
    onHudToggleAutoPage: () -> Unit,
    onHudOpenReplaceRule: () -> Unit,
    onHudToggleNightTheme: () -> Unit,
    onHudToggleBrightnessAuto: () -> Unit,
    onHudBrightnessChange: (Int) -> Unit,
    onHudBrightnessChangeFinished: (Int) -> Unit,
    onHudPrevChapter: () -> Unit,
    onHudNextChapter: () -> Unit,
    onHudProgressChangeFinished: (Int) -> Unit,
    onHudOpenToc: () -> Unit,
    onHudClickReadAloud: () -> Unit,
    onHudOpenTypography: () -> Unit,
    onHudOpenSettings: () -> Unit,
    onHudOpenMemo: () -> Unit,
    onHudOverflowAction: (String) -> Unit,
    onHudCustomizeMenu: () -> Unit,
    // Typography / Appearance / Margins callbacks
    onSelectTypographyTab: (ReaderTypographyTab) -> Unit,
    onSelectMarginRegion: (ReaderMarginRegion) -> Unit,
    onTextSizeChange: (Int) -> Unit,
    onLetterSpacingChange: (Float) -> Unit,
    onLineSpacingChange: (Int) -> Unit,
    onParagraphSpacingChange: (Int) -> Unit,
    onPaddingHorizontalChange: (Int) -> Unit,
    onPaddingVerticalChange: (Int) -> Unit,
    onRegionPaddingChange: (ReaderMarginRegion, Int, Int, Int, Int) -> Unit,
    onValueChangeFinished: () -> Unit,
    onToggleVerticalLayout: (Boolean) -> Unit,
    onToggleShareLayout: (Boolean) -> Unit,
    onSelectStylePreset: (Int) -> Unit,
    onApplyEyeCareSwatch: (ReaderEyeCareSwatch) -> Unit,
    onOpenFontSelect: () -> Unit,
    onOpenBgTextConfig: () -> Unit,
    onOpenTipConfig: () -> Unit,
    onOpenLegacyStyleDialog: () -> Unit,
    // TOC callbacks
    onSelectChapter: (Int) -> Unit,
    onOpenLegacyToc: () -> Unit,
    // Search HUD callbacks
    onSearchPrev: () -> Unit,
    onSearchNext: () -> Unit,
    onSearchOpenResults: () -> Unit,
    onSearchOpenMainMenu: () -> Unit,
    onSearchExit: () -> Unit,
    // Read-aloud callbacks
    onAloudPlayPause: () -> Unit,
    onAloudStop: () -> Unit,
    onAloudPrevParagraph: () -> Unit,
    onAloudNextParagraph: () -> Unit,
    onAloudPrevChapter: () -> Unit,
    onAloudNextChapter: () -> Unit,
    onAloudToggleFollowSystem: (Boolean) -> Unit,
    onAloudSpeechRateChange: (Int) -> Unit,
    onAloudTimerChange: (Int) -> Unit,
    onAloudOpenSleepTimer: () -> Unit,
    onAloudOpenSpeakEngine: () -> Unit,
    onAloudOpenSettings: () -> Unit,
    onAloudToBackstage: () -> Unit,
    // Auto-read callbacks
    onAutoReadSpeedChange: (Int) -> Unit,
    onAutoReadOpenPageAnim: () -> Unit,
    onAutoReadStop: () -> Unit,
    onDismiss: () -> Unit,
) {
    ReaderEyeCareTheme(darkTheme = isDarkTheme) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Non-modal transparent tap-outside-to-dismiss area over exposed reading text
            if (activeOverlay !is ReaderOverlay.None) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(activeOverlay) {
                            detectTapGestures(onTap = { onDismiss() })
                        },
                )
            }

            // Full-frame calm HUD (top scrim/capsule + bottom thumb hub)
            AnimatedVisibility(
                visible = activeOverlay is ReaderOverlay.Hud,
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(150)),
            ) {
                ReaderHudOverlay(
                    state = hudState,
                    onBack = onHudBack,
                    onOpenBookInfo = onHudOpenBookInfo,
                    onChangeSource = onHudChangeSource,
                    onSearch = onHudSearch,
                    onToggleAutoPage = onHudToggleAutoPage,
                    onOpenReplaceRule = onHudOpenReplaceRule,
                    onToggleNightTheme = onHudToggleNightTheme,
                    onToggleBrightnessAuto = onHudToggleBrightnessAuto,
                    onBrightnessChange = onHudBrightnessChange,
                    onBrightnessChangeFinished = onHudBrightnessChangeFinished,
                    onPrevChapter = onHudPrevChapter,
                    onNextChapter = onHudNextChapter,
                    onProgressChangeFinished = onHudProgressChangeFinished,
                    onOpenToc = onHudOpenToc,
                    onClickReadAloud = onHudClickReadAloud,
                    onOpenTypography = onHudOpenTypography,
                    onOpenSettings = onHudOpenSettings,
                    onOpenMemo = onHudOpenMemo,
                    onOverflowAction = onHudOverflowAction,
                    onCustomizeMenu = onHudCustomizeMenu,
                )
            }

            // Single unified bottom overlay slot for sub-panels & search/aloud/auto-read controls
            val bottomOverlay = if (activeOverlay is ReaderOverlay.Hud) ReaderOverlay.None else activeOverlay
            AnimatedContent(
                targetState = bottomOverlay,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                transitionSpec = {
                    val enter = fadeIn(tween(180)) + slideInVertically(tween(220)) { it / 3 }
                    val exit = fadeOut(tween(150)) + slideOutVertically(tween(180)) { it / 3 }
                    enter togetherWith exit
                },
                label = "reader_overlay_host",
            ) { overlay ->
                when (overlay) {
                    ReaderOverlay.None,
                    ReaderOverlay.Hud,
                    -> Unit

                    ReaderOverlay.Typography -> {
                        ReaderTypographyOverlay(
                            state = typographyState,
                            onSelectTab = onSelectTypographyTab,
                            onSelectMarginRegion = onSelectMarginRegion,
                            onTextSizeChange = onTextSizeChange,
                            onLetterSpacingChange = onLetterSpacingChange,
                            onLineSpacingChange = onLineSpacingChange,
                            onParagraphSpacingChange = onParagraphSpacingChange,
                            onPaddingHorizontalChange = onPaddingHorizontalChange,
                            onPaddingVerticalChange = onPaddingVerticalChange,
                            onRegionPaddingChange = onRegionPaddingChange,
                            onValueChangeFinished = onValueChangeFinished,
                            onToggleVerticalLayout = onToggleVerticalLayout,
                            onToggleShareLayout = onToggleShareLayout,
                            onSelectStylePreset = onSelectStylePreset,
                            onApplyEyeCareSwatch = onApplyEyeCareSwatch,
                            onOpenFontSelect = onOpenFontSelect,
                            onOpenBgTextConfig = onOpenBgTextConfig,
                            onOpenTipConfig = onOpenTipConfig,
                            onOpenLegacyStyleDialog = onOpenLegacyStyleDialog,
                            onDismiss = onDismiss,
                        )
                    }

                    ReaderOverlay.Toc -> {
                        ReaderTocOverlay(
                            chapters = tocChapters,
                            currentChapterIndex = currentChapterIndex,
                            onSelectChapter = onSelectChapter,
                            onOpenLegacyToc = onOpenLegacyToc,
                            onDismiss = onDismiss,
                        )
                    }

                    ReaderOverlay.SearchHud -> {
                        ReaderSearchHudOverlay(
                            state = searchHudState,
                            onPrevResult = onSearchPrev,
                            onNextResult = onSearchNext,
                            onOpenResultsList = onSearchOpenResults,
                            onOpenMainMenu = onSearchOpenMainMenu,
                            onExitSearch = onSearchExit,
                        )
                    }

                    ReaderOverlay.ReadAloud -> {
                        ReaderReadAloudOverlay(
                            state = readAloudState,
                            onPlayPause = onAloudPlayPause,
                            onStop = onAloudStop,
                            onPrevParagraph = onAloudPrevParagraph,
                            onNextParagraph = onAloudNextParagraph,
                            onPrevChapter = onAloudPrevChapter,
                            onNextChapter = onAloudNextChapter,
                            onToggleFollowSystem = onAloudToggleFollowSystem,
                            onSpeechRateChange = onAloudSpeechRateChange,
                            onTimerChange = onAloudTimerChange,
                            onOpenSleepTimerDialog = onAloudOpenSleepTimer,
                            onOpenSpeakEngine = onAloudOpenSpeakEngine,
                            onOpenAloudSettings = onAloudOpenSettings,
                            onOpenToc = onHudOpenToc,
                            onOpenMainMenu = onSearchOpenMainMenu,
                            onToBackstage = onAloudToBackstage,
                            onDismiss = onDismiss,
                        )
                    }

                    ReaderOverlay.AutoRead -> {
                        ReaderAutoReadOverlay(
                            state = autoReadState,
                            onSpeedChange = onAutoReadSpeedChange,
                            onOpenToc = onHudOpenToc,
                            onOpenPageAnimConfig = onAutoReadOpenPageAnim,
                            onOpenMainMenu = onSearchOpenMainMenu,
                            onStopAutoPage = onAutoReadStop,
                            onDismiss = onDismiss,
                        )
                    }
                }
            }
        }
    }
}
