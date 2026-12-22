package io.legado.app.ui.book.info

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BookInfoExpressiveStateTest {

    @Test
    fun `splitKinds trims deduplicates and caps pills`() {
        val kinds = BookInfoExpressiveState.splitKinds("玄幻, 奇幻，熱血 / 奇幻 | 異界、爽文, 升級, 穿越, 系統, 完本")
        assertEquals(listOf("玄幻", "奇幻", "熱血", "異界", "爽文", "升級", "穿越", "系統"), kinds)
    }

    @Test
    fun `canToggleIntro respects length and newline threshold`() {
        assertFalse(BookInfoExpressiveState(intro = "短簡介").canToggleIntro)
        assertTrue(BookInfoExpressiveState(intro = "a".repeat(141)).canToggleIntro)
        assertTrue(BookInfoExpressiveState(intro = "1\n2\n3\n4\n5").canToggleIntro)
    }

    @Test
    fun `edit state validates name and maps book type spinner positions`() {
        assertFalse(BookInfoEditExpressiveState(name = "  ").canSave)
        assertTrue(BookInfoEditExpressiveState(name = "凡人修仙傳").canSave)
        assertEquals(4, BookInfoEditExpressiveState(typeIndex = 3).toBookTypeSelection())
        assertEquals(3, BookInfoEditExpressiveState.fromBookTypeSelection(4))
        assertEquals(0, BookInfoEditExpressiveState.fromBookTypeSelection(0))
    }
}
