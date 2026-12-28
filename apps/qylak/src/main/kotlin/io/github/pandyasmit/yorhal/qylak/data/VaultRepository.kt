package io.github.pandyasmit.yorhal.qylak.data

import android.content.Context
import io.github.pandyasmit.yorhal.core.crypto.DomainHashRecord
import io.github.pandyasmit.yorhal.core.crypto.EnvelopeCrypto
import io.github.pandyasmit.yorhal.core.crypto.JsonDepthGuard
import io.github.pandyasmit.yorhal.core.crypto.android.BiometricKeystoreHelper
import io.github.pandyasmit.yorhal.core.design.theme.SeedPalette
import io.github.pandyasmit.yorhal.core.design.theme.ThemeMode
import io.github.pandyasmit.yorhal.core.storage.EnvelopeFileStore
import io.github.pandyasmit.yorhal.core.storage.EnvelopeLoadResult
import io.github.pandyasmit.yorhal.core.storage.JsonPrefsStore
import io.github.pandyasmit.yorhal.core.storage.LockoutState
import io.github.pandyasmit.yorhal.core.storage.optCleanString
import io.github.pandyasmit.yorhal.qylak.model.AppPrefs
import io.github.pandyasmit.yorhal.qylak.model.AutoLockOption
import io.github.pandyasmit.yorhal.qylak.model.CardHelpers
import io.github.pandyasmit.yorhal.qylak.model.DecryptedVaultPayload
import io.github.pandyasmit.yorhal.qylak.model.ItemType
import io.github.pandyasmit.yorhal.qylak.model.QYLAK_SCHEMA
import io.github.pandyasmit.yorhal.qylak.model.QYLAK_STEP_UP_PIN_DOMAIN
import io.github.pandyasmit.yorhal.qylak.model.VaultItem
import io.github.pandyasmit.yorhal.qylak.model.VaultSortOrder
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.File
import java.nio.charset.StandardCharsets
import java.time.Instant
import java.time.YearMonth
import java.util.UUID

/**
 * Qylak repository built directly on `:core:crypto` and `:core:storage`.
 * Separates encrypted `vault.enc.json` (`qylak-vault-v1`) from non-secret `app_prefs.json`.
 */
