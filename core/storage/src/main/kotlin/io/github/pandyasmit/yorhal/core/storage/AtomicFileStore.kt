package io.github.pandyasmit.yorhal.core.storage

import java.io.File
import java.io.FileOutputStream
import java.nio.channels.FileChannel
import java.nio.charset.StandardCharsets
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.nio.file.StandardOpenOption

/**
 * Crash-safe atomic file writer and bounded reader with optional zero-overwrite deletion.
 */
object AtomicFileStore {
    const val DEFAULT_MAX_FILE_BYTES = 32L * 1024L * 1024L

    fun writeUtf8(target: File, content: String) {
        val parent = target.parentFile ?: error("Missing parent directory for ${target.name}")
        if (!parent.exists()) {
            parent.mkdirs()
        }
        val tmp = File.createTempFile("${target.name}.", ".tmp", parent)
        try {
            FileOutputStream(tmp).use { fos ->
                fos.write(content.toByteArray(StandardCharsets.UTF_8))
                fos.flush()
                fos.fd.sync()
            }
            try {
                Files.move(
                    tmp.toPath(),
                    target.toPath(),
                    StandardCopyOption.ATOMIC_MOVE,
                    StandardCopyOption.REPLACE_EXISTING,
                )
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
            runCatching {
                FileChannel.open(parent.toPath(), StandardOpenOption.READ).use { it.force(true) }
            }
        } catch (t: Throwable) {
            runCatching { tmp.delete() }
            throw t
        }
    }

    fun readUtf8Bounded(file: File, maxBytes: Long = DEFAULT_MAX_FILE_BYTES): String {
        require(file.exists()) { "File does not exist: ${file.name}" }
        require(file.length() <= maxBytes) { "File exceeds safe size limit (${maxBytes} bytes)." }
        return file.readText(StandardCharsets.UTF_8)
    }

    fun cleanupTempFiles(target: File) {
        runCatching {
            val parent = target.parentFile ?: return@runCatching
            parent.listFiles { f ->
                f.name.startsWith("${target.name}.") && f.name.endsWith(".tmp")
            }?.forEach { runCatching { it.delete() } }
        }
    }

    fun overwriteAndDelete(file: File, maxOverwriteBytes: Long = DEFAULT_MAX_FILE_BYTES) {
        if (!file.exists()) return
        runCatching {
            val len = file.length()
            if (len in 1..maxOverwriteBytes) {
                FileOutputStream(file).use { fos ->
                    val zeroes = ByteArray(8192)
                    var remaining = len
                    while (remaining > 0L) {
                        val chunk = minOf(remaining, zeroes.size.toLong()).toInt()
                        fos.write(zeroes, 0, chunk)
                        remaining -= chunk
                    }
                    fos.flush()
                    fos.fd.sync()
                }
            }
        }
        file.delete()
    }
}
