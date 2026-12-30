package io.github.pandyasmit.yorhal.qylak.ui.hub

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NoteAlt
import androidx.compose.material.icons.rounded.Pin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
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
import io.github.pandyasmit.yorhal.core.design.components.TacticalItemRow
import io.github.pandyasmit.yorhal.core.design.components.TacticalSectionHeader
import io.github.pandyasmit.yorhal.core.design.components.TacticalTone
import io.github.pandyasmit.yorhal.core.design.components.YorhalBentoTile
import io.github.pandyasmit.yorhal.core.design.theme.HomeSectionsLayout
import io.github.pandyasmit.yorhal.core.design.theme.LocalYorhalTactical
import io.github.pandyasmit.yorhal.qylak.crypto.VaultAuditReport
import io.github.pandyasmit.yorhal.qylak.model.CardBranding
import io.github.pandyasmit.yorhal.qylak.model.ItemType
import io.github.pandyasmit.yorhal.qylak.model.QuickCopyAction
import io.github.pandyasmit.yorhal.qylak.model.SensitiveField
import io.github.pandyasmit.yorhal.qylak.model.VaultItem
import io.github.pandyasmit.yorhal.qylak.model.VaultSection
import io.github.pandyasmit.yorhal.qylak.state.ClipboardCountdown
import io.github.pandyasmit.yorhal.qylak.ui.components.TotpLiveChip

private data class BentoTileSpec(
    val section: VaultSection,
    val icon: ImageVector,
    val start: Color,
    val end: Color,
    val count: Int,
    val subtitle: String,
    val subtleCornerCircle: Boolean,
)

