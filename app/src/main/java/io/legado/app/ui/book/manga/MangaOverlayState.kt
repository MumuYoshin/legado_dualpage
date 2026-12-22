package io.legado.app.ui.book.manga

import io.legado.app.ui.book.manga.config.MangaColorFilterConfig
import io.legado.app.ui.book.manga.config.MangaFooterConfig

/**
 * Active non-modal overlay slot for the Manga Reader HUD (`Tier 5.1`).
 */
enum class MangaOverlaySlot {
    NONE,
    HUD,
    SETTINGS,
    COLOR_FILTER,
    FOOTER,
    EPAPER,
}

/**
 * Immutable UI state snapshot for the calm dark eye-care Manga Reader HUD and its
 * non-modal stepless configuration sheets.
 */
data class MangaOverlayState(
    val activeSlot: MangaOverlaySlot = MangaOverlaySlot.NONE,
    val bookTitle: String = "",
    val chapterName: String = "",
    val sourceName: String = "",
    val pageIndex: Int = 0,
    val pageCount: Int = 1,
    val chapterIndex: Int = 0,
    val chapterCount: Int = 1,
    val isHorizontalScroll: Boolean = false,
    val isRightToLeft: Boolean = false,
    val disableHorizontalPageSnap: Boolean = false,
    val disableMangaPageAnim: Boolean = false,
    val disableMangaScale: Boolean = false,
    val disableClickScroll: Boolean = false,
    val longClickSaveImage: Boolean = true,
    val hideMangaTitle: Boolean = false,
    val enableAutoPage: Boolean = false,
    val enableAutoScroll: Boolean = false,
    val autoPageSpeed: Int = 3,
    val preDownloadNum: Int = 3,
    val enableEInk: Boolean = false,
    val eInkThreshold: Int = 150,
    val enableGray: Boolean = false,
    val colorFilter: MangaColorFilterConfig = MangaColorFilterConfig(),
    val footerConfig: MangaFooterConfig = MangaFooterConfig(),
    val isLeftHanded: Boolean = false,
) {
    val isAnyOpen: Boolean get() = activeSlot != MangaOverlaySlot.NONE

    val safePageCount: Int get() = pageCount.coerceAtLeast(1)

    val safePageIndex: Int get() = pageIndex.coerceIn(0, safePageCount - 1)
}

/**
 * Pure state machine for Manga Reader overlay navigation, implementing onion-layer
 * back priority (`Sub-sheet -> HUD -> Exit`).
 */
object MangaOverlayReducer {

    fun openHud(state: MangaOverlayState): MangaOverlayState =
        state.copy(activeSlot = MangaOverlaySlot.HUD)

    fun openSubSheet(state: MangaOverlayState, slot: MangaOverlaySlot): MangaOverlayState =
        state.copy(activeSlot = slot)

    fun dismissTopLayer(state: MangaOverlayState): MangaOverlayState = when (state.activeSlot) {
        MangaOverlaySlot.NONE -> state
        MangaOverlaySlot.HUD -> state.copy(activeSlot = MangaOverlaySlot.NONE)
        MangaOverlaySlot.SETTINGS,
        MangaOverlaySlot.COLOR_FILTER,
        MangaOverlaySlot.FOOTER,
        MangaOverlaySlot.EPAPER -> state.copy(activeSlot = MangaOverlaySlot.HUD)
    }

    fun dismissAll(state: MangaOverlayState): MangaOverlayState =
        if (state.activeSlot == MangaOverlaySlot.NONE) state
        else state.copy(activeSlot = MangaOverlaySlot.NONE)

    fun toggleAutoPage(state: MangaOverlayState, enabled: Boolean): MangaOverlayState =
        state.copy(
            enableAutoPage = enabled,
            enableAutoScroll = if (enabled) false else state.enableAutoScroll,
        )

    fun toggleAutoScroll(state: MangaOverlayState, enabled: Boolean): MangaOverlayState =
        state.copy(
            enableAutoScroll = enabled,
            enableAutoPage = if (enabled) false else state.enableAutoPage,
        )

    fun toggleEInk(state: MangaOverlayState, enabled: Boolean): MangaOverlayState =
        state.copy(
            enableEInk = enabled,
            enableGray = if (enabled) false else state.enableGray,
        )

    fun toggleGray(state: MangaOverlayState, enabled: Boolean): MangaOverlayState =
        state.copy(
            enableGray = enabled,
            enableEInk = if (enabled) false else state.enableEInk,
        )

    fun clampPreDownload(value: Int): Int = value.coerceIn(0, 50)

    fun clampAutoSpeed(value: Int): Int = value.coerceIn(1, 30)
}
