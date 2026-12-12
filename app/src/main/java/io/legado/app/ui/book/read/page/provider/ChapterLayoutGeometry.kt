package io.legado.app.ui.book.read.page.provider

internal data class ResolvedPageGeometry(
    val doublePage: Boolean,
    val paddingLeft: Int,
    val paddingTop: Int,
    val paddingRight: Int,
    val paddingBottom: Int,
    val visibleWidth: Int,
    val visibleHeight: Int,
    val visibleRight: Int,
    val visibleBottom: Int,
    val usedFallbackPadding: Boolean,
)

internal fun resolvePageGeometry(
    viewWidth: Int,
    viewHeight: Int,
    requestedDoublePage: Boolean,
    paddingLeft: Int,
    paddingTop: Int,
    paddingRight: Int,
    paddingBottom: Int,
    fallbackHorizontalPadding: Int,
    fallbackVerticalPadding: Int,
): ResolvedPageGeometry {
    require(viewWidth > 0 && viewHeight > 0)
    require(fallbackHorizontalPadding >= 0 && fallbackVerticalPadding >= 0)

    var doublePage = requestedDoublePage
    var pageWidth = if (doublePage) viewWidth / 2 else viewWidth
    var left = paddingLeft
    var top = paddingTop
    var right = paddingRight
    var bottom = paddingBottom

    // 双页按半页宽度检查；用 Long 求和，避免极大边距溢出后误判为有效。
    val usedFallbackPadding = left < 0 || right < 0 || top < 0 || bottom < 0 ||
        left.toLong() + right >= pageWidth || top.toLong() + bottom >= viewHeight
    if (usedFallbackPadding) {
        if (doublePage && 2L * fallbackHorizontalPadding >= pageWidth) {
            doublePage = false
            pageWidth = viewWidth
        }
        left = if (2L * fallbackHorizontalPadding < pageWidth) fallbackHorizontalPadding else 0
        right = left
        top = if (2L * fallbackVerticalPadding < viewHeight) fallbackVerticalPadding else 0
        bottom = top
    }

    return ResolvedPageGeometry(
        doublePage = doublePage,
        paddingLeft = left,
        paddingTop = top,
        paddingRight = right,
        paddingBottom = bottom,
        visibleWidth = pageWidth - left - right,
        visibleHeight = viewHeight - top - bottom,
        visibleRight = viewWidth - right,
        visibleBottom = viewHeight - bottom,
        usedFallbackPadding = usedFallbackPadding,
    )
}
