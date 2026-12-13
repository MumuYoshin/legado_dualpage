package io.legado.app.ui.compose

/**
 * Pure policy helpers decoupling Library UI mode (Thumb-First Bookshelf) from
 * Reader Compose Overlay mode so users can adopt or toggle each surface independently.
 */
object ExpressiveUiPolicy {
    const val BOOKSHELF_STYLE_THUMB_FIRST = 2

    fun isThumbFirstBookshelf(bookGroupStyle: Int): Boolean =
        bookGroupStyle == BOOKSHELF_STYLE_THUMB_FIRST

    /**
     * Resolves whether the Reader Compose overlays (Typography / TOC) are enabled.
     *
     * When [explicitPreference] is `null` (user has never toggled the dedicated reader
     * overlay switch), it defaults to following [bookGroupStyle] for backward compatibility
     * with existing Thumb-First bookshelf users.
     */
    fun isComposeReaderOverlayEnabled(
        bookGroupStyle: Int,
        explicitPreference: Boolean?,
    ): Boolean = explicitPreference ?: isThumbFirstBookshelf(bookGroupStyle)
}
