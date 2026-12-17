package io.legado.app.ui.main.explore

import io.legado.app.data.entities.rule.ExploreKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExploreExpressiveStateTest {

    @Test
    fun resolveExploreBackAction_followsOnionLayerPriority() {
        assertEquals(
            ExploreBackAction.DismissOverlay,
            resolveExploreBackAction(
                activeOverlay = ExploreOverlayType.Groups,
                searchQuery = "test",
                selectedGroup = "fiction",
                expandedSourceUrl = "https://example.com",
            ),
        )
        assertEquals(
            ExploreBackAction.ClearSearchOrGroup,
            resolveExploreBackAction(
                activeOverlay = ExploreOverlayType.None,
                searchQuery = "test",
                selectedGroup = null,
                expandedSourceUrl = "https://example.com",
            ),
        )
        assertEquals(
            ExploreBackAction.ClearSearchOrGroup,
            resolveExploreBackAction(
                activeOverlay = ExploreOverlayType.None,
                searchQuery = "",
                selectedGroup = "fiction",
                expandedSourceUrl = "https://example.com",
            ),
        )
        assertEquals(
            ExploreBackAction.CollapseExpanded,
            resolveExploreBackAction(
                activeOverlay = ExploreOverlayType.None,
                searchQuery = "",
                selectedGroup = null,
                expandedSourceUrl = "https://example.com",
            ),
        )
        assertEquals(
            ExploreBackAction.PassThrough,
            resolveExploreBackAction(
                activeOverlay = ExploreOverlayType.None,
                searchQuery = "",
                selectedGroup = null,
                expandedSourceUrl = null,
            ),
        )
    }

    @Test
    fun chunkExploreKindsForRows_separatesHeadersAndChunksButtons() {
        val kinds = listOf(
            ExploreKind(title = "Section A", url = null),
            ExploreKind(title = "Cat 1", url = "/1"),
            ExploreKind(title = "Cat 2", url = "/2"),
            ExploreKind(title = "Cat 3", url = "/3"),
            ExploreKind(title = "Cat 4", url = "/4"),
            ExploreKind(title = "Section B", url = ""),
            ExploreKind(title = "Cat 5", url = "/5"),
        )
        val rows = chunkExploreKindsForRows(kinds, columnsPerRow = 3)
        assertEquals(5, rows.size)
        assertEquals(listOf("Section A"), rows[0].map { it.title })
        assertEquals(listOf("Cat 1", "Cat 2", "Cat 3"), rows[1].map { it.title })
        assertEquals(listOf("Cat 4"), rows[2].map { it.title })
        assertEquals(listOf("Section B"), rows[3].map { it.title })
        assertEquals(listOf("Cat 5"), rows[4].map { it.title })
    }

    @Test
    fun buildExploreDaoQuery_prioritizesGroupOverSearch() {
        assertNull(buildExploreDaoQuery("", null))
        assertEquals("fantasy", buildExploreDaoQuery(" fantasy ", null))
        assertEquals("group:VIP", buildExploreDaoQuery("fantasy", "VIP"))
    }
}
