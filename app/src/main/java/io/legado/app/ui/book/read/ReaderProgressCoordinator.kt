package io.legado.app.ui.book.read

/**
 * The model owns the snapshot, including positions saved while opening the book. Keep only
 * the reader's decisions here. Except for network and layout notifications, calls are on main.
 */
internal class ReaderProgressCoordinator<P : Any>(
    private val savedProgress: () -> P?,
    private val saveProgress: () -> Unit,
    private val restoreProgress: () -> Unit,
    private val discardProgress: () -> Unit,
    private val confirmRestore: (answer: (Boolean) -> Unit) -> Unit,
    private val openChapter: (index: Int, success: (() -> Unit)?) -> Unit,
    private val sync: (SyncAction) -> Unit,
    private val schedule: (Runnable, Long) -> Unit,
    private val refreshSeekBar: () -> Unit,
) {
    enum class SyncAction { CHECK_FOR_NEWER, SYNC, UPLOAD }

    fun interface BackupJob {
        fun cancel()
    }

    private enum class Restore { ASK, ACCEPTED, DECLINED }
    private class Confirmation<P>(val snapshot: P)

    private var restore = Restore.ASK
    private var pendingConfirmation: Confirmation<P>? = null
    private var searchGeneration = 0L
    private var backupJob: BackupJob? = null
    @Volatile private var initialResume = true
    @Volatile private var resumed = false

    fun onReaderStart() {
        initialResume = true
        restore = Restore.ASK
        pendingConfirmation = null
        cancelSearch()
        cancelBackup()
    }

    private fun saveBeforeJump() {
        // Repeated seeks and search hits must keep the original, not the previous hit.
        if (restore != Restore.DECLINED && savedProgress() == null) saveProgress()
    }

    fun skipToChapter(index: Int) {
        saveBeforeJump()
        cancelSearch()
        openChapter(index, null)
    }

    fun jumpToSearch(currentChapter: Int, targetChapter: Int, onReady: (Long) -> Unit) {
        saveBeforeJump()
        val generation = ++searchGeneration
        if (currentChapter == targetChapter) {
            onReady(generation)
        } else {
            openChapter(targetChapter) {
                if (isCurrentSearch(generation)) onReady(generation)
            }
        }
    }

    fun cancelSearch() {
        searchGeneration++
    }

    fun isCurrentSearch(generation: Long) = generation == searchGeneration

    /** Whether the back press belongs to a jump rather than the rest of the reader. */
    fun restoreIfNeeded(): Boolean {
        val snapshot = savedProgress() ?: return false
        when (restore) {
            Restore.DECLINED -> return false
            Restore.ACCEPTED -> restoreProgress()
            Restore.ASK -> {
                if (pendingConfirmation?.snapshot === snapshot) return true
                val request = Confirmation(snapshot)
                pendingConfirmation = request
                confirmRestore { accepted -> answerRestore(request, accepted) }
            }
        }
        return true
    }

    private fun answerRestore(request: Confirmation<P>, accepted: Boolean) {
        // Dialog results must match both the current reader and the original model snapshot.
        if (pendingConfirmation !== request) return
        pendingConfirmation = null
        if (savedProgress() !== request.snapshot) return
        if (accepted) {
            restore = Restore.ACCEPTED
            restoreProgress()
        } else {
            restore = Restore.DECLINED
            discardProgress()
        }
    }

    fun onResume() {
        resumed = true
    }

    fun onNetworkChanged(syncPlus: Boolean, available: () -> Boolean, inBookshelf: Boolean) {
        // Initial book loading already handles synchronization.
        if (resumed && !initialResume && syncPlus && inBookshelf && available()) {
            sync(SyncAction.CHECK_FOR_NEWER)
        }
    }

    fun onPageChanged(startBackup: (delayMillis: Long) -> BackupJob) {
        if (!resumed) return
        cancelBackup()
        backupJob = startBackup(BACKUP_DELAY_MS)
    }

    private fun cancelBackup() {
        backupJob?.cancel()
        backupJob = null
    }

    fun onPause(debug: Boolean, syncPlus: Boolean, inBookshelf: Boolean) {
        resumed = false
        initialResume = false
        cancelBackup()
        if (!debug && inBookshelf) sync(if (syncPlus) SyncAction.SYNC else SyncAction.UPLOAD)
    }

    fun seekPosition(behavior: String?, page: () -> Int, chapter: Int): Int =
        if (behavior == "page") page() else chapter

    // Layout may report hundreds of pages from a worker thread. Queue at most one main-thread
    // tick; read the latest position on the UI thread, never a stale position from layout.
    private var disposed = false
    private var tickScheduled = false
    private var layoutChanged = false
    private val seekBarTick = Runnable { flushSeekBar() }

    @Synchronized
    fun onLayoutPageCompleted() {
        if (disposed) return
        layoutChanged = true
        if (tickScheduled) return
        tickScheduled = true
        schedule(seekBarTick, 0L)
    }

    private fun flushSeekBar() {
        synchronized(this) {
            if (!layoutChanged) {
                tickScheduled = false
                return
            }
            layoutChanged = false
            schedule(seekBarTick, SEEK_BAR_INTERVAL_MS)
        }
        refreshSeekBar()
    }

    @Synchronized
    fun dispose() {
        disposed = true
        layoutChanged = false
        resumed = false
        pendingConfirmation = null
        cancelSearch()
        cancelBackup()
    }

    private companion object {
        const val SEEK_BAR_INTERVAL_MS = 200L
        const val BACKUP_DELAY_MS = 300_000L
    }
}
