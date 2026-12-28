package io.github.pandyasmit.yorhal.qylak.ui.sections

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.pandyasmit.yorhal.core.design.components.TacticalBadge
import io.github.pandyasmit.yorhal.core.design.components.TacticalButton
import io.github.pandyasmit.yorhal.core.design.components.TacticalCard
import io.github.pandyasmit.yorhal.core.design.components.TacticalChip
import io.github.pandyasmit.yorhal.core.design.components.TacticalHeaderIconButton
import io.github.pandyasmit.yorhal.core.design.components.TacticalTone
import io.github.pandyasmit.yorhal.core.design.theme.LocalYorhalTactical
import io.github.pandyasmit.yorhal.core.design.theme.YorhalGradient
import io.github.pandyasmit.yorhal.qylak.crypto.VaultAuditReport
import io.github.pandyasmit.yorhal.qylak.model.CardHelpers
import io.github.pandyasmit.yorhal.qylak.model.ItemType
import io.github.pandyasmit.yorhal.qylak.model.PIN_REVEAL_SECONDS
import io.github.pandyasmit.yorhal.qylak.model.SensitiveField
import io.github.pandyasmit.yorhal.qylak.model.VaultItem
import io.github.pandyasmit.yorhal.qylak.model.VaultSection
import io.github.pandyasmit.yorhal.qylak.state.RevealedSecret
import io.github.pandyasmit.yorhal.qylak.ui.components.BankBadge
import io.github.pandyasmit.yorhal.qylak.ui.components.GradientCreditCard
import io.github.pandyasmit.yorhal.qylak.ui.components.TotpLiveChip

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SectionScreen(
    section: VaultSection,
    allItems: List<VaultItem>,
    audit: VaultAuditReport,
    revealedSecret: RevealedSecret?,
    clipboardTimeoutSec: Int,
    onBack: (() -> Unit)?,
    onAddOfType: (ItemType) -> Unit,
    onEditItem: (VaultItem) -> Unit,
    onCopy: (String, String, Boolean) -> Unit,
    onRevealSensitive: (String, SensitiveField) -> Unit,
    onCopySensitive: (String, SensitiveField, String) -> Unit,
    onHideSecret: () -> Unit,
    contentPadding: PaddingValues,
) {
    val t = LocalYorhalTactical.current
    var subFilter by remember(section) { mutableStateOf("ALL") }

    val baseItems = remember(allItems, section) {
        when (section) {
            VaultSection.CARDS -> allItems.filter { it.type == ItemType.CARD }
            VaultSection.PINS -> allItems.filter { it.type == ItemType.PIN || (it.type == ItemType.CARD && it.pin.isNotBlank()) }
            VaultSection.LOGINS -> allItems.filter { it.type == ItemType.LOGIN }
            VaultSection.KEYS -> allItems.filter { it.type == ItemType.KEY }
            VaultSection.NOTES -> allItems.filter { it.type == ItemType.NOTE }
            VaultSection.PINNED -> allItems.filter { it.isFavorite }
        }.sortedWith(compareByDescending<VaultItem> { it.isFavorite }.thenBy { it.displayTitle().lowercase() })
    }

    val expiringIds = remember(audit) { (audit.expiredCardIds + audit.expiringSoonCardIds).toSet() }
    val flaggedLoginIds = remember(audit) {
        (audit.weakPasswordIds + audit.emptyPasswordIds + audit.reusedPasswordIds + audit.insecureHttpIds).toSet()
    }

    val items = remember(baseItems, subFilter, expiringIds, flaggedLoginIds) {
        when (section) {
            VaultSection.CARDS -> when (subFilter) {
                "EXPIRING" -> baseItems.filter { it.id in expiringIds }
                "VISA" -> baseItems.filter { it.network.equals("Visa", true) }
                "RUPAY" -> baseItems.filter { it.network.equals("RuPay", true) }
                "MASTERCARD" -> baseItems.filter { it.network.equals("Mastercard", true) }
                else -> baseItems
            }
            VaultSection.PINS -> when (subFilter) {
                "STANDALONE" -> baseItems.filter { it.type == ItemType.PIN }
                "CARD" -> baseItems.filter { it.type == ItemType.CARD }
                else -> baseItems
            }
            VaultSection.LOGINS -> when (subFilter) {
                "2FA" -> baseItems.filter { it.totpSecret.isNotBlank() }
                "ISSUES" -> baseItems.filter { it.id in flaggedLoginIds }
                else -> baseItems
            }
            else -> baseItems
        }
    }

    val addType = when (section) {
        VaultSection.CARDS -> ItemType.CARD
        VaultSection.PINS -> ItemType.PIN
        VaultSection.LOGINS -> ItemType.LOGIN
        VaultSection.KEYS -> ItemType.KEY
        VaultSection.NOTES -> ItemType.NOTE
        VaultSection.PINNED -> null
    }

    val gradientMap = remember(items) {
        YorhalGradient.assignDistinct(items.map { it.id to it.colorKey })
    }
    val revealedCardNumbers = remember { mutableStateMapOf<String, Boolean>() }
    val revealedPasswords = remember { mutableStateMapOf<String, Boolean>() }
    val revealedKeys = remember { mutableStateMapOf<String, Boolean>() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 14.dp,
            end = 14.dp,
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "sec_header") {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (onBack != null) {
                            TacticalHeaderIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onBack)
                        }
                        Column {
                            Text(
                                text = section.label.uppercase(),
                                fontFamily = FontFamily.Monospace,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 2.2.sp,
                                color = t.text,
                            )
                            Text(
                                text = when (section) {
                                    VaultSection.CARDS -> "${items.size} SAVED CARDS"
                                    VaultSection.PINS -> "AUTO-HIDES IN ${PIN_REVEAL_SECONDS}S"
                                    VaultSection.KEYS -> "AUTO-CLEARS IN ${clipboardTimeoutSec}S"
                                    else -> "${items.size} SAVED"
                                },
                                fontFamily = FontFamily.Monospace,
                                fontSize = 9.sp,
                                letterSpacing = 0.8.sp,
                                color = t.textDim,
                            )
                        }
                    }
                    if (addType != null) {
                        TacticalHeaderIconButton(Icons.Rounded.Add, "Add ${addType.singular}", { onAddOfType(addType) }, primary = true)
                    }
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(t.border))
            }
        }

        val chips: List<Pair<String, String>> = when (section) {
            VaultSection.CARDS -> listOf("ALL" to "ALL (${baseItems.size})", "EXPIRING" to "EXPIRING", "VISA" to "VISA", "RUPAY" to "RUPAY", "MASTERCARD" to "MC")
            VaultSection.PINS -> listOf("ALL" to "ALL (${baseItems.size})", "STANDALONE" to "UPI / ATM", "CARD" to "CARD PINS")
            VaultSection.LOGINS -> listOf("ALL" to "ALL (${baseItems.size})", "2FA" to "2FA LIVE", "ISSUES" to "ALERTS")
            else -> emptyList()
        }
        if (chips.isNotEmpty()) {
            item(key = "sec_chips") {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for ((key, label) in chips) {
                        TacticalChip(label = label, selected = subFilter == key, onClick = { subFilter = key })
                    }
                }
            }
        }

        if (items.isEmpty()) {
            item(key = "sec_empty") {
                TacticalCard(contentPadding = 22.dp) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        TacticalBadge(if (baseItems.isEmpty()) "0 ENTRIES" else "0 MATCHES")
                        Text(
                            text = if (baseItems.isEmpty()) "No ${section.label.lowercase()} yet" else "No matching entries",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = t.text,
                        )
                        Text(
                            text = if (baseItems.isEmpty()) "Add your first encrypted entry to ${section.label}." else "Switch the filter chip above to view all items.",
                            fontSize = 12.sp,
                            color = t.textMuted,
                            textAlign = TextAlign.Center,
                        )
                        TacticalButton(
                            text = if (baseItems.isEmpty() && addType != null) "+ ADD ${addType.singular}" else "SHOW ALL",
                            tone = TacticalTone.PRIMARY,
                            onClick = {
                                if (baseItems.isEmpty() && addType != null) onAddOfType(addType) else subFilter = "ALL"
                            },
                        )
                    }
                }
            }
        } else if (section == VaultSection.NOTES) {
            val rows = items.chunked(2)
            items(rows.size, key = { "note_row_$it" }) { rowIdx ->
                val pair = rows[rowIdx]
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (item in pair) {
                        TacticalCard(
                            modifier = Modifier.weight(1f),
                            onClick = { onEditItem(item) },
                            contentPadding = 12.dp,
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = item.displayTitle(),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = t.text,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (item.isFavorite) {
                                        Icon(Icons.Rounded.Star, "Pinned", tint = t.warn, modifier = Modifier.size(14.dp))
                                    }
                                }
                                Text(
                                    text = item.text.ifBlank { "—" },
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.5.sp,
                                    lineHeight = 15.sp,
                                    color = t.textMuted,
                                    maxLines = 5,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        } else {
            items(items.size, key = { items[it].id }) { idx ->
                val item = items[idx]
                val grad = gradientMap[item.id] ?: YorhalGradient.LAGOON

                when {
                    item.type == ItemType.CARD && section != VaultSection.PINS -> {
                        GradientCreditCard(
                            item = item,
                            gradient = grad,
                            numberRevealed = revealedCardNumbers[item.id] == true,
                            revealedSecret = revealedSecret,
                            onToggleNumber = { revealedCardNumbers[item.id] = !(revealedCardNumbers[item.id] ?: false) },
                            onRevealCvv = { onRevealSensitive(item.id, SensitiveField.CVV) },
                            onRevealPin = { onRevealSensitive(item.id, SensitiveField.PIN) },
                            onHideSecret = onHideSecret,
                            onCopyNumber = { onCopy("Card number", item.number.replace(" ", ""), true) },
                            onCopyCvv = { onCopySensitive(item.id, SensitiveField.CVV, item.cvv) },
                            onCopyPin = { onCopySensitive(item.id, SensitiveField.PIN, item.pin) },
                            onClick = { onEditItem(item) },
                        )
                    }
                    item.type == ItemType.PIN || (section == VaultSection.PINS && item.type == ItemType.CARD) -> {
                        val pinState = revealedSecret?.takeIf { it.itemId == item.id && it.field == SensitiveField.PIN }
                        val masked = "•".repeat(item.pin.length.coerceIn(4, 12))
                        TacticalEntryShell(
                            title = if (item.type == ItemType.CARD) "${item.displayTitle()} · Card PIN" else item.displayTitle(),
                            subtitle = if (item.type == ItemType.CARD) "LINKED CARD •••• ${item.last4}" else item.pinApp.ifBlank { "STANDALONE PIN" },
                            bankKey = item.bankKey,
                            badgeText = if (pinState != null) "T-${pinState.secondsLeft}S" else "LOCKED",
                            badgeTone = if (pinState != null) TacticalTone.WARN else TacticalTone.DEFAULT,
                            favorite = item.isFavorite,
                            onClick = { onEditItem(item) },
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(t.bgInset, t.chipShape)
                                    .border(1.dp, if (pinState != null) t.warnBorder else t.border, t.chipShape)
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                            ) {
                                Text(
                                    text = if (pinState != null) item.pin else masked,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 5.sp,
                                    color = if (pinState != null) t.accent else t.text,
                                )
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TacticalButton(
                                    text = if (pinState != null) "HIDE (${pinState.secondsLeft}S)" else "REVEAL PIN",
                                    leadingIcon = if (pinState != null) Icons.Rounded.VisibilityOff else Icons.Rounded.Lock,
                                    tone = if (pinState != null) TacticalTone.WARN else TacticalTone.PRIMARY,
                                    onClick = { if (pinState != null) onHideSecret() else onRevealSensitive(item.id, SensitiveField.PIN) },
                                    modifier = Modifier.weight(1f),
                                )
                                TacticalButton(
                                    text = "COPY PIN",
                                    leadingIcon = Icons.Rounded.ContentCopy,
                                    onClick = { onCopySensitive(item.id, SensitiveField.PIN, item.pin) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                    item.type == ItemType.LOGIN -> {
                        val showPw = revealedPasswords[item.id] == true
                        val isFlagged = item.id in flaggedLoginIds
                        TacticalEntryShell(
                            title = item.displayTitle(),
                            subtitle = item.username.ifBlank { CardHelpers.displayHost(item.url) },
                            bankKey = "",
                            badgeText = when {
                                isFlagged -> "ALERT"
                                item.totpSecret.isNotBlank() -> "2FA"
                                else -> "LOGIN"
                            },
                            badgeTone = when {
                                isFlagged -> TacticalTone.WARN
                                item.totpSecret.isNotBlank() -> TacticalTone.OK
                                else -> TacticalTone.DEFAULT
                            },
                            favorite = item.isFavorite,
                            onClick = { onEditItem(item) },
                        ) {
                            if (item.totpSecret.isNotBlank()) {
                                TotpLiveChip(secret = item.totpSecret, onCopy = { code -> onCopy("2FA code", code, true) })
                            }
                            if (item.password.isNotBlank()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(t.bgInset, t.chipShape)
                                        .border(1.dp, t.border, t.chipShape)
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                ) {
                                    Text(
                                        text = if (showPw) item.password else "•".repeat(item.password.length.coerceIn(8, 18)),
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 12.sp,
                                        color = if (showPw) t.accent else t.textMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (item.username.isNotBlank()) {
                                    TacticalButton(
                                        text = "USER",
                                        leadingIcon = Icons.Rounded.ContentCopy,
                                        onClick = { onCopy("Username", item.username, false) },
                                    )
                                }
                                if (item.password.isNotBlank()) {
                                    TacticalButton(
                                        text = "PASS",
                                        leadingIcon = Icons.Rounded.ContentCopy,
                                        tone = TacticalTone.PRIMARY,
                                        onClick = { onCopy("Password", item.password, true) },
                                    )
                                    TacticalButton(
                                        text = if (showPw) "HIDE" else "SHOW",
                                        leadingIcon = if (showPw) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        onClick = { revealedPasswords[item.id] = !showPw },
                                    )
                                }
                            }
                        }
                    }
                    item.type == ItemType.KEY -> {
                        val showVal = revealedKeys[item.id] == true
                        TacticalEntryShell(
                            title = item.displayTitle(),
                            subtitle = item.notes.ifBlank { "SECRET KEY · AUTO-CLEAR ${clipboardTimeoutSec}S" },
                            bankKey = "",
                            badgeText = "KEY",
                            badgeTone = TacticalTone.INFO,
                            favorite = item.isFavorite,
                            onClick = { onEditItem(item) },
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(t.bgInset, t.chipShape)
                                    .border(1.dp, t.border, t.chipShape)
                                    .padding(horizontal = 10.dp, vertical = 9.dp),
                            ) {
                                Text(
                                    text = if (showVal) item.value else "•".repeat(item.value.length.coerceIn(10, 24)),
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.5.sp,
                                    color = if (showVal) t.accent else t.textMuted,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TacticalButton(
                                    text = "COPY KEY",
                                    leadingIcon = Icons.Rounded.ContentCopy,
                                    tone = TacticalTone.PRIMARY,
                                    onClick = { onCopy("Key", item.value, true) },
                                    modifier = Modifier.weight(1f),
                                )
                                TacticalButton(
                                    text = if (showVal) "HIDE" else "SHOW",
                                    leadingIcon = if (showVal) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    onClick = { revealedKeys[item.id] = !showVal },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                    else -> {
                        TacticalCard(onClick = { onEditItem(item) }) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(item.displayTitle(), fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = t.text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                    TacticalBadge("NOTE")
                                }
                                Text(
                                    text = item.text,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    color = t.textMuted,
                                    maxLines = 4,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TacticalEntryShell(
    title: String,
    subtitle: String,
    bankKey: String,
    badgeText: String,
    badgeTone: TacticalTone,
    favorite: Boolean,
    onClick: () -> Unit,
    body: @Composable () -> Unit,
) {
    val t = LocalYorhalTactical.current
    TacticalCard(onClick = onClick) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    if (bankKey.isNotBlank()) BankBadge(bankKey)
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(title, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = t.text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                            if (favorite) Icon(Icons.Rounded.Star, "Pinned", tint = t.warn, modifier = Modifier.size(13.dp))
                        }
                        if (subtitle.isNotBlank()) {
                            Text(subtitle, fontFamily = FontFamily.Monospace, fontSize = 9.5.sp, color = t.textDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                TacticalBadge(badgeText, tone = badgeTone)
            }
            body()
        }
    }
}
