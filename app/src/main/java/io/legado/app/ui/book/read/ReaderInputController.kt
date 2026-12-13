package io.legado.app.ui.book.read

import io.legado.app.ui.book.read.page.entities.PageDirection
import io.legado.app.ui.book.read.page.entities.PageDirection.NEXT
import io.legado.app.ui.book.read.page.entities.PageDirection.NONE
import io.legado.app.ui.book.read.page.entities.PageDirection.PREV

/** Reader input policy. Events and delayed callbacks run on the same (UI) thread. */
internal class ReaderInputController(
    private val policy: Policy,
    private val turnPage: (PageDirection) -> Unit,
    private val scrollParagraphScreen: (forward: Boolean) -> Unit,
    private val scrollParagraphPixels: (Int) -> Unit,
    private val scrollPagePixels: (Int) -> Unit,
    private val schedule: (Runnable, Long) -> Unit,
    private val cancel: (Runnable) -> Unit,
) {
    enum class Key { VOLUME_UP, VOLUME_DOWN, UP, DOWN, LEFT, RIGHT, SPACE, ENTER, OTHER }

    interface Policy {
        val menuVisible: Boolean
        val paragraphMode: Boolean
        val verticalLayout: Boolean
        val scrollMode: Boolean
        val volumeKeyPage: Boolean
        val volumeKeyPageOnPlay: Boolean
        val playing: Boolean
        val keyPageOnLongPress: Boolean
        val mouseWheelPage: Boolean
        val mouseWheelScrollSpeed: Int
    }

    private enum class Mode { PARAGRAPH, SCROLL, PAGE }

    private val mode: Mode
        get() = when {
            policy.verticalLayout -> Mode.PAGE
            policy.paragraphMode -> Mode.PARAGRAPH
            policy.scrollMode -> Mode.SCROLL
            else -> Mode.PAGE
        }

    private val volumeEnabled
        get() = policy.volumeKeyPage && (policy.volumeKeyPageOnPlay || !policy.playing)

    private val lastPress = mutableMapOf<PageDirection, Long>()
    private var pendingWheel: Runnable? = null

    fun onMenuKey(down: Boolean, canShowMenu: Boolean, show: () -> Unit, enable: () -> Unit): Boolean {
        if (canShowMenu) return false
        if (down) show() else enable()
        return true
    }

    fun onKeyDown(
        key: Key,
        repeatCount: Int,
        eventTime: Long,
        customPrevious: Boolean = false,
        customNext: Boolean = false,
    ): Boolean {
        if (policy.menuVisible) return false
        val direction = when {
            customPrevious -> PREV
            customNext -> NEXT
            else -> when (key) {
                Key.VOLUME_UP -> if (volumeEnabled) PREV else return false
                Key.VOLUME_DOWN -> if (volumeEnabled) NEXT else return false
                Key.UP -> PREV
                Key.DOWN, Key.SPACE, Key.ENTER -> NEXT
                Key.LEFT -> if (policy.verticalLayout) NEXT else PREV
                Key.RIGHT -> if (policy.verticalLayout) PREV else NEXT
                Key.OTHER -> return false
            }
        }
        cancelWheel()
        if (!policy.keyPageOnLongPress) {
            if (repeatCount > 0) return true
            // Leading edge, independently for each direction. Repeats don't extend the window.
            val previous = lastPress.put(direction, eventTime)
            if (previous != null && eventTime - previous in 0L until KEY_WAIT_MS) return true
        }
        if (mode == Mode.PARAGRAPH) scrollParagraphScreen(direction == NEXT) else turnPage(direction)
        return true
    }

    fun onKeyUp(key: Key): Boolean {
        if (key != Key.VOLUME_UP && key != Key.VOLUME_DOWN) return false
        if (!volumeEnabled) return false
        if (mode != Mode.PARAGRAPH) turnPage(NONE)
        return true
    }

    /** Valid scroll events are consumed even when paging is disabled, as in the reader's menu. */
    fun onWheel(axis: Float): Boolean {
        if (!axis.isFinite() || axis == 0f) return false
        cancelWheel()
        if (policy.menuVisible || !policy.mouseWheelPage) return true
        val currentMode = mode
        if (currentMode != Mode.PAGE) {
            val pixels = (axis * (policy.mouseWheelScrollSpeed / 2f)).toInt()
            if (currentMode == Mode.PARAGRAPH) scrollParagraphPixels(-pixels) else scrollPagePixels(pixels)
        } else {
            // A burst produces one trailing page turn. Don't turn a newly opened view or menu.
            val direction = if (axis < 0f) NEXT else PREV
            val task = Runnable {
                pendingWheel = null
                if (!policy.menuVisible && policy.mouseWheelPage && mode == Mode.PAGE) {
                    turnPage(direction)
                }
            }
            pendingWheel = task
            schedule(task, WHEEL_WAIT_MS)
        }
        return true
    }

    private fun cancelWheel() {
        pendingWheel?.let(cancel)
        pendingWheel = null
    }

    fun reset() {
        cancelWheel()
        lastPress.clear()
    }

    private companion object {
        const val KEY_WAIT_MS = 600L
        const val WHEEL_WAIT_MS = 200L
    }
}
