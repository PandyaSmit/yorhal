package io.github.pandyasmit.yorhal.qylak.model

import io.github.pandyasmit.yorhal.core.crypto.DomainHashRecord
import io.github.pandyasmit.yorhal.core.design.theme.CornerStyle
import io.github.pandyasmit.yorhal.core.design.theme.HomeSectionsLayout
import io.github.pandyasmit.yorhal.core.design.theme.SeedPalette
import io.github.pandyasmit.yorhal.core.design.theme.TacticalTheme
import io.github.pandyasmit.yorhal.core.design.theme.ThemeMode
import io.github.pandyasmit.yorhal.core.storage.LockoutState
import java.net.URI
import java.time.Instant
import java.time.YearMonth
import java.util.UUID

const val QYLAK_SCHEMA = "qylak-vault-v1"
const val QYLAK_STEP_UP_PIN_DOMAIN = "qylak-stepup-pin-v1"
const val PIN_REVEAL_SECONDS = 20

enum class ItemType(val key: String, val plural: String, val singular: String) {
    CARD("card", "Cards", "Card"),
    LOGIN("login", "Logins", "Login"),
    PIN("pin", "PINs", "PIN"),
    KEY("key", "Keys", "Key"),
    NOTE("note", "Notes", "Note");

    companion object {
        fun fromKey(raw: String?): ItemType? =
            entries.firstOrNull { it.key.equals(raw, ignoreCase = true) }
    }
}

enum class VaultSection(val key: String, val label: String) {
    CARDS("cards", "Cards"),
    PINS("pins", "PINs"),
    LOGINS("logins", "Logins"),
    KEYS("keys", "Keys"),
    NOTES("notes", "Notes"),
    PINNED("pinned", "Pinned"),
}

enum class AutoLockOption(val key: String, val label: String, val timeoutMs: Long) {
    IMMEDIATE("immediate", "Immediate", 0L),
    SEC_30("30s", "30s", 30_000L),
    MIN_1("1m", "1 min", 60_000L),
    MIN_5("5m", "5 min", 300_000L),
    MIN_15("15m", "15 min", 900_000L);

    companion object {
        fun fromKey(raw: String?): AutoLockOption =
            entries.firstOrNull { it.key == raw } ?: MIN_1
    }
}

enum class ClipboardTimeoutOption(val seconds: Int, val label: String) {
    SEC_30(30, "30s"),
    SEC_45(45, "45s"),
    SEC_60(60, "60s"),
}

enum class VaultSortOrder(val label: String) {
    FAVORITES_FIRST("Pinned first"),
    NAME_ASC("Name A-Z"),
    RECENT("Recently updated"),
}

enum class SensitiveField { CVV, PIN }

enum class ConflictMode(val label: String) {
    KEEP_NEWER("Keep newer"),
    OVERWRITE("Overwrite existing"),
}

enum class ExportFormat(val label: String, val extension: String, val mimeType: String, val encrypted: Boolean) {
    QYLAK_ENCRYPTED("Encrypted backup (.qylak.json)", "qylak.json", "application/json", true),
    BITWARDEN_JSON("Bitwarden JSON", "bitwarden.json", "application/json", false),
    CHROME_LOGIN_CSV("Chrome / Edge / Brave CSV", "logins.csv", "text/csv", false),
}

data class MergePreview(
    val fileName: String,
    val formatLabel: String,
    val sourceEncrypted: Boolean,
    val incomingItems: List<VaultItem>,
    val addCount: Int,
    val updateCount: Int,
    val olderConflictCount: Int,
    val skippedCount: Int,
    val assignedIdCount: Int,
)

/**
 * Non-secret UI & lockout preferences stored separately from the encrypted envelope.
 */
data class AppPrefs(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val palette: SeedPalette = SeedPalette.OCEAN,
    val tacticalTheme: TacticalTheme = TacticalTheme.MONO,
    val cornerStyle: CornerStyle = CornerStyle.CHAMFER,
    val semanticSignals: Boolean = true,
    val scanlines: Boolean = false,
    val homeSectionsLayout: HomeSectionsLayout = HomeSectionsLayout.COMPACT,
    val dynamicColor: Boolean = false,
    val blockScreenshots: Boolean = true,
    val skipStepUpWhenUnlocked: Boolean = false,
    val clipboardClear: Boolean = true,
    val clipboardTimeoutSec: Int = 45,
    val autoLock: AutoLockOption = AutoLockOption.MIN_1,
    val sortOrder: VaultSortOrder = VaultSortOrder.FAVORITES_FIRST,
    val lastBackupEpochMs: Long = 0L,
    val lastSeenVersion: String = "",
    val vaultLockout: LockoutState = LockoutState(),
    val stepUpLockout: LockoutState = LockoutState(),
)