class VaultRepository(
    vaultFile: File,
    prefsFile: File,
) {
    constructor(context: Context) : this(
        vaultFile = File(context.filesDir, "vault.enc.json"),
        prefsFile = File(context.filesDir, "app_prefs.json"),
    )

    val envelopeStore = EnvelopeFileStore(vaultFile, schema = QYLAK_SCHEMA)
    private val prefsStore = JsonPrefsStore(prefsFile)

    fun loadEnvelope(): EnvelopeLoadResult = envelopeStore.load()

    fun wipeAllVaultData() {
        BiometricKeystoreHelper.deleteAllYorhalBioKeys()
        envelopeStore.wipe()
    }

    fun loadPrefs(): AppPrefs {
        val o = prefsStore.load()
        if (o.length() == 0) return AppPrefs()
        return AppPrefs(
            themeMode = ThemeMode.fromKey(o.optCleanString("themeMode")),
            palette = SeedPalette.fromKey(o.optCleanString("palette")),
            dynamicColor = o.optBoolean("dynamicColor", false),
            blockScreenshots = o.optBoolean("blockScreenshots", true),
            clipboardClear = o.optBoolean("clipboardClear", true),
            clipboardTimeoutSec = o.optInt("clipboardTimeoutSec", 45).coerceIn(15, 120),
            autoLock = AutoLockOption.fromKey(o.optCleanString("autoLock")),
            sortOrder = VaultSortOrder.entries.firstOrNull { it.name == o.optCleanString("sortOrder") }
                ?: VaultSortOrder.FAVORITES_FIRST,
            vaultLockout = LockoutState(
                failedAttempts = o.optInt("vaultFailedAttempts", 0).coerceAtLeast(0),
                lockoutUntilEpochMs = o.optLong("vaultLockoutEpochMs", 0L).coerceAtLeast(0L),
                lockoutUntilElapsedMs = o.optLong("vaultLockoutElapsedMs", 0L).coerceAtLeast(0L),
                lockoutBootCount = o.optInt("vaultLockoutBootCount", -1),
            ),
            stepUpLockout = LockoutState(
                failedAttempts = o.optInt("stepUpFailedAttempts", 0).coerceAtLeast(0),
                lockoutUntilEpochMs = o.optLong("stepUpLockoutEpochMs", 0L).coerceAtLeast(0L),
                lockoutUntilElapsedMs = o.optLong("stepUpLockoutElapsedMs", 0L).coerceAtLeast(0L),
                lockoutBootCount = o.optInt("stepUpLockoutBootCount", -1),
            ),
        )
    }

    fun savePrefs(prefs: AppPrefs) {
        val o = JSONObject()
            .put("themeMode", prefs.themeMode.key)
            .put("palette", prefs.palette.key)
            .put("dynamicColor", prefs.dynamicColor)
            .put("blockScreenshots", prefs.blockScreenshots)
            .put("clipboardClear", prefs.clipboardClear)
            .put("clipboardTimeoutSec", prefs.clipboardTimeoutSec)
            .put("autoLock", prefs.autoLock.key)
            .put("sortOrder", prefs.sortOrder.name)
            .put("vaultFailedAttempts", prefs.vaultLockout.failedAttempts)
            .put("vaultLockoutEpochMs", prefs.vaultLockout.lockoutUntilEpochMs)
            .put("vaultLockoutElapsedMs", prefs.vaultLockout.lockoutUntilElapsedMs)
            .put("vaultLockoutBootCount", prefs.vaultLockout.lockoutBootCount)
            .put("stepUpFailedAttempts", prefs.stepUpLockout.failedAttempts)
            .put("stepUpLockoutEpochMs", prefs.stepUpLockout.lockoutUntilEpochMs)
            .put("stepUpLockoutElapsedMs", prefs.stepUpLockout.lockoutUntilElapsedMs)
            .put("stepUpLockoutBootCount", prefs.stepUpLockout.lockoutBootCount)
        prefsStore.save(o)
    }

    companion object {
        fun encodePayloadBytes(
            items: List<VaultItem>,
            stepUpPin: DomainHashRecord? = null,
        ): ByteArray {
            val root = JSONObject()
            root.put("version", 1)
            root.put("updatedAt", Instant.now().toString())
            stepUpPin?.let { rec ->
                root.put(
                    "stepUpPin",
                    JSONObject()
                        .put("domain", rec.domain)
                        .put("saltB64", rec.saltB64)
                        .put("hashB64", rec.hashB64)
                        .put("memoryKiB", rec.memoryKiB)
                        .put("iterations", rec.iterations)
                        .put("parallelism", rec.parallelism)
                        .put("version", rec.version),
                )
            }
            val arr = JSONArray()
            items.forEach { arr.put(encodeItem(it)) }
            root.put("items", arr)
            return root.toString().toByteArray(StandardCharsets.UTF_8)
        }

        fun decodePayloadBytes(bytes: ByteArray): DecryptedVaultPayload {
            val raw = String(bytes, StandardCharsets.UTF_8)
            JsonDepthGuard.check(raw)
            val root = try {
                JSONObject(raw)
            } catch (_: JSONException) {
                throw IllegalArgumentException("Vault payload JSON is malformed.")
            }

            val arr = root.optJSONArray("items") ?: JSONArray()
            val seenIds = HashSet<String>()
            val items = mutableListOf<VaultItem>()
            for (i in 0 until arr.length()) {
                val decoded = arr.optJSONObject(i)?.let(::decodeItem) ?: continue
                var id = decoded.id
                while (!seenIds.add(id)) {
                    id = UUID.randomUUID().toString()
                }
                items.add(if (id == decoded.id) decoded else decoded.copy(id = id))
            }

            val stepUpPin = root.optJSONObject("stepUpPin")?.let { p ->
                val domain = p.optCleanString("domain")
                val saltB64 = p.optCleanString("saltB64")
                val hashB64 = p.optCleanString("hashB64")
                val mem = p.optInt("memoryKiB", EnvelopeCrypto.DEFAULT_PIN_MEMORY_KIB)
                val iters = p.optInt("iterations", EnvelopeCrypto.DEFAULT_PIN_ITERATIONS)
                val par = p.optInt("parallelism", EnvelopeCrypto.DEFAULT_PIN_PARALLELISM)
                val ver = p.optInt("version", 1)
                val valid = domain == QYLAK_STEP_UP_PIN_DOMAIN &&
                    saltB64.isNotBlank() && hashB64.isNotBlank() &&
                    mem in EnvelopeCrypto.MIN_ARGON2_MEMORY_KIB..EnvelopeCrypto.MAX_ARGON2_MEMORY_KIB &&
                    iters in EnvelopeCrypto.MIN_ARGON2_ITERATIONS..EnvelopeCrypto.MAX_ARGON2_ITERATIONS &&
                    par in EnvelopeCrypto.MIN_ARGON2_PARALLELISM..EnvelopeCrypto.MAX_ARGON2_PARALLELISM &&
                    mem.toLong() * iters.toLong() <= EnvelopeCrypto.MAX_ARGON2_COST &&
                    ver == 1
                if (valid) {
                    DomainHashRecord(
                        domain = domain,
                        saltB64 = saltB64,
                        hashB64 = hashB64,
                        memoryKiB = mem,
                        iterations = iters,
                        parallelism = par,
                        version = ver,
                    )
                } else null
            }

            return DecryptedVaultPayload(
                version = root.optInt("version", 1),
                updatedAt = root.optCleanString("updatedAt").ifEmpty { Instant.now().toString() },
                items = items,
                stepUpPin = stepUpPin,
            )
        }

        private fun encodeItem(item: VaultItem): JSONObject {
            val obj = JSONObject()
                .put("id", item.id)
                .put("type", item.type.key)
                .put("createdAt", item.createdAt)
                .put("updatedAt", item.updatedAt)
                .put("isFavorite", item.isFavorite)
            if (item.colorKey.isNotBlank()) obj.put("colorKey", item.colorKey)
            when (item.type) {
                ItemType.CARD -> {
                    obj.put("nickname", item.nickname)
                    obj.put("network", item.network)
                    obj.put("number", item.number)
                    obj.put("last4", item.last4)
                    obj.put("expiry", item.expiry)
                    obj.put("cvv", item.cvv)
                    obj.put("pin", item.pin)
                    if (item.bankKey.isNotBlank()) obj.put("bankKey", item.bankKey)
                    if (item.cardTier.isNotBlank()) obj.put("cardTier", item.cardTier)
                    obj.put("name", item.name)
                    obj.put("billDate", item.billDate)
                    obj.put("dueDate", item.dueDate)
                    obj.put("notes", item.notes)
                }
                ItemType.LOGIN -> {
                    obj.put("site", item.site)
                    obj.put("url", item.url)
                    obj.put("username", item.username)
                    obj.put("password", item.password)
                    obj.put("notes", item.notes)
                }
                ItemType.PIN -> {
                    obj.put("label", item.label)
                    obj.put("pinApp", item.pinApp)
                    obj.put("pin", item.pin)
                    if (item.bankKey.isNotBlank()) obj.put("bankKey", item.bankKey)
                    obj.put("notes", item.notes)
                }
                ItemType.KEY -> {
                    obj.put("label", item.label)
                    obj.put("value", item.value)
                    obj.put("notes", item.notes)
                }
                ItemType.NOTE -> {
                    obj.put("text", item.text)
                }
            }
            return obj
        }

        private fun decodeItem(obj: JSONObject): VaultItem? {
            val type = ItemType.fromKey(obj.optCleanString("type")) ?: return null
            val now = Instant.now().toString()
            val id = obj.optCleanString("id").trim().ifEmpty { UUID.randomUUID().toString() }
            val createdAt = obj.optCleanString("createdAt").ifEmpty { now }
            val updatedAt = obj.optCleanString("updatedAt").ifEmpty { now }
            val isFavorite = obj.optBoolean("isFavorite", false)
            val colorKey = obj.optCleanString("colorKey").trim()

            return when (type) {
                ItemType.CARD -> {
                    val digits = CardHelpers.digitsOnly(obj.optCleanString("number")).take(19)
                    val network = obj.optCleanString("network").trim()
                        .ifEmpty { CardHelpers.detectNetwork(digits) }
                    val last4 = CardHelpers.digitsOnly(obj.optCleanString("last4")).takeLast(4)
                        .ifEmpty { digits.takeLast(4) }
                    val rawExpiry = obj.optCleanString("expiry").trim().take(32)
                    VaultItem(
                        id = id, type = type, createdAt = createdAt, updatedAt = updatedAt,
                        isFavorite = isFavorite, colorKey = colorKey,
                        nickname = obj.optCleanString("nickname").trim(),
                        network = network,
                        number = if (digits.isNotEmpty()) CardHelpers.formatCardFours(digits) else obj.optCleanString("number").trim().take(24),
                        last4 = last4,
                        expiry = CardHelpers.normalizeExpiry(rawExpiry).ifEmpty { rawExpiry },
                        cvv = CardHelpers.digitsOnly(obj.optCleanString("cvv")).take(4),
                        pin = CardHelpers.digitsOnly(obj.optCleanString("pin")).take(6),
                        bankKey = obj.optCleanString("bankKey").trim(),
                        cardTier = obj.optCleanString("cardTier").trim(),
                        name = obj.optCleanString("name").trim(),
                        billDate = obj.optCleanString("billDate").trim(),
                        dueDate = obj.optCleanString("dueDate").trim(),
                        notes = obj.optCleanString("notes").trim(),
                    )
                }
                ItemType.LOGIN -> VaultItem(
                    id = id, type = type, createdAt = createdAt, updatedAt = updatedAt,
                    isFavorite = isFavorite, colorKey = colorKey,
                    site = obj.optCleanString("site").trim(),
                    url = obj.optCleanString("url").trim(),
                    username = obj.optCleanString("username").trim(),
                    password = obj.optCleanString("password"),
                    notes = obj.optCleanString("notes").trim(),
                )
                ItemType.PIN -> VaultItem(
                    id = id, type = type, createdAt = createdAt, updatedAt = updatedAt,
                    isFavorite = isFavorite, colorKey = colorKey,
                    label = obj.optCleanString("label").trim(),
                    pinApp = obj.optCleanString("pinApp").trim(),
                    pin = CardHelpers.digitsOnly(obj.optCleanString("pin")).take(12),
                    bankKey = obj.optCleanString("bankKey").trim(),
                    notes = obj.optCleanString("notes").trim(),
                )
                ItemType.KEY -> VaultItem(
                    id = id, type = type, createdAt = createdAt, updatedAt = updatedAt,
                    isFavorite = isFavorite, colorKey = colorKey,
                    label = obj.optCleanString("label").trim(),
                    value = obj.optCleanString("value"),
                    notes = obj.optCleanString("notes").trim(),
                )
                ItemType.NOTE -> VaultItem(
                    id = id, type = type, createdAt = createdAt, updatedAt = updatedAt,
                    isFavorite = isFavorite, colorKey = colorKey,
                    text = obj.optCleanString("text"),
                )
            }
        }

        fun sampleItems(): List<VaultItem> {
            val now = Instant.now().toString()
            val nextMonth = YearMonth.now().plusMonths(1)
            val exp = "%02d/%02d".format(nextMonth.monthValue, nextMonth.year % 100)
            return listOf(
                VaultItem(
                    id = "sample-card-hdfc",
                    type = ItemType.CARD,
                    createdAt = now, updatedAt = now,
                    isFavorite = true, colorKey = "cobalt",
                    nickname = "Regalia Gold (Sample)",
                    network = "Visa",
                    number = "4532 0151 1283 0366",
                    last4 = "0366",
                    expiry = "08/29",
                    cvv = "412",
                    pin = "7391",
                    bankKey = "hdfc",
                    cardTier = "signature",
                    name = "Smit Pandya",
                    billDate = "5",
                    dueDate = "25",
                    notes = "Sample card — safe to delete anytime",
                ),
                VaultItem(
                    id = "sample-card-rupay",
                    type = ItemType.CARD,
                    createdAt = now, updatedAt = now,
                    colorKey = "lagoon",
                    nickname = "SBI RuPay Select (Sample)",
                    network = "RuPay",
                    number = "6070 9311 4520 8847",
                    last4 = "8847",
                    expiry = exp,
                    cvv = "789",
                    bankKey = "sbi",
                    cardTier = "select",
                    name = "Smit Pandya",
                    billDate = "12",
                    dueDate = "2",
                    notes = "Sample RuPay card",
                ),
                VaultItem(
                    id = "sample-login-demo",
                    type = ItemType.LOGIN,
                    createdAt = now, updatedAt = now,
                    isFavorite = true, colorKey = "berry",
                    site = "Example Banking (Sample)",
                    url = "https://example-bank.test",
                    username = "smit@example.test",
                    password = "K9!mP2#qR7@vX4\$nL8&z",
                    notes = "Sample login",
                ),
                VaultItem(
                    id = "sample-pin-upi",
                    type = ItemType.PIN,
                    createdAt = now, updatedAt = now,
                    isFavorite = true, colorKey = "sunset",
                    label = "UPI PIN (Sample)",
                    pinApp = "ICICI Bank · 6-digit UPI",
                    pin = "482916",
                    bankKey = "icici",
                    notes = "Protected by Reveal Lock",
                ),
                VaultItem(
                    id = "sample-key-demo",
                    type = ItemType.KEY,
                    createdAt = now, updatedAt = now,
                    colorKey = "mango",
                    label = "Recovery Codes (Sample)",
                    value = "ABCD-1234-EFGH-5678",
                    notes = "Backup key sample",
                ),
                VaultItem(
                    id = "sample-note-wifi",
                    type = ItemType.NOTE,
                    createdAt = now, updatedAt = now,
                    colorKey = "mint",
                    text = "Guest Wi-Fi (Sample)\nSSID: CedarGuest_5G\nPass: lantern-48-rain",
                ),
            )
        }
    }
}
