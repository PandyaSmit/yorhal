package io.github.pandyasmit.yorhal.siqor.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import io.github.pandyasmit.yorhal.core.design.theme.CornerStyle
import io.github.pandyasmit.yorhal.core.design.theme.TacticalTheme
import io.github.pandyasmit.yorhal.core.storage.AtomicFileStore
import io.github.pandyasmit.yorhal.core.storage.JsonPrefsStore
import io.github.pandyasmit.yorhal.core.storage.optCleanString
import io.github.pandyasmit.yorhal.siqor.model.HotspotSession
import io.github.pandyasmit.yorhal.siqor.model.SavedHotspotProfile
import io.github.pandyasmit.yorhal.siqor.model.SecurityType
import io.github.pandyasmit.yorhal.siqor.model.SiqorPrefs
import io.github.pandyasmit.yorhal.siqor.model.SpeedTestResult
import io.github.pandyasmit.yorhal.siqor.model.WolDevice
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Local-only persistence for Siqor preferences, hotspot session history,
 * and Android Keystore AES-256-GCM encrypted hotspot credentials.
 */
class SiqorRepository(context: Context) {

    private val dir = File(context.applicationContext.filesDir, "siqor").apply { mkdirs() }
    private val prefsStore = JsonPrefsStore(File(dir, "prefs.json"))
    private val sessionsFile = File(dir, "hotspot_sessions.json")
    private val secretFile = File(dir, "hotspot_secret.json")
    private val wolFile = File(dir, "wol_devices.json")
    private val speedFile = File(dir, "speed_history.json")

    companion object {
        private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
        private const val KEY_ALIAS = "yorhal_siqor_hotspot_aes256"
        private const val MAX_SESSIONS = 100
        private const val MAX_SPEED_RESULTS = 30
    }

    fun loadPrefs(): SiqorPrefs {
        val j = prefsStore.load()
        return SiqorPrefs(
            tacticalTheme = TacticalTheme.fromKey(j.optString("tacticalTheme", "mono")),
            cornerStyle = CornerStyle.fromKey(j.optString("cornerStyle", "chamfer")),
            semanticSignals = j.optBoolean("semanticSignals", true),
            scanlines = j.optBoolean("scanlines", false),
            hideWeakOnGraph = j.optBoolean("hideWeakOnGraph", true),
            dataCapMb = j.optInt("dataCapMb", 2048).coerceIn(100, 102400),
            lowBatteryAlertPct = j.optInt("lowBatteryAlertPct", 20).coerceIn(5, 60),
            highTempAlertC = j.optInt("highTempAlertC", 42).coerceIn(34, 55),
            idleAlertMinutes = j.optInt("idleAlertMinutes", 15).coerceIn(0, 120),
            alertsEnabled = j.optBoolean("alertsEnabled", true),
            watchdogAutoPromptDismissed = j.optBoolean("watchdogAutoPromptDismissed", false),
            autoPollSeconds = j.optInt("autoPollSeconds", 5).coerceIn(2, 30),
            showTechnicalDetails = j.optBoolean("showTechnicalDetails", false),
        )
    }

    fun savePrefs(prefs: SiqorPrefs) {
        val j = JSONObject()
            .put("tacticalTheme", prefs.tacticalTheme.key)
            .put("cornerStyle", prefs.cornerStyle.key)
            .put("semanticSignals", prefs.semanticSignals)
            .put("scanlines", prefs.scanlines)
            .put("hideWeakOnGraph", prefs.hideWeakOnGraph)
            .put("dataCapMb", prefs.dataCapMb)
            .put("lowBatteryAlertPct", prefs.lowBatteryAlertPct)
            .put("highTempAlertC", prefs.highTempAlertC)
            .put("idleAlertMinutes", prefs.idleAlertMinutes)
            .put("alertsEnabled", prefs.alertsEnabled)
            .put("watchdogAutoPromptDismissed", prefs.watchdogAutoPromptDismissed)
            .put("autoPollSeconds", prefs.autoPollSeconds)
            .put("showTechnicalDetails", prefs.showTechnicalDetails)
        prefsStore.save(j)
    }