data class VaultItem(
    val id: String = UUID.randomUUID().toString(),
    val type: ItemType,
    val createdAt: String = Instant.now().toString(),
    val updatedAt: String = Instant.now().toString(),
    val isFavorite: Boolean = false,
    val colorKey: String = "",
    // CARD
    val nickname: String = "",
    val network: String = "",
    val number: String = "",
    val last4: String = "",
    val expiry: String = "",
    val cvv: String = "",
    val pin: String = "",
    val bankKey: String = "",
    val cardTier: String = "",
    val name: String = "",
    val billDate: String = "",
    val dueDate: String = "",
    // LOGIN
    val site: String = "",
    val url: String = "",
    val username: String = "",
    val password: String = "",
    val totpSecret: String = "",
    val passwordHistory: List<String> = emptyList(),
    // PIN
    val label: String = "",
    val pinApp: String = "",
    // KEY
    val value: String = "",
    // NOTE & shared notes
    val text: String = "",
    val notes: String = "",
) {
    fun displayTitle(): String = when (type) {
        ItemType.CARD -> nickname.ifBlank {
            val bank = CardBranding.findBank(bankKey)?.shortName
            val suffix = last4.ifBlank { CardHelpers.digitsOnly(number).takeLast(4) }
            listOfNotNull(bank, network.ifBlank { null }, suffix.takeIf { it.isNotEmpty() }?.let { "••$it" })
                .joinToString(" ")
                .ifBlank { "Card" }
        }
        ItemType.LOGIN -> site.ifBlank { CardHelpers.displayHost(url).ifBlank { username.ifBlank { "Login" } } }
        ItemType.PIN -> label.ifBlank { pinApp.ifBlank { "PIN" } }
        ItemType.KEY -> label.ifBlank { "Key" }
        ItemType.NOTE -> text.lineSequence().firstOrNull { it.isNotBlank() }?.take(48) ?: "Note"
    }

    fun matchesQuery(query: String): Boolean {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return true
        // Never index raw CVV, PIN, password, or key value in search.
        return when (type) {
            ItemType.CARD -> listOf(
                nickname, network, last4, name,
                CardBranding.findBank(bankKey)?.displayName.orEmpty(),
                CardBranding.findTier(cardTier)?.label.orEmpty(),
                notes,
            ).any { it.lowercase().contains(q) }
            ItemType.LOGIN -> listOf(site, url, username, notes).any { it.lowercase().contains(q) }
            ItemType.PIN -> listOf(
                label, pinApp,
                CardBranding.findBank(bankKey)?.displayName.orEmpty(),
                notes,
            ).any { it.lowercase().contains(q) }
            ItemType.KEY -> listOf(label, notes).any { it.lowercase().contains(q) }
            ItemType.NOTE -> text.lowercase().contains(q)
        }
    }

    fun resolveQuickCopy(inPinsFilter: Boolean = false): QuickCopyAction? = when (type) {
        ItemType.PIN -> pin.takeIf { it.isNotBlank() }?.let { QuickCopyAction.Sensitive(SensitiveField.PIN, it) }
        ItemType.CARD -> if (inPinsFilter && pin.isNotBlank()) {
            QuickCopyAction.Sensitive(SensitiveField.PIN, pin)
        } else {
            CardHelpers.digitsOnly(number).takeIf { it.isNotEmpty() }?.let {
                QuickCopyAction.Copy("Card number", it, sensitive = true)
            }
        }
        ItemType.LOGIN -> when {
            password.isNotBlank() -> QuickCopyAction.Copy("Password", password, sensitive = true)
            username.isNotBlank() -> QuickCopyAction.Copy("Username", username, sensitive = false)
            else -> null
        }
        ItemType.KEY -> value.takeIf { it.isNotBlank() }?.let { QuickCopyAction.Copy("Key", it, sensitive = true) }
        ItemType.NOTE -> text.takeIf { it.isNotBlank() }?.let { QuickCopyAction.Copy("Note", it, sensitive = true) }
    }
}

sealed interface QuickCopyAction {
    data class Copy(val label: String, val value: String, val sensitive: Boolean) : QuickCopyAction
    data class Sensitive(val field: SensitiveField, val value: String) : QuickCopyAction
}

data class DecryptedVaultPayload(
    val version: Int = 1,
    val updatedAt: String = Instant.now().toString(),
    val items: List<VaultItem> = emptyList(),
    val stepUpPin: DomainHashRecord? = null,
)

