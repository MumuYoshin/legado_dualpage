package io.legado.app.ui.book.read

import io.legado.app.ui.book.searchContent.SearchResult

/**
 * Standalone in-book search navigation state holder decoupled from legacy XML [SearchMenu].
 *
 * Tracks the active [SearchResult] list, current/previous indices, and relative navigation
 * without requiring [SearchMenu] to be inflated or visible.
 */
class ReaderSearchController {

    private val searchResultList: MutableList<SearchResult> = mutableListOf()
    private var currentSearchResultIndex: Int = -1
    private var lastSearchResultIndex: Int = -1

    val hasSearchResult: Boolean
        get() = searchResultList.isNotEmpty()

    val searchResultCount: Int
        get() = searchResultList.size

    val currentResultIndex: Int
        get() = currentSearchResultIndex

    val selectedSearchResult: SearchResult?
        get() = searchResultList.getOrNull(currentSearchResultIndex)

    val previousSearchResult: SearchResult?
        get() = searchResultList.getOrNull(lastSearchResultIndex)

    fun setSearchResults(results: List<SearchResult>) {
        searchResultList.clear()
        searchResultList.addAll(results)
        currentSearchResultIndex = -1
        lastSearchResultIndex = -1
    }

    fun updateIndex(updateIndex: Int) {
        if (!hasSearchResult) {
            lastSearchResultIndex = -1
            currentSearchResultIndex = -1
            return
        }
        lastSearchResultIndex = currentSearchResultIndex
        currentSearchResultIndex = when {
            updateIndex < 0 -> 0
            updateIndex >= searchResultList.size -> searchResultList.size - 1
            else -> updateIndex
        }
    }

    fun navigateByDelta(delta: Int): Pair<SearchResult, Int>? {
        if (!hasSearchResult) return null
        updateIndex(currentSearchResultIndex + delta)
        val selected = searchResultList.getOrNull(currentSearchResultIndex) ?: return null
        return selected to currentSearchResultIndex
    }

    fun clear() {
        searchResultList.clear()
        currentSearchResultIndex = -1
        lastSearchResultIndex = -1
    }
}
