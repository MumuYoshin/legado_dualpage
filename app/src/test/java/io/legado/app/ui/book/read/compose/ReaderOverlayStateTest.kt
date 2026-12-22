package io.legado.app.ui.book.read.compose

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderOverlayStateTest {

    @Test
    fun computeNextReaderStateOnBack_followsReaderOnionLayerPriority() {
        // 1. Sub-panels take highest priority
        assertEquals(
            ReaderBackAction.DISMISS_TYPOGRAPHY,
            computeNextReaderStateOnBack(ReaderOverlay.Typography, isHudVisible = true),
        )
        assertEquals(
            ReaderBackAction.DISMISS_READ_ALOUD,
            computeNextReaderStateOnBack(ReaderOverlay.ReadAloud, isHudVisible = true),
        )
        assertEquals(
            ReaderBackAction.DISMISS_AUTO_READ,
            computeNextReaderStateOnBack(ReaderOverlay.AutoRead, isHudVisible = true),
        )

        // 2. Navigation overlays next (TOC / Search HUD)
        assertEquals(
            ReaderBackAction.DISMISS_TOC,
            computeNextReaderStateOnBack(ReaderOverlay.Toc, isHudVisible = true),
        )
        assertEquals(
            ReaderBackAction.DISMISS_SEARCH_HUD,
            computeNextReaderStateOnBack(ReaderOverlay.SearchHud, isHudVisible = true),
        )

        // 3. Top/Bottom HUD next (both Compose Hud and legacy Hud)
        assertEquals(
            ReaderBackAction.HIDE_HUD,
            computeNextReaderStateOnBack(ReaderOverlay.Hud, isHudVisible = false),
        )
        assertEquals(
            ReaderBackAction.HIDE_HUD,
            computeNextReaderStateOnBack(ReaderOverlay.None, isHudVisible = true),
        )

        // 4. Pass through to exit Reader when everything is dismissed
        assertEquals(
            ReaderBackAction.PASS_THROUGH,
            computeNextReaderStateOnBack(ReaderOverlay.None, isHudVisible = false),
        )
    }

    @Test
    fun resolveHudPrimaryActions_mirrorsForLeftHandedMode() {
        val rightDefault = resolveHudPrimaryActions(isLeftHanded = false, showMemo = false)
        assertEquals(
            listOf(
                ReaderHudPrimaryAction.TOC,
                ReaderHudPrimaryAction.READ_ALOUD,
                ReaderHudPrimaryAction.TYPOGRAPHY,
                ReaderHudPrimaryAction.SETTINGS,
            ),
            rightDefault,
        )

        val leftDefault = resolveHudPrimaryActions(isLeftHanded = true, showMemo = false)
        assertEquals(rightDefault.asReversed(), leftDefault)

        val rightWithMemo = resolveHudPrimaryActions(isLeftHanded = false, showMemo = true)
        assertEquals(5, rightWithMemo.size)
        assertTrue(ReaderHudPrimaryAction.MEMO in rightWithMemo)
        assertEquals(
            rightWithMemo.asReversed(),
            resolveHudPrimaryActions(isLeftHanded = true, showMemo = true),
        )
    }

    @Test
    fun computeSearchNavigationIndex_clampsAndHandlesEmptyResults() {
        assertEquals(-1, computeSearchNavigationIndex(currentIndex = 0, delta = 1, totalResults = 0))
        assertEquals(0, computeSearchNavigationIndex(currentIndex = -1, delta = 0, totalResults = 5))
        assertEquals(1, computeSearchNavigationIndex(currentIndex = 0, delta = 1, totalResults = 5))
        assertEquals(0, computeSearchNavigationIndex(currentIndex = 0, delta = -1, totalResults = 5))
        assertEquals(4, computeSearchNavigationIndex(currentIndex = 4, delta = 1, totalResults = 5))
        assertEquals(3, computeSearchNavigationIndex(currentIndex = 4, delta = -1, totalResults = 5))
    }

    @Test
    fun coerceAutoReadSpeed_clampsToSafeRange() {
        assertEquals(1, coerceAutoReadSpeed(0))
        assertEquals(1, coerceAutoReadSpeed(-10))
        assertEquals(15, coerceAutoReadSpeed(15))
        assertEquals(120, coerceAutoReadSpeed(300))
    }

    @Test
    fun defaultEyeCareSwatches_areUniqueAndWellFormed() {
        assertTrue(DefaultReaderEyeCareSwatches.size >= 4)
        val ids = DefaultReaderEyeCareSwatches.map { it.id }.toSet()
        assertEquals(DefaultReaderEyeCareSwatches.size, ids.size)
        DefaultReaderEyeCareSwatches.forEach { swatch ->
            assertTrue(swatch.bgHex.startsWith("#"))
            assertTrue(swatch.textHex.startsWith("#"))
        }
    }
}
