package io.legado.app.ui.book.read

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Main-confined. Replacing a request also cancels its wait for layout/queue idle. */
internal class ReaderStartup(private val scope: CoroutineScope) {
    private var job: Job? = null

    fun start(block: suspend () -> Unit) {
        cancel()
        job = scope.launch { block() }
    }

    fun cancel() {
        job?.cancel()
        job = null
    }
}

// ReadBookConfig is process-wide. Serialize only the switch, never a blocking DAO lookup.
private val configLock = Mutex()

/** Called on the UI dispatcher. Returns false only when the requested book was not found. */
internal suspend fun <B : Any> openReaderBook(
    lookup: () -> B?,
    configure: (B) -> Unit,
    applyStyle: () -> Unit,
    open: suspend (B) -> Unit,
): Boolean {
    val book = withContext(IO) {
        val result = lookup() ?: return@withContext null
        configLock.withLock {
            // A synchronous Room call can finish even after the Activity cancelled us.
            ensureActive()
            configure(result)
        }
        result
    } ?: return false
    applyStyle()
    withContext(IO) {
        ensureActive()
        open(book)
    }
    return true
}
