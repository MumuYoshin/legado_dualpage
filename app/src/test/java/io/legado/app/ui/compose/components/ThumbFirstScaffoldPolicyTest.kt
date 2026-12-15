package io.legado.app.ui.compose.components

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

class ThumbFirstScaffoldPolicyTest {

    @Test
    fun computeBottomHubHeightDp_clampsToErgonomicBounds() {
        assertEquals(56f, computeBottomHubHeightDp(600), 0.001f)
        assertEquals(60f, computeBottomHubHeightDp(750), 0.001f)
        assertEquals(64f, computeBottomHubHeightDp(900), 0.001f)
        assertEquals(64f, computeBottomHubHeightDp(1200), 0.001f)
    }

    @Test
    fun resolveHandednessOrder_mirrorsOnlyWhenLeftHanded() {
        val items = listOf("settings", "explore", "bookshelf", "search")

        assertEquals(items, resolveHandednessOrder(isLeftHanded = false, items = items))
        assertEquals(
            listOf("search", "bookshelf", "explore", "settings"),
            resolveHandednessOrder(isLeftHanded = true, items = items),
        )
    }

    @Test
    fun expressiveMaxOverlayWidth_matchesDualPageSpec() {
        assertEquals(560.dp, ExpressiveMaxOverlayWidth)
    }
}
