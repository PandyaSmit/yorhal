package io.github.pandyasmit.yorhal.qylak.crypto

import io.github.pandyasmit.yorhal.qylak.model.CardHelpers
import io.github.pandyasmit.yorhal.qylak.model.ItemType
import io.github.pandyasmit.yorhal.qylak.model.VaultItem
import java.time.YearMonth

data class VaultAuditReport(
    val score: Int,
    val weakPasswordIds: List<String> = emptyList(),
    val emptyPasswordIds: List<String> = emptyList(),
    val reusedPasswordIds: List<String> = emptyList(),
    val missing2faIds: List<String> = emptyList(),
    val insecureHttpIds: List<String> = emptyList(),
    val weakOrReusedPinIds: List<String> = emptyList(),
    val expiredCardIds: List<String> = emptyList(),
    val expiringSoonCardIds: List<String> = emptyList(),
) {
    val totalIssues: Int
        get() = listOf(
            weakPasswordIds,
            emptyPasswordIds,
            reusedPasswordIds,
            insecureHttpIds,
            weakOrReusedPinIds,
            expiredCardIds,
            expiringSoonCardIds,
        ).count { it.isNotEmpty() }

    val allFlaggedIds: Set<String>
        get() = (weakPasswordIds + emptyPasswordIds + reusedPasswordIds + missing2faIds +
            insecureHttpIds + weakOrReusedPinIds + expiredCardIds + expiringSoonCardIds).toSet()
}

/**
 * Offline security health analyzer computing a 0–100 score and tappable item-ID findings.
 */
object SecurityAudit {
    fun analyze(
        items: List<VaultItem>,
        today: YearMonth = YearMonth.now(),
    ): VaultAuditReport {
        if (items.isEmpty()) return VaultAuditReport(score = 100)

        val logins = items.filter { it.type == ItemType.LOGIN }
        val cards = items.filter { it.type == ItemType.CARD }
        val pinEntries = items.filter { (it.type == ItemType.PIN || it.type == ItemType.CARD) && it.pin.isNotBlank() }

        val emptyPw = logins.filter { it.password.isBlank() }.map { it.id }
        val weakPw = logins.filter {
            it.password.isNotBlank() && PasswordGenerator.estimateEntropyBits(it.password) < 52
        }.map { it.id }
        val reusedPw = logins.filter { it.password.isNotBlank() }
            .groupBy { it.password }
            .filter { it.value.size > 1 }
            .values.flatten().map { it.id }
        val missing2fa = logins.filter { it.totpSecret.isBlank() }.map { it.id }
        val httpLogins = logins.filter { it.url.trim().startsWith("http://", ignoreCase = true) }.map { it.id }

        val weakPins = pinEntries.filter { p ->
            val chars = p.pin.toCharArray()
            p.pin.length < 4 ||
                (p.pin.length == 6 && !CardHelpers.isStrongSixDigitPin(chars)) ||
                p.pin.all { it == p.pin[0] } ||
                p.pin == "1234" || p.pin == "4321" || p.pin == "0000"
        }.map { it.id }.toMutableSet()
        pinEntries.groupBy { it.pin }.filter { it.value.size > 1 }.values.flatten().forEach {
            weakPins.add(it.id)
        }

        val expiredCards = mutableListOf<String>()
        val expiringSoon = mutableListOf<String>()
        val soonCutoff = today.plusMonths(2)
        for (card in cards) {
            val ym = parseExpiryMonth(card.expiry) ?: continue
            when {
                ym.isBefore(today) -> expiredCards.add(card.id)
                !ym.isAfter(soonCutoff) -> expiringSoon.add(card.id)
            }
        }

        var penalty = 0
        penalty += emptyPw.size * 14
        penalty += weakPw.size * 8
        penalty += reusedPw.size * 7
        penalty += httpLogins.size * 6
        penalty += weakPins.size * 6
        penalty += expiredCards.size * 8
        penalty += expiringSoon.size * 3
        penalty += minOf(missing2fa.size * 2, 12)

        return VaultAuditReport(
            score = (100 - penalty).coerceIn(0, 100),
            weakPasswordIds = weakPw,
            emptyPasswordIds = emptyPw,
            reusedPasswordIds = reusedPw,
            missing2faIds = missing2fa,
            insecureHttpIds = httpLogins,
            weakOrReusedPinIds = weakPins.toList(),
            expiredCardIds = expiredCards,
            expiringSoonCardIds = expiringSoon,
        )
    }

    private fun parseExpiryMonth(expiry: String): YearMonth? {
        val parts = expiry.trim().split("/", "-")
        if (parts.size != 2) return null
        val month = parts[0].toIntOrNull() ?: return null
        val rawYear = parts[1].toIntOrNull() ?: return null
        if (month !in 1..12) return null
        val year = if (rawYear < 100) 2000 + rawYear else rawYear
        if (year !in 2000..2100) return null
        return runCatching { YearMonth.of(year, month) }.getOrNull()
    }
}
