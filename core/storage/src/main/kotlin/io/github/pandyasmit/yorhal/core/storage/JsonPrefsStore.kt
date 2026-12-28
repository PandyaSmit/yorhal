package io.github.pandyasmit.yorhal.core.storage

import io.github.pandyasmit.yorhal.core.crypto.JsonDepthGuard
import org.json.JSONObject
import java.io.File

/**
 * Bounded non-secret JSON preferences store.
 * Never store secrets, item titles, or item counts here.
 */
class JsonPrefsStore(
    private val prefsFile: File,
    private val maxBytes: Long = DEFAULT_MAX_PREFS_BYTES,
) {
    companion object {
        const val DEFAULT_MAX_PREFS_BYTES = 256L * 1024L
    }

    fun load(): JSONObject {
        AtomicFileStore.cleanupTempFiles(prefsFile)
        if (!prefsFile.exists() || prefsFile.length() > maxBytes) return JSONObject()
        return runCatching {
            val raw = AtomicFileStore.readUtf8Bounded(prefsFile, maxBytes)
            JsonDepthGuard.check(raw)
            JSONObject(raw)
        }.getOrElse { JSONObject() }
    }

    fun save(json: JSONObject) {
        AtomicFileStore.writeUtf8(prefsFile, json.toString(2))
    }

    fun clear() {
        AtomicFileStore.overwriteAndDelete(prefsFile, maxBytes)
        AtomicFileStore.cleanupTempFiles(prefsFile)
    }
}

/**
 * Reads a string field from [JSONObject], returning `""` instead of the literal string `"null"`.
 */
fun JSONObject.optCleanString(key: String): String =
    if (isNull(key)) "" else optString(key, "")
