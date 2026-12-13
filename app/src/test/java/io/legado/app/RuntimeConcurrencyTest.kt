package io.legado.app

import com.script.ScriptBindings
import com.script.rhino.RhinoContext
import com.script.rhino.RhinoScriptEngine
import com.script.rhino.rhinoContext
import com.script.rhino.rhinoContextOrNull
import com.script.rhino.runScriptWithContext
import com.script.rhino.suspendContinuation
import io.legado.app.ui.book.read.page.entities.AppendOnlyPageList
import io.legado.app.ui.book.read.page.provider.LayoutPageUpdates
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CyclicBarrier
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class RuntimeConcurrencyTest {

    @Test
    fun scriptContextOverloadsAlwaysUseRhinoContext() = runBlocking {
        val suspendContext = withContext(CoroutineName("suspend-script")) {
            runScriptWithContext {
                rhinoContext.javaClass to rhinoContext.coroutineContext?.get(CoroutineName)?.name
            }
        }
        assertEquals(RhinoContext::class.java, suspendContext.first)
        assertEquals("suspend-script", suspendContext.second)
        assertNull(rhinoContextOrNull)

        val explicitContext = runScriptWithContext(CoroutineName("explicit-script")) {
            rhinoContext.javaClass to rhinoContext.coroutineContext?.get(CoroutineName)?.name
        }
        assertEquals(RhinoContext::class.java, explicitContext.first)
        assertEquals("explicit-script", explicitContext.second)
        assertNull(rhinoContextOrNull)
    }

    @Test
    fun suspendedScriptsCanResumeAcrossDispatcherHandoffs() = runBlocking {
        repeat(50) {
            val bindings = ScriptBindings().apply {
                this["bridge"] = SuspendBridge()
            }
            val result = withContext(Dispatchers.Default) {
                RhinoScriptEngine.evalSuspend("bridge.hop()", bindings)
            }

            assertEquals("resumed", result)
            assertNull(rhinoContextOrNull)
        }
    }

    // TextPage initializes Android drawing resources. Use page numbers with the
    // same storage and notification paths as horizontal and vertical layout.
    @Test
    fun layoutSnapshotsNeverExposeLaterPages() {
        val pages = AppendOnlyPageList<Int>()
        assertNull(pages.snapshot.lastOrNull())
        pages.append(0)
        val first = pages.snapshot
        pages.append(1)
        assertEquals(listOf(0), first)
        assertThrows(IndexOutOfBoundsException::class.java) { first[1] }
        assertEquals(listOf(0, 1), pages.snapshot)
    }

    @Test
    fun layoutPageStorageSupportsConcurrentAppendAndIteration() {
        val pages = AppendOnlyPageList<Int>()
        val readerCount = 4
        val pool = Executors.newFixedThreadPool(readerCount + 1)
        val barrier = CyclicBarrier(readerCount + 1)
        try {
            val readers = List(readerCount) {
                pool.submit {
                    repeat(50) { batch ->
                        val before = pages.snapshot
                        val iterator = before.iterator()
                        barrier.await(5, TimeUnit.SECONDS)
                        val snapshot = pages.snapshot
                        val size = snapshot.size
                        assertTrue(size in batch * 100..(batch + 1) * 100)
                        snapshot.forEachIndexed { index, page -> assertEquals(index, page) }
                        if (size > 0) {
                            assertEquals(size - 1, snapshot.last())
                            assertEquals(size - 1, pages.snapshot.getOrNull(size - 1))
                        }
                        barrier.await(5, TimeUnit.SECONDS)
                        // Force iteration across writes, even if the OS ran the writer first.
                        assertEquals(batch * 100, before.size)
                        assertEquals(size, snapshot.size)
                        var index = 0
                        while (iterator.hasNext()) assertEquals(index++, iterator.next())
                        assertEquals(before.size, index)
                        assertEquals((batch + 1) * 100, pages.snapshot.size)
                    }
                }
            }
            val writer = pool.submit {
                repeat(50) { batch ->
                    barrier.await(5, TimeUnit.SECONDS)
                    repeat(100) { pages.append(batch * 100 + it) }
                    barrier.await(5, TimeUnit.SECONDS)
                }
            }
            (readers + writer).forEach { it.get(15, TimeUnit.SECONDS) }
            assertEquals((0 until 5_000).toList(), pages.snapshot)
        } finally {
            pool.shutdownNow()
        }
    }

    @Test
    fun stalledReaderDoesNotBlockLayoutOrGrowItsBuffer() = runBlocking {
        val pages = AppendOnlyPageList<Int>()
        val updates = LayoutPageUpdates({ pages.snapshot }) { it }
        val producer = launch(Dispatchers.Default) {
            repeat(5_000) {
                pages.append(it)
                updates.publish(it)
            }
            updates.close()
        }
        val notifications = mutableListOf<Int>()
        withTimeout(5_000) {
            producer.join()
            for (page in updates.channel) notifications.add(page)
        }
        assertTrue(notifications.size in 1..64)
        assertEquals(4_999, notifications.last())
        assertEquals(5_000, pages.snapshot.size)
    }

    @Test
    fun slowReaderRecoversEveryPageBeforeCompletionOrFailure() = runBlocking {
        for (failure in listOf(null, IllegalStateException("layout failed"))) {
            val pages = AppendOnlyPageList<Int>()
            val updates = LayoutPageUpdates({ pages.snapshot }) { it }
            repeat(5_000) {
                pages.append(it)
                updates.publish(it)
            }
            updates.close(failure)
            val received = mutableListOf<Int>()
            val error = runCatching {
                withTimeout(5_000) { updates.forEachPage { received.add(it) } }
            }.exceptionOrNull()
            if (failure == null) {
                assertNull(error)
            } else {
                assertTrue(error is IllegalStateException)
                assertEquals(failure.message, error?.message)
            }
            assertEquals((0 until 5_000).toList(), received)
        }
    }

    @Test
    fun earlyReaderExitCancelsFurtherPublicationWithoutDeadlock() = runBlocking {
        val pages = AppendOnlyPageList<Int>()
        val updates = LayoutPageUpdates({ pages.snapshot }) { it }
        val readerExited = CompletableDeferred<Unit>()
        val producer = launch(Dispatchers.Default) {
            pages.append(0)
            updates.publish(0)
            readerExited.await()
            pages.append(1)
            updates.publish(1)
        }
        withTimeout(5_000) {
            val error = runCatching {
                updates.forEachPage { throw CancellationException("reader stopped") }
            }.exceptionOrNull()
            assertTrue(error is CancellationException)
            readerExited.complete(Unit)
            producer.join()
            assertTrue(producer.isCancelled)
            assertTrue(updates.channel.tryReceive().isClosed)
        }
    }

    @Test
    fun cancellingFullBufferStopsEvenASuspendedProducer() = runBlocking {
        val pages = AppendOnlyPageList<Int>()
        val updates = LayoutPageUpdates({ pages.snapshot }) { it }
        val full = CompletableDeferred<Unit>()
        val producer = launch(Dispatchers.Default) {
            repeat(100) {
                pages.append(it)
                updates.publish(it)
            }
            full.complete(Unit)
            awaitCancellation()
        }
        updates.onCancelled { producer.cancel() }
        withTimeout(5_000) {
            full.await()
            updates.channel.cancel()
            producer.join()
            assertTrue(producer.isCancelled)
            assertTrue(updates.channel.tryReceive().isClosed)
        }
    }

    class SuspendBridge {
        fun hop(): String = suspendContinuation {
            repeat(4) {
                withContext(Dispatchers.IO) {
                    yield()
                }
                withContext(Dispatchers.Default) {
                    yield()
                }
            }
            "resumed"
        }
    }
}
