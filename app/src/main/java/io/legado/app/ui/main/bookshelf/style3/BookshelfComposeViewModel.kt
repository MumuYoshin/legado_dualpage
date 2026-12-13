package io.legado.app.ui.main.bookshelf.style3

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.legado.app.constant.AppLog
import io.legado.app.data.appDb
import io.legado.app.data.entities.Book
import io.legado.app.help.config.AppConfig
import io.legado.app.utils.getPrefBoolean
import io.legado.app.utils.getPrefInt
import io.legado.app.utils.putPrefBoolean
import io.legado.app.utils.putPrefInt
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val PREF_THUMB_FIRST_LEFT_HANDED = "thumbFirstLeftHanded"
private const val PREF_THUMB_FIRST_AMOLED_BLACK = "thumbFirstAmoledBlack"
private const val PREF_THUMB_FIRST_WIDE_DOCK_ALIGNMENT = "thumbFirstWideDockAlignment"
private const val PREF_THUMB_FIRST_WIDE_GRID_COLUMNS = "thumbFirstWideGridColumns"

class BookshelfComposeViewModel(application: Application) : AndroidViewModel(application) {
    private val query = MutableStateFlow(ShelfQuery())
    private val controlState = MutableStateFlow(
        UiControlState(
            isLeftHanded = application.getPrefBoolean(PREF_THUMB_FIRST_LEFT_HANDED, false),
            amoledPureBlack = application.getPrefBoolean(PREF_THUMB_FIRST_AMOLED_BLACK, false),
            composeReaderOverlayEnabled = AppConfig.isComposeReaderOverlayEnabled,
            showDiscoveryTab = AppConfig.showDiscovery,
            showRssTab = AppConfig.showRSS,
            wideDockAlignment = WideDockAlignment.fromPrefValue(
                application.getPrefInt(
                    PREF_THUMB_FIRST_WIDE_DOCK_ALIGNMENT,
                    WideDockAlignment.RIGHT.prefValue,
                ),
            ),
            wideGridColumns = application.getPrefInt(
                PREF_THUMB_FIRST_WIDE_GRID_COLUMNS,
                DEFAULT_WIDE_GRID_COLUMNS,
            ).coerceIn(MIN_WIDE_GRID_COLUMNS, MAX_WIDE_GRID_COLUMNS),
        ),
    )

