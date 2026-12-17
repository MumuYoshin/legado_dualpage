package io.legado.app.ui.book.cache

import org.junit.Assert.assertEquals
import org.junit.Test

class CacheExpressiveStateTest {

    @Test
    fun computeCacheProgress_handlesLocalZeroAndClamping() {
        assertEquals(1f, computeCacheProgress(0, 0, isLocal = true), 0.001f)
        assertEquals(0f, computeCacheProgress(0, 0, isLocal = false), 0.001f)
        assertEquals(0.5f, computeCacheProgress(50, 100, isLocal = false), 0.001f)
        assertEquals(1f, computeCacheProgress(150, 100, isLocal = false), 0.001f)
    }

    @Test
    fun resolveCacheBackAction_followsOnionLayerPriority() {
        assertEquals(
            CacheBackAction.DismissOverlay,
            resolveCacheBackAction(CacheOverlayType.Groups, selectedCount = 3),
        )
        assertEquals(
            CacheBackAction.ClearSelection,
            resolveCacheBackAction(CacheOverlayType.None, selectedCount = 2),
        )
        assertEquals(
            CacheBackAction.Exit,
            resolveCacheBackAction(CacheOverlayType.None, selectedCount = 0),
        )
    }

    @Test
    fun selectionHelpers_toggleSingleAndAll() {
        val afterAdd = toggleCacheSelection(emptySet(), "u1")
        assertEquals(setOf("u1"), afterAdd)
        assertEquals(emptySet<String>(), toggleCacheSelection(afterAdd, "u1"))

        val all = listOf("u1", "u2", "u3")
        val selectedAll = toggleSelectAllCache(setOf("u1"), all)
        assertEquals(setOf("u1", "u2", "u3"), selectedAll)
        assertEquals(emptySet<String>(), toggleSelectAllCache(selectedAll, all))
    }
}
