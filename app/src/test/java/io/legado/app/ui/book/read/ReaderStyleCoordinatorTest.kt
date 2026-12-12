package io.legado.app.ui.book.read

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderStyleCoordinatorTest {

    @Test
    fun sliderPlansReloadAfterUpdatingStyleOrLayout() {
        assertEquals(listOf(8, 5), ReaderStyleCoordinator.planTypographyUpdateCodes())
        assertEquals(listOf(2, 10, 5), ReaderStyleCoordinator.planPaddingUpdateCodes())
        assertEquals(listOf(2, 8, 10, 5), ReaderStyleCoordinator.planTypographyAndPaddingUpdateCodes())
    }

    @Test
    fun verticalLayoutToggleUpdatesPageAnimationBeforeReload() {
        assertEquals(listOf(2, 8, 10, 13, 5), ReaderStyleCoordinator.planVerticalLayoutToggleCodes())
    }

    @Test
    fun presetUpdatesPageAnimationOnceWhenAnimationOrOrientationChanges() {
        val expected = listOf(1, 2, 8, 10, 13, 5)
        assertEquals(expected, ReaderStyleCoordinator.planStylePresetSelectCodes(1, 2, false, false))
        assertEquals(expected, ReaderStyleCoordinator.planStylePresetSelectCodes(1, 1, false, true))
        assertEquals(expected, ReaderStyleCoordinator.planStylePresetSelectCodes(2, 1, true, false))
    }

    @Test
    fun presetSkipsPageAnimationWhenAnimationAndOrientationAreUnchanged() {
        assertEquals(
            listOf(1, 2, 8, 10, 5),
            ReaderStyleCoordinator.planStylePresetSelectCodes(2, 2, true, true),
        )
    }

    @Test
    fun valueChangesIgnoreEqualRoundedValues() {
        assertFalse(ReaderStyleCoordinator.shouldDispatchValueChange(20, 20))
        assertFalse(ReaderStyleCoordinator.shouldDispatchValueChange(0.15f, 3 / 20f))
        assertFalse(ReaderStyleCoordinator.shouldDispatchValueChange(null, null))
        assertTrue(ReaderStyleCoordinator.shouldDispatchValueChange(20, 21))
        assertTrue(ReaderStyleCoordinator.shouldDispatchValueChange(0.15f, 0.2f))
        assertTrue(ReaderStyleCoordinator.shouldDispatchValueChange(null, 0))
    }
}
