package io.legado.app.ui.replace

import org.junit.Assert.assertEquals
import org.junit.Test

class ReplaceRuleExpressiveStateTest {

    @Test
    fun `buildQueryKey prioritizes text search over group filter`() {
        assertEquals("", ReplaceRuleExpressiveState().buildQueryKey())
        assertEquals("group:淨化", ReplaceRuleExpressiveState(selectedGroup = "淨化").buildQueryKey())
        assertEquals(
            "ads",
            ReplaceRuleExpressiveState(searchQuery = " ads ", selectedGroup = "淨化").buildQueryKey(),
        )
    }
}
