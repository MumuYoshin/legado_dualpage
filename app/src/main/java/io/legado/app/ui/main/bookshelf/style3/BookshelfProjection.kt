package io.legado.app.ui.main.bookshelf.style3

import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookGroup
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map

internal data class ShelfQuery(
    val groupId: Long = BookGroup.IdAll,
    val quickFilter: QuickFilter = QuickFilter.ALL,
    val search: String = "",
)

internal data class UiControlState(
    val recentSearchHistory: List<String> = emptyList(),
    val activeOverlay: BookshelfOverlay = BookshelfOverlay.None,
    val isSelectionMode: Boolean = false,
    val selectedBookUrls: ImmutableSet<String> = persistentSetOf(),
    val refreshPendingCount: Int = 0,
    val isLeftHanded: Boolean = false,
    val amoledPureBlack: Boolean = false,
    val composeReaderOverlayEnabled: Boolean = false,
    val showDiscoveryTab: Boolean = true,
    val showRssTab: Boolean = true,
    val wideDockAlignment: WideDockAlignment = WideDockAlignment.RIGHT,
    val wideGridColumns: Int = DEFAULT_WIDE_GRID_COLUMNS,
    val batchError: String? = null,
    val batchRunning: Boolean = false,
) {
    fun withSelection(urls: ImmutableSet<String>): UiControlState {
        val batchOverlay = activeOverlay == BookshelfOverlay.BatchActionSheet ||
            activeOverlay == BookshelfOverlay.BatchGroupPicker
        return copy(
            isSelectionMode = urls.isNotEmpty(),
            selectedBookUrls = urls,
            activeOverlay = if (urls.isEmpty() && batchOverlay) BookshelfOverlay.None else activeOverlay,
        )
    }
}

// Book.equals compares URLs only. Keep the raw Room result and its derived cards together,
// without distinctUntilChanged/stateIn on List<Book> or leaking mutable Books into Compose.
private class GroupBooks(val groupId: Long, val books: List<Book>, nowMillis: Long) {
    val active: ImmutableList<BookShelfCardUi>
    val dormant: ImmutableList<BookShelfCardUi>
    val hero: BookShelfCardUi?

    init {
        val tiers = partitionBooksIntoTiers(books, nowMillis)
        active = tiers.first.toImmutableList()
        dormant = tiers.second.toImmutableList()
        hero = selectContinueReadingBook(active, dormant)
    }
}

internal class ShelfProjection(
    val query: ShelfQuery,
    val books: List<Book>,
    val content: BookshelfUiState,
) {
    val visibleUrls = persistentSetOf<String>().builder().apply {
        content.activeBooks.forEach { add(it.bookUrl) }
        content.dormantBooks.forEach { add(it.bookUrl) }
    }.build()

    fun isCurrent(request: ShelfQuery): Boolean = !content.isLoading && query == request

    fun selectedUrls(control: UiControlState): ImmutableSet<String> {
        if (!control.isSelectionMode || content.isLoading) return persistentSetOf()
        val urls = control.selectedBookUrls
        if (urls === visibleUrls || urls.all { it in visibleUrls }) return urls
        return urls.filter { it in visibleUrls }.toImmutableSet()
    }

    fun pruneSelection(control: UiControlState): UiControlState {
        val selected = selectedUrls(control)
        return if (selected == control.selectedBookUrls) control else control.withSelection(selected)
    }
}

private fun ImmutableList<BookShelfCardUi>.filtered(query: ShelfQuery): ImmutableList<BookShelfCardUi> {
    val text = query.search.trim()
    if (text.isEmpty() && query.quickFilter == QuickFilter.ALL) return this
    return filter { card ->
        val matches = when (query.quickFilter) {
            QuickFilter.ALL -> true
            QuickFilter.UNREAD -> card.unreadCount > 0
            QuickFilter.LOCAL -> card.isLocal
            QuickFilter.UPDATE_ERROR -> card.isUpdateError
        }
        matches && (text.isEmpty() || card.name.contains(text, ignoreCase = true) ||
            card.author.contains(text, ignoreCase = true))
    }.toImmutableList()
}

/** Only a Room book emission sorts the shelf. Search narrows already sorted tiers, never the Hero. */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun shelfProjections(
    queries: StateFlow<ShelfQuery>,
    groups: Flow<List<BookGroup>>,
    booksForGroup: (Long) -> Flow<List<Book>>,
    nowMillis: () -> Long = System::currentTimeMillis,
): Flow<ShelfProjection> {
    val shelves = queries.map { it.groupId }.distinctUntilChanged().flatMapLatest { id ->
        booksForGroup(id).map { GroupBooks(id, it, nowMillis()) }
    }
    return combine(shelves, groups, queries) { result, allGroups, query ->
        // Never put a new label on an old Room result, even while flatMapLatest is switching.
        val shelf = result.takeIf { it.groupId == query.groupId }
        val chips = allGroups.filter { it.show || it.groupId == BookGroup.IdAll }.map {
            BookGroupChipUi(it.groupId, it.groupName, it.groupId == query.groupId)
        }.toImmutableList()
        val content = BookshelfUiState(
            activeBooks = shelf?.active?.filtered(query) ?: persistentListOf(),
            dormantBooks = shelf?.dormant?.filtered(query) ?: persistentListOf(),
            continueReadingBook = shelf?.hero,
            groups = chips,
            selectedGroupId = query.groupId,
            selectedGroupName = chips.firstOrNull { it.isSelected }?.name.orEmpty(),
            activeQuickFilter = query.quickFilter,
            searchQuery = query.search,
            isLoading = shelf == null,
        )
        ShelfProjection(query, shelf?.books.orEmpty(), content)
    }
}

internal class ShelfState(val projection: ShelfProjection?, val uiState: BookshelfUiState)

internal fun Flow<ShelfProjection>.withControls(controls: Flow<UiControlState>): Flow<ShelfState> =
    combine(controls) { projection, requested ->
        // The control emission that drops a removed URL can arrive after the new projection.
        val control = projection.pruneSelection(requested)
        val ui = projection.content.copy(
            recentSearchHistory = control.recentSearchHistory.toImmutableList(),
            activeOverlay = control.activeOverlay,
            isSelectionMode = control.isSelectionMode,
            selectedBookUrls = control.selectedBookUrls,
            isRefreshing = control.refreshPendingCount > 0,
            refreshPendingCount = control.refreshPendingCount,
            isLeftHanded = control.isLeftHanded,
            amoledPureBlack = control.amoledPureBlack,
            composeReaderOverlayEnabled = control.composeReaderOverlayEnabled,
            showDiscoveryTab = control.showDiscoveryTab,
            showRssTab = control.showRssTab,
            wideDockAlignment = control.wideDockAlignment,
            wideGridColumns = control.wideGridColumns,
            batchError = control.batchError,
            batchRunning = control.batchRunning,
        )
        ShelfState(projection, ui)
    }
