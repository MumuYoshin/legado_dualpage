package io.legado.app.ui.book.toc

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class TocExpressiveStateTest {

    @Test
    fun `default state selects chapter tab and keeps search collapsed`() {
        val state = TocExpressiveState()
        assertEquals(0, state.selectedTab)
        assertEquals(3, state.tabLabelCount())
        assertFalse(state.isSearchExpanded)
        assertFalse(state.isReversed)
    }
}
