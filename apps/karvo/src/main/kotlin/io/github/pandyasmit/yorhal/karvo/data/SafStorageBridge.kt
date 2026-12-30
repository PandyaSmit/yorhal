package io.github.pandyasmit.yorhal.karvo.data

import android.content.Context
import android.net.Uri
import android.os.StatFs
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import io.github.pandyasmit.yorhal.karvo.domain.SafePath
import io.github.pandyasmit.yorhal.karvo.domain.StorageBridge
import io.github.pandyasmit.yorhal.karvo.domain.UploadSink
import io.github.pandyasmit.yorhal.karvo.model.SharedFileItem
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Storage Access Framework (SAF) bridge for Karvo — zero broad storage permissions required.
 *
 * - Shares individually picked `content://` files and/or an optional SAF folder tree.
 * - Saves incoming uploads atomically via `.part` temp files into the chosen SAF folder,
 *   or falls back cleanly to app-specific `received/` storage when no folder is set yet.
 */
class SafStorageBridge(context: Context) : StorageBridge {
    private val appContext = context.applicationContext
    private val resolver = appContext.contentResolver
    private val pickedFiles = CopyOnWriteArrayList<SharedFileItem>()
    private val fallbackReceiveDir: File
        get() = (appContext.getExternalFilesDir("received") ?: File(appContext.filesDir, "received")).apply {
            if (!exists()) mkdirs()
        }

    @Volatile
    private var sharedFolderUri: Uri? = null

    @Volatile
    private var receivedFolderUri: Uri? = null

    fun setSharedFolder(uri: Uri?) {
        sharedFolderUri = uri
    }

    fun setReceivedFolder(uri: Uri?) {
        receivedFolderUri = uri
    }

    fun addPickedFile(uri: Uri): SharedFileItem? {
        val (name, size) = queryDisplayNameAndSize(uri)
        val safeName = SafePath.sanitizeFileName(name.ifBlank { "shared_file" })
        val mime = resolver.getType(uri) ?: SafePath.guessMimeType(safeName)
        val id = stableId("p:${uri}")
        val item = SharedFileItem(
            id = id,
            name = safeName,
            sizeBytes = size,
            mimeType = mime,
            fromFolder = false,
            uriString = uri.toString(),
        )
        pickedFiles.removeAll { it.id == id }
        pickedFiles.add(0, item)
        return item
    }

    fun removePickedFile(id: String) {
        pickedFiles.removeAll { it.id == id }
    }

    fun clearPickedFiles() {
        pickedFiles.clear()
    }

    fun listReceivedFallbackFiles(): List<File> =
        fallbackReceiveDir.listFiles()
            ?.filter { it.isFile && !it.name.endsWith(".part") }
            ?.sortedByDescending { it.lastModified() }
            ?: emptyList()

    fun getReceivedFallbackDir(): File = fallbackReceiveDir

    override fun listSharedFiles(): List<SharedFileItem> {
        val out = mutableListOf<SharedFileItem>()
        out.addAll(pickedFiles)
        val folder = sharedFolderUri
        if (folder != null) {
            out.addAll(listFolderChildren(folder))
        }
        return out
    }

    override fun findSharedFile(fileId: String): SharedFileItem? =
        listSharedFiles().firstOrNull { it.id == fileId }

    override fun openDownloadStream(item: SharedFileItem): InputStream? {
        return try {
            if (item.uriString.startsWith("file://")) {
                FileInputStream(File(Uri.parse(item.uriString).path!!))
            } else {
                resolver.openInputStream(Uri.parse(item.uriString))
            }
        } catch (_: Exception) {
            null
        }
    }

    override fun createUploadSink(requestedFileName: String, expectedBytes: Long): UploadSink {
        val folder = receivedFolderUri
        return if (folder != null) {
            createSafUploadSink(folder, requestedFileName)
        } else {
            createLocalUploadSink(requestedFileName)
        }
    }

    override fun availableBytes(): Long {
        return try {
            val stats = StatFs(fallbackReceiveDir.absolutePath)
            stats.availableBytes
        } catch (_: Exception) {
            -1L
        }
    }

