package io.legado.app.data

/** Synchronous boundary for DAO writes. A commit failure must reach the caller before publication. */
internal fun runWriteTransaction(block: () -> Unit) {
    appDb.runInTransaction { block() }
}
