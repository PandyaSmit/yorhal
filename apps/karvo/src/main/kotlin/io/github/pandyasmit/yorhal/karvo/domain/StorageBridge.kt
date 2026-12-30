package io.github.pandyasmit.yorhal.karvo.domain

import io.github.pandyasmit.yorhal.karvo.model.SharedFileItem
import java.io.Closeable
import java.io.InputStream
import java.io.OutputStream

interface UploadSink : Closeable {
    val finalFileName: String
    val outputStream: OutputStream
    /** Atomically commits the uploaded `.part` file into its final destination. */
    fun commit(): SharedFileItem?
    /** Deletes the temporary `.part` file on abort, disconnect, or error. */
    fun abort()
}

interface StorageBridge {
    fun listSharedFiles(): List<SharedFileItem>
    fun findSharedFile(fileId: String): SharedFileItem?
    fun openDownloadStream(item: SharedFileItem): InputStream?
    fun createUploadSink(requestedFileName: String, expectedBytes: Long): UploadSink
    fun availableBytes(): Long
}

interface StaticAssetProvider {
    fun openAsset(assetPath: String): ByteArray?
}
