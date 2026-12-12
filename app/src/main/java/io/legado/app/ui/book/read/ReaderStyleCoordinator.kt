package io.legado.app.ui.book.read

/** Ordered UP_CONFIG plans for the reader. Reload only after the new layout is ready. */
object ReaderStyleCoordinator {
    const val CODE_BG = 1
    const val CODE_VIEW_STYLE = 2
    const val CODE_RELOAD_CONTENT = 5
    const val CODE_PROVIDER_STYLE = 8
    const val CODE_LAYOUT = 10
    const val CODE_PAGE_ANIM = 13

    fun planTypographyUpdateCodes(): ArrayList<Int> =
        arrayListOf(CODE_PROVIDER_STYLE, CODE_RELOAD_CONTENT)

    fun planPaddingUpdateCodes(): ArrayList<Int> =
        arrayListOf(CODE_VIEW_STYLE, CODE_LAYOUT, CODE_RELOAD_CONTENT)

    fun planTypographyAndPaddingUpdateCodes(): ArrayList<Int> =
        planLayoutUpdateCodes(updateBackground = false, updatePageAnim = false)

    fun planVerticalLayoutToggleCodes(): ArrayList<Int> =
        planLayoutUpdateCodes(updateBackground = false, updatePageAnim = true)

    fun planStylePresetSelectCodes(
        oldPageAnim: Int,
        newPageAnim: Int,
        oldVertical: Boolean,
        newVertical: Boolean,
    ): ArrayList<Int> = planLayoutUpdateCodes(
        updateBackground = true,
        updatePageAnim = oldPageAnim != newPageAnim || oldVertical != newVertical,
    )

    private fun planLayoutUpdateCodes(updateBackground: Boolean, updatePageAnim: Boolean) =
        arrayListOf<Int>().apply {
            if (updateBackground) add(CODE_BG)
            add(CODE_VIEW_STYLE)
            add(CODE_PROVIDER_STYLE)
            add(CODE_LAYOUT)
            if (updatePageAnim) add(CODE_PAGE_ANIM)
            add(CODE_RELOAD_CONTENT)
        }

    fun shouldDispatchValueChange(previous: Any?, next: Any?): Boolean = previous != next
}
