package io.legado.app.ui.book.searchContent

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SearchContentExpressiveStateTest {

    @Test
    fun resolveContentSearchBackAction_stopsActiveSearchFirst() {
        assertEquals(ContentSearchBackAction.StopSearch, resolveContentSearchBackAction(isSearching = true))
        assertEquals(ContentSearchBackAction.Exit, resolveContentSearchBackAction(isSearching = false))
    }

    @Test
    fun findContentMatchRange_findsPlainAndRegexMatches() {
        assertNull(findContentMatchRange("hello world", "", isRegex = false))
        assertEquals(6..10, findContentMatchRange("hello world", "world", isRegex = false))
        assertEquals(6..8, findContentMatchRange("hello 123 world", "\\d+", isRegex = true))
        assertNull(findContentMatchRange("hello world", "[invalid", isRegex = true))
    }

    @Test
    fun findContentMatchRange_prefersMatchAfterContextWindowOffset() {
        val text = "cat " + "a".repeat(22) + " cat end"
        val range = findContentMatchRange(text, "cat", isRegex = false)
        assertEquals(27..29, range)
    }
}
