package io.legado.app.ui.book.read

import io.legado.app.ui.book.searchContent.SearchResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderSearchControllerTest {

    @Test
    fun setResultsUpdateIndexAndNavigateByDelta() {
        val controller = ReaderSearchController()
        assertFalse(controller.hasSearchResult)
        assertNull(controller.selectedSearchResult)
        assertNull(controller.navigateByDelta(1))

        val r0 = SearchResult(resultCount = 0, chapterIndex = 0, query = "magic")
        val r1 = SearchResult(resultCount = 1, chapterIndex = 1, query = "magic")
        val r2 = SearchResult(resultCount = 2, chapterIndex = 2, query = "magic")

        controller.setSearchResults(listOf(r0, r1, r2))
        assertTrue(controller.hasSearchResult)
        assertEquals(3, controller.searchResultCount)
        assertEquals(-1, controller.currentResultIndex)

        controller.updateIndex(1)
        assertEquals(1, controller.currentResultIndex)
        assertEquals(r1, controller.selectedSearchResult)

        val next = controller.navigateByDelta(1)
        assertEquals(r2 to 2, next)
        assertEquals(r1, controller.previousSearchResult)

        // Clamps at upper bound
        val clampedHigh = controller.navigateByDelta(5)
        assertEquals(r2 to 2, clampedHigh)

        // Clamps at lower bound
        val clampedLow = controller.navigateByDelta(-10)
        assertEquals(r0 to 0, clampedLow)

        controller.clear()
        assertFalse(controller.hasSearchResult)
        assertEquals(-1, controller.currentResultIndex)
        assertNull(controller.selectedSearchResult)
    }
}