    private fun createLocalUploadSink(requestedName: String): UploadSink {
        val dir = fallbackReceiveDir
        val existing = dir.list()?.toSet().orEmpty()
        val finalName = SafePath.uniqueFileName(requestedName, existing)
        val partFile = File(dir, ".${finalName}.${System.nanoTime()}.part")
        val finalFile = File(dir, finalName)
        val fos = FileOutputStream(partFile)
        return object : UploadSink {
            override val finalFileName: String = finalName
            override val outputStream: OutputStream = fos
            private var closed = false

            override fun commit(): SharedFileItem? {
                close()
                val ok = partFile.renameTo(finalFile)
                if (!ok) {
                    try {
                        partFile.copyTo(finalFile, overwrite = true)
                        partFile.delete()
                    } catch (_: Exception) {
                        return null
                    }
                }
                return SharedFileItem(
                    id = stableId("f:${finalFile.absolutePath}"),
                    name = finalFile.name,
                    sizeBytes = finalFile.length(),
                    mimeType = SafePath.guessMimeType(finalFile.name),
                    fromFolder = false,
                    uriString = Uri.fromFile(finalFile).toString(),
                )
            }

            override fun abort() {
                close()
                if (partFile.exists()) partFile.delete()
            }

            override fun close() {
                if (!closed) {
                    closed = true
                    try {
                        fos.close()
                    } catch (_: Exception) {
                    }
                }
            }
        }
    }

    private fun createSafUploadSink(treeUri: Uri, requestedName: String): UploadSink {
        val existingNames = listFolderChildren(treeUri).map { it.name }.toSet()
        val finalName = SafePath.uniqueFileName(requestedName, existingNames)
        val parentDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, parentDocId)
        val partName = ".karvo_${System.nanoTime()}.part"
        val partUri = DocumentsContract.createDocument(
            resolver,
            parentDocUri,
            "application/octet-stream",
            partName,
        ) ?: return createLocalUploadSink(requestedName)

        val outStream = resolver.openOutputStream(partUri, "w")
            ?: run {
                try {
                    DocumentsContract.deleteDocument(resolver, partUri)
                } catch (_: Exception) {
                }
                return createLocalUploadSink(requestedName)
            }

        val mime = SafePath.guessMimeType(finalName)
        return object : UploadSink {
            override val finalFileName: String = finalName
            override val outputStream: OutputStream = outStream
            private var closed = false

            override fun commit(): SharedFileItem? {
                close()
                val renamedUri = try {
                    DocumentsContract.renameDocument(resolver, partUri, finalName) ?: partUri
                } catch (_: Exception) {
                    partUri
                }
                val (actualName, actualSize) = queryDisplayNameAndSize(renamedUri)
                return SharedFileItem(
                    id = stableId("s:$renamedUri"),
                    name = actualName.ifBlank { finalName },
                    sizeBytes = actualSize,
                    mimeType = mime,
                    fromFolder = true,
                    uriString = renamedUri.toString(),
                )
            }

            override fun abort() {
                close()
                try {
                    DocumentsContract.deleteDocument(resolver, partUri)
                } catch (_: Exception) {
                }
            }

            override fun close() {
                if (!closed) {
                    closed = true
                    try {
                        outStream.close()
                    } catch (_: Exception) {
                    }
                }
            }
        }
    }

    private fun listFolderChildren(treeUri: Uri): List<SharedFileItem> {
        val result = mutableListOf<SharedFileItem>()
        return try {
            val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, treeDocId)
            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_SIZE,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
            )
            resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val idCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val sizeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                val mimeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                while (cursor.moveToNext()) {
                    val docId = if (idCol >= 0) cursor.getString(idCol).orEmpty() else continue
                    val name = if (nameCol >= 0) cursor.getString(nameCol).orEmpty() else docId
                    val mime = if (mimeCol >= 0) cursor.getString(mimeCol).orEmpty() else ""
                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) continue
                    if (name.startsWith(".karvo_") && name.endsWith(".part")) continue
                    val size = if (sizeCol >= 0 && !cursor.isNull(sizeCol)) cursor.getLong(sizeCol) else -1L
                    val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                    result.add(
                        SharedFileItem(
                            id = stableId("s:$docUri"),
                            name = name,
                            sizeBytes = size,
                            mimeType = mime.ifBlank { SafePath.guessMimeType(name) },
                            fromFolder = true,
                            uriString = docUri.toString(),
                        ),
                    )
                }
            }
            result.sortedBy { it.name.lowercase() }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun queryDisplayNameAndSize(uri: Uri): Pair<String, Long> {
        return try {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val nIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sIdx = c.getColumnIndex(OpenableColumns.SIZE)
                    val name = if (nIdx >= 0) c.getString(nIdx).orEmpty() else ""
                    val size = if (sIdx >= 0 && !c.isNull(sIdx)) c.getLong(sIdx) else -1L
                    name to size
                } else {
                    "" to -1L
                }
            } ?: ("" to -1L)
        } catch (_: Exception) {
            "" to -1L
        }
    }

    private fun stableId(seed: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(seed.toByteArray(Charsets.UTF_8))
        return digest.take(8).joinToString("") { "%02x".format(it) }
    }
}
