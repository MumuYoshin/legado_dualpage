package io.legado.app.data.entities

import io.legado.app.data.appDb
import io.legado.app.data.runWriteTransaction

/** Parsers can change the URL, metadata and config. Never give them the active reader object. */
internal fun Book.copyForChapterList(): Book = copy(readConfig = readConfig?.copy()).also {
    it.infoHtml = infoHtml
    it.tocHtml = tocHtml
    it.downloadUrls = downloadUrls
}

/** Room's chapter insert uses REPLACE: duplicate URLs or indices would silently drop rows. */
internal fun <T> replaceChapterList(
    book: Book,
    chapters: List<BookChapter>,
    writeBook: () -> Unit,
    transaction: (() -> Unit) -> Unit = ::runWriteTransaction,
    delete: (String) -> Unit = { appDb.bookChapterDao.delByBook(it) },
    insert: (List<BookChapter>) -> Int = {
        appDb.bookChapterDao.insert(*it.toTypedArray())
        appDb.bookChapterDao.getChapterCount(book.bookUrl)
    },
    afterCommit: () -> T,
): T {
    transaction {
        require(book.bookUrl.isNotBlank() && chapters.isNotEmpty()) { "书籍地址或目录为空" }
        require(book.totalChapterNum == chapters.size) { "章节总数与目录不符" }
        val urls = HashSet<String>(chapters.size)
        chapters.forEachIndexed { index, chapter ->
            require(chapter.bookUrl == book.bookUrl && chapter.index == index) {
                "章节归属或序号错误: $index"
            }
            require(chapter.url.isNotBlank() && urls.add(chapter.url)) {
                "章节地址为空或重复: $index"
            }
        }
        writeBook()
        // BookDao.replace cascades the old URL's chapters. Clear the destination too.
        delete(book.bookUrl)
        check(insert(chapters) == book.totalChapterNum) { "写入的章节数量与目录不符" }
    }
    return afterCommit()
}
