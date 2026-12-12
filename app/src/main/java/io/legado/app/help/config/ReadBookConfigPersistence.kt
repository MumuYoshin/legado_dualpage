package io.legado.app.help.config

import java.io.Closeable
import java.io.File
import java.io.IOException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING

internal fun writeTextAtomically(target: File, content: String) {
    val parent = target.absoluteFile.parentFile ?: throw IOException("No parent for $target")
    if (!parent.mkdirs() && !parent.isDirectory) {
        throw IOException("Cannot create directory $parent")
    }
    val tmp = File.createTempFile(".${target.name}.", ".tmp", parent)
    Closeable { Files.deleteIfExists(tmp.toPath()) }.use {
        tmp.outputStream().use { output ->
            output.write(content.toByteArray(Charsets.UTF_8))
            output.flush()
            output.fd.sync()
        }
        try {
            Files.move(tmp.toPath(), target.toPath(), REPLACE_EXISTING, ATOMIC_MOVE)
        } catch (_: AtomicMoveNotSupportedException) {
            replaceWithoutAtomicMove(tmp, target)
        }
    }
}

private fun replaceWithoutAtomicMove(tmp: File, target: File) {
    val destination = target.toPath()
    if (Files.notExists(destination)) {
        Files.move(tmp.toPath(), destination, REPLACE_EXISTING)
        return
    }
    if (!Files.isRegularFile(destination)) throw IOException("Not a regular file: $target")

    // Non-atomic moves may unlink the destination before failing. Keep a rollback copy.
    val backup = File.createTempFile(".${target.name}.", ".bak", tmp.parentFile)
    var keepBackup = false
    Closeable { if (!keepBackup) Files.deleteIfExists(backup.toPath()) }.use {
        Files.copy(destination, backup.toPath(), REPLACE_EXISTING)
        try {
            Files.move(tmp.toPath(), destination, REPLACE_EXISTING)
        } catch (failure: Throwable) {
            try {
                val unchanged = target.isFile && target.readBytes().contentEquals(backup.readBytes())
                if (!unchanged && !backup.renameTo(target)) {
                    throw IOException("Cannot restore $target")
                }
            } catch (restoreFailure: Throwable) {
                // Do not discard the only remaining copy if the filesystem also rejects rollback.
                keepBackup = true
                failure.addSuppressed(IOException("Original retained at $backup", restoreFailure))
            }
            throw failure
        }
    }
}

internal class CoalescingDiskSaver(
    private val submit: (Runnable) -> Unit,
    private val writeAction: () -> Unit,
    private val onError: (Throwable) -> Unit = {},
) {
    private val lock = Any()
    private var dirty = false
    private var running = false

    fun requestSave() {
        synchronized(lock) {
            dirty = true
            if (running) return
            running = true
        }
        try {
            submit(Runnable(::drain))
        } catch (failure: Throwable) {
            synchronized(lock) { running = false }
            reportError(failure)
        }
    }

    private fun drain() {
        while (true) {
            synchronized(lock) {
                // Going idle and checking for new requests must be one operation.
                if (!dirty) {
                    running = false
                    return
                }
                dirty = false
            }
            try {
                writeAction()
            } catch (failure: Throwable) {
                reportError(failure)
            }
        }
    }

    private fun reportError(failure: Throwable) {
        try {
            onError(failure)
        } catch (loggingFailure: Throwable) {
            // A broken error callback must not strand a pending save.
            if (loggingFailure !== failure) failure.addSuppressed(loggingFailure)
            failure.printStackTrace()
        }
    }
}
