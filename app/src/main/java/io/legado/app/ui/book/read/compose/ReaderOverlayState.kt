package io.legado.app.ui.book.read.compose

import androidx.compose.runtime.Immutable
import io.legado.app.help.config.ReadBookConfig
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

sealed interface ReaderOverlay {
    data object None : ReaderOverlay
    data object Hud : ReaderOverlay
    data object Typography : ReaderOverlay
    data object Toc : ReaderOverlay
    data object SearchHud : ReaderOverlay
    data object ReadAloud : ReaderOverlay
    data object AutoRead : ReaderOverlay
}

enum class ReaderBackAction {
    DISMISS_TYPOGRAPHY,
    DISMISS_READ_ALOUD,
    DISMISS_AUTO_READ,
    DISMISS_TOC,
    DISMISS_SEARCH_HUD,
    HIDE_HUD,
    PASS_THROUGH,
}

enum class ReaderTypographyTab {
    TYPOGRAPHY,
    APPEARANCE,
    MARGINS,
}

enum class ReaderMarginRegion {
    BODY,
    HEADER,
    FOOTER,
}

enum class ReaderHudPrimaryAction {
    TOC,
    READ_ALOUD,
    TYPOGRAPHY,
    SETTINGS,
    MEMO,
}

@Immutable
data class ReaderEyeCareSwatch(
    val id: String,
    val label: String,
    val bgHex: String,
    val textHex: String,
    val bgArgb: Long,
    val textArgb: Long,
)

val DefaultReaderEyeCareSwatches: ImmutableList<ReaderEyeCareSwatch> = persistentListOf(
    ReaderEyeCareSwatch("warm_paper", "暖紙", "#F6F1E7", "#2B2621", 0xFFF6F1E7, 0xFF2B2621),
    ReaderEyeCareSwatch("parchment", "羊皮", "#EDE2C8", "#342A1E", 0xFFEDE2C8, 0xFF342A1E),
    ReaderEyeCareSwatch("sage_green", "豆沙", "#DCEAD7", "#223325", 0xFFDCEAD7, 0xFF223325),
    ReaderEyeCareSwatch("soft_mist", "雲灰", "#E8ECEF", "#242A30", 0xFFE8ECEF, 0xFF242A30),
    ReaderEyeCareSwatch("dark_ink", "墨夜", "#1B1C1E", "#C8C4BC", 0xFF1B1C1E, 0xFFC8C4BC),
    ReaderEyeCareSwatch("amoled_ink", "純黑", "#000000", "#B4B0A8", 0xFF000000, 0xFFB4B0A8),
)

@Immutable
data class ReaderHudMenuItemUi(
    val key: String,
    val title: String,
)

@Immutable
data class ReaderHudUiState(
    val bookName: String = "",
    val chapterTitle: String = "",
    val sourceName: String = "",
    val isLocalBook: Boolean = false,
    val progressValue: Int = 0,
    val progressMax: Int = 1,
    val isChapterProgressMode: Boolean = false,
    val canMovePrevChapter: Boolean = false,
    val canMoveNextChapter: Boolean = false,
    val brightness: Int = 128,
    val brightnessAuto: Boolean = true,
    val showBrightnessControl: Boolean = true,
    val isNightTheme: Boolean = false,
    val isAutoPage: Boolean = false,
    val isReadAloudRunning: Boolean = false,
    val showMemo: Boolean = false,
    val isLeftHanded: Boolean = false,
    val overflowActions: ImmutableList<ReaderHudMenuItemUi> = persistentListOf(),
)

@Immutable
data class ReaderSearchHudUiState(
    val currentIndex: Int = -1,
    val totalResults: Int = 0,
    val chapterTitle: String = "",
    val query: String = "",
)

@Immutable
data class ReaderReadAloudUiState(
    val isPaused: Boolean = false,
    val speechRate: Int = 5,
    val followSystemRate: Boolean = true,
    val timerMinutes: Int = 0,
    val chapterToStop: Int = 0,
    val engineName: String = "",
    val isLeftHanded: Boolean = false,
)

@Immutable
data class ReaderAutoReadUiState(
    val speedSeconds: Int = 10,
    val isLeftHanded: Boolean = false,
)

@Immutable
data class ReaderTypographyUiState(
    val selectedTab: ReaderTypographyTab = ReaderTypographyTab.TYPOGRAPHY,
    val marginRegion: ReaderMarginRegion = ReaderMarginRegion.BODY,
    val textSize: Int = 20,
    val letterSpacing: Float = 0f,
    val lineSpacingExtra: Int = 12,
    val paragraphSpacing: Int = 4,
    val paddingHorizontal: Int = 16,
    val paddingVertical: Int = 8,
    val paddingLeft: Int = 16,
    val paddingRight: Int = 16,
    val paddingTop: Int = 8,
    val paddingBottom: Int = 8,
    val headerPaddingTop: Int = 0,
    val headerPaddingBottom: Int = 0,
    val headerPaddingLeft: Int = 16,
    val headerPaddingRight: Int = 16,
    val footerPaddingTop: Int = 0,
    val footerPaddingBottom: Int = 0,
    val footerPaddingLeft: Int = 16,
    val footerPaddingRight: Int = 16,
    val verticalLayout: Boolean = false,
    val shareLayout: Boolean = false,
    val styleSelect: Int = 0,
    val styleNames: ImmutableList<String> = persistentListOf(),
)

