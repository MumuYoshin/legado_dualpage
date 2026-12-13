package io.legado.app.ui.main.bookshelf.style3

import com.script.rhino.runScriptWithContext
import io.legado.app.data.appDb
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.writeReadRecordSnapshot
import io.legado.app.help.book.BookHelp
import io.legado.app.help.book.ReadRecordCoverCache
import io.legado.app.help.book.getLocalUri
import io.legado.app.help.book.isLocal
import io.legado.app.model.SourceCallBack
import io.legado.app.model.localBook.LocalBook
import io.legado.app.utils.FileDoc
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.concurrent.Callable

/** Read the latest progress, preserve history and delete the book (including its memo) atomically. */
internal fun removeShelfBook(target: BookShelfCardUi): RemovedBook = appDb.runInTransaction(Callable {
    val current = checkNotNull(appDb.bookDao.getBook(target.bookUrl)) { "Book no longer exists" }
    check(target.matchesForRemoval(current)) { "Book changed since confirmation" }
    val record = current.writeReadRecordSnapshot()
    appDb.bookDao.delete(current)
    RemovedBook(current, record)
})

internal suspend fun finishShelfRemoval(removed: RemovedBook, deleteOriginal: Boolean) {
    val book = removed.book
    removed.record?.let { ReadRecordCoverCache.request(it, book.getCoverSourceOrigin()) }
    if (book.isLocal) {
        clearLocalFiles(book, deleteOriginal)
    } else {
        notifyBookSource(book)
    }
}

// LocalBook.deleteBook discards exceptions and FileDoc.delete discards the provider's Boolean.
private fun clearLocalFiles(book: Book, deleteOriginal: Boolean) {
    if (deleteOriginal) {
        val original = FileDoc.fromUri(book.getLocalUri(), false)
        val deleted = if (original.isContentScheme) {
            val document = checkNotNull(original.asDocumentFile())
            document.isFile && document.delete()
        } else {
            val file = checkNotNull(original.asFile())
            file.isFile && file.delete()
        }
        check(deleted) { "Cannot delete original book file" }
    }
    val cache = File(BookHelp.cachePath, book.getFolderName())
    BookHelp.clearCache(book)
    check(!cache.exists()) { "Cannot clear local book cache" }
    // Only clean the app-generated cover, not an arbitrary URL or a user-selected file.
    val cover = File(LocalBook.getCoverPath(book))
    check(!cover.exists() || (cover.isFile && cover.delete())) { "Cannot clear local cover" }
}

// SourceCallBack.callBackBook launches detached work and returns Unit. Use the same optional
// listener and bindings here, but wait for completion and turn a listener timeout into a failure.
private suspend fun notifyBookSource(book: Book) {
    val source = appDb.bookSourceDao.getBookSource(book.origin) ?: return
    if (!source.eventListener) return
    val script = source.getContentRule().callBackJs
    if (script.isNullOrEmpty()) return
    withTimeoutOrNull(60_000L) {
        runScriptWithContext(coroutineContext) {
            source.evalJS(script) {
                put("event", SourceCallBack.DEL_BOOK_SHELF)
                put("result", null)
                put("book", book)
                put("chapter", null)
            }
        }
        Unit
    } ?: error("Book source removal callback timed out")
}
