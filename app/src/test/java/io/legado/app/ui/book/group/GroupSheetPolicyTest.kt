package io.legado.app.ui.book.group

import io.legado.app.data.entities.BookGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GroupSheetPolicyTest {

    @Test
    fun toggleBookGroupBit_isIdempotentAndPreservesOtherBits() {
        val initial = 0b0011L
        val added = toggleBookGroupBit(initial, 0b0100L, selected = true)
        assertEquals(0b0111L, added)
        assertEquals(0b0111L, toggleBookGroupBit(added, 0b0100L, selected = true))

        val removed = toggleBookGroupBit(added, 0b0010L, selected = false)
        assertEquals(0b0101L, removed)
        assertEquals(0b0101L, toggleBookGroupBit(removed, 0b0010L, selected = false))
    }

    @Test
    fun moveGroupItem_reordersAndReindexesOrder() {
        val groups = listOf(
            BookGroup(groupId = 1L, groupName = "A", order = 1),
            BookGroup(groupId = 2L, groupName = "B", order = 2),
            BookGroup(groupId = 4L, groupName = "C", order = 3),
        )

        assertNull(moveGroupItem(groups, 0, -1))
        assertNull(moveGroupItem(groups, 2, 1))

        val moved = moveGroupItem(groups, 1, -1)!!
        assertEquals(listOf(2L, 1L, 4L), moved.map { it.groupId })
        assertEquals(listOf(1, 2, 3), moved.map { it.order })
    }
}
