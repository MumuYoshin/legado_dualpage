package io.legado.app.ui.book.manga

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MangaOverlayStateTest {

    @Test
    fun `onion-layer back pops sub-sheet to HUD then HUD to NONE`() {
        var state = MangaOverlayState()
        assertFalse(state.isAnyOpen)

        state = MangaOverlayReducer.openHud(state)
        assertEquals(MangaOverlaySlot.HUD, state.activeSlot)
        assertTrue(state.isAnyOpen)

        state = MangaOverlayReducer.openSubSheet(state, MangaOverlaySlot.COLOR_FILTER)
        assertEquals(MangaOverlaySlot.COLOR_FILTER, state.activeSlot)

        // First back pops sub-sheet back to HUD
        state = MangaOverlayReducer.dismissTopLayer(state)
        assertEquals(MangaOverlaySlot.HUD, state.activeSlot)

        // Second back dismisses HUD completely
        state = MangaOverlayReducer.dismissTopLayer(state)
        assertEquals(MangaOverlaySlot.NONE, state.activeSlot)
        assertFalse(state.isAnyOpen)
    }

    @Test
    fun `autoPage and autoScroll are mutually exclusive`() {
        var state = MangaOverlayState()
        state = MangaOverlayReducer.toggleAutoPage(state, true)
        assertTrue(state.enableAutoPage)
        assertFalse(state.enableAutoScroll)

        state = MangaOverlayReducer.toggleAutoScroll(state, true)
        assertFalse(state.enableAutoPage)
        assertTrue(state.enableAutoScroll)
    }

    @Test
    fun `eInk and grayscale modes are mutually exclusive`() {
        var state = MangaOverlayState()
        state = MangaOverlayReducer.toggleEInk(state, true)
        assertTrue(state.enableEInk)
        assertFalse(state.enableGray)

        state = MangaOverlayReducer.toggleGray(state, true)
        assertFalse(state.enableEInk)
        assertTrue(state.enableGray)
    }

    @Test
    fun `bounds clamping protects page index, pre-download count, and auto speed`() {
        val state = MangaOverlayState(pageIndex = 99, pageCount = 0)
        assertEquals(1, state.safePageCount)
        assertEquals(0, state.safePageIndex)

        assertEquals(0, MangaOverlayReducer.clampPreDownload(-5))
        assertEquals(50, MangaOverlayReducer.clampPreDownload(100))
        assertEquals(1, MangaOverlayReducer.clampAutoSpeed(0))
        assertEquals(30, MangaOverlayReducer.clampAutoSpeed(99))
    }
}
