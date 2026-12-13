package io.legado.app.lib.cronet

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import java.nio.file.AtomicMoveNotSupportedException
import java.security.MessageDigest
import java.util.concurrent.CountDownLatch
import java.util.concurrent.CyclicBarrier
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit.SECONDS
import java.util.concurrent.atomic.AtomicInteger

class CronetBinaryInstallerTest {
    @get:Rule
    val folder: TemporaryFolder = TemporaryFolder.builder().assureDeletion().build()

    private val target get() = File(folder.root, "arm64-v8a/libcronet.test.so")
    private val original = "abc".toByteArray()
    private val originalMd5 = "900150983CD24FB0D6963F7D28E17F72"
    private val update = ByteArray(96 * 1024 + 7) { (it * 31).toByte() }
    private val updateHash = MessageDigest.getInstance("SHA-256").digest(update).toHexString()

    @Test
    fun `fresh MD5 install stages beside target and reuses verified file`() {
        val installer = CronetBinaryInstaller(target, originalMd5)
        assertFalse(installer.isInstalled())
        installer.install { output ->
            output.write(original)
            assertFalse(target.exists())
            assertTrue(target.parentFile!!.listFiles()!!.single().name.endsWith(".tmp"))
        }
        assertTrue(installer.isInstalled())
        installer.install { fail("A valid cached library must not be downloaded again") }
        assertOnlyLibrary(original)
    }

    @Test
    fun `SHA-256 update replaces original only after writing finishes`() {
        installOriginal()
        val installer = CronetBinaryInstaller(target, updateHash)
        assertFalse(installer.isInstalled())
        installer.install { output ->
            output.write(update)
            assertArrayEquals(original, target.readBytes())
        }
        assertTrue(installer.isInstalled())
        assertOnlyLibrary(update)
    }

    @Test
    fun `wrong digest never reaches move or overwrites a valid library`() {
        installOriginal()
        val installer = CronetBinaryInstaller(target, updateHash) { _, _ ->
            fail("An unverified binary reached the move step")
        }
        val failure = assertThrows(IOException::class.java) {
            installer.install { it.write(update, 0, update.size - 1) }
        }
        assertTrue(failure.message!!.contains("SHA-256"))
        assertOnlyLibrary(original)
    }

    @Test
    fun `failed first download leaves neither library nor temporary file`() {
        val installer = CronetBinaryInstaller(target, originalMd5)
        assertThrows(IOException::class.java) { installer.install { it.write(update) } }
        assertFalse(target.exists())
        assertTrue(folder.root.walkTopDown().none { it.isFile })
    }

    @Test
    fun `interrupted write preserves original cleans staging and permits retry`() {
        installOriginal()
        val installer = CronetBinaryInstaller(target, updateHash)
        val interrupted = IOException("interrupted download")
        val failure = assertThrows(IOException::class.java) {
            installer.install { output ->
                output.write(update, 0, 1024)
                throw interrupted
            }
        }
        assertSame(interrupted, failure)
        assertOnlyLibrary(original)
        installer.install { it.write(update) }
        assertOnlyLibrary(update)
    }

    @Test
    fun `sync failure rejects even a complete matching download`() {
        installOriginal()
        val installer = CronetBinaryInstaller(target, updateHash)
        assertThrows(IOException::class.java) {
            installer.install { output ->
                output.write(update)
                output.close() // The descriptor can no longer be synced.
            }
        }
        assertOnlyLibrary(original)
    }

    @Test
    fun `a directory at the destination is never removed or written through`() {
        assertTrue(target.mkdirs())
        val installer = CronetBinaryInstaller(target, originalMd5)
        assertThrows(IOException::class.java) {
            installer.install { fail("Invalid destination should not start a download") }
        }
        assertTrue(target.isDirectory)
        assertTrue(folder.root.walkTopDown().none { it.isFile })
    }

    @Test
    fun `malformed hashes are rejected before staging`() {
        for (hash in listOf("", "0".repeat(31), "g".repeat(32), "f".repeat(63) + " ")) {
            assertThrows(IllegalArgumentException::class.java) {
                CronetBinaryInstaller(target, hash)
            }
        }
        assertFalse(target.parentFile!!.exists())
    }

    @Test
    fun `unsupported atomic move falls back to same directory rename`() {
        val installer = CronetBinaryInstaller(target, originalMd5) { source, destination ->
            assertEquals(destination.parentFile, source.parentFile)
            assertArrayEquals(original, source.readBytes())
            throw AtomicMoveNotSupportedException(source.path, destination.path, "unsupported")
        }
        installer.install { it.write(original) }
        assertOnlyLibrary(original)
    }

    @Test
    fun `failed fallback rename leaves the original in place`() {
        installOriginal()
        val installer = CronetBinaryInstaller(target, updateHash) { source, destination ->
            // Simulate losing the staging file before the fallback can rename it.
            assertTrue(source.delete())
            throw AtomicMoveNotSupportedException(source.path, destination.path, "unsupported")
        }
        val failure = assertThrows(IOException::class.java) { installer.install { it.write(update) } }
        assertTrue(failure.cause is AtomicMoveNotSupportedException)
        assertOnlyLibrary(original)
    }

    @Test
    fun `other move errors propagate without a destructive fallback`() {
        installOriginal()
        val denied = IOException("move denied")
        val installer = CronetBinaryInstaller(target, updateHash) { _, _ -> throw denied }
        val failure = assertThrows(IOException::class.java) { installer.install { it.write(update) } }
        assertSame(denied, failure)
        assertOnlyLibrary(original)
    }

    @Test
    fun `concurrent installers share one writer and never expose a partial update`() {
        installOriginal()
        val workers = Executors.newFixedThreadPool(8)
        val start = CyclicBarrier(8)
        val partial = CountDownLatch(1)
        val resume = CountDownLatch(1)
        val writes = AtomicInteger()
        try {
            val results = (1..8).map {
                workers.submit<Boolean> {
                    val installer = CronetBinaryInstaller(target, updateHash)
                    start.await(10, SECONDS)
                    installer.install { output ->
                        writes.incrementAndGet()
                        output.write(update, 0, 1024)
                        partial.countDown()
                        assertTrue(resume.await(10, SECONDS))
                        output.write(update, 1024, update.size - 1024)
                    }
                    installer.isInstalled()
                }
            }
            assertTrue(partial.await(10, SECONDS))
            assertArrayEquals(original, target.readBytes())
            resume.countDown()
            results.forEach { assertTrue(it.get(10, SECONDS)) }
        } finally {
            resume.countDown()
            workers.shutdownNow()
            assertTrue(workers.awaitTermination(10, SECONDS))
        }
        assertEquals(1, writes.get())
        assertOnlyLibrary(update)
    }

    private fun installOriginal() {
        CronetBinaryInstaller(target, originalMd5).install { it.write(original) }
    }

    private fun assertOnlyLibrary(contents: ByteArray) {
        assertArrayEquals(contents, target.readBytes())
        assertEquals(listOf(target), folder.root.walkTopDown().filter { it.isFile }.toList())
    }
}
