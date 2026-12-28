package io.github.pandyasmit.yorhal.qylak.ui.sections

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.pandyasmit.yorhal.core.design.components.YorhalEmptyStateCard
import io.github.pandyasmit.yorhal.core.design.components.YorhalFilterPill
import io.github.pandyasmit.yorhal.core.design.components.YorhalFrostedPill
import io.github.pandyasmit.yorhal.core.design.theme.LocalYorhalExtraColors
import io.github.pandyasmit.yorhal.core.design.theme.YorhalGradient
import io.github.pandyasmit.yorhal.core.design.theme.tabularMono
import io.github.pandyasmit.yorhal.qylak.crypto.VaultAuditReport
import io.github.pandyasmit.yorhal.qylak.model.CardHelpers
import io.github.pandyasmit.yorhal.qylak.model.ItemType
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
    onBack: () -> Unit,
    onAddOfType: (ItemType) -> Unit,
    onEditItem: (VaultItem) -> Unit,
    onCopy: (String, String, Boolean) -> Unit,
    onRevealSensitive: (String, SensitiveField) -> Unit,
    onCopySensitive: (String, SensitiveField, String) -> Unit,
    onHideSecret: () -> Unit,
    contentPadding: PaddingValues,
) {
    val cs = MaterialTheme.colorScheme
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

    val (chipStart, chipEnd) = when (section) {
        VaultSection.CARDS -> Color(0xFF12429E) to Color(0xFF0E88A8)
        VaultSection.PINS -> Color(0xFF212D7D) to Color(0xFF007799)
        VaultSection.LOGINS -> Color(0xFF4536B8) to Color(0xFFC23676)
        VaultSection.KEYS -> Color(0xFFA84705) to Color(0xFFC96F0A)
        VaultSection.NOTES -> Color(0xFF0A6048) to Color(0xFF2E8540)
        VaultSection.PINNED -> Color(0xFFB52F45) to Color(0xFFC96F0A)
    }

    val gradientMap = remember(items) {
        YorhalGradient.assignDistinct(items.map { it.id to it.colorKey })
    }
    val revealedCardNumbers = remember { mutableStateMapOf<String, Boolean>() }
    val revealedPasswords = remember { mutableStateMapOf<String, Boolean>() }
    val revealedKeys = remember { mutableStateMapOf<String, Boolean>() }
    val isDark = LocalYorhalExtraColors.current.isDark

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 10.dp,
            bottom = contentPadding.calculateBottomPadding() + 116.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "sec_header") {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalIconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Column {
                    Text(section.label, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = cs.onBackground)
                    Text("${items.size} saved · Offline", style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                }
            }
        }

        val chips: List<Pair<String, String>> = when (section) {
            VaultSection.CARDS -> listOf("ALL" to "All", "EXPIRING" to "Expiring", "VISA" to "Visa", "RUPAY" to "RuPay", "MASTERCARD" to "Mastercard")
            VaultSection.PINS -> listOf("ALL" to "All", "STANDALONE" to "UPI / ATM", "CARD" to "Card PINs")
            VaultSection.LOGINS -> listOf("ALL" to "All", "2FA" to "With 2FA", "ISSUES" to "Audit alerts")
            else -> emptyList()
        }
        if (chips.isNotEmpty()) {
            item(key = "sec_chips") {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for ((key, label) in chips) {
                        YorhalFilterPill(
                            label = label,
                            selected = subFilter == key,
                            startColor = chipStart,
                            endColor = chipEnd,
                            count = if (key == "ALL") baseItems.size else null,
                            onClick = { subFilter = key },
                        )
                    }
                }
            }
        }

        if (items.isEmpty()) {
            item(key = "sec_empty") {
                val addType = when (section) {
                    VaultSection.CARDS -> ItemType.CARD
                    VaultSection.PINS -> ItemType.PIN
                    VaultSection.LOGINS -> ItemType.LOGIN
                    VaultSection.KEYS -> ItemType.KEY
                    VaultSection.NOTES -> ItemType.NOTE
                    VaultSection.PINNED -> null
                }
                YorhalEmptyStateCard(
                    title = if (baseItems.isEmpty()) "No ${section.label.lowercase()} yet" else "No matching items",
                    subtitle = if (baseItems.isEmpty()) "Add your first encrypted entry to ${section.label}." else "Try switching the filter pill above.",
                    primaryLabel = if (baseItems.isEmpty() && addType != null) "Add ${addType.singular}" else "Show all",
                    onPrimary = {
                        if (baseItems.isEmpty() && addType != null) onAddOfType(addType) else subFilter = "ALL"
                    },
                )
            }
        } else if (section == VaultSection.NOTES) {
            items(items.chunked(2).size) { rowIdx ->
                val pair = items.chunked(2)[rowIdx]
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    for (item in pair) {
                        val grad = gradientMap[item.id] ?: YorhalGradient.MINT
                        val bg = if (isDark) grad.spec.pastelDark else grad.spec.pastelLight
                        val ink = if (isDark) grad.spec.pastelDarkInk else grad.spec.pastelLightInk
                        Box(
                            modifier = Modifier.weight(1f).clip(RoundedCornerShape(22.dp)).background(bg).clickable { onEditItem(item) }.padding(14.dp),
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(item.displayTitle(), style = MaterialTheme.typography.titleMedium, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                    if (item.isFavorite) Icon(Icons.Rounded.Star, null, tint = ink, modifier = Modifier.size(16.dp))
                                }
                                Text(item.text, style = MaterialTheme.typography.bodyMedium, color = ink.copy(alpha = 0.85f), maxLines = 5, overflow = TextOverflow.Ellipsis)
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
                        GradientEntryCard(
                            title = if (item.type == ItemType.CARD) "${item.displayTitle()} · Card PIN" else item.displayTitle(),
                            subtitle = if (item.type == ItemType.CARD) "Linked card ••${item.last4}" else item.pinApp.ifBlank { "Standalone PIN" },
                            bankKey = item.bankKey,
                            favorite = item.isFavorite,
                            gradient = grad,
                            onClick = { onEditItem(item) },
                        ) {
                            Text(if (pinState != null) item.pin else masked, style = MaterialTheme.typography.headlineSmall.tabularMono(), color = Color.White)
                            Spacer(Modifier.height(10.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                YorhalFrostedPill(
                                    label = if (pinState != null) "Hide (${pinState.secondsLeft}s)" else "Reveal PIN",
                                    icon = if (pinState != null) Icons.Rounded.VisibilityOff else Icons.Rounded.Lock,
                                    onClick = { if (pinState != null) onHideSecret() else onRevealSensitive(item.id, SensitiveField.PIN) },
                                )
                                YorhalFrostedPill(
                                    label = "Copy PIN",
                                    icon = Icons.Rounded.ContentCopy,
                                    onClick = { onCopySensitive(item.id, SensitiveField.PIN, item.pin) },
                                )
                            }
                        }
                    }
                    item.type == ItemType.LOGIN -> {
                        val showPw = revealedPasswords[item.id] == true
                        GradientEntryCard(
                            title = item.displayTitle(),
                            subtitle = item.username.ifBlank { CardHelpers.displayHost(item.url) },
                            bankKey = "",
                            favorite = item.isFavorite,
                            gradient = grad,
                            onClick = { onEditItem(item) },
                        ) {
                            if (item.totpSecret.isNotBlank()) {
                                TotpLiveChip(secret = item.totpSecret, onCopy = { code -> onCopy("2FA code", code, true) })
                                Spacer(Modifier.height(10.dp))
                            }
                            if (item.password.isNotBlank()) {
                                Text(
                                    text = if (showPw) item.password else "•".repeat(item.password.length.coerceIn(8, 16)),
                                    style = MaterialTheme.typography.bodyLarge.tabularMono(),
                                    color = Color.White.copy(alpha = 0.92f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(Modifier.height(10.dp))
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (item.username.isNotBlank()) {
                                    YorhalFrostedPill(label = "User", icon = Icons.Rounded.ContentCopy, morphOnCopy = true, onClick = { onCopy("Username", item.username, false) })
                                }
                                if (item.password.isNotBlank()) {
                                    YorhalFrostedPill(label = "Pass", icon = Icons.Rounded.ContentCopy, morphOnCopy = true, onClick = { onCopy("Password", item.password, true) })
                                    YorhalFrostedPill(
                                        label = if (showPw) "Hide" else "Show",
                                        icon = if (showPw) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        onClick = { revealedPasswords[item.id] = !showPw },
                                    )
                                }
                            }
                        }
                    }
                    item.type == ItemType.KEY -> {
                        val showVal = revealedKeys[item.id] == true
                        GradientEntryCard(
                            title = item.displayTitle(),
                            subtitle = item.notes.ifBlank { "Secret key" },
                            bankKey = "",
                            favorite = item.isFavorite,
                            gradient = grad,
                            onClick = { onEditItem(item) },
                        ) {
                            Text(
                                text = if (showVal) item.value else "•".repeat(item.value.length.coerceIn(8, 20)),
                                style = MaterialTheme.typography.bodyMedium.tabularMono(),
                                color = Color.White.copy(alpha = 0.92f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(10.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                YorhalFrostedPill(label = "Copy key", icon = Icons.Rounded.ContentCopy, morphOnCopy = true, onClick = { onCopy("Key", item.value, true) })
                                YorhalFrostedPill(
                                    label = if (showVal) "Hide" else "Show",
                                    icon = if (showVal) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    onClick = { revealedKeys[item.id] = !showVal },
                                )
                            }
                        }
                    }
                    else -> {
                        val bg = if (isDark) grad.spec.pastelDark else grad.spec.pastelLight
                        val ink = if (isDark) grad.spec.pastelDarkInk else grad.spec.pastelLightInk
                        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(bg).clickable { onEditItem(item) }.padding(16.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(item.displayTitle(), style = MaterialTheme.typography.titleMedium, color = ink)
                                Text(item.text, style = MaterialTheme.typography.bodyMedium, color = ink.copy(alpha = 0.85f), maxLines = 4, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GradientEntryCard(
    title: String,
    subtitle: String,
    bankKey: String,
    favorite: Boolean,
    gradient: YorhalGradient,
    onClick: () -> Unit,
    body: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(gradient.spec.brush())
            .clickable(onClick = onClick)
            .padding(16.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                BankBadge(bankKey)
                Column {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (subtitle.isNotBlank()) {
                        Text(subtitle, style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.84f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            if (favorite) Icon(Icons.Rounded.Star, "Pinned", tint = Color(0xFFFFE066), modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.height(10.dp))
        body()
    }
}
