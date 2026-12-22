package io.legado.app.ui.book.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioPlayExpressiveStateTest {

    @Test
    fun `dismissTopLayer clears chapter search query before closing chapters sheet`() {
        var state = AudioPlayExpressiveState(
            activeOverlay = AudioPlayerOverlaySlot.CHAPTERS,
            chapterSearchQuery = "第100章",
        )
        state = AudioPlayExpressiveReducer.dismissTopLayer(state)
        assertEquals(AudioPlayerOverlaySlot.CHAPTERS, state.activeOverlay)
        assertEquals("", state.chapterSearchQuery)

        state = AudioPlayExpressiveReducer.dismissTopLayer(state)
        assertEquals(AudioPlayerOverlaySlot.NONE, state.activeOverlay)
        assertFalse(state.hasActiveOverlay)
    }

    @Test
    fun `filterChapters matches case-insensitively and returns all on blank`() {
        val chapters = listOf(
            AudioChapterUiItem(0, "Chapter 1: Intro"),
            AudioChapterUiItem(1, "Chapter 2: Journey"),
            AudioChapterUiItem(2, "番外篇"),
        )
        assertEquals(3, AudioPlayExpressiveReducer.filterChapters(chapters, "  ").size)
        assertEquals(
            listOf(AudioChapterUiItem(1, "Chapter 2: Journey")),
            AudioPlayExpressiveReducer.filterChapters(chapters, "journey"),
        )
    }

    @Test
    fun `speed normalization and duration formatting handle edge cases`() {
        assertEquals(0.5f, AudioPlayExpressiveReducer.normalizeSpeed(0.1f), 0.001f)
        assertEquals(3.0f, AudioPlayExpressiveReducer.normalizeSpeed(5.0f), 0.001f)
        assertEquals("1.5X", AudioPlayExpressiveReducer.formatSpeedLabel(1.52f))

        assertEquals("00:00", AudioPlayExpressiveReducer.formatDurationMs(-100))
        assertEquals("02:05", AudioPlayExpressiveReducer.formatDurationMs(125_000))
        assertEquals("1:01:01", AudioPlayExpressiveReducer.formatDurationMs(3_661_000))
    }

    @Test
    fun `skip previous and next flags honor chapter boundaries`() {
        val first = AudioPlayExpressiveState(chapterIndex = 0, chapterCount = 5)
        assertFalse(first.canSkipPrevious)
        assertTrue(first.canSkipNext)

        val last = AudioPlayExpressiveState(chapterIndex = 4, chapterCount = 5)
        assertTrue(last.canSkipPrevious)
        assertFalse(last.canSkipNext)
    }
}
