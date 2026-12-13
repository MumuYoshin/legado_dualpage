package io.legado.app.ui.main.bookshelf.style3

import io.legado.app.data.entities.Book
import io.legado.app.data.entities.ReadRecord
import io.legado.app.help.book.isLocal
import io.legado.app.help.book.isNotShelf
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/** Only immutable, visible cards participate. Never look up a replacement selection on confirm. */
class DeleteSelection internal constructor(
    private val query: ShelfQuery,
    internal val targets: ImmutableList<BookShelfCardUi>,
) {
    init {
        require(targets.isNotEmpty())
    }

    val hasLocal = targets.any { it.isLocal }

    internal fun isCurrent(
        projection: ShelfProjection?,
        request: ShelfQuery,
        control: UiControlState,
    ): Boolean {
        if (query != request || projection == null || !projection.isCurrent(request)) return false
        val selected = projection.selectedUrls(control)
        return selected.size == targets.size && targets.all { it.bookUrl in selected }
    }
}

internal fun BookshelfUiState.freezeDeleteSelection(): DeleteSelection? {
    if (isLoading || batchRunning || !isSelectionMode || selectedBookUrls.isEmpty()) return null
    val targets = buildList<BookShelfCardUi> {
        activeBooks.filterTo(this) { it.bookUrl in selectedBookUrls }
        dormantBooks.filterTo(this) { it.bookUrl in selectedBookUrls }
    }.toImmutableList()
    if (targets.isEmpty()) return null
    return DeleteSelection(ShelfQuery(selectedGroupId, activeQuickFilter, searchQuery), targets)
}

/** A URL may have been repurposed or moved while the confirmation was open. */
internal fun BookShelfCardUi.matchesForRemoval(book: Book): Boolean =
    !book.isNotShelf && bookUrl == book.bookUrl && isLocal == book.isLocal &&
        origin == book.origin && name == book.name && author == book.author && groupMask == book.group

internal class RemovedBook(val book: Book, val record: ReadRecord?)

internal data class DeleteResult(val total: Int, val notRemoved: Int, val cleanupFailed: Int) {
    val errorMessage: String?
        get() = when {
            notRemoved == total -> "無法移出所選的 $total 本書，請重新確認書架狀態。"
            notRemoved + cleanupFailed > 0 -> buildString {
                append("已從書架移出 ${total - notRemoved} / $total 本書。")
                if (notRemoved > 0) append("有 $notRemoved 本移除失敗。")
                if (cleanupFailed > 0) append("有 $cleanupFailed 本的檔案清理或書源回呼未完成。")
            }
            else -> null
        }
}

/** Commit before irreversible file/script work. A failure on one book must not skip the rest. */
internal suspend fun DeleteSelection.execute(
    deleteOriginal: Boolean,
    remove: (BookShelfCardUi) -> RemovedBook,
    cleanup: suspend (RemovedBook, Boolean) -> Unit,
    report: (BookShelfCardUi, Exception) -> Unit,
): DeleteResult {
    var notRemoved = 0
    var cleanupFailed = 0
    for (target in targets) {
        currentCoroutineContext().ensureActive()
        var committed = false
        try {
            val removed = remove(target)
            committed = true
            cleanup(removed, deleteOriginal && target.isLocal)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            if (committed) cleanupFailed++ else notRemoved++
            report(target, failure)
        }
    }
    return DeleteResult(targets.size, notRemoved, cleanupFailed)
}
