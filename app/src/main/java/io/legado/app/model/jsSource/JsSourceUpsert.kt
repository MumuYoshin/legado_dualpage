package io.legado.app.model.jsSource

import io.legado.app.data.appDb
import io.legado.app.data.entities.BookSource
import io.legado.app.data.runWriteTransaction
import io.legado.app.help.ConcurrentRateLimiter.Companion.concurrentRecordMap
import io.legado.app.help.config.SourceConfig
import io.legado.app.help.source.SourceHelp
import io.legado.app.help.source.clearExploreKindsCache
import io.legado.app.model.SharedJsScope
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

object JsSourceUpsert {

    const val MAX_SOURCE_BYTES = 1024 * 1024

    enum class PayloadIssue {
        EMPTY,
        TOO_LARGE,
    }

    private val saveMutex = Mutex()

    fun validatePayload(text: String?): PayloadIssue? {
        if (text.isNullOrBlank()) return PayloadIssue.EMPTY
        if (text.length > MAX_SOURCE_BYTES ||
            text.toByteArray(Charsets.UTF_8).size > MAX_SOURCE_BYTES
        ) {
            return PayloadIssue.TOO_LARGE
        }
        return null
    }

    suspend fun save(
        text: String,
        openedSourceUrl: String? = null,
        timeoutMillis: Long? = null,
    ): BookSource {
        return withSaveLock(timeoutMillis) {
            withContext(IO) {
                val source = if (timeoutMillis == null) {
                    JsSourceConfig.extract(text, currentCoroutineContext())
                } else {
                    withTimeout(timeoutMillis) {
                        JsSourceConfig.extract(text, currentCoroutineContext())
                    }
                }
                persist(source, openedSourceUrl) { old -> prepareForSave(source, old) }
            }
        }
    }

    /** Called under withSaveLock, after JSON parsing or script execution has finished. */
    internal suspend fun persist(
        source: BookSource,
        openedSourceUrl: String? = null,
        transaction: (() -> Unit) -> Unit = ::runWriteTransaction,
        find: (String) -> BookSource? = { appDb.bookSourceDao.getBookSource(it) },
        delete: (BookSource, Boolean) -> Unit = { old, renamed ->
            if (renamed) SourceHelp.deleteBookSourceRows(old.bookSourceUrl)
            else appDb.bookSourceDao.delete(old)
        },
        insert: (BookSource) -> Unit = { appDb.bookSourceDao.insert(it) },
        afterCommit: suspend (BookSource?, BookSource) -> Unit = ::invalidateCaches,
        prepare: (BookSource?) -> Boolean,
    ): BookSource {
        var previous: BookSource? = null
        var changed = false
        transaction {
            val oldUrl = openedSourceUrl?.takeIf { it.isNotBlank() }
            val opened = oldUrl?.let { requireNotNull(find(it)) { "原书源已不存在，请重新打开后保存" } }
            val target = find(source.bookSourceUrl)
            require(!hasTargetConflict(opened, target, source.bookSourceUrl)) {
                "目标书源URL已存在，请先删除目标书源"
            }
            val old = opened ?: target
            previous = old
            changed = prepare(old)
            if (changed) {
                if (old != null) delete(old, old.bookSourceUrl != source.bookSourceUrl)
                insert(source)
            }
        }
        if (!changed) return checkNotNull(previous)
        // Once Room has committed, caller cancellation must not leave stale cache entries.
        withContext(NonCancellable) { afterCommit(previous, source) }
        return source
    }

    private suspend fun invalidateCaches(old: BookSource?, source: BookSource) {
        if (old != null) {
            val renamed = old.bookSourceUrl != source.bookSourceUrl
            if (renamed || old.exploreUrl != source.exploreUrl) old.clearExploreKindsCache()
            if (old.jsLib != source.jsLib) SharedJsScope.remove(old.jsLib)
            if (renamed) {
                SourceHelp.clearDeletedBookSources(listOf(old.bookSourceUrl))
                concurrentRecordMap.remove(old.bookSourceUrl)
            } else {
                SourceConfig.removeSource(old.bookSourceUrl)
            }
        }
        concurrentRecordMap.remove(source.bookSourceUrl)
    }

    internal suspend fun <T> withSaveLock(
        timeoutMillis: Long? = null,
        block: suspend () -> T,
    ): T {
        if (timeoutMillis == null) {
            saveMutex.lock()
        } else {
            withTimeout(timeoutMillis) { saveMutex.lock() }
        }
        return try {
            block()
        } finally {
            saveMutex.unlock()
        }
    }

    internal fun prepareForSave(
        source: BookSource,
        old: BookSource?,
        stamp: Long = System.currentTimeMillis(),
    ): Boolean {
        preserveUserState(source, old)
        val changed = old == null || !equalIgnoringManagedUpdateTime(source, old)
        if (changed) {
            source.lastUpdateTime = stamp
            source.mainJs?.let { script ->
                JsSourceConfig.stampLastUpdateTime(script, stamp)?.let { source.mainJs = it }
            }
        } else {
            source.lastUpdateTime = old.lastUpdateTime
            source.mainJs = old.mainJs
        }
        return changed
    }

    internal fun equalIgnoringManagedUpdateTime(source: BookSource, old: BookSource): Boolean {
        val normalizedSource = source.copy(
            mainJs = normalizeManagedUpdateTime(source.mainJs),
        )
        val normalizedOld = old.copy(
            mainJs = normalizeManagedUpdateTime(old.mainJs),
        )
        return normalizedSource.equal(normalizedOld) &&
            normalizedSource.exploreScreen.orEmpty() == normalizedOld.exploreScreen.orEmpty() &&
            normalizedSource.ruleReview == normalizedOld.ruleReview &&
            normalizedSource.eventListener == normalizedOld.eventListener &&
            normalizedSource.customButton == normalizedOld.customButton
    }

    private fun normalizeManagedUpdateTime(script: String?): String? {
        return script?.let { JsSourceConfig.stampLastUpdateTime(it, 0) ?: it }
    }

    internal fun hasTargetConflict(
        openedSource: BookSource?,
        targetSource: BookSource?,
        targetUrl: String,
    ): Boolean {
        return openedSource != null &&
            openedSource.bookSourceUrl != targetUrl &&
            targetSource != null
    }

    internal fun preserveUserState(source: BookSource, old: BookSource?) {
        old ?: return
        source.enabled = old.enabled
        source.enabledExplore = old.enabledExplore
        source.customOrder = old.customOrder
        source.weight = old.weight
        source.respondTime = old.respondTime
        if (source.bookSourceGroup.isNullOrBlank()) {
            source.bookSourceGroup = old.bookSourceGroup
        }
    }
}
