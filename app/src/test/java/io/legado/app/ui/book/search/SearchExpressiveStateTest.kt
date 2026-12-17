package io.legado.app.ui.book.search

import io.legado.app.data.entities.SearchKeyword
import org.junit.Assert.assertEquals
import org.junit.Test

class SearchExpressiveStateTest {

    @Test
    fun resolveSearchBackAction_followsOnionLayerPriority() {
        assertEquals(
            SearchBackAction.DismissOverlay,
            resolveSearchBackAction(
                activeOverlay = SearchOverlayType.Options,
                isSearching = true,
                showInputHelp = false,
                hasResults = true,
            ),
        )
        assertEquals(
            SearchBackAction.DismissOverlay,
            resolveSearchBackAction(
                activeOverlay = SearchOverlayType.Scope,
                isSearching = false,
                showInputHelp = true,
                hasResults = false,
            ),
        )
        assertEquals(
            SearchBackAction.StopSearch,
            resolveSearchBackAction(
                activeOverlay = SearchOverlayType.None,
                isSearching = true,
                showInputHelp = false,
                hasResults = true,
            ),
        )
        assertEquals(
            SearchBackAction.ShowHistory,
            resolveSearchBackAction(
                activeOverlay = SearchOverlayType.None,
                isSearching = false,
                showInputHelp = false,
                hasResults = true,
            ),
        )
        assertEquals(
            SearchBackAction.Exit,
            resolveSearchBackAction(
                activeOverlay = SearchOverlayType.None,
                isSearching = false,
                showInputHelp = true,
                hasResults = true,
            ),
        )
        assertEquals(
            SearchBackAction.Exit,
            resolveSearchBackAction(
                activeOverlay = SearchOverlayType.None,
                isSearching = false,
                showInputHelp = false,
                hasResults = false,
            ),
        )
    }

    @Test
    fun invertHistoryForThumbReach_putsNewestAtBottom() {
        val newest = SearchKeyword(word = "newest", usage = 3, lastUseTime = 300L)
        val middle = SearchKeyword(word = "middle", usage = 2, lastUseTime = 200L)
        val oldest = SearchKeyword(word = "oldest", usage = 1, lastUseTime = 100L)

        val inverted = invertHistoryForThumbReach(listOf(newest, middle, oldest))
        assertEquals(listOf("oldest", "middle", "newest"), inverted.map { it.word })
    }

    @Test
    fun countActiveFilterWords_ignoresBlanksAndDuplicates() {
        assertEquals(0, countActiveFilterWords(""))
        assertEquals(0, countActiveFilterWords("   \n \n "))
        assertEquals(2, countActiveFilterWords("alpha\n beta \nalpha\n\n"))
    }
}
