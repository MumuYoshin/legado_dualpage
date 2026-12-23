package io.legado.app.ui.compose

/**
 * Pure policy helpers decoupling Library UI mode (Thumb-First Bookshelf) from
 * Reader Compose Overlay mode so users can adopt or toggle each surface independently.
 */
object ExpressiveUiPolicy {
    const val BOOKSHELF_STYLE_THUMB_FIRST = 2

    /**
     * Thumb-First Expressive UI is now the sole primary UI; legacy XML bookshelf styles
     * have been retired.
     */
    fun isThumbFirstBookshelf(@Suppress("UNUSED_PARAMETER") bookGroupStyle: Int): Boolean = true

    /**
     * Compose reader overlays are now the sole reader UI; legacy XML ReadMenu/SearchMenu
     * have been retired.
     */
    fun isComposeReaderOverlayEnabled(
        @Suppress("UNUSED_PARAMETER") bookGroupStyle: Int,
        @Suppress("UNUSED_PARAMETER") explicitPreference: Boolean?,
    ): Boolean = true
}
