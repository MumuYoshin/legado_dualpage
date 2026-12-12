package io.legado.app.ui.compose.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SteplessOverlaySheetDragTest {

    private val minHeightDp = 112f
    private val maxHeightDp = 560f

    @Test
    fun slowDownwardDrag_accumulatesSmallStepsAtMinimum() {
        var state = SheetDragState(minHeightDp + 20f).dragBy(20f)
        assertEquals(SheetDragState(minHeightDp), state)

        repeat(10) { state = state.dragBy(4f) }

        assertEquals(SheetDragState(minHeightDp, overDragDownDp = 40f), state)
        assertTrue(state.shouldDismiss())
    }

    @Test
    fun dragAcrossMinimum_countsOnlyExcessAndDismissesAtThreshold() {
        val state = SheetDragState(minHeightDp + 10f).dragBy(41f)

        assertEquals(SheetDragState(minHeightDp, overDragDownDp = 31f), state)
        assertFalse(state.shouldDismiss())
        assertTrue(state.dragBy(1f).shouldDismiss())
    }

    @Test
    fun upwardDrag_cancelsOverdragBeforeIncreasingHeight() {
        val overDragged = SheetDragState(minHeightDp).dragBy(40f)
        val partiallyReversed = overDragged.dragBy(-16f)
        assertEquals(SheetDragState(minHeightDp, overDragDownDp = 24f), partiallyReversed)

        val raised = partiallyReversed.dragBy(-34f)
        assertEquals(SheetDragState(minHeightDp + 10f), raised)
        assertFalse(raised.shouldDismiss())
        assertEquals(SheetDragState(maxHeightDp), raised.dragBy(-600f))
    }

    @Test
    fun fling_requiresDownwardVelocityAndProximityToMinimum() {
        val nearMinimum = SheetDragState(minHeightDp + 12f)

        assertFalse(SheetDragState(minHeightDp + 13f).shouldDismiss(1500f))
        assertFalse(nearMinimum.shouldDismiss(-1500f))
        assertFalse(nearMinimum.shouldDismiss(899f))
        assertTrue(nearMinimum.shouldDismiss(900f))
    }

    @Test
    fun dismissalDisabled_doesNotAccumulateOverdragOrDismiss() {
        var state = SheetDragState(minHeightDp + 8f)
        repeat(12) { state = state.dragBy(4f, canDismiss = false) }

        assertEquals(SheetDragState(minHeightDp), state)
        assertFalse(state.shouldDismiss())
    }

    private fun SheetDragState.dragBy(amountDp: Float, canDismiss: Boolean = true) =
        reduceSheetVerticalDrag(this, amountDp, minHeightDp, maxHeightDp, canDismiss)

    private fun SheetDragState.shouldDismiss(velocityDownDpPerSec: Float = 0f) =
        shouldDismissSheetOnDragEnd(this, velocityDownDpPerSec, minHeightDp = minHeightDp)
}
