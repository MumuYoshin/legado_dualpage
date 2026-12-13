package io.legado.app.data.entities

import io.legado.app.data.appDb
import io.legado.app.help.book.ReadRecordCoverCache
import io.legado.app.model.ReadBook

/** Commit the snapshot, new book, chapters and memo together after source loading succeeds. */
fun replaceBookAfterSourceChange(
    oldBook: Book?, newBook: Book, chapters: List<BookChapter>, clearActiveReader: Boolean = true,
) {
    var snapshot: ReadRecord? = null
    replaceChapterList<Unit>(newBook, chapters, writeBook = {
        if (oldBook == null) {
            appDb.bookDao.insert(newBook)
        } else {
            snapshot = oldBook.writeReadRecordSnapshot()
            appDb.bookDao.replace(oldBook, newBook)
        }
    }) {
        if (oldBook != null) {
            if (clearActiveReader && ReadBook.book?.bookUrl == oldBook.bookUrl) ReadBook.book = null
            snapshot?.let { ReadRecordCoverCache.request(it, oldBook.getCoverSourceOrigin()) }
        }
    }
}
