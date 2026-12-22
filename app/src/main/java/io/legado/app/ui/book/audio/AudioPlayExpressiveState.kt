package io.legado.app.ui.book.audio

import io.legado.app.model.AudioPlay
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Non-modal Unified Overlay Slot options for the Expressive Audiobook Player (`Tier 5.2`).
 */
enum class AudioPlayerOverlaySlot {
    NONE,
    CHAPTERS,
    TIMER,
    SPEED,
    MORE,
}

data class AudioChapterUiItem(
    val index: Int,
    val title: String,
)

data class AudioPlayExpressiveState(
    val bookTitle: String = "",
    val chapterTitle: String = "",
    val sourceName: String = "",
    val coverUrl: String? = null,
    val coverSourceOrigin: String? = null,
    val chapterIndex: Int = 0,
    val chapterCount: Int = 0,
    val chapters: List<AudioChapterUiItem> = emptyList(),
    val chapterSearchQuery: String = "",
    val isPlaying: Boolean = false,
    val isLoading: Boolean = false,
    val positionMs: Int = 0,
    val durationMs: Int = 0,
    val bufferPositionMs: Int = 0,
    val playSpeed: Float = 1.0f,
    val playMode: AudioPlay.PlayMode = AudioPlay.PlayMode.LIST_END_STOP,
    val timerMinutes: Int = 0,
    val chapterToStop: Int = 0,
    val canAdjustSpeed: Boolean = true,
    val hasLogin: Boolean = false,
    val hasCustomButton: Boolean = false,
    val wakeLockEnabled: Boolean = false,
    val activeOverlay: AudioPlayerOverlaySlot = AudioPlayerOverlaySlot.NONE,
    val isLeftHanded: Boolean = false,
    val amoledPureBlack: Boolean = false,
) {
    val canSkipPrevious: Boolean get() = chapterIndex > 0
    val canSkipNext: Boolean get() = chapterCount > 0 && chapterIndex < chapterCount - 1
    val hasActiveOverlay: Boolean get() = activeOverlay != AudioPlayerOverlaySlot.NONE
}

/**
 * Pure state helpers and onion-layer back navigation logic for the Audiobook Player.
 */
object AudioPlayExpressiveReducer {

    fun toggleOverlay(
        state: AudioPlayExpressiveState,
        slot: AudioPlayerOverlaySlot,
    ): AudioPlayExpressiveState {
        val next = if (state.activeOverlay == slot) AudioPlayerOverlaySlot.NONE else slot
        return state.copy(activeOverlay = next)
    }

    fun dismissTopLayer(state: AudioPlayExpressiveState): AudioPlayExpressiveState = when {
        state.activeOverlay == AudioPlayerOverlaySlot.CHAPTERS && state.chapterSearchQuery.isNotBlank() ->
            state.copy(chapterSearchQuery = "")
        state.activeOverlay != AudioPlayerOverlaySlot.NONE ->
            state.copy(activeOverlay = AudioPlayerOverlaySlot.NONE)
        else -> state
    }

    fun filterChapters(
        chapters: List<AudioChapterUiItem>,
        query: String,
    ): List<AudioChapterUiItem> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return chapters
        return chapters.filter { it.title.contains(trimmed, ignoreCase = true) }
    }

    fun normalizeSpeed(raw: Float): Float {
        val rounded = (raw * 10f).roundToInt() / 10f
        return rounded.coerceIn(0.5f, 3.0f)
    }

    fun formatSpeedLabel(speed: Float): String =
        String.format(Locale.ROOT, "%.1fX", normalizeSpeed(speed))

    fun formatDurationMs(ms: Int): String {
        val totalSeconds = (ms / 1000).coerceAtLeast(0)
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        return if (hours > 0) {
            String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.ROOT, "%02d:%02d", minutes, seconds)
        }
    }
}