    internal val shelfState = shelfProjections(
        queries = query,
        groups = appDb.bookGroupDao.flowAll(),
        booksForGroup = appDb.bookDao::flowByGroup,
    ).flowOn(Dispatchers.Default)
        .filter { it.query == query.value }
        .onEach { projection ->
            // Prune at the source too: removed books must not become selected on reappearance.
            controlState.update(projection::pruneSelection)
        }
        .withControls(controlState)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L, replayExpirationMillis = 0),
            initialValue = ShelfState(null, BookshelfUiState()),
        )

    // A new request takes effect synchronously, before the next Room or Compose emission.
    private fun currentProjection(): ShelfProjection? =
        shelfState.value.projection?.takeIf { it.isCurrent(query.value) }

    fun currentBooksSnapshot(): List<Book> = currentProjection()?.books.orEmpty()

    fun findBookByUrl(bookUrl: String): Book? =
        currentBooksSnapshot().firstOrNull { it.bookUrl == bookUrl }

    fun selectedBooksSnapshot(): List<Book> {
        val projection = currentProjection() ?: return emptyList()
        val selected = projection.selectedUrls(controlState.value)
        if (selected.isEmpty()) return emptyList()
        return projection.books.filter { it.bookUrl in selected }
    }

    private fun changeQuery(next: ShelfQuery) {
        if (next == query.value) return
        // A selection belongs to exactly one group/filter/search, never to the hidden shelf.
        controlState.update { it.withSelection(persistentSetOf()) }
        query.value = next
    }

    fun selectGroup(groupId: Long) {
        changeQuery(query.value.copy(groupId = groupId))
        dismissOverlay()
    }

    fun selectQuickFilter(filter: QuickFilter) {
        val current = query.value
        val next = if (current.quickFilter == filter) QuickFilter.ALL else filter
        changeQuery(current.copy(quickFilter = next))
    }

    fun updateSearchQuery(query: String) {
        changeQuery(this.query.value.copy(search = query))
    }

    fun recordSearchHistory(query: String) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        controlState.update { state ->
            val updated = (state.recentSearchHistory.filterNot { it == trimmed } + trimmed).takeLast(12)
            state.copy(recentSearchHistory = updated)
        }
    }

    fun clearSearchHistory() {
        controlState.update { it.copy(recentSearchHistory = emptyList()) }
    }

    fun showOverlay(overlay: BookshelfOverlay) {
        controlState.update {
            val next = if (it.activeOverlay == overlay) BookshelfOverlay.None else overlay
            it.copy(activeOverlay = next)
        }
    }

    fun dismissOverlay() {
        controlState.update { it.copy(activeOverlay = BookshelfOverlay.None) }
    }

    fun setLeftHanded(enabled: Boolean) {
        getApplication<Application>().putPrefBoolean(PREF_THUMB_FIRST_LEFT_HANDED, enabled)
        controlState.update { it.copy(isLeftHanded = enabled) }
    }

    fun setAmoledPureBlack(enabled: Boolean) {
        getApplication<Application>().putPrefBoolean(PREF_THUMB_FIRST_AMOLED_BLACK, enabled)
        controlState.update { it.copy(amoledPureBlack = enabled) }
    }

    fun setComposeReaderOverlayEnabled(enabled: Boolean) {
        AppConfig.isComposeReaderOverlayEnabled = enabled
        controlState.update { it.copy(composeReaderOverlayEnabled = enabled) }
    }

    fun syncNavigationConfig() {
        controlState.update {
            it.copy(
                showDiscoveryTab = AppConfig.showDiscovery,
                showRssTab = AppConfig.showRSS,
                composeReaderOverlayEnabled = AppConfig.isComposeReaderOverlayEnabled,
            )
        }
    }

    fun setWideDockAlignment(alignment: WideDockAlignment) {
        getApplication<Application>().putPrefInt(PREF_THUMB_FIRST_WIDE_DOCK_ALIGNMENT, alignment.prefValue)
        controlState.update { it.copy(wideDockAlignment = alignment) }
    }

    fun setWideGridColumns(columns: Int) {
        val clamped = columns.coerceIn(MIN_WIDE_GRID_COLUMNS, MAX_WIDE_GRID_COLUMNS)
        getApplication<Application>().putPrefInt(PREF_THUMB_FIRST_WIDE_GRID_COLUMNS, clamped)
        controlState.update { it.copy(wideGridColumns = clamped) }
    }

    fun toggleBookSelection(bookUrl: String) {
        val projection = currentProjection() ?: return
        if (bookUrl !in projection.visibleUrls) return
        controlState.update { control ->
            val updated = projection.selectedUrls(control).toMutableSet()
            if (!updated.add(bookUrl)) updated.remove(bookUrl)
            control.withSelection(updated.toImmutableSet())
        }
    }

    fun selectAllVisible() {
        val visible = currentProjection()?.visibleUrls ?: return
        controlState.update { it.withSelection(visible) }
    }

    fun invertVisibleSelection() {
        val visible = currentProjection()?.visibleUrls ?: return
        controlState.update { it.withSelection((visible - it.selectedBookUrls).toImmutableSet()) }
    }

    fun enterSelectionMode(initialBookUrl: String? = null) {
        val projection = currentProjection() ?: return
        if (initialBookUrl != null && initialBookUrl !in projection.visibleUrls) return
        controlState.update { state ->
            val updated = if (initialBookUrl != null) persistentSetOf(initialBookUrl) else persistentSetOf()
            state.copy(
                isSelectionMode = true,
                selectedBookUrls = updated,
                activeOverlay = BookshelfOverlay.None,
            )
        }
    }

    fun exitSelectionMode() {
        controlState.update { it.withSelection(persistentSetOf()).copy(activeOverlay = BookshelfOverlay.None) }
    }

    fun moveSelectedBooksToGroup(groupMask: Long) {
        updateSelected("分組") { urls -> appDb.bookDao.setShelfGroup(urls, groupMask) }
    }

    fun markSelectedBooksRead() {
        updateSelected("標記已讀") { urls -> appDb.bookDao.markShelfRead(urls) }
    }

    private fun selectionChanged() {
        controlState.update { it.copy(batchError = "書架或選取內容已變更，請重新確認。") }
    }

    private fun updateSelected(action: String, write: (List<String>) -> Unit) {
        if (controlState.value.batchRunning) return
        val urls = currentProjection()?.selectedUrls(controlState.value)
        if (urls.isNullOrEmpty()) return selectionChanged()
        runBatch(action) {
            write(urls.toList())
            null
        }
    }

    fun deleteSelectedBooks(selection: DeleteSelection, deleteOriginal: Boolean) {
        if (controlState.value.batchRunning) return
        if (!selection.isCurrent(currentProjection(), query.value, controlState.value)) {
            return selectionChanged()
        }
        runBatch("移出書架") {
            selection.execute(
                deleteOriginal = deleteOriginal,
                remove = ::removeShelfBook,
                cleanup = ::finishShelfRemoval,
                report = { target, error -> AppLog.put("移出書架失敗：${target.name}", error) },
            ).errorMessage
        }
    }

    private fun runBatch(action: String, execute: suspend () -> String?) {
        controlState.update { it.copy(batchRunning = true, batchError = null) }
        viewModelScope.launch {
            val error = try {
                withContext(Dispatchers.IO) { execute() }
            } catch (cancelled: CancellationException) {
                controlState.update { it.copy(batchRunning = false, batchError = "$action 已中止，請確認書架狀態。") }
                throw cancelled
            } catch (failure: Exception) {
                AppLog.put("$action 失敗", failure)
                "$action 失敗，請重新確認書架狀態。"
            }
            controlState.update { state ->
                val next = if (error == null) state.withSelection(persistentSetOf()) else state
                next.copy(batchRunning = false, batchError = error)
            }
        }
    }

    fun dismissBatchError() {
        controlState.update { it.copy(batchError = null) }
    }

    fun updateRefreshPendingCount(pendingCount: Int) {
        controlState.update { it.copy(refreshPendingCount = pendingCount.coerceAtLeast(0)) }
    }

    fun consumeBack(): Boolean {
        val control = controlState.value
        if (control.batchRunning) return true
        if (control.batchError != null) {
            dismissBatchError()
            return true
        }
        val request = query.value
        val current = BookshelfUiState(
            selectedGroupId = request.groupId,
            activeQuickFilter = request.quickFilter,
            searchQuery = request.search,
            activeOverlay = control.activeOverlay,
            isSelectionMode = control.isSelectionMode,
            selectedBookUrls = control.selectedBookUrls,
        )
        val (next, consumed) = computeNextStateOnBack(current)
        if (consumed) {
            changeQuery(ShelfQuery(next.selectedGroupId, next.activeQuickFilter, next.searchQuery))
            controlState.update {
                it.copy(
                    activeOverlay = next.activeOverlay,
                    isSelectionMode = next.isSelectionMode,
                    selectedBookUrls = next.selectedBookUrls,
                )
            }
        }
        return consumed
    }
}
