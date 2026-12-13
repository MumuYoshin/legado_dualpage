package io.legado.app.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class ReadBookPrefetchStateTest {
    @Test
    fun `concurrent writers count every failure and readers can iterate snapshots`() {
        val state = PrefetchState()
        val session = requireNotNull(state.reset("A"))
        val workers = 8
        val iterations = 3000
        parallel(workers) { worker ->
            repeat(iterations) { i ->
                state.recordFailure(session, 0)
                state.markDownloaded(session, worker * iterations + i + 1)
                if (i % 250 == 0) {
                    assertTrue(state.downloadedSnapshot().all { it > 0 })
                    assertTrue(state.failureSnapshot().all { it.key == 0 && it.value > 0 })
                }
            }
        }
        assertEquals(workers * iterations, state.downloadedSnapshot().size)
        assertEquals(mapOf(0 to workers * iterations), state.failureSnapshot())
        assertFalse(state.shouldPrefetch(session, 0))
        val failures = state.failureSnapshot()
        state.markDownloaded(session, 0)
        assertEquals(workers * iterations, failures.getValue(0))
        assertTrue(state.failureSnapshot().isEmpty())
        assertFalse(state.shouldPrefetch(session, 0))
    }

    @Test
    fun `a stale result cannot affect a reopened URL or release a newer load`() {
        val state = PrefetchState()
        val first = requireNotNull(state.reset("A"))
        assertTrue(state.startLoading(first, 1))
        state.markDownloaded(first, 2)
        state.recordFailure(first, 3)
        val other = requireNotNull(state.reset("B"))
        assertTrue(state.downloadedSnapshot().isEmpty())
        assertTrue(state.failureSnapshot().isEmpty())
        assertNull(state.sessionFor("A"))
        val current = requireNotNull(state.reset("A"))
        assertTrue(first.sessionId < other.sessionId && other.sessionId < current.sessionId)
        assertSame(current, state.sessionFor("A"))
        assertTrue(state.startLoading(current, 1))
        state.markDownloaded(current, 1)
        state.recordFailure(current, 2)
        for (stale in listOf(first, other)) {
            assertFalse(state.isCurrent(stale))
            assertFalse(state.shouldPrefetch(stale, 4))
            assertFalse(state.startLoading(stale, 4))
            state.markDownloaded(stale, 2)
            state.recordFailure(stale, 3)
            state.finishLoading(stale, 1)
            state.invalidate(stale, 1)
        }
        assertFalse(state.startLoading(current, 1))
        assertEquals(setOf(1), state.downloadedSnapshot())
        assertEquals(mapOf(2 to 1), state.failureSnapshot())
        state.reset(null)
        assertFalse(state.isCurrent(current))
        assertNull(state.sessionFor("A"))
    }

    @Test
    fun `reset while writers are active rejects late successes and failures even for the same URL`() {
        val state = PrefetchState()
        var session = requireNotNull(state.reset("A"))
        val initial = session
        val resetDone = CountDownLatch(1)
        parallel(8) { worker ->
            if (worker == 0) {
                repeat(500) {
                    session = requireNotNull(state.reset(if (it % 2 == 0) "B" else "A"))
                    state.markDownloaded(session, 1)
                    state.recordFailure(session, 2)
                }
                resetDone.countDown()
            } else {
                repeat(2000) {
                    state.markDownloaded(initial, 2)
                    state.recordFailure(initial, 1)
                    state.downloadedSnapshot().forEach { index -> state.shouldPrefetch(initial, index) }
                }
                assertTrue(resetDone.await(10, TimeUnit.SECONDS))
                state.markDownloaded(initial, 2)
                state.recordFailure(initial, 1)
            }
        }
        assertSame(session, state.sessionFor("A"))
        assertEquals(setOf(1), state.downloadedSnapshot())
        assertEquals(mapOf(2 to 1), state.failureSnapshot())
    }

    @Test
    fun `shared download keeps the producer session when a reopened reader joins`() {
        val prefetch = PrefetchState()
        val downloads = ChapterDownloadState()
        val first = requireNotNull(prefetch.reset("A"))
        val owner = downloads.claimRead(7).first
        val second = requireNotNull(prefetch.reset("A"))
        val (joined, isOwner) = downloads.claimRead(7)
        assertFalse(isOwner)
        assertTrue(downloads.finish(owner, Result.failure(IllegalStateException("offline")), session = first))
        assertTrue(joined.result.isCompleted)
        assertSame(first, joined.resultSession)
        assertFalse(downloads.finish(owner, session = second))
        prefetch.recordFailure(requireNotNull(joined.resultSession), 7)
        assertTrue(prefetch.failureSnapshot().isEmpty())
        val fresh = downloads.claimRead(7).first
        assertTrue(downloads.finish(fresh, Result.success("new"), session = second))
        assertSame(second, fresh.resultSession)
    }

    @Test
    fun `retry threshold and targeted invalidation are scoped to a chapter`() {
        val state = PrefetchState()
        val session = requireNotNull(state.reset("A"))
        repeat(3) {
            assertTrue(state.shouldPrefetch(session, 3))
            state.recordFailure(session, 3)
        }
        assertFalse(state.shouldPrefetch(session, 3))
        state.markDownloaded(session, 4)
        val downloaded = state.downloadedSnapshot()
        state.invalidate(session, 3)
        assertTrue(state.shouldPrefetch(session, 3))
        assertFalse(state.shouldPrefetch(session, 4))
        state.invalidate(session, 4)
        assertTrue(state.shouldPrefetch(session, 4))
        assertEquals(setOf(4), downloaded)
    }

    private fun parallel(workers: Int, action: (Int) -> Unit) {
        val pool = Executors.newFixedThreadPool(workers)
        val start = CountDownLatch(1)
        try {
            val tasks = List(workers) { worker ->
                pool.submit {
                    start.await()
                    action(worker)
                }
            }
            start.countDown()
            // Future.get propagates exceptions and assertions from every worker to JUnit.
            tasks.forEach { it.get(20, TimeUnit.SECONDS) }
        } finally {
            pool.shutdownNow()
        }
    }
}
