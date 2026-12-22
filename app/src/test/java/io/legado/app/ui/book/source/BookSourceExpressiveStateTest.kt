package io.legado.app.ui.book.source

import io.legado.app.ui.book.source.debug.BookSourceDebugExpressiveReducer
import io.legado.app.ui.book.source.debug.BookSourceDebugExpressiveState
import io.legado.app.ui.book.source.debug.DebugLogFilter
import io.legado.app.ui.book.source.edit.BookSourceEditExpressiveState
import io.legado.app.ui.book.source.edit.DefaultRuleQuickInsertTokens
import io.legado.app.ui.book.source.manage.BookSourceExpressiveReducer
import io.legado.app.ui.book.source.manage.BookSourceExpressiveState
import io.legado.app.ui.book.source.manage.BookSourceOverlaySlot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BookSourceExpressiveStateTest {

    @Test
    fun `book source manage reducer formats group filter and unwinds back stack`() {
        var state = BookSourceExpressiveState(
            isSearchExpanded = true,
            activeOverlay = BookSourceOverlaySlot.GROUPS,
        )
        state = BookSourceExpressiveReducer.selectGroupFilter(state, "精選")
        assertEquals("group:精選", state.searchQuery)
        assertEquals("精選", state.activeGroupLabel)
        assertEquals(BookSourceOverlaySlot.NONE, state.activeOverlay)

        // Onion-layer unwind: search bar -> query
        state = BookSourceExpressiveReducer.dismissTopLayer(state)
        assertFalse(state.isSearchExpanded)
        assertEquals("group:精選", state.searchQuery)

        state = BookSourceExpressiveReducer.dismissTopLayer(state)
        assertEquals("", state.searchQuery)
        assertNull(state.activeGroupLabel)
        assertFalse(BookSourceExpressiveReducer.canHandleBack(state))
    }

    @Test
    fun `book source debug reducer filters errors and urls and prefixes commands`() {
        val logs = listOf(
            "⇒开始获取搜索页:https://example.com/search",
            "解析列表成功: 12 条",
            "Error: 超时连接失败",
        )
        assertEquals(3, BookSourceDebugExpressiveReducer.filterLogs(logs, DebugLogFilter.ALL).size)
        assertEquals(
            listOf("Error: 超时连接失败"),
            BookSourceDebugExpressiveReducer.filterLogs(logs, DebugLogFilter.ERRORS),
        )
        assertEquals(
            listOf("⇒开始获取搜索页:https://example.com/search"),
            BookSourceDebugExpressiveReducer.filterLogs(logs, DebugLogFilter.URLS),
        )
        assertEquals("++https://a.com", BookSourceDebugExpressiveReducer.applyPrefix("https://a.com", "++"))
        assertEquals("++https://a.com", BookSourceDebugExpressiveReducer.applyPrefix("++https://a.com", "++"))

        var state = BookSourceDebugExpressiveState(
            isHtmlSheetOpen = true,
            isFilterBarOpen = true,
            logFilter = DebugLogFilter.ERRORS,
        )
        state = BookSourceDebugExpressiveReducer.dismissTopLayer(state)
        assertFalse(state.isHtmlSheetOpen)
        assertTrue(state.isFilterBarOpen)

        state = BookSourceDebugExpressiveReducer.dismissTopLayer(state)
        assertFalse(state.isFilterBarOpen)
        assertEquals(DebugLogFilter.ERRORS, state.logFilter)

        state = BookSourceDebugExpressiveReducer.dismissTopLayer(state)
        assertEquals(DebugLogFilter.ALL, state.logFilter)
    }

    @Test
    fun `book source edit state provides quick insert rule syntax tokens`() {
        val state = BookSourceEditExpressiveState()
        assertTrue(DefaultRuleQuickInsertTokens.contains("&&"))
        assertTrue(DefaultRuleQuickInsertTokens.contains("@js:"))
        assertEquals(DefaultRuleQuickInsertTokens, state.quickTokens)
    }
}
