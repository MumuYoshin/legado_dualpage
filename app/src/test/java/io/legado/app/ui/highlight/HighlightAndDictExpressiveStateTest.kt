package io.legado.app.ui.highlight

import io.legado.app.ui.dict.DictExpressiveState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class HighlightAndDictExpressiveStateTest {

    @Test
    fun `default dict and highlight states are clean`() {
        val dict = DictExpressiveState(word = "修仙", tabNames = listOf("百度", "漢典"))
        assertEquals(0, dict.selectedTabIndex)
        assertFalse(dict.isLoading)
        assertEquals(2, dict.tabNames.size)

        val highlight = HighlightRuleExpressiveState(activeGroup = "重點", ruleCount = 5)
        assertEquals("重點", highlight.activeGroup)
        assertEquals(5, highlight.ruleCount)
    }
}
