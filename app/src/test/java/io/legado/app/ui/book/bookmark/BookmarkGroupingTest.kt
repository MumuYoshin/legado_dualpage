package io.legado.app.ui.book.bookmark

import io.legado.app.data.entities.Bookmark
import org.junit.Assert.assertEquals
import org.junit.Test

class BookmarkGroupingTest {

    @Test
    fun groupAndFilterBookmarks_groupsByBookAndFiltersAcrossFields() {
        val list = listOf(
            Bookmark(
                time = 1L,
                bookName = "Book A",
                bookAuthor = "Author 1",
                chapterName = "Ch 1",
                bookText = "Hello world",
                content = "Note alpha",
            ),
            Bookmark(
                time = 2L,
                bookName = "Book B",
                bookAuthor = "Author 2",
                chapterName = "Ch 5",
                bookText = "Second text",
                content = "Note beta",
            ),
            Bookmark(
                time = 3L,
                bookName = "Book A",
                bookAuthor = "Author 1",
                chapterName = "Ch 2",
                bookText = "Another quote",
                content = "",
            ),
        )

        val allGroups = groupAndFilterBookmarks(list, "")
        assertEquals(2, allGroups.size)
        assertEquals(2, allGroups[0].entries.size)
        assertEquals(listOf(0, 2), allGroups[0].entries.map { it.originalIndex })

        val filtered = groupAndFilterBookmarks(list, "beta")
        assertEquals(1, filtered.size)
        assertEquals("Book B", filtered[0].bookName)
        assertEquals(1, filtered[0].entries[0].originalIndex)
    }
}