@Immutable
data class ReaderTocItemUi(
    val index: Int,
    val title: String,
    val isCurrent: Boolean,
    val isVolume: Boolean,
)

fun captureTypographyState(
    selectedTab: ReaderTypographyTab = ReaderTypographyTab.TYPOGRAPHY,
    marginRegion: ReaderMarginRegion = ReaderMarginRegion.BODY,
): ReaderTypographyUiState {
    val names = ReadBookConfig.configList.mapIndexed { idx, config ->
        config.name.ifBlank { "樣式 ${idx + 1}" }
    }.toImmutableList()
    return ReaderTypographyUiState(
        selectedTab = selectedTab,
        marginRegion = marginRegion,
        textSize = ReadBookConfig.textSize,
        letterSpacing = ReadBookConfig.letterSpacing,
        lineSpacingExtra = ReadBookConfig.lineSpacingExtra,
        paragraphSpacing = ReadBookConfig.paragraphSpacing,
        paddingHorizontal = ReadBookConfig.paddingLeft,
        paddingVertical = ReadBookConfig.paddingTop,
        paddingLeft = ReadBookConfig.paddingLeft,
        paddingRight = ReadBookConfig.paddingRight,
        paddingTop = ReadBookConfig.paddingTop,
        paddingBottom = ReadBookConfig.paddingBottom,
        headerPaddingTop = ReadBookConfig.headerPaddingTop,
        headerPaddingBottom = ReadBookConfig.headerPaddingBottom,
        headerPaddingLeft = ReadBookConfig.headerPaddingLeft,
        headerPaddingRight = ReadBookConfig.headerPaddingRight,
        footerPaddingTop = ReadBookConfig.footerPaddingTop,
        footerPaddingBottom = ReadBookConfig.footerPaddingBottom,
        footerPaddingLeft = ReadBookConfig.footerPaddingLeft,
        footerPaddingRight = ReadBookConfig.footerPaddingRight,
        verticalLayout = ReadBookConfig.verticalLayout,
        shareLayout = ReadBookConfig.shareLayout,
        styleSelect = ReadBookConfig.styleSelect,
        styleNames = names,
    )
}

/**
 * Resolves the primary bottom HUD action order, mirroring horizontally when left-handed
 * mode is active so the highest-frequency actions stay closest to the user's thumb.
 */
fun resolveHudPrimaryActions(
    isLeftHanded: Boolean,
    showMemo: Boolean,
): List<ReaderHudPrimaryAction> {
    val base = buildList {
        add(ReaderHudPrimaryAction.TOC)
        add(ReaderHudPrimaryAction.READ_ALOUD)
        add(ReaderHudPrimaryAction.TYPOGRAPHY)
        if (showMemo) add(ReaderHudPrimaryAction.MEMO)
        add(ReaderHudPrimaryAction.SETTINGS)
    }
    return if (isLeftHanded) base.asReversed() else base
}

/**
 * Clamps and steps search result indices safely. Returns `-1` when there are no results.
 */
fun computeSearchNavigationIndex(
    currentIndex: Int,
    delta: Int,
    totalResults: Int,
): Int {
    if (totalResults <= 0) return -1
    val base = if (currentIndex < 0) 0 else currentIndex
    return (base + delta).coerceIn(0, totalResults - 1)
}

/**
 * Coerces auto-read interval seconds into a safe interactive range.
 */
fun coerceAutoReadSpeed(seconds: Int): Int = seconds.coerceIn(1, 120)

/**
 * Onion-layer back navigation priority for the Reader layer (`legado-thumb-first-spec` Section 6):
 * Sub-panels (Typography / ReadAloud / AutoRead) -> Navigation overlays (TOC / SearchHud)
 * -> Top/Bottom HUD -> Pass through to exit Reader.
 */
fun computeNextReaderStateOnBack(
    activeOverlay: ReaderOverlay,
    isHudVisible: Boolean,
): ReaderBackAction {
    return when {
        activeOverlay is ReaderOverlay.Typography -> ReaderBackAction.DISMISS_TYPOGRAPHY
        activeOverlay is ReaderOverlay.ReadAloud -> ReaderBackAction.DISMISS_READ_ALOUD
        activeOverlay is ReaderOverlay.AutoRead -> ReaderBackAction.DISMISS_AUTO_READ
        activeOverlay is ReaderOverlay.Toc -> ReaderBackAction.DISMISS_TOC
        activeOverlay is ReaderOverlay.SearchHud -> ReaderBackAction.DISMISS_SEARCH_HUD
        activeOverlay is ReaderOverlay.Hud || isHudVisible -> ReaderBackAction.HIDE_HUD
        else -> ReaderBackAction.PASS_THROUGH
    }
}
