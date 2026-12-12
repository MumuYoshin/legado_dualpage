package io.legado.app.ui.book.read.page.provider

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChapterLayoutGeometryTest {

    private fun resolve(
        width: Int = 600,
        height: Int = 800,
        doublePage: Boolean = false,
        left: Int = 16,
        top: Int = 12,
        right: Int = 24,
        bottom: Int = 18,
    ) = resolvePageGeometry(
        viewWidth = width,
        viewHeight = height,
        requestedDoublePage = doublePage,
        paddingLeft = left,
        paddingTop = top,
        paddingRight = right,
        paddingBottom = bottom,
        fallbackHorizontalPadding = 20,
        fallbackVerticalPadding = 5,
    )

    @Test
    fun `single page keeps asymmetric padding and full view bounds`() {
        val page = resolve()
        assertFalse(page.usedFallbackPadding)
        assertFalse(page.doublePage)
        assertEquals(16, page.paddingLeft)
        assertEquals(12, page.paddingTop)
        assertEquals(24, page.paddingRight)
        assertEquals(18, page.paddingBottom)
        assertEquals(560, page.visibleWidth)
        assertEquals(770, page.visibleHeight)
        assertEquals(576, page.visibleRight)
        assertEquals(782, page.visibleBottom)
    }

    @Test
    fun `double page uses half width but keeps the physical right edge`() {
        val page = resolve(width = 601, doublePage = true)
        assertFalse(page.usedFallbackPadding)
        assertTrue(page.doublePage)
        assertEquals(260, page.visibleWidth)
        assertEquals(770, page.visibleHeight)
        assertEquals(577, page.visibleRight)
        assertEquals(782, page.visibleBottom)
    }

    @Test
    fun `margins that fit the view but not a half page trigger fallback`() {
        val page = resolve(width = 600, doublePage = true, left = 160, right = 160)
        assertTrue(page.usedFallbackPadding)
        assertTrue(page.doublePage)
        assertEquals(20, page.paddingLeft)
        assertEquals(20, page.paddingRight)
        assertEquals(5, page.paddingTop)
        assertEquals(5, page.paddingBottom)
        assertEquals(260, page.visibleWidth)
        assertEquals(790, page.visibleHeight)
        assertEquals(580, page.visibleRight)
        assertEquals(795, page.visibleBottom)
    }

    @Test
    fun `zero width with fallback padding switches to single page`() {
        val page = resolve(width = 80, doublePage = true, left = 20, right = 20)
        assertTrue(page.usedFallbackPadding)
        assertFalse(page.doublePage)
        assertEquals(40, page.visibleWidth)
        assertEquals(60, page.visibleRight)
    }

    @Test
    fun `tiny window clears both axes after switching to single page`() {
        val page = resolve(width = 20, height = 10, doublePage = true)
        assertTrue(page.usedFallbackPadding)
        assertFalse(page.doublePage)
        assertEquals(0, page.paddingLeft)
        assertEquals(0, page.paddingRight)
        assertEquals(0, page.paddingTop)
        assertEquals(0, page.paddingBottom)
        assertEquals(20, page.visibleWidth)
        assertEquals(10, page.visibleHeight)
        assertEquals(20, page.visibleRight)
        assertEquals(10, page.visibleBottom)
    }

    @Test
    fun `only the axis that cannot fit fallback padding is cleared`() {
        val narrow = resolve(width = 40)
        assertEquals(40, narrow.visibleWidth)
        assertEquals(790, narrow.visibleHeight)

        val short = resolve(height = 10, doublePage = true)
        assertTrue(short.doublePage)
        assertEquals(260, short.visibleWidth)
        assertEquals(10, short.visibleHeight)
    }

    @Test
    fun `negative or overflowing margins cannot bypass fallback`() {
        assertTrue(resolve(left = -1).usedFallbackPadding)
        assertTrue(resolve(right = -1).usedFallbackPadding)
        assertTrue(resolve(top = -1).usedFallbackPadding)
        assertTrue(resolve(bottom = -1).usedFallbackPadding)
        assertTrue(resolve(left = Int.MAX_VALUE, right = Int.MAX_VALUE).usedFallbackPadding)
        assertTrue(resolve(top = Int.MAX_VALUE, bottom = Int.MAX_VALUE).usedFallbackPadding)
    }
}
