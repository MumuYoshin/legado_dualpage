package io.legado.app.ui.book.manage

import org.junit.Assert.assertEquals
import org.junit.Test

class BookshelfManageExpressiveStateTest {

    @Test
    fun resolveManageBackAction_followsOnionLayerPriority() {
        assertEquals(
            ManageBackAction.DismissOverlay,
            resolveManageBackAction(ManageOverlayType.BatchActions, selectedCount = 3, searchQuery = "abc"),
        )
        assertEquals(
            ManageBackAction.ClearSelection,
            resolveManageBackAction(ManageOverlayType.None, selectedCount = 2, searchQuery = "abc"),
        )
        assertEquals(
            ManageBackAction.ClearSearch,
            resolveManageBackAction(ManageOverlayType.None, selectedCount = 0, searchQuery = "abc"),
        )
        assertEquals(
            ManageBackAction.Exit,
            resolveManageBackAction(ManageOverlayType.None, selectedCount = 0, searchQuery = ""),
        )
    }

    @Test
    fun selectionHelpers_handleToggleAllInvertAndInterval() {
        val visible = listOf("b1", "b2", "b3", "b4")
        assertEquals(setOf("b1"), toggleManageSelection(emptySet(), "b1"))
        assertEquals(visible.toSet(), toggleManageSelectAll(setOf("b1"), visible))
        assertEquals(emptySet<String>(), toggleManageSelectAll(visible.toSet(), visible))
        assertEquals(setOf("b2", "b4"), invertManageSelection(setOf("b1", "b3"), visible))
        assertEquals(setOf("b1", "b2", "b3", "b4"), selectIntervalBetweenChecked(setOf("b1", "b4"), visible))
    }
}
