package io.legado.app.model

/** One opening of a book. Reopening the same URL must not revive an old request. */
internal class ReaderSession(val sessionId: Long, val bookUrl: String)

/**
 * Session changes and conditional mutations share a monitor. In particular, checking a URL
 * before updating a concurrent map would still let a reset race with that update.
 */
internal class PrefetchState {
    private var generation = 0L
    private var current: ReaderSession? = null
    private val downloaded = hashSetOf<Int>()
    private val failures = hashMapOf<Int, Int>()
    private val loading = hashSetOf<Int>()

    @Synchronized
    fun reset(bookUrl: String?): ReaderSession? {
        generation++
        downloaded.clear()
        failures.clear()
        loading.clear()
        current = bookUrl?.let { ReaderSession(generation, it) }
        return current
    }

    @Synchronized
    fun sessionFor(bookUrl: String): ReaderSession? = current?.takeIf { it.bookUrl == bookUrl }

    @Synchronized
    fun isCurrent(session: ReaderSession): Boolean = current === session

    @Synchronized
    fun shouldPrefetch(session: ReaderSession, index: Int): Boolean =
        current === session && index !in downloaded && (failures[index] ?: 0) < 3

    @Synchronized
    fun markDownloaded(session: ReaderSession, index: Int) {
        if (current !== session) return
        downloaded.add(index)
        failures.remove(index)
    }

    @Synchronized
    fun recordFailure(session: ReaderSession, index: Int) {
        if (current !== session) return
        failures[index] = (failures[index] ?: 0) + 1
    }

    @Synchronized
    fun startLoading(session: ReaderSession, index: Int): Boolean =
        current === session && loading.add(index)

    @Synchronized
    fun finishLoading(session: ReaderSession, index: Int) {
        if (current === session) loading.remove(index)
    }

    @Synchronized
    fun invalidate(session: ReaderSession, index: Int) {
        if (current !== session) return
        loading.remove(index)
        downloaded.remove(index)
        failures.remove(index)
    }

    // Never leak an iterator over a live collection to callers.
    @Synchronized
    fun downloadedSnapshot(): Set<Int> = downloaded.toSet()

    @Synchronized
    fun failureSnapshot(): Map<Int, Int> = failures.toMap()
}
