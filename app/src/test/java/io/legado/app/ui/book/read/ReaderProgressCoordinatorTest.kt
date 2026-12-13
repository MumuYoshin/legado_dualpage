package io.legado.app.ui.book.read

import io.legado.app.ui.book.read.ReaderProgressCoordinator.BackupJob
import io.legado.app.ui.book.read.ReaderProgressCoordinator.SyncAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderProgressCoordinatorTest {
    private data class Position(val chapter: Int, val offset: Int)

    private val original = Position(2, 98)
    private var current = original
    private var saved: Position? = null
    private val prompts = mutableListOf<(Boolean) -> Unit>()
    private val opened = mutableListOf<Int>()
    private val loaded = mutableListOf<() -> Unit>()
    private val syncs = mutableListOf<SyncAction>()
    private val ticks = mutableListOf<Pair<Runnable, Long>>()
    private val rendered = mutableListOf<Position>()
    private val progress = ReaderProgressCoordinator(
        savedProgress = { saved },
        saveProgress = { saved = current },
        restoreProgress = {
            current = checkNotNull(saved)
            saved = null
        },
        discardProgress = { saved = null },
        confirmRestore = { prompts.add(it) },
        openChapter = { index, success ->
            opened.add(index)
            current = Position(index, 0)
            if (success != null) loaded.add(success)
        },
        sync = { syncs.add(it) },
        schedule = { task, delay -> ticks.add(task to delay) },
        refreshSeekBar = { rendered.add(current) },
    )

    @Test
    fun `repeated chapter jumps keep first position and remember confirmation`() {
        assertFalse(progress.restoreIfNeeded())
        progress.skipToChapter(5)
        progress.skipToChapter(9)
        assertEquals(original, saved)
        assertEquals(listOf(5, 9), opened)
        assertTrue(progress.restoreIfNeeded())
        assertTrue(progress.restoreIfNeeded())
        assertEquals(Position(9, 0), current)
        prompts.single()(true)
        assertEquals(original, current)
        assertNull(saved)
        assertFalse(progress.restoreIfNeeded())

        current = Position(3, 52)
        progress.skipToChapter(1)
        assertTrue(progress.restoreIfNeeded())
        assertEquals(Position(3, 52), current)
        assertEquals(1, prompts.size)
    }

    @Test
    fun `negative or cancelled confirmation clears the snapshot and lets back through`() {
        progress.skipToChapter(7)
        assertTrue(progress.restoreIfNeeded())
        prompts.single()(false)
        assertNull(saved)
        assertEquals(Position(7, 0), current)
        assertFalse(progress.restoreIfNeeded())
        progress.skipToChapter(8)
        assertNull(saved)
        assertFalse(progress.restoreIfNeeded())
        assertEquals(1, prompts.size)

        progress.onReaderStart()
        progress.skipToChapter(4)
        assertTrue(progress.restoreIfNeeded())
        assertEquals(2, prompts.size)
    }

    @Test
    fun `startup snapshot is honored but an old dialog cannot restore a new snapshot`() {
        saved = original
        assertTrue(progress.restoreIfNeeded())
        progress.onReaderStart()
        saved = original.copy()
        current = Position(4, 5)
        assertTrue(progress.restoreIfNeeded())
        prompts.first()(true)
        assertEquals(Position(4, 5), current)
        prompts.last()(true)
        assertEquals(original, current)
        assertNull(saved)
    }

    @Test
    fun `same chapter is ready immediately and only latest cross chapter callback wins`() {
        val ready = mutableListOf<Long>()
        progress.jumpToSearch(2, 2) { ready.add(it) }
        assertTrue(opened.isEmpty())
        val first = ready.single()
        assertTrue(progress.isCurrentSearch(first))
        current = Position(2, 125)
        progress.jumpToSearch(2, 4) { ready.add(it) }
        progress.jumpToSearch(4, 6) { ready.add(it) }
        assertFalse(progress.isCurrentSearch(first))
        assertEquals(listOf(4, 6), opened)
        loaded[0]()
        assertEquals(1, ready.size)
        loaded[1]()
        assertEquals(2, ready.size)
        assertTrue(progress.isCurrentSearch(ready.last()))
        assertEquals(original, saved)
        progress.jumpToSearch(6, 8) { ready.add(it) }
        progress.cancelSearch()
        loaded.last()()
        assertEquals(2, ready.size)
        assertTrue(progress.restoreIfNeeded())
        prompts.single()(true)
        assertEquals(original, current)
    }

    @Test
    fun `network sync skips initial registration disabled offline and unshelved readers`() {
        progress.onReaderStart()
        progress.onResume()
        progress.onNetworkChanged(syncPlus = true, available = { true }, inBookshelf = true)
        progress.onPause(debug = true, syncPlus = true, inBookshelf = true)
        progress.onNetworkChanged(syncPlus = true, available = { true }, inBookshelf = true)
        progress.onResume()
        progress.onPause(debug = false, syncPlus = true, inBookshelf = false)
        progress.onResume()
        progress.onNetworkChanged(syncPlus = false, available = { error("sync disabled") }, inBookshelf = true)
        progress.onNetworkChanged(syncPlus = true, available = { false }, inBookshelf = true)
        progress.onNetworkChanged(syncPlus = true, available = { true }, inBookshelf = false)
        assertTrue(syncs.isEmpty())
        progress.onNetworkChanged(syncPlus = true, available = { true }, inBookshelf = true)
        progress.onPause(debug = false, syncPlus = true, inBookshelf = true)
        progress.onResume()
        progress.onPause(debug = false, syncPlus = false, inBookshelf = true)
        assertEquals(listOf(SyncAction.CHECK_FOR_NEWER, SyncAction.SYNC, SyncAction.UPLOAD), syncs)
    }

    @Test
    fun `layout coalesces and reads latest position at most every 200 ms`() {
        assertEquals(4, progress.seekPosition("page", page = { 4 }, chapter = 8))
        assertEquals(8, progress.seekPosition("chapter", page = { error("no layout") }, chapter = 8))
        assertEquals(8, progress.seekPosition(null, page = { 4 }, chapter = 8))
        repeat(100) { progress.onLayoutPageCompleted() }
        tick(0)
        assertEquals(listOf(original), rendered)
        repeat(100) { progress.onLayoutPageCompleted() }
        current = Position(6, 120)
        tick(200)
        assertEquals(listOf(original, current), rendered)
        tick(200)
        assertTrue(ticks.isEmpty())
        assertEquals(2, rendered.size)
        progress.onLayoutPageCompleted()
        tick(0)
        assertEquals(3, rendered.size)
    }

    @Test
    fun `page changes replace idle backup and pause cancels it`() {
        var scheduled = 0
        var cancelled = 0
        fun startBackup(delay: Long): BackupJob {
            assertEquals(300_000L, delay)
            scheduled++
            return BackupJob { cancelled++ }
        }
        progress.onResume()
        progress.onPageChanged(::startBackup)
        progress.onPageChanged(::startBackup)
        assertEquals(1, cancelled)
        progress.onPause(debug = true, syncPlus = false, inBookshelf = true)
        progress.onPageChanged(::startBackup)
        assertEquals(2, scheduled)
        assertEquals(2, cancelled)
    }

    @Test
    fun `dispose invalidates pending dialog search and layout callbacks`() {
        progress.jumpToSearch(2, 4) { error("reader has closed") }
        progress.restoreIfNeeded()
        progress.onLayoutPageCompleted()
        progress.dispose()
        prompts.single()(true)
        loaded.single()()
        tick(0)
        progress.onLayoutPageCompleted()
        assertTrue(ticks.isEmpty())
        assertTrue(rendered.isEmpty())
        assertEquals(original, saved)
    }

    private fun tick(delay: Long) {
        val (task, wait) = ticks.single()
        ticks.clear()
        assertEquals(delay, wait)
        task.run()
    }
}