object CardHelpers {
    private val COMMON_WEAK_PINS = setOf(
        "112233", "223344", "159753", "258025", "147258", "090909", "102030", "131313", "696969",
    )

    fun digitsOnly(raw: String): String = buildString(raw.length) {
        for (ch in raw) if (ch in '0'..'9') append(ch)
    }

    fun formatCardFours(raw: String): String {
        val d = digitsOnly(raw).take(19)
        if (d.isEmpty()) return ""
        return d.chunked(4).joinToString(" ")
    }

    fun maskCardNumber(number: String, last4: String): String {
        val tail = last4.ifBlank { digitsOnly(number).takeLast(4) }.ifBlank { "••••" }
        return "••••  ••••  ••••  $tail"
    }

    fun isValidLuhn(raw: String): Boolean {
        val digits = digitsOnly(raw)
        if (digits.length < 12) return false
        var sum = 0
        var doubleNext = false
        for (i in digits.length - 1 downTo 0) {
            var n = digits[i] - '0'
            if (doubleNext) {
                n *= 2
                if (n > 9) n -= 9
            }
            sum += n
            doubleNext = !doubleNext
        }
        return sum % 10 == 0
    }

    fun detectNetwork(raw: String): String {
        val d = digitsOnly(raw)
        if (d.isEmpty()) return ""
        return when {
            d.startsWith("4") -> "Visa"
            d.startsWith("34") || d.startsWith("37") -> "Amex"
            d.startsWith("35") -> "JCB"
            d.startsWith("62") -> "UnionPay"
            d.startsWith("30") || d.startsWith("36") || d.startsWith("38") -> "Diners"
            d.startsWith("6011") || d.startsWith("644") || d.startsWith("65") -> "Discover"
            d.startsWith("60") || d.startsWith("81") || d.startsWith("82") || d.startsWith("508") -> "RuPay"
            d.startsWith("50") || d.startsWith("56") || d.startsWith("57") || d.startsWith("58") || d.startsWith("6") -> "Maestro"
            d.take(2).toIntOrNull()?.let { it in 51..55 } == true -> "Mastercard"
            d.take(4).toIntOrNull()?.let { it in 2221..2720 } == true -> "Mastercard"
            else -> ""
        }
    }

    fun normalizeExpiry(raw: String): String {
        val d = digitsOnly(raw).take(6)
        if (d.isEmpty()) return ""
        return when {
            d.length <= 2 -> d
            d.length == 3 -> "${d.substring(0, 2)}/${d.substring(2)}"
            d.length == 4 -> "${d.substring(0, 2)}/${d.substring(2, 4)}"
            else -> "${d.substring(0, 2)}/${d.takeLast(2)}"
        }
    }

    fun displayHost(url: String): String {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) return ""
        return runCatching {
            val withScheme = if ("://" in trimmed) trimmed else "https://$trimmed"
            val host = URI(withScheme).host.orEmpty()
            host.removePrefix("www.")
        }.getOrElse { trimmed.removePrefix("https://").removePrefix("http://").substringBefore("/") }
    }

    fun isExpiringSoonOrExpired(expiry: String, today: YearMonth = YearMonth.now()): Boolean {
        val parts = expiry.trim().split("/", "-")
        if (parts.size != 2) return false
        val month = parts[0].toIntOrNull() ?: return false
        val rawYear = parts[1].toIntOrNull() ?: return false
        if (month !in 1..12) return false
        val year = if (rawYear < 100) 2000 + rawYear else rawYear
        if (year !in 2000..2100) return false
        val ym = runCatching { YearMonth.of(year, month) }.getOrNull() ?: return false
        return !ym.isAfter(today.plusMonths(2))
    }

    fun isSixDigitPin(pin: CharArray): Boolean =
        pin.size == 6 && pin.all { it in '0'..'9' }

    fun isStrongSixDigitPin(pin: CharArray): Boolean {
        if (!isSixDigitPin(pin)) return false
        if (pin.all { it == pin[0] }) return false
        val asc = (1 until 6).all { pin[it] - pin[it - 1] == 1 }
        val desc = (1 until 6).all { pin[it - 1] - pin[it] == 1 }
        if (asc || desc) return false
        if (pin[0] == pin[2] && pin[2] == pin[4] && pin[1] == pin[3] && pin[3] == pin[5]) return false
        if (pin[0] == pin[3] && pin[1] == pin[4] && pin[2] == pin[5]) return false
        return String(pin) !in COMMON_WEAK_PINS
    }
}
