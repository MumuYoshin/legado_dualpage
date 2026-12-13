package io.legado.app.lib.cronet

import java.io.Closeable
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.security.MessageDigest

internal class CronetBinaryInstaller(
    target: File,
    expectedHash: String,
    private val atomicMove: (File, File) -> Unit = { source, destination ->
        Files.move(source.toPath(), destination.toPath(), REPLACE_EXISTING, ATOMIC_MOVE)
    }
) {
    private val target = target.absoluteFile
    private val algorithm = when (expectedHash.length) {
        32 -> "MD5" // Existing ABI entries in cronet.json
        64 -> "SHA-256"
        else -> throw IllegalArgumentException("Expected a Cronet MD5 or SHA-256 digest")
    }
    private val expected = expectedHash.hexToByteArray()

    fun isInstalled(): Boolean = target.isFile && matches(target)

    fun install(write: (OutputStream) -> Unit) {
        // Cronet has one active ABI/version per process. Serialize even distinct installer
        // instances, and recheck inside the lock before opening a network connection.
        synchronized(installLock) {
            if (isInstalled()) return
            if (target.exists() && !target.isFile) {
                throw IOException("Not a regular Cronet file: $target")
            }
            val parent = target.parentFile ?: throw IOException("No parent for $target")
            if (!parent.mkdirs() && !parent.isDirectory) {
                throw IOException("Cannot create Cronet directory $parent")
            }
            val temporary = File.createTempFile(".${target.name}.", ".tmp", parent)
            Closeable { Files.deleteIfExists(temporary.toPath()) }.use {
                temporary.outputStream().use { output ->
                    write(output)
                    output.flush()
                    output.fd.sync()
                }
                if (!matches(temporary)) {
                    throw IOException("Cronet $algorithm mismatch for $target")
                }
                publish(temporary)
            }
        }
    }

    private fun matches(file: File): Boolean {
        if (file.length() == 0L) return false
        val digest = MessageDigest.getInstance(algorithm)
        file.inputStream().use { input ->
            val buffer = ByteArray(32 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return MessageDigest.isEqual(expected, digest.digest())
    }

    private fun publish(temporary: File) {
        try {
            atomicMove(temporary, target)
        } catch (e: AtomicMoveNotSupportedException) {
            renameOrFail(temporary, e)
        } catch (e: UnsupportedOperationException) {
            renameOrFail(temporary, e)
        }
    }

    private fun renameOrFail(temporary: File, cause: Exception) {
        // Same-directory rename uses rename(2) on Android. Never unlink the old library
        // or retry with a copy if the filesystem cannot replace it in one rename.
        if (!temporary.renameTo(target)) {
            throw IOException("Cannot rename $temporary to $target", cause)
        }
    }

    private companion object {
        val installLock = Any()
    }
}
