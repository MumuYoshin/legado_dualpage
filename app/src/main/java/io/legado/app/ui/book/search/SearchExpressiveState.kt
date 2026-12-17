package io.legado.app.ui.book.search

import io.legado.app.data.entities.Book
import io.legado.app.data.entities.SearchBook
import io.legado.app.data.entities.SearchKeyword

internal enum class SearchOverlayType {
    None,
    Options,
    Scope,
}

internal enum class SearchBackAction {
    DismissOverlay,
    StopSearch,
    ShowHistory,
    Exit,
}

internal data class SearchBookUiItem(
    val id: String,
    val name: String,
    val author: String,
    val bookUrl: String,
    val coverUrl: String?,
    val sourceOrigin: String,
    val originCount: Int,
    val latestChapter: String?,
    val intro: String?,
    val kinds: List<String>,
    val isInBookshelf: Boolean,
    val hasReadRecord: Boolean,
)

internal data class SearchShelfMatchItem(
    val bookUrl: String,
    val name: String,
    val author: String,
)

internal data class SearchExpressiveUiState(
    val query: String = "",
    val isSearching: Boolean = false,
    val searchedCount: Int = 0,
    val totalCount: Int = 0,
    val hasMore: Boolean = false,
    val isManualStopped: Boolean = false,
    val showInputHelp: Boolean = true,
    val results: List<SearchBookUiItem> = emptyList(),
    val bookshelfMatches: List<SearchShelfMatchItem> = emptyList(),
    val historyKeywords: List<SearchKeyword> = emptyList(),
    val precisionSearch: Boolean = false,
    val showReadRecord: Boolean = true,
    val scopeDisplay: String = "",
    val isAllScope: Boolean = true,
    val selectedScopeNames: List<String> = emptyList(),
    val availableGroups: List<String> = emptyList(),
    val activeFilterCount: Int = 0,
    val isLeftHanded: Boolean = false,
    val amoledPureBlack: Boolean = false,
)

/**
 * Onion-layer back navigation priority for Global Search (`thumb-first-expressive-ui` Principle 6):
 * 1. Dismiss any open non-modal bottom overlay (options / scope picker).
 * 2. Stop an active search job without leaving the screen.
 * 3. If currently viewing results, return to the history/input-help view.
 * 4. Otherwise exit the Search screen.
 */
internal fun resolveSearchBackAction(
    activeOverlay: SearchOverlayType,
    isSearching: Boolean,
    showInputHelp: Boolean,
    hasResults: Boolean,
): SearchBackAction = when {
    activeOverlay != SearchOverlayType.None -> SearchBackAction.DismissOverlay
    isSearching -> SearchBackAction.StopSearch
    !showInputHelp && hasResults -> SearchBackAction.ShowHistory
    else -> SearchBackAction.Exit
}

/**
 * Inverts search history order so the most recently used keywords appear at the bottom,
 * closest to the user's thumb and IME keyboard (`thumb-first-expressive-ui` Principle 3).
 */
internal fun invertHistoryForThumbReach(keywords: List<SearchKeyword>): List<SearchKeyword> =
    keywords.asReversed()

internal fun countActiveFilterWords(rawWords: String): Int =
    rawWords.lineSequence()
        .map(String::trim)
        .filter(String::isNotEmpty)
        .distinct()
        .count()

internal fun mapSearchBookToUiItem(
    book: SearchBook,
    trimmedIntro: String?,
    isInBookshelf: Boolean,
    hasReadRecord: Boolean,
): SearchBookUiItem = SearchBookUiItem(
    id = "${book.name}\u0000${book.author}\u0000${book.bookUrl}",
    name = book.name,
    author = book.author,
    bookUrl = book.bookUrl,
    coverUrl = book.coverUrl,
    sourceOrigin = book.origin,
    originCount = book.origins.size.coerceAtLeast(1),
    latestChapter = book.latestChapterTitle?.takeIf { it.isNotBlank() },
    intro = trimmedIntro?.takeIf { it.isNotBlank() },
    kinds = book.getKindList().take(3),
    isInBookshelf = isInBookshelf,
    hasReadRecord = hasReadRecord,
)

internal fun mapShelfBookToMatchItem(book: Book): SearchShelfMatchItem =
    SearchShelfMatchItem(
        bookUrl = book.bookUrl,
        name = book.name,
        author = book.author,
    )
