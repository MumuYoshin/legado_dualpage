package io.legado.app.ui.book.toc

/**
 * Pure UI state for the Thumb-First Expressive bottom control bar in [TocActivity].
 */
data class TocExpressiveState(
    val selectedTab: Int = 0, // 0=chapters, 1=bookmarks, 2=highlights
    val searchQuery: String = "",
    val isReversed: Boolean = false,
    val isLocalTxt: Boolean = false,
    val isSearchExpanded: Boolean = false,
    val isLeftHanded: Boolean = false,
    val amoledPureBlack: Boolean = false,
) {
    fun tabLabelCount(): Int = 3
}
