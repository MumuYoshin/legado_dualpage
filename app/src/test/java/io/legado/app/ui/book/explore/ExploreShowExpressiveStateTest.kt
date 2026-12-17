package io.legado.app.ui.book.explore

import org.junit.Assert.assertEquals
import org.junit.Test

class ExploreShowExpressiveStateTest {

    @Test
    fun resolveExploreShowBackAction_dismissesOverlayBeforeExit() {
        assertEquals(
            ExploreShowBackAction.DismissOverlay,
            resolveExploreShowBackAction(ExploreShowOverlayType.Categories),
        )
        assertEquals(
            ExploreShowBackAction.DismissOverlay,
            resolveExploreShowBackAction(ExploreShowOverlayType.Options),
        )
        assertEquals(
            ExploreShowBackAction.Exit,
            resolveExploreShowBackAction(ExploreShowOverlayType.None),
        )
    }
}
