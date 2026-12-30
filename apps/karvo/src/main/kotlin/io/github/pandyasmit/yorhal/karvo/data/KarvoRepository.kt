package io.github.pandyasmit.yorhal.karvo.data

import android.content.Context
import android.os.Build
import io.github.pandyasmit.yorhal.core.design.theme.CornerStyle
import io.github.pandyasmit.yorhal.core.design.theme.TacticalTheme
import io.github.pandyasmit.yorhal.core.storage.AtomicFileStore
import io.github.pandyasmit.yorhal.karvo.model.KarvoPrefs
import io.github.pandyasmit.yorhal.karvo.model.TransferDirection
import io.github.pandyasmit.yorhal.karvo.model.TransferRecord
import io.github.pandyasmit.yorhal.karvo.model.TransferStatus
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class KarvoRepository(context: Context) {
    private val dir = File(context.applicationContext.filesDir, "karvo").apply { mkdirs() }
    private val prefsFile = File(dir, "prefs.json")
    private val historyFile = File(dir, "history.json")
    private val defaultDeviceName = Build.MODEL?.takeIf { it.isNotBlank() } ?: "Karvo Android"

    fun loadPrefs(): KarvoPrefs {
        if (!prefsFile.exists()) return KarvoPrefs(deviceName = defaultDeviceName)
        val raw = runCatching { AtomicFileStore.readUtf8Bounded(prefsFile) }.getOrNull()
            ?: return KarvoPrefs(deviceName = defaultDeviceName)
        return try {
            val j = JSONObject(raw)
            KarvoPrefs(
                port = j.optInt("port", 8443).coerceIn(1024, 65535),
                deviceName = j.optString("deviceName", defaultDeviceName).ifBlank { defaultDeviceName },
                autoApproveSameDevice = j.optBoolean("autoApproveSameDevice", false),
                receivedFolderUri = j.optString("receivedFolderUri", ""),
                receivedFolderLabel = j.optString("receivedFolderLabel", ""),
                sharedFolderUri = j.optString("sharedFolderUri", ""),
                sharedFolderLabel = j.optString("sharedFolderLabel", ""),
                tacticalTheme = TacticalTheme.fromKey(j.optString("tacticalTheme", "mono")),
                cornerStyle = CornerStyle.fromKey(j.optString("cornerStyle", "chamfer")),
                semanticSignals = j.optBoolean("semanticSignals", true),
                scanlines = j.optBoolean("scanlines", false),
            )
        } catch (_: Exception) {
            KarvoPrefs(deviceName = defaultDeviceName)
        }
    }

    fun savePrefs(prefs: KarvoPrefs) {
        val j = JSONObject()
            .put("port", prefs.port)
            .put("deviceName", prefs.deviceName)
            .put("autoApproveSameDevice", prefs.autoApproveSameDevice)
            .put("receivedFolderUri", prefs.receivedFolderUri)
            .put("receivedFolderLabel", prefs.receivedFolderLabel)
            .put("sharedFolderUri", prefs.sharedFolderUri)
            .put("sharedFolderLabel", prefs.sharedFolderLabel)
            .put("tacticalTheme", prefs.tacticalTheme.name.lowercase())
            .put("cornerStyle", prefs.cornerStyle.name.lowercase())
            .put("semanticSignals", prefs.semanticSignals)
            .put("scanlines", prefs.scanlines)
        AtomicFileStore.writeUtf8(prefsFile, j.toString())
    }

    fun loadHistory(): List<TransferRecord> {
        if (!historyFile.exists()) return emptyList()
        val raw = runCatching { AtomicFileStore.readUtf8Bounded(historyFile) }.getOrNull() ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val dirEnum = runCatching { TransferDirection.valueOf(o.optString("direction", "RECEIVE")) }
                        .getOrDefault(TransferDirection.RECEIVE)
                    val statusEnum = runCatching { TransferStatus.valueOf(o.optString("status", "COMPLETED")) }
                        .getOrDefault(TransferStatus.COMPLETED)
                    add(
                        TransferRecord(
                            id = o.optString("id"),
                            fileName = o.optString("fileName"),
                            sizeBytes = o.optLong("sizeBytes", 0L),
                            direction = dirEnum,
                            deviceName = o.optString("deviceName", "Browser"),
                            timestampMs = o.optLong("timestampMs", 0L),
                            status = statusEnum,
                            error = o.optString("error", ""),
                        ),
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveHistory(records: List<TransferRecord>) {
        val arr = JSONArray()
        for (r in records.take(MAX_HISTORY)) {
            arr.put(
                JSONObject()
                    .put("id", r.id)
                    .put("fileName", r.fileName)
                    .put("sizeBytes", r.sizeBytes)
                    .put("direction", r.direction.name)
                    .put("deviceName", r.deviceName)
                    .put("timestampMs", r.timestampMs)
                    .put("status", r.status.name)
                    .put("error", r.error),
            )
        }
        AtomicFileStore.writeUtf8(historyFile, arr.toString())
    }

    companion object {
        private const val MAX_HISTORY = 200
    }
}
