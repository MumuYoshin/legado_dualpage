package io.legado.app.help.coroutine

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import io.legado.app.utils.TimeoutCancellationException as AsyncTimeoutCancellationException

class CoroutineLifecycleTest {

    // Unconfined runs inline until the first suspension, including completion for fast blocks.
    private fun <T> task(
        start: CoroutineStart = CoroutineStart.DEFAULT,
        scope: CoroutineScope = CoroutineScope(Dispatchers.Unconfined),
        semaphore: Semaphore? = null,
        block: suspend CoroutineScope.() -> T
    ) = Coroutine.async(
        scope = scope,
        context = Dispatchers.Unconfined,
        start = start,
        executeContext = Dispatchers.Unconfined + CoroutineName("execute"),
        semaphore = semaphore,
        block = block
    )

    @Test
    fun `completed success including null is replayed once in callback contexts`() {
        val events = mutableListOf<String>()
        val task = task<String?> { null }
        assertTrue(task.isCompleted)

        task.onSuccess(CoroutineName("success")) {
            events += "${coroutineContext[CoroutineName]?.name}:$it"
        }.onError { events += "error" }
            .onFinally { events += "${coroutineContext[CoroutineName]?.name}:finally" }
            .onCancel { events += "cancel" }
        task.cancel()
        task.cancel()

        assertEquals(listOf("success:null", "execute:finally"), events)
        assertFalse(task.isCancelled)
    }

    @Test
    fun `completed failure is replayed once before finally`() {
        val events = mutableListOf<String>()
        val task = task<Int> { throw IllegalStateException("failed") }
        assertTrue(task.isCompleted)

        task.onSuccess { events += "success" }
            .onError(CoroutineName("error")) {
                events += "${coroutineContext[CoroutineName]?.name}:${it.message}"
            }.onFinally { events += "finally" }
            .onCancel { events += "cancel" }
        task.cancel()

        assertEquals(listOf("error:failed", "finally"), events)
        assertFalse(task.isCancelled)
    }

    @Test
    fun `callbacks registered during suspended replay are serialized and not lost`() {
        val resume = CompletableDeferred<Unit>()
        val events = mutableListOf<String>()
        val task = task { 7 }
        assertTrue(task.isCompleted)
        task.onSuccess {
            events += "first=$it"
            resume.await()
            events += "resumed"
        }
        task.onSuccess { events += "second=$it" }
            .onFinally { events += "finally" }
        assertEquals(listOf("first=7"), events)

        resume.complete(Unit)

        assertEquals(listOf("first=7", "resumed", "second=7", "finally"), events)
    }

    @Test
    fun `cancellation escapes the job and skips error fallback and finally`() {
        val events = mutableListOf<String>()
        val task = task<String>(CoroutineStart.LAZY) { throw CancellationException("stop") }
            .onErrorReturn {
                events += "fallback"
                "recovered"
            }.onSuccess { events += it }
            .onError { events += "error" }
            .onFinally { events += "finally" }
            .onCancel { events += "cancel" }
        var cause: Throwable? = null
        task.invokeOnCompletion { cause = it }

        task.start()
        task.cancel()

        assertTrue(task.isCancelled)
        assertTrue(cause is CancellationException)
        assertEquals("stop", cause?.message)
        assertEquals(listOf("cancel"), events)
    }

    @Test
    fun `immediate cancellation is replayed only to onCancel`() {
        val task = task<Int> { throw CancellationException("stop") }
        assertTrue(task.isCancelled)
        val events = mutableListOf<String>()

        task.onErrorReturn(42)
            .onSuccess { events += "success" }
            .onError { events += "error" }
            .onFinally { events += "finally" }
            .onCancel { events += "cancel" }
        task.cancel()

        assertEquals(listOf("cancel"), events)
    }

    @Test
    fun `timeout is an ordinary failure and can also be recovered after completion`() {
        // A non-positive timeout throws immediately without a timer or a real clock.
        val failed = task<Int> { withTimeout(0L) { 1 } }
        val errors = mutableListOf<Throwable>()
        val events = mutableListOf<String>()
        failed.onError { errors += it }
            .onFinally { events += "finally" }
            .onCancel { events += "cancel" }
        assertTrue(errors.single() is TimeoutCancellationException)
        assertFalse(failed.isCancelled)

        val recovered = task<Int> { withTimeout(0L) { 1 } }
        recovered.onErrorReturn(42)
            .onSuccess { events += "value=$it" }
            .onError { events += "error" }
            .onFinally { events += "recovered finally" }
            .onCancel { events += "cancel" }

        assertFalse(recovered.isCancelled)
        assertEquals(listOf("finally", "value=42", "recovered finally"), events)
    }

