package io.legado.app.ui.book.read

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class ReaderStartupTest {
    @Test
    fun `one background lookup supplies both configuration and opening around the UI update`() = runBlocking {
        val ui = Thread.currentThread()
        val book = Any()
        val steps = CopyOnWriteArrayList<String>()
        val found = openReaderBook(
            lookup = {
                assertNotSame(ui, Thread.currentThread())
                steps.add("lookup")
                book
            },
            configure = {
                assertNotSame(ui, Thread.currentThread())
                assertSame(book, it)
                steps.add("configure")
            },
            applyStyle = {
                assertSame(ui, Thread.currentThread())
                steps.add("style")
            },
            open = {
                assertNotSame(ui, Thread.currentThread())
                assertSame(book, it)
                steps.add("open")
            },
        )
        assertTrue(found)
        assertEquals(listOf("lookup", "configure", "style", "open"), steps)
    }

    @Test
    fun `missing and failed lookups never configure or open an old book`() = runBlocking {
        suspend fun attempt(lookup: () -> String?) = openReaderBook(
            lookup = lookup,
            configure = { error("configured a missing book") },
            applyStyle = { error("applied style without a book") },
            open = { error("opened a missing book") },
        )
        assertFalse(attempt { null })
        val failure = IllegalStateException("DAO failed")
        try {
            attempt { throw failure }
            error("lookup failure was lost")
        } catch (e: IllegalStateException) {
            assertEquals(failure.message, e.message)
        }
    }

    @Test
    fun `replacement opens without waiting for a stale synchronous DAO call`() = runBlocking {
        val steps = CopyOnWriteArrayList<String>()
        coroutineScope {
            val startup = ReaderStartup(this)
            val entered = CompletableDeferred<Unit>()
            val release = CountDownLatch(1)
            val opened = CompletableDeferred<Unit>()
            fun start(book: String) = startup.start {
                openReaderBook(
                    lookup = {
                        if (book == "old") {
                            entered.complete(Unit)
                            check(release.await(10, TimeUnit.SECONDS))
                        }
                        book
                    },
                    configure = { steps.add("configure:$it") },
                    applyStyle = { steps.add("style:$book") },
                    open = {
                        steps.add("open:$it")
                        opened.complete(Unit)
                    },
                )
            }
            try {
                start("old")
                withTimeout(5000) { entered.await() }
                start("new")
                withTimeout(5000) { opened.await() }
            } finally {
                release.countDown()
            }
        } // Wait for both jobs so a late write cannot escape the assertion.
        assertEquals(listOf("configure:new", "style:new", "open:new"), steps)
    }

    @Test
    fun `replacement while waiting for layout never starts the first lookup`() = runBlocking {
        val steps = mutableListOf<String>()
        coroutineScope {
            val startup = ReaderStartup(this)
            val waiting = CompletableDeferred<Unit>()
            val layout = CompletableDeferred<Unit>()
            startup.start {
                waiting.complete(Unit)
                layout.await()
                steps.add("stale")
            }
            withTimeout(5000) { waiting.await() }
            startup.start { steps.add("current") }
            layout.complete(Unit)
        }
        assertEquals(listOf("current"), steps)
    }

    @Test
    fun `cancelling from the UI update prevents opening content`() = runBlocking {
        val steps = CopyOnWriteArrayList<String>()
        coroutineScope {
            val startup = ReaderStartup(this)
            startup.start {
                openReaderBook(
                    lookup = { "book" },
                    configure = { steps.add("configure") },
                    applyStyle = {
                        steps.add("style")
                        startup.cancel()
                    },
                    open = { steps.add("open") },
                )
            }
        }
        assertEquals(listOf("configure", "style"), steps)
    }

    @Test
    fun `destroy during a blocking lookup discards its result`() = runBlocking {
        val steps = CopyOnWriteArrayList<String>()
        coroutineScope {
            val startup = ReaderStartup(this)
            val entered = CompletableDeferred<Unit>()
            val release = CountDownLatch(1)
            startup.start {
                openReaderBook(
                    lookup = {
                        entered.complete(Unit)
                        check(release.await(10, TimeUnit.SECONDS))
                        "cancelled"
                    },
                    configure = { steps.add("configure") },
                    applyStyle = { steps.add("style") },
                    open = { steps.add("open") },
                )
            }
            try {
                withTimeout(5000) { entered.await() }
                startup.cancel()
            } finally {
                release.countDown()
            }
        }
        assertTrue(steps.isEmpty())
    }
}