    fun loadSessions(): List<HotspotSession> {
        if (!sessionsFile.exists()) return emptyList()
        return runCatching {
            val raw = AtomicFileStore.readUtf8Bounded(sessionsFile, 1024L * 1024L)
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        HotspotSession(
                            id = o.optCleanString("id"),
                            startedAtMs = o.optLong("startedAtMs", 0L),
                            endedAtMs = o.optLong("endedAtMs", 0L),
                            durationSeconds = o.optLong("durationSeconds", 0L),
                            txBytes = o.optLong("txBytes", 0L),
                            rxBytes = o.optLong("rxBytes", 0L),
                            peakRateBps = o.optLong("peakRateBps", 0L),
                            interfaceName = o.optCleanString("interfaceName"),
                            mode = o.optString("mode", "System"),
                            endReason = o.optCleanString("endReason"),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun appendSession(session: HotspotSession): List<HotspotSession> {
        val updated = (listOf(session) + loadSessions()).take(MAX_SESSIONS)
        saveSessions(updated)
        return updated
    }

    private fun saveSessions(list: List<HotspotSession>) {
        val arr = JSONArray()
        for (s in list) {
            arr.put(
                JSONObject()
                    .put("id", s.id)
                    .put("startedAtMs", s.startedAtMs)
                    .put("endedAtMs", s.endedAtMs)
                    .put("durationSeconds", s.durationSeconds)
                    .put("txBytes", s.txBytes)
                    .put("rxBytes", s.rxBytes)
                    .put("peakRateBps", s.peakRateBps)
                    .put("interfaceName", s.interfaceName)
                    .put("mode", s.mode)
                    .put("endReason", s.endReason),
            )
        }
        AtomicFileStore.writeUtf8(sessionsFile, arr.toString())
    }

    fun clearSessions() {
        AtomicFileStore.overwriteAndDelete(sessionsFile)
    }

    fun formatSessionsCsv(sessions: List<HotspotSession>): String {
        val df = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        val sb = StringBuilder()
        sb.appendLine("id,mode,interface,started_at,ended_at,duration_sec,tx_bytes,rx_bytes,peak_bps,end_reason")
        for (s in sessions) {
            sb.append(csvEscape(s.id)).append(',')
                .append(csvEscape(s.mode)).append(',')
                .append(csvEscape(s.interfaceName)).append(',')
                .append(csvEscape(df.format(Date(s.startedAtMs)))).append(',')
                .append(csvEscape(df.format(Date(s.endedAtMs)))).append(',')
                .append(s.durationSeconds).append(',')
                .append(s.txBytes).append(',')
                .append(s.rxBytes).append(',')
                .append(s.peakRateBps).append(',')
                .append(csvEscape(s.endReason))
                .appendLine()
        }
        return sb.toString()
    }

    private fun csvEscape(v: String): String {
        val clean = v.replace("\r", " ").replace("\n", " ")
        return if (clean.contains(',') || clean.contains('"')) {
            "\"${clean.replace("\"", "\"\"")}\""
        } else clean
    }

    /** Loads metadata only (password is decrypted strictly on demand when revealing/QR). */
    fun loadHotspotProfile(): SavedHotspotProfile {
        if (!secretFile.exists()) return SavedHotspotProfile()
        return runCatching {
            val o = JSONObject(AtomicFileStore.readUtf8Bounded(secretFile, 64L * 1024L))
            val secRaw = o.optString("security", SecurityType.WPA2.name)
            val sec = SecurityType.entries.firstOrNull { it.name == secRaw } ?: SecurityType.WPA2
            SavedHotspotProfile(
                ssid = o.optCleanString("ssid"),
                security = sec,
                hasPassword = o.optCleanString("cipher").isNotBlank(),
                updatedAtMs = o.optLong("updatedAtMs", 0L),
            )
        }.getOrDefault(SavedHotspotProfile())
    }

    fun saveHotspotProfile(ssid: String, password: String, security: SecurityType): SavedHotspotProfile {
        val now = System.currentTimeMillis()
        val o = JSONObject()
            .put("ssid", ssid.trim())
            .put("security", security.name)
            .put("updatedAtMs", now)
        if (password.isNotEmpty() && security != SecurityType.OPEN && security != SecurityType.OWE) {
            val (ivB64, ctB64) = encryptWithKeystore(password)
            o.put("iv", ivB64).put("cipher", ctB64)
        }
        AtomicFileStore.writeUtf8(secretFile, o.toString())
        return SavedHotspotProfile(
            ssid = ssid.trim(),
            security = security,
            hasPassword = password.isNotEmpty() && security != SecurityType.OPEN && security != SecurityType.OWE,
            updatedAtMs = now,
        )
    }

    fun revealHotspotPassword(): String {
        if (!secretFile.exists()) return ""
        return runCatching {
            val o = JSONObject(AtomicFileStore.readUtf8Bounded(secretFile, 64L * 1024L))
            val ivB64 = o.optCleanString("iv")
            val ctB64 = o.optCleanString("cipher")
            if (ivB64.isBlank() || ctB64.isBlank()) return ""
            decryptWithKeystore(ivB64, ctB64)
        }.getOrDefault("")
    }

    fun clearHotspotProfile() {
        AtomicFileStore.overwriteAndDelete(secretFile)
    }

    private fun getOrCreateKey(): SecretKey {
        val ks = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        val existing = ks.getKey(KEY_ALIAS, null)
        if (existing is SecretKey) return existing
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        gen.init(spec)
        return gen.generateKey()
    }

    private fun encryptWithKeystore(plaintext: String): Pair<String, String> {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val ct = cipher.doFinal(plaintext.toByteArray(StandardCharsets.UTF_8))
        return Base64.encodeToString(cipher.iv, Base64.NO_WRAP) to
            Base64.encodeToString(ct, Base64.NO_WRAP)
    }

    private fun decryptWithKeystore(ivB64: String, ctB64: String): String {
        val iv = Base64.decode(ivB64, Base64.NO_WRAP)
        val ct = Base64.decode(ctB64, Base64.NO_WRAP)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
        return String(cipher.doFinal(ct), StandardCharsets.UTF_8)
    }

    fun loadWolDevices(): List<WolDevice> {
        if (!wolFile.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(AtomicFileStore.readUtf8Bounded(wolFile, 256L * 1024L))
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        WolDevice(
                            id = o.optCleanString("id"),
                            name = o.optCleanString("name"),
                            mac = o.optCleanString("mac"),
                            broadcastIp = o.optString("broadcastIp", "255.255.255.255"),
                            port = o.optInt("port", 9),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveWolDevices(list: List<WolDevice>) {
        val arr = JSONArray()
        for (d in list) {
            arr.put(
                JSONObject()
                    .put("id", d.id)
                    .put("name", d.name)
                    .put("mac", d.mac)
                    .put("broadcastIp", d.broadcastIp)
                    .put("port", d.port),
            )
        }
        AtomicFileStore.writeUtf8(wolFile, arr.toString())
    }

    fun loadSpeedHistory(): List<SpeedTestResult> {
        if (!speedFile.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(AtomicFileStore.readUtf8Bounded(speedFile, 256L * 1024L))
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        SpeedTestResult(
                            id = o.optCleanString("id"),
                            timestampMs = o.optLong("timestampMs", 0L),
                            downloadMbps = o.optDouble("downloadMbps", 0.0),
                            uploadMbps = o.optDouble("uploadMbps", 0.0),
                            latencyMs = o.optInt("latencyMs", 0),
                            networkLabel = o.optCleanString("networkLabel"),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun appendSpeedResult(result: SpeedTestResult): List<SpeedTestResult> {
        val updated = (listOf(result) + loadSpeedHistory()).take(MAX_SPEED_RESULTS)
        val arr = JSONArray()
        for (r in updated) {
            arr.put(
                JSONObject()
                    .put("id", r.id)
                    .put("timestampMs", r.timestampMs)
                    .put("downloadMbps", r.downloadMbps)
                    .put("uploadMbps", r.uploadMbps)
                    .put("latencyMs", r.latencyMs)
                    .put("networkLabel", r.networkLabel),
            )
        }
        AtomicFileStore.writeUtf8(speedFile, arr.toString())
        return updated
    }

    fun clearSpeedHistory() {
        AtomicFileStore.overwriteAndDelete(speedFile)
    }
}
