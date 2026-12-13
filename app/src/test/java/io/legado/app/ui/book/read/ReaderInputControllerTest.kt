package io.legado.app.ui.book.read

import io.legado.app.ui.book.read.ReaderInputController.Key
import io.legado.app.ui.book.read.page.entities.PageDirection
import io.legado.app.ui.book.read.page.entities.PageDirection.NEXT
import io.legado.app.ui.book.read.page.entities.PageDirection.NONE
import io.legado.app.ui.book.read.page.entities.PageDirection.PREV
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderInputControllerTest {
    private val policy = object : ReaderInputController.Policy {
        override var menuVisible = false
        override var paragraphMode = false
        override var verticalLayout = false
        override var scrollMode = false
        override var volumeKeyPage = true
        override var volumeKeyPageOnPlay = false
        override var playing = false
        override var keyPageOnLongPress = false
        override var mouseWheelPage = true
        override var mouseWheelScrollSpeed = 101
    }
    private val pages = mutableListOf<PageDirection>()
    private val screens = mutableListOf<Boolean>()
    private val paragraphPixels = mutableListOf<Int>()
    private val pagePixels = mutableListOf<Int>()
    private var pending: Runnable? = null
    private val input = ReaderInputController(
        policy = policy,
        turnPage = { pages.add(it) },
        scrollParagraphScreen = { screens.add(it) },
        scrollParagraphPixels = { paragraphPixels.add(it) },
        scrollPagePixels = { pagePixels.add(it) },
        schedule = { task, delay ->
            assertNull(pending)
            assertEquals(200L, delay)
            pending = task
        },
        cancel = { task ->
            assertSame(pending, task)
            pending = null
        },
    )

    private fun press(key: Key, at: Long = 0, repeat: Int = 0) =
        input.onKeyDown(key, repeat, at)

    private fun finishWheel() {
        val task = checkNotNull(pending)
        pending = null
        task.run()
    }

    @Test
    fun `menu key opens on down and releases to system after up`() {
        var enabled = false
        var shown = 0
        fun menu(down: Boolean) = input.onMenuKey(down, enabled, { shown++ }, { enabled = true })
        assertTrue(menu(down = true))
        assertFalse(enabled)
        assertTrue(menu(down = false))
        assertTrue(enabled)
        assertFalse(menu(down = true))
        assertEquals(1, shown)
    }

    @Test
    fun `arrows mirror only the horizontal axis for vertical text`() {
        policy.keyPageOnLongPress = true
        for (vertical in listOf(false, true)) {
            policy.verticalLayout = vertical
            listOf(Key.UP, Key.DOWN, Key.LEFT, Key.RIGHT, Key.SPACE, Key.ENTER).forEach {
                assertTrue(press(it))
                assertFalse(input.onKeyUp(it))
            }
        }
        assertEquals(
            listOf(PREV, NEXT, PREV, NEXT, NEXT, NEXT, PREV, NEXT, NEXT, PREV, NEXT, NEXT),
            pages,
        )
    }

    @Test
    fun `menu wins over custom binding and previous wins over next and default`() {
        policy.menuVisible = true
        assertFalse(input.onKeyDown(Key.SPACE, 0, 0, customPrevious = true, customNext = true))
        policy.menuVisible = false
        assertFalse(press(Key.OTHER))
        assertTrue(input.onKeyDown(Key.SPACE, 0, 0, customPrevious = true, customNext = true))
        policy.volumeKeyPage = false
        assertTrue(input.onKeyDown(Key.VOLUME_UP, 0, 0, customPrevious = false, customNext = true))
        assertEquals(listOf(PREV, NEXT), pages)
    }

    @Test
    fun `volume keys stay with audio unless enabled during playback`() {
        policy.volumeKeyPage = false
        assertFalse(press(Key.VOLUME_UP))
        assertFalse(input.onKeyUp(Key.VOLUME_UP))
        policy.volumeKeyPage = true
        policy.playing = true
        assertFalse(press(Key.VOLUME_DOWN))
        assertFalse(input.onKeyUp(Key.VOLUME_DOWN))
        policy.volumeKeyPageOnPlay = true
        assertTrue(press(Key.VOLUME_UP))
        assertTrue(input.onKeyUp(Key.VOLUME_UP))
        assertTrue(press(Key.VOLUME_DOWN))
        assertTrue(input.onKeyUp(Key.VOLUME_DOWN))
        assertEquals(listOf(PREV, NONE, NEXT, NONE), pages)
    }

    @Test
    fun `leading debounce is per direction and repeats do not extend it`() {
        assertTrue(press(Key.SPACE))
        assertTrue(press(Key.DOWN, at = 599))
        assertTrue(press(Key.UP, at = 600))
        assertTrue(press(Key.DOWN, at = 900, repeat = 1))
        assertTrue(press(Key.ENTER, at = 1199))
        assertEquals(listOf(NEXT, PREV, NEXT), pages)
        policy.keyPageOnLongPress = true
        assertTrue(press(Key.DOWN, at = 1200, repeat = 2))
        assertEquals(listOf(NEXT, PREV, NEXT, NEXT), pages)
    }

    @Test
    fun `paragraph consumes screens and wheel before scroll delegate and ignores volume release`() {
        policy.paragraphMode = true
        policy.scrollMode = true
        assertTrue(press(Key.VOLUME_DOWN))
        assertTrue(input.onKeyUp(Key.VOLUME_DOWN))
        assertTrue(press(Key.UP))
        assertTrue(input.onWheel(-1.5f))
        assertEquals(listOf(true, false), screens)
        assertEquals(listOf(75), paragraphPixels)
        assertTrue(pages.isEmpty())
        assertTrue(pagePixels.isEmpty())
        policy.paragraphMode = false
        assertTrue(input.onWheel(-1.5f))
        assertEquals(listOf(-75), pagePixels)
        assertNull(pending)
    }

    @Test
    fun `vertical text excludes paragraph input even with paragraph preference set`() {
        policy.paragraphMode = true
        policy.scrollMode = true
        policy.verticalLayout = true
        assertTrue(press(Key.LEFT))
        assertTrue(input.onWheel(1f))
        finishWheel()
        assertEquals(listOf(NEXT, PREV), pages)
        assertTrue(screens.isEmpty())
        assertTrue(paragraphPixels.isEmpty())
    }

    @Test
    fun `invalid wheel deltas fall through and valid blocked events are consumed`() {
        for (axis in listOf(0f, Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY)) {
            assertFalse(input.onWheel(axis))
        }
        policy.menuVisible = true
        assertTrue(input.onWheel(1f))
        policy.menuVisible = false
        policy.mouseWheelPage = false
        assertTrue(input.onWheel(-1f))
        assertNull(pending)
        assertTrue(pages.isEmpty())
    }

    @Test
    fun `wheel burst uses last direction and cannot race a key or new view`() {
        input.onWheel(1f)
        input.onWheel(-2f)
        assertTrue(pages.isEmpty())
        finishWheel()
        assertEquals(listOf(NEXT), pages)
        input.onWheel(-1f)
        assertTrue(press(Key.LEFT))
        assertNull(pending)
        input.onWheel(1f)
        policy.paragraphMode = true
        finishWheel()
        policy.paragraphMode = false
        input.onWheel(1f)
        input.reset()
        assertNull(pending)
        assertEquals(listOf(NEXT, PREV), pages)
        assertTrue(screens.isEmpty())
    }
}