    @Test
    fun `async timeout uses the configured fallback exactly once`() {
        val events = mutableListOf<String>()
        val task = task<Int>(CoroutineStart.LAZY) { throw AsyncTimeoutCancellationException("timeout") }
            .onErrorReturn {
                events += "fallback"
                42
            }.onSuccess { events += "value=$it" }
            .onError { events += "error" }
            .onFinally { events += "finally" }
            .onCancel { events += "cancel" }
        assertTrue(events.isEmpty())

        task.start()

        assertEquals(listOf("fallback", "value=42", "finally"), events)
        assertFalse(task.isCancelled)
    }

    @Test
    fun `repeated cancellation while suspended releases the permit and notifies once`() {
        val semaphore = Semaphore(1)
        val events = mutableListOf<String>()
        val task = task<Unit>(semaphore = semaphore) { awaitCancellation() }
            .onError { events += "error" }
            .onCancel { events += "cancel" }
            .onFinally { events += "finally" }
        assertEquals(0, semaphore.availablePermits)

        task.cancel()
        task.cancel()

        assertTrue(task.isCancelled)
        assertTrue(task.isCompleted)
        assertEquals(1, semaphore.availablePermits)
        assertEquals(listOf("cancel"), events)
    }

    @Test
    fun `cancellation during success delivery skips pending callbacks`() {
        val events = mutableListOf<String>()
        val task = task(CoroutineStart.LAZY) { 7 }.onSuccess {
            events += "started"
            awaitCancellation()
        }.onError { events += "error" }
            .onCancel { events += "cancel" }
        task.start()
        task.onFinally { events += "finally" }
        assertTrue(task.isActive)

        task.cancel()

        assertEquals(listOf("started", "cancel"), events)
        assertTrue(task.isCancelled)
    }

    @Test
    fun `parent cancellation before lazy start is replayed without running the block`() {
        val parent = Job()
        val events = mutableListOf<String>()
        val task = task(CoroutineStart.LAZY, CoroutineScope(parent + Dispatchers.Unconfined)) {
            events += "block"
        }
        parent.cancel()
        assertTrue(task.isCompleted)

        task.onCancel(CoroutineName("cancel")) { events += coroutineContext[CoroutineName]!!.name }
            .onFinally { events += "finally" }
        task.start()
        task.cancel()

        assertTrue(task.isCancelled)
        assertEquals(listOf("cancel"), events)
    }

    @Test
    fun `explicit cancellation before lazy start supports a late cancel handler`() {
        val events = mutableListOf<String>()
        val task = task(CoroutineStart.LAZY) { events += "block" }
            .onStart { events += "start" }
            .onFinally { events += "finally" }
        task.cancel()
        task.onCancel { events += "cancel" }
        task.cancel()
        task.start()

        assertTrue(task.isCancelled)
        assertEquals(listOf("cancel"), events)
    }

    @Test
    fun `registration during completion joins the same delivery before finally`() {
        val value = CompletableDeferred<Int>()
        val events = mutableListOf<String>()
        val task = task { value.await() }
        task.onSuccess {
            events += "first=$it"
            task.onSuccess { next -> events += "second=$next" }
        }.onFinally { events += "finally" }

        value.complete(7)

        assertTrue(task.isCompleted)
        assertEquals(listOf("first=7", "second=7", "finally"), events)
    }

    @Test
    fun `lazy task starts only once and keeps callback order`() {
        val events = mutableListOf<String>()
        val task = task(CoroutineStart.LAZY) {
            events += "block"
            7
        }.onStart { events += "start" }
            .onSuccess { events += "value=$it" }
            .onError { events += "error" }
            .onFinally { events += "finally" }
            .onCancel { events += "cancel" }
        assertFalse(task.isActive)
        assertFalse(task.isCompleted)
        assertTrue(events.isEmpty())

        task.start()
        task.start()

        assertTrue(task.isCompleted)
        assertEquals(listOf("start", "block", "value=7", "finally"), events)
    }
}
