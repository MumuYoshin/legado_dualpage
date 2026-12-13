package io.legado.app.data

import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookChapter
import io.legado.app.data.entities.copyForChapterList
import io.legado.app.data.entities.replaceChapterList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Test

class ChapterListReplacementTest {
    private val original = Book(bookUrl = "old", totalChapterNum = 1, readConfig = Book.ReadConfig())
    private val updated = original.copyForChapterList().apply {
        bookUrl = "new"
        totalChapterNum = 2
        config.reverseToc = true
    }
    private val chapters = List(2) { BookChapter(bookUrl = "new", url = "url$it", index = it) }
    private var stored = original
    private val rows = mutableListOf("old chapter")
    private val events = mutableListOf<String>()

    private fun replace(input: List<BookChapter> = chapters, failAt: String? = null) {
        replaceChapterList(updated, input,
            transaction = { write ->
                val before = stored
                val previousRows = rows.toList()
                events += "begin"
                try {
                    write()
                    check(failAt != "commit")
                    events += "commit"
                } catch (e: Throwable) {
                    stored = before
                    rows.clear()
                    rows.addAll(previousRows)
                    events += "rollback"
                    throw e
                }
            },
            writeBook = {
                events += "book"
                stored = updated
            },
            delete = { url ->
                assertEquals(updated.bookUrl, url)
                events += "delete"
                rows.clear()
            },
            insert = { incoming ->
                events += "insert"
                for (chapter in incoming) {
                    rows += chapter.url
                    check(failAt != "insert")
                    if (failAt == "short write") break
                }
                rows.size
            },
            afterCommit = { events += "publish" },
        )
    }

    @Test
    fun `redirect publishes only after the book and full list commit`() {
        replace()
        assertEquals(listOf("begin", "book", "delete", "insert", "commit", "publish"), events)
        assertSame(updated, stored)
        assertEquals(listOf("url0", "url1"), rows)
    }

    @Test
    fun `insert failures short writes and commit failures preserve the original book and chapters`() {
        for (failure in listOf("insert", "short write", "commit")) {
            events.clear()
            assertThrows(IllegalStateException::class.java) { replace(failAt = failure) }
            assertEquals(listOf("begin", "book", "delete", "insert", "rollback"), events)
            assertSame(original, stored)
            assertEquals("old", original.bookUrl)
            assertFalse(original.config.reverseToc)
            assertEquals(1, original.totalChapterNum)
            assertEquals(listOf("old chapter"), rows)
        }
    }

    @Test
    fun `invalid or conflicting rows fail inside the transaction before any write`() {
        val first = chapters.first()
        val last = chapters.last()
        for (invalid in listOf(
            emptyList(), listOf(first), listOf(first, last.copy(bookUrl = "old")),
            listOf(first, last.copy(index = 0)), listOf(first, last.copy(index = 2)),
            listOf(first, last.copy(url = first.url)), listOf(first, last.copy(url = " ")),
        )) {
            events.clear()
            assertThrows(IllegalArgumentException::class.java) { replace(invalid) }
            assertEquals(listOf("begin", "rollback"), events)
            assertSame(original, stored)
            assertEquals(listOf("old chapter"), rows)
        }
    }
}
