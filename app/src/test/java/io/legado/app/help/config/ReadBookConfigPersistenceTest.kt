package io.legado.app.help.config

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Path
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class ReadBookConfigPersistenceTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test
    fun `creates parent directories and writes UTF-8 without leaving temporary files`() {
        val target = File(temporary.root, "nested/config/readConfig.json")
        val content = """{"name":"閱讀📖"}"""

        writeTextAtomically(target, content)

        assertArrayEquals(content.toByteArray(Charsets.UTF_8), target.readBytes())
        assertOnlyTarget(target)
    }

    @Test
    fun `replaces the complete previous file without leaving temporary files`() {
        val target = temporary.newFile("shareReadConfig.json")
        target.writeText("previous longer content")

        writeTextAtomically(target, "{}")

        assertEquals("{}", target.readText())
        assertOnlyTarget(target)
    }

    @Test
    fun `falls back to replacement when atomic move is unsupported`() {
        val original = temporary.newFile("readConfig.json")
        original.writeText("old")
        val target = object : File(original.path) {
            var firstMove = true
            override fun toPath(): Path {
                if (firstMove) {
                    firstMove = false
                    throw AtomicMoveNotSupportedException("staged.tmp", path, "unsupported")
                }
                return super.toPath()
            }
        }

        writeTextAtomically(target, "new")

        assertEquals("new", original.readText())
        assertOnlyTarget(original)
    }

    @Test
    fun `failed replacement propagates the error and leaves the old file intact`() {
        val original = temporary.newFile("readConfig.json")
        original.writeText("舊設定")
        val failure = IOException("cannot move")
        // Fail at the move boundary, independent of OS permissions or the test user's privileges.
        val target = object : File(original.path) {
            override fun toPath(): Path {
                val staged = checkNotNull(temporary.root.listFiles()).single { it.extension == "tmp" }
                assertEquals("new", staged.readText())
                throw failure
            }
        }

        assertSame(failure, assertThrows(IOException::class.java) {
            writeTextAtomically(target, "new")
        })
        assertEquals("舊設定", original.readText())
        assertOnlyTarget(original)
    }

    @Test
    fun `twenty requests during a write use one worker and persist only the latest follow-up`() {
        val target = File(temporary.root, "readConfig.json")
        val started = CountDownLatch(1)
        val resume = CountDownLatch(1)
        val value = AtomicInteger()
        val writes = mutableListOf<Int>()
        val errors = mutableListOf<Throwable>()
        val executor = Executors.newSingleThreadExecutor()
        val tasks = mutableListOf<Future<*>>()
        val saver = CoalescingDiskSaver(
            submit = { tasks.add(executor.submit(it)) },
            writeAction = {
                val snapshot = value.get()
                if (snapshot == 0) {
                    started.countDown()
                    check(resume.await(5, TimeUnit.SECONDS))
                }
                writeTextAtomically(target, snapshot.toString())
                writes.add(snapshot)
            },
            onError = { errors.add(it) }
        )

        try {
            saver.requestSave()
            assertTrue(started.await(5, TimeUnit.SECONDS))
            repeat(20) {
                value.incrementAndGet()
                saver.requestSave()
            }
            resume.countDown()
            tasks.single().get(5, TimeUnit.SECONDS)

            assertTrue(errors.toString(), errors.isEmpty())
            assertEquals(1, tasks.size)
            assertEquals(listOf(0, 20), writes)
            assertEquals("20", target.readText())
        } finally {
            resume.countDown()
            executor.shutdownNow()
            assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS))
        }
    }

    @Test
    fun `requests queued before the worker starts share one write`() {
        val tasks = mutableListOf<Runnable>()
        var writes = 0
        val saver = CoalescingDiskSaver(
            submit = { tasks.add(it) },
            writeAction = { writes++ }
        )

        repeat(50) { saver.requestSave() }
        tasks.single().run()

        assertEquals(1, writes)
    }

    @Test
    fun `a request made during a failed write is not lost`() {
        val failure = IOException("first write failed")
        val errors = mutableListOf<Throwable>()
        val tasks = mutableListOf<Runnable>()
        var attempts = 0
        lateinit var saver: CoalescingDiskSaver
        saver = CoalescingDiskSaver(
            submit = { tasks.add(it) },
            writeAction = {
                if (++attempts == 1) {
                    saver.requestSave()
                    throw failure
                }
            },
            onError = { errors.add(it) }
        )

        saver.requestSave()
        tasks.single().run()

        assertSame(failure, errors.single())
        assertEquals(1, tasks.size)
        assertEquals(2, attempts)
    }

    @Test
    fun `a failed write is reported and the next request can save`() {
        val failure = IOException("disk full")
        val errors = mutableListOf<Throwable>()
        val target = File(temporary.root, "readConfig.json")
        var attempts = 0
        val saver = CoalescingDiskSaver(
            submit = { it.run() },
            writeAction = {
                if (++attempts == 1) throw failure
                writeTextAtomically(target, "recovered")
            },
            onError = { errors.add(it) }
        )

        saver.requestSave()
        assertSame(failure, errors.single())
        saver.requestSave()

        assertEquals(2, attempts)
        assertEquals(1, errors.size)
        assertEquals("recovered", target.readText())
    }

    private fun assertOnlyTarget(target: File) {
        assertEquals(listOf(target.name), checkNotNull(target.parentFile?.list()).toList())
    }
}