@Composable
fun HubScreen(
    items: List<VaultItem>,
    audit: VaultAuditReport,
    query: String,
    auditFilterIds: Set<String>?,
    clipboardCountdown: ClipboardCountdown?,
    homeSectionsLayout: HomeSectionsLayout,
    hasStepUpPin: Boolean,
    hasBiometric: Boolean,
    onQueryChange: (String) -> Unit,
    onClearAuditFilter: () -> Unit,
    onClearClipboard: () -> Unit,
    onCopy: (String, String, Boolean) -> Unit,
    onCopySensitive: (String, SensitiveField, String, Boolean) -> Unit,
    onOpenSection: (VaultSection) -> Unit,
    onOpenItem: (VaultItem) -> Unit,
    onAddFirstItem: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenSecurity: () -> Unit,
    onLockNow: () -> Unit,
    contentPadding: PaddingValues,
) {
    val t = LocalYorhalTactical.current
    val haptic = LocalHapticFeedback.current
    var chipFilter by remember { mutableStateOf("ALL") }

    val cards = remember(items) { items.filter { it.type == ItemType.CARD } }
    val logins = remember(items) { items.filter { it.type == ItemType.LOGIN } }
    val standalonePins = remember(items) { items.filter { it.type == ItemType.PIN } }
    val cardPins = remember(cards) { cards.filter { it.pin.isNotBlank() } }
    val keys = remember(items) { items.filter { it.type == ItemType.KEY } }
    val notes = remember(items) { items.filter { it.type == ItemType.NOTE } }
    val pinned = remember(items) { items.filter { it.isFavorite } }

    val firstTotpLogin = remember(logins) { logins.firstOrNull { it.totpSecret.isNotBlank() } }
    val expCount = audit.expiredCardIds.size + audit.expiringSoonCardIds.size

    val bentoTiles = remember(cards, logins, standalonePins, cardPins, keys, notes, pinned, expCount) {
        val bankNames = cards.mapNotNull { CardBranding.findBank(it.bankKey)?.shortName }.distinct()
        val cardsSub = when {
            expCount > 0 -> "$expCount expiring soon"
            bankNames.isNotEmpty() -> bankNames.take(3).joinToString(" · ")
            else -> "Visa, Mastercard & RuPay"
        }
        val pinsSub = when {
            standalonePins.isNotEmpty() && cardPins.isNotEmpty() -> "${standalonePins.size} UPI · ${cardPins.size} Card"
            cardPins.isNotEmpty() -> "${cardPins.size} linked from Cards"
            else -> "UPI, ATM & Card PINs"
        }
        listOf(
            BentoTileSpec(VaultSection.CARDS, Icons.Rounded.CreditCard, Color(0xFF12429E), Color(0xFF0E88A8), cards.size, cardsSub, false),
            BentoTileSpec(VaultSection.PINS, Icons.Rounded.Pin, Color(0xFF212D7D), Color(0xFF007799), standalonePins.size + cardPins.size, pinsSub, false),
            BentoTileSpec(VaultSection.LOGINS, Icons.Rounded.VpnKey, Color(0xFF4536B8), Color(0xFFC23676), logins.size, "Apps & live 2FA", true),
            BentoTileSpec(VaultSection.KEYS, Icons.Rounded.Key, Color(0xFFA84705), Color(0xFFC96F0A), keys.size, "API & recovery keys", true),
            BentoTileSpec(VaultSection.NOTES, Icons.Rounded.NoteAlt, Color(0xFF0A6048), Color(0xFF2E8540), notes.size, "Encrypted notes", false),
            BentoTileSpec(VaultSection.PINNED, Icons.Rounded.Star, Color(0xFFB52F45), Color(0xFFC96F0A), pinned.size, "Quick access", true),
        )
    }

    val filtered = remember(items, query, auditFilterIds, chipFilter) {
        val base = items.filter {
            (auditFilterIds == null || it.id in auditFilterIds) &&
                (query.isBlank() || it.matchesQuery(query))
        }
        if (homeSectionsLayout == HomeSectionsLayout.COMPACT && query.isBlank() && auditFilterIds == null) {
            when (chipFilter) {
                "CARDS" -> base.filter { it.type == ItemType.CARD }
                "LOGINS" -> base.filter { it.type == ItemType.LOGIN }
                "PINS" -> base.filter { it.type == ItemType.PIN || (it.type == ItemType.CARD && it.pin.isNotBlank()) }
                "KEYS" -> base.filter { it.type == ItemType.KEY }
                "NOTES" -> base.filter { it.type == ItemType.NOTE }
                else -> base
            }
        } else {
            base
        }
    }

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
        // Header bar
        item(key = "header") {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "QYLAK",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 2.4.sp,
                            color = t.text,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Box(Modifier.size(6.dp).background(t.ok))
                            Text(
                                text = if (items.size == 1) "1 SAVED ITEM" else "${items.size} SAVED ITEMS",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 9.sp,
                                letterSpacing = 0.8.sp,
                                color = t.textDim,
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TacticalHeaderIconButton(Icons.Rounded.Add, "Add item", onAddFirstItem, primary = true)
                        TacticalHeaderIconButton(Icons.Rounded.Lock, "Lock vault", onLockNow)
                    }
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(t.border))
            }
        }

        if (clipboardCountdown != null) {
            item(key = "clip_pill") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(t.accentSoft, t.chipShape)
                        .border(1.dp, t.accentBorder, t.chipShape)
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.Timer, null, tint = t.accent, modifier = Modifier.size(14.dp))
                        Text(
                            "${clipboardCountdown.label.uppercase()} CLEARS IN ${clipboardCountdown.remainingSec}S",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = t.accent,
                        )
                    }
                    Text(
                        "CLEAR",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = t.text,
                        modifier = Modifier.clickable(onClick = onClearClipboard),
                    )
                }
            }
        }

        // Compact search bar
        item(key = "search") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(t.bgInset, t.chipShape)
                    .border(1.dp, t.border, t.chipShape)
                    .padding(horizontal = 10.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Search, null, tint = t.textDim, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text(
                            "Search cards, logins, PINs, keys...",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            color = t.textDim,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 11.5.sp, color = t.text),
                        cursorBrush = SolidColor(t.accent),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (query.isNotEmpty()) {
                    Icon(Icons.Rounded.Close, "Clear", tint = t.textMuted, modifier = Modifier.size(16.dp).clickable { onQueryChange("") })
                }
            }
        }

        if (auditFilterIds != null) {
            item(key = "audit_filter") {
                Row(
                    modifier = Modifier
                        .background(t.warnSoft, t.chipShape)
                        .border(1.dp, t.warnBorder, t.chipShape)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        "FILTERED: ${filtered.size} FLAGGED",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = t.warn,
                    )
                    Icon(Icons.Rounded.Close, "Clear filter", tint = t.warn, modifier = Modifier.size(15.dp).clickable(onClick = onClearAuditFilter))
                }
            }
        }

        if (items.isEmpty() && query.isBlank()) {
            item(key = "clean_empty") {
                TacticalCard(contentPadding = 22.dp) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        TacticalBadge("0 ITEMS · CLEAN START")
                        Text("Vault initialized", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = t.text)
                        Text(
                            "No sample items loaded. Add your first card, login, or PIN — or import a local backup.",
                            fontSize = 12.sp,
                            color = t.textMuted,
                            textAlign = TextAlign.Center,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TacticalButton("+ ADD ITEM", onClick = onAddFirstItem, tone = TacticalTone.PRIMARY)
                            TacticalButton("IMPORT", onClick = onOpenBackup)
                        }
                    }
                }
            }
        } else if (query.isNotBlank() || auditFilterIds != null) {
            items(filtered.size, key = { "q_${filtered[it].id}" }) { idx ->
                val item = filtered[idx]
                HomeQuickCopyRow(
                    item = item,
                    inPinsFilter = false,
                    onCopy = { label, value, sensitive ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onCopy(label, value, sensitive)
                    },
                    onCopySensitive = { id, field, value ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onCopySensitive(id, field, value, false)
                    },
                    onEdit = { onOpenItem(item) },
                )
            }
        } else {
            // Vault Health hero card
            item(key = "health_hero") {
                TacticalCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            Text("VAULT HEALTH", fontFamily = FontFamily.Monospace, fontSize = 9.sp, letterSpacing = 1.sp, color = t.textDim)
                            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text(
                                    text = "${audit.score}",
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 26.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = t.text,
                                )
                                Text("/ 100", fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = t.textMuted, modifier = Modifier.padding(bottom = 4.dp))
                            }
                            Text(
                                text = "${if (hasStepUpPin) "PIN protected" else "Passphrase protected"} · Saved on device",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 9.sp,
                                color = t.textDim,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            if (expCount > 0) {
                                TacticalBadge("$expCount EXPIRING", tone = TacticalTone.WARN)
                            } else if (audit.totalIssues > 0) {
                                TacticalBadge("${audit.totalIssues} ALERT", tone = TacticalTone.WARN)
                            } else {
                                TacticalBadge("SECURE", tone = TacticalTone.OK)
                            }
                            TacticalButton("AUDIT >", onClick = onOpenSecurity)
                        }
                    }
                }
            }

            // Switchable Sections Layout: COMPACT (horizontal filter bar) vs GRID (2x3 category cards)
            if (homeSectionsLayout == HomeSectionsLayout.GRID) {
                item(key = "grid_hdr") {
                    TacticalSectionHeader("CATEGORIES", "TAP TO OPEN")
                }
                items(bentoTiles.chunked(2).size, key = { "grid_$it" }) { rowIdx ->
                    val pair = bentoTiles.chunked(2)[rowIdx]
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (tile in pair) {
                            YorhalBentoTile(
                                title = tile.section.label,
                                subtitle = tile.subtitle,
                                count = tile.count,
                                icon = tile.icon,
                                startColor = tile.start,
                                endColor = tile.end,
                                subtleCornerCircle = tile.subtleCornerCircle,
                                onClick = { onOpenSection(tile.section) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            } else {
                item(key = "filter_strip") {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("ALL", "CARDS", "LOGINS", "PINS", "KEYS", "NOTES").forEach { key ->
                            TacticalChip(
                                label = key,
                                selected = chipFilter == key,
                                onClick = { chipFilter = key },
                            )
                        }
                    }
                }
            }

            // Live 2FA TOTP card
            if (firstTotpLogin != null && (chipFilter == "ALL" || chipFilter == "LOGINS" || homeSectionsLayout == HomeSectionsLayout.GRID)) {
                item(key = "totp_live") {
                    TotpLiveChip(
                        secret = firstTotpLogin.totpSecret,
                        title = firstTotpLogin.displayTitle(),
                        subtitle = firstTotpLogin.username.ifBlank { firstTotpLogin.url },
                        onCopy = { code -> onCopy("2FA code", code, true) },
                        onCardClick = { onOpenItem(firstTotpLogin) },
                    )
                }
            }

            // Section header + action link when a specific filter is active
            item(key = "recent_hdr") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (homeSectionsLayout == HomeSectionsLayout.COMPACT && chipFilter != "ALL") "$chipFilter // ${filtered.size}" else "RECENT ITEMS",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                        color = t.textDim,
                    )
                    if (homeSectionsLayout == HomeSectionsLayout.COMPACT && chipFilter != "ALL") {
                        Text(
                            text = "OPEN FULL VIEW >",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = t.accent,
                            modifier = Modifier.clickable {
                                val sec = when (chipFilter) {
                                    "CARDS" -> VaultSection.CARDS
                                    "LOGINS" -> VaultSection.LOGINS
                                    "PINS" -> VaultSection.PINS
                                    "KEYS" -> VaultSection.KEYS
                                    "NOTES" -> VaultSection.NOTES
                                    else -> null
                                }
                                if (sec != null) onOpenSection(sec)
                            },
                        )
                    }
                }
            }

            val listToShow = (if (homeSectionsLayout == HomeSectionsLayout.COMPACT) filtered else items)
                .sortedByDescending { it.updatedAt }
                .take(if (chipFilter == "ALL") 8 else 30)

            if (listToShow.isEmpty()) {
                item(key = "chip_empty") {
                    TacticalCard {
                        Text(
                            "No items in $chipFilter yet. Tap + above to add one.",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            color = t.textMuted,
                        )
                    }
                }
            } else {
                val isPinsFilter = homeSectionsLayout == HomeSectionsLayout.COMPACT && chipFilter == "PINS"
                items(listToShow.size, key = { "rec_${listToShow[it].id}" }) { idx ->
                    val item = listToShow[idx]
                    HomeQuickCopyRow(
                        item = item,
                        inPinsFilter = isPinsFilter,
                        onCopy = { label, value, sensitive ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onCopy(label, value, sensitive)
                        },
                        onCopySensitive = { id, field, value ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onCopySensitive(id, field, value, false)
                        },
                        onEdit = { onOpenItem(item) },
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeQuickCopyRow(
    item: VaultItem,
    inPinsFilter: Boolean,
    onCopy: (String, String, Boolean) -> Unit,
    onCopySensitive: (String, SensitiveField, String) -> Unit,
    onEdit: () -> Unit,
) {
    val t = LocalYorhalTactical.current
    val action = remember(item, inPinsFilter) { item.resolveQuickCopy(inPinsFilter) }
    val badgeLabel = if (inPinsFilter && item.type == ItemType.CARD) {
        "CARD PIN"
    } else {
        item.type.singular.uppercase()
    }
    TacticalItemRow(
        title = item.displayTitle(),
        subtitle = itemSubtitle(item, inPinsFilter),
        onClick = {
            when (action) {
                is QuickCopyAction.Copy -> onCopy(action.label, action.value, action.sensitive)
                is QuickCopyAction.Sensitive -> onCopySensitive(item.id, action.field, action.value)
                null -> onEdit()
            }
        },
    ) {
        TacticalBadge(badgeLabel)
        if (action != null) {
            Icon(
                imageVector = Icons.Rounded.ContentCopy,
                contentDescription = "Tap row to copy",
                tint = t.accent,
                modifier = Modifier.size(13.dp),
            )
        }
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(t.chipShape)
                .background(t.bgInset, t.chipShape)
                .border(1.dp, t.border, t.chipShape)
                .clickable(onClick = onEdit),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Edit,
                contentDescription = "Edit ${item.displayTitle()}",
                tint = t.textMuted,
                modifier = Modifier.size(15.dp),
            )
        }
    }
}

private fun itemSubtitle(item: VaultItem, inPinsFilter: Boolean = false): String = when (item.type) {
    ItemType.CARD -> if (inPinsFilter) {
        val tail = item.last4.takeIf { it.isNotBlank() }?.let { "•••• $it" }
        listOfNotNull("Card PIN", tail).joinToString(" · ")
    } else {
        listOfNotNull(
            CardBranding.findBank(item.bankKey)?.shortName,
            item.network.ifBlank { null },
            item.last4.takeIf { it.isNotBlank() }?.let { "•••• $it" },
        ).joinToString(" · ").ifBlank { "Card" }
    }
    ItemType.LOGIN -> item.username.ifBlank { item.url.ifBlank { "Login credential" } }
    ItemType.PIN -> item.pinApp.ifBlank { "Protected by Reveal Lock" }
    ItemType.KEY -> item.notes.ifBlank { "Secret key · masked" }
    ItemType.NOTE -> item.text.lineSequence().drop(1).firstOrNull { it.isNotBlank() }?.take(42) ?: "Encrypted note"
}
