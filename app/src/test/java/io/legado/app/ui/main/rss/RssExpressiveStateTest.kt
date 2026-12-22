package io.legado.app.ui.main.rss

import org.junit.Assert.assertEquals
import org.junit.Test

class RssExpressiveStateTest {

    @Test
    fun `filteredItems filters by selected group and returns all when empty`() {
        val items = listOf(
            RssSourceUiItem("u1", "Tech News", "科技"),
            RssSourceUiItem("u2", "Novel Weekly", "小說"),
            RssSourceUiItem("u3", "Dev Blog", "科技,程式"),
        )
        assertEquals(3, RssExpressiveState(items = items).filteredItems.size)
        assertEquals(
            listOf("u1", "u3"),
            RssExpressiveState(items = items, selectedGroup = "科技").filteredItems.map { it.sourceUrl },
        )
    }
}
