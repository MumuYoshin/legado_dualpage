package io.legado.app.ui.book.read.page.provider

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.consume
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/**
 * Progress notifications, not a second copy of the page list. Layout may start
 * before a reader attaches, or run without a reader at all. Only notifications
 * may be coalesced; the single reader can recover every page from its chapter.
 */
internal class LayoutPageUpdates<T : Any>(
    private val pages: () -> List<T>,
    private val indexOf: (T) -> Int,
) {
    val channel = Channel<T>(capacity = 64, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    fun onCancelled(cancelProducer: () -> Unit) {
        channel.invokeOnClose { cause ->
            if (cause is CancellationException) cancelProducer()
        }
    }

    fun close(cause: Throwable? = null) {
        // Drain pending progress on success/failure, but discard it on cancellation.
        if (cause is CancellationException) channel.cancel(cause) else channel.close(cause)
    }

    fun publish(page: T) {
        // DROP_OLDEST never fails for a full buffer. Propagate receiver cancellation.
        channel.trySend(page).getOrThrow()
    }

    suspend fun forEachPage(action: (T) -> Unit) {
        val context = currentCoroutineContext()
        var nextIndex = 0
        channel.consume {
            for (latest in this) {
                val lastIndex = indexOf(latest)
                val snapshot = pages()
                check(lastIndex in nextIndex..snapshot.lastIndex) {
                    "Invalid layout progress: $lastIndex, next: $nextIndex, size: ${snapshot.size}"
                }
                while (nextIndex <= lastIndex) {
                    context.ensureActive()
                    action(snapshot[nextIndex++])
                }
            }
        }
    }
}
