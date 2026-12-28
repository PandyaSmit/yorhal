package io.github.pandyasmit.yorhal.qylak.ui.hub

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NoteAlt
import androidx.compose.material.icons.rounded.Pin
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.pandyasmit.yorhal.core.design.components.YorhalBentoTile
import io.github.pandyasmit.yorhal.core.design.components.YorhalEmptyStateCard
import io.github.pandyasmit.yorhal.core.design.components.YorhalGradientIconTile
import io.github.pandyasmit.yorhal.core.design.components.YorhalSearchPill
import io.github.pandyasmit.yorhal.core.design.components.YorhalSectionHeader
import io.github.pandyasmit.yorhal.core.design.theme.YorhalGradient
import io.github.pandyasmit.yorhal.core.design.theme.tabular
import io.github.pandyasmit.yorhal.qylak.crypto.VaultAuditReport
import io.github.pandyasmit.yorhal.qylak.model.CardBranding
import io.github.pandyasmit.yorhal.qylak.model.ItemType
import io.github.pandyasmit.yorhal.qylak.model.VaultItem
import io.github.pandyasmit.yorhal.qylak.model.VaultSection
import io.github.pandyasmit.yorhal.qylak.state.ClipboardCountdown
import io.github.pandyasmit.yorhal.qylak.ui.auth.QylakBrandEmblem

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
    hasStepUpPin: Boolean,
    hasBiometric: Boolean,
    onQueryChange: (String) -> Unit,
    onClearAuditFilter: () -> Unit,
    onClearClipboard: () -> Unit,
    onOpenSection: (VaultSection) -> Unit,
    onOpenItem: (VaultItem) -> Unit,
    onAddFirstItem: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenSecurity: () -> Unit,
    onLockNow: () -> Unit,
    contentPadding: PaddingValues,
) {
    val cs = MaterialTheme.colorScheme
    val cards = remember(items) { items.filter { it.type == ItemType.CARD } }
    val logins = remember(items) { items.filter { it.type == ItemType.LOGIN } }
    val standalonePins = remember(items) { items.filter { it.type == ItemType.PIN } }
    val cardPins = remember(cards) { cards.filter { it.pin.isNotBlank() } }
    val keys = remember(items) { items.filter { it.type == ItemType.KEY } }
    val notes = remember(items) { items.filter { it.type == ItemType.NOTE } }
    val pinned = remember(items) { items.filter { it.isFavorite } }

    // Per user preference: plain clean gradient colors on Cards, PINs & Notes;
    // subtle corner round accent on Logins, Keys & Pinned.
    val tiles = remember(cards, logins, standalonePins, cardPins, keys, notes, pinned, audit) {
        val bankNames = cards.mapNotNull { CardBranding.findBank(it.bankKey)?.shortName }.distinct()
        val expCount = audit.expiredCardIds.size + audit.expiringSoonCardIds.size
        val cardsSub = when {
            expCount > 0 -> "$expCount expiring soon"
            bankNames.isNotEmpty() -> bankNames.take(3).joinToString(" · ")
            else -> "Visa, Mastercard & RuPay"
        }
        val pinsSub = when {
            standalonePins.isNotEmpty() && cardPins.isNotEmpty() -> "${standalonePins.size} UPI/ATM · ${cardPins.size} Card"
            cardPins.isNotEmpty() -> "${cardPins.size} linked from Cards"
            standalonePins.isNotEmpty() -> "Reveal Lock protected"
            else -> "UPI, ATM & Card PINs"
        }
        val totpCount = logins.count { it.totpSecret.isNotBlank() }
        val loginsSub = when {
            totpCount > 0 -> "$totpCount with live 2FA"
            logins.isNotEmpty() -> "Copy user & password"
            else -> "Apps & websites"
        }
        listOf(
            BentoTileSpec(VaultSection.CARDS, Icons.Rounded.CreditCard, Color(0xFF12429E), Color(0xFF0E88A8), cards.size, cardsSub, subtleCornerCircle = false),
            BentoTileSpec(VaultSection.PINS, Icons.Rounded.Pin, Color(0xFF212D7D), Color(0xFF007799), standalonePins.size + cardPins.size, pinsSub, subtleCornerCircle = false),
            BentoTileSpec(VaultSection.LOGINS, Icons.Rounded.VpnKey, Color(0xFF4536B8), Color(0xFFC23676), logins.size, loginsSub, subtleCornerCircle = true),
            BentoTileSpec(VaultSection.KEYS, Icons.Rounded.Key, Color(0xFFA84705), Color(0xFFC96F0A), keys.size, if (keys.isEmpty()) "API & recovery keys" else "Masked 1-tap copy", subtleCornerCircle = true),
            BentoTileSpec(VaultSection.NOTES, Icons.Rounded.NoteAlt, Color(0xFF0A6048), Color(0xFF2E8540), notes.size, if (notes.isEmpty()) "Private freeform notes" else "Pastel note grid", subtleCornerCircle = false),
            BentoTileSpec(VaultSection.PINNED, Icons.Rounded.Star, Color(0xFFB52F45), Color(0xFFC96F0A), pinned.size, if (pinned.isEmpty()) "Star favorites" else "Quick access", subtleCornerCircle = true),
        )
    }

    val filtered = remember(items, query, auditFilterIds) {
        if (query.isBlank() && auditFilterIds == null) emptyList()
        else items.filter {
            (auditFilterIds == null || it.id in auditFilterIds) &&
                (query.isBlank() || it.matchesQuery(query))
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 116.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Explicit theme-colored header (never black in dark mode!)
        item(key = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    QylakBrandEmblem(sizeDp = 44, withHalo = false)
                    Column {
                        Text(
                            text = "Qylak",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = cs.onBackground,
                        )
                        Text(
                            text = "${items.size} ${if (items.size == 1) "item" else "items"} · Offline",
                            style = MaterialTheme.typography.bodySmall.tabular(),
                            color = cs.onSurfaceVariant,
                        )
                    }
                }
                FilledTonalIconButton(onClick = onLockNow) {
                    Icon(Icons.Rounded.Lock, contentDescription = "Lock vault")
                }
            }
        }

        if (clipboardCountdown != null) {
            item(key = "clip_pill") {
                Surface(shape = CircleShape, color = cs.primaryContainer, contentColor = cs.onPrimaryContainer, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Timer, null, modifier = Modifier.size(16.dp))
                            Text("${clipboardCountdown.label} clears in ${clipboardCountdown.remainingSec}s", style = MaterialTheme.typography.labelLarge.tabular())
                        }
                        TextButton(onClick = onClearClipboard, contentPadding = PaddingValues(horizontal = 8.dp)) { Text("Clear now") }
                    }
                }
            }
        }

        item(key = "search") {
            YorhalSearchPill(
                query = query,
                placeholder = "Search cards, logins, PINs, keys…",
                onQueryChange = onQueryChange,
            )
        }

        if (auditFilterIds != null) {
            item(key = "audit_filter") {
                Surface(shape = CircleShape, color = cs.errorContainer, contentColor = cs.onErrorContainer) {
                    Row(
                        modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Showing ${filtered.size} flagged item(s)", style = MaterialTheme.typography.labelLarge)
                        Spacer(Modifier.width(6.dp))
                        Icon(Icons.Rounded.Close, "Clear filter", modifier = Modifier.size(20.dp).clickable(onClick = onClearAuditFilter).padding(2.dp))
                    }
                }
            }
        }

        if (query.isNotBlank() || auditFilterIds != null) {
            items(filtered.size, key = { filtered[it].id }) { idx ->
                val item = filtered[idx]
                val grad = YorhalGradient.pickForId(item.colorKey, item.id)
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = cs.surfaceContainerHigh,
                    contentColor = cs.onSurface,
                    modifier = Modifier.fillMaxWidth().clickable { onOpenItem(item) },
                ) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        YorhalGradientIconTile(
                            icon = when (item.type) {
                                ItemType.CARD -> Icons.Rounded.CreditCard
                                ItemType.LOGIN -> Icons.Rounded.VpnKey
                                ItemType.PIN -> Icons.Rounded.Pin
                                ItemType.KEY -> Icons.Rounded.Key
                                ItemType.NOTE -> Icons.Rounded.NoteAlt
                            },
                            gradient = grad,
                            size = 40.dp,
                            iconSize = 20.dp,
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(item.displayTitle(), style = MaterialTheme.typography.titleMedium, color = cs.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(item.type.singular, style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                        }
                    }
                }
            }
        } else if (items.isEmpty()) {
            item(key = "clean_empty") {
                Spacer(Modifier.height(4.dp))
                YorhalEmptyStateCard(
                    title = "Your vault is clean",
                    subtitle = "No sample items loaded. Add your first card, login, or PIN — or import a Bitwarden / Chrome backup.",
                    primaryLabel = "Add first item",
                    onPrimary = onAddFirstItem,
                    secondaryLabel = "Import backup",
                    onSecondary = onOpenBackup,
                    iconContent = {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(Modifier.size(16.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Color(0xFFB52F45), Color(0xFFC96F0A)))))
                            QylakBrandEmblem(sizeDp = 58, withHalo = false)
                            Box(Modifier.size(16.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Color(0xFF4536B8), Color(0xFF0E88A8)))))
                        }
                    },
                )
            }
            item(key = "empty_bento_hdr") {
                Spacer(Modifier.height(4.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Sections", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = cs.onBackground)
                    Text("Tap to open", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                }
            }
            items(tiles.chunked(2).size, key = { "eb_$it" }) { rowIdx ->
                val pair = tiles.chunked(2)[rowIdx]
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    for (t in pair) {
                        YorhalBentoTile(
                            title = t.section.label,
                            subtitle = t.subtitle,
                            count = t.count,
                            icon = t.icon,
                            startColor = t.start,
                            endColor = t.end,
                            subtleCornerCircle = t.subtleCornerCircle,
                            onClick = { onOpenSection(t.section) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        } else {
            item(key = "health_hero") {
                val heroGrad = when {
                    audit.score >= 85 -> YorhalGradient.MINT
                    audit.score >= 60 -> YorhalGradient.LAGOON
                    else -> YorhalGradient.SUNSET
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(heroGrad.spec.brush())
                        .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(24.dp))
                        .clickable(onClick = onOpenSecurity),
                ) {
                    Canvas(Modifier.matchParentSize()) {
                        drawRect(
                            Brush.linearGradient(
                                listOf(Color.White.copy(alpha = 0.12f), Color.Transparent),
                                start = Offset.Zero,
                                end = Offset(size.width, size.height),
                            ),
                        )
                    }
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Box(Modifier.size(44.dp).clip(RoundedCornerShape(13.dp)).background(Color.White.copy(alpha = 0.22f)), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Shield, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                        }
                        Column(Modifier.weight(1f)) {
                            Text("Vault Health · ${audit.score}/100", style = MaterialTheme.typography.titleMedium.tabular(), fontWeight = FontWeight.Bold, color = Color.White)
                            Text(
                                "Reveal Lock: ${if (hasStepUpPin) "6-digit PIN" else "Passphrase"}${if (hasBiometric) " + Bio" else ""}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.88f),
                            )
                        }
                        Text("Inspect", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            }

            item(key = "bento_hdr") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Sections", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = cs.onBackground)
                    Text("Tap to open", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                }
            }

            items(tiles.chunked(2).size, key = { "bento_$it" }) { rowIdx ->
                val pair = tiles.chunked(2)[rowIdx]
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    for (t in pair) {
                        YorhalBentoTile(
                            title = t.section.label,
                            subtitle = t.subtitle,
                            count = t.count,
                            icon = t.icon,
                            startColor = t.start,
                            endColor = t.end,
                            subtleCornerCircle = t.subtleCornerCircle,
                            onClick = { onOpenSection(t.section) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            item(key = "recent_hdr") {
                Spacer(Modifier.height(4.dp))
                YorhalSectionHeader(
                    title = "Recent items",
                    icon = Icons.Rounded.Star,
                    startColor = Color(0xFF4536B8),
                    endColor = Color(0xFF0E88A8),
                    count = items.size,
                )
            }
            val recent = items.sortedByDescending { it.updatedAt }.take(5)
            items(recent.size, key = { "rec_${recent[it].id}" }) { idx ->
                val item = recent[idx]
                val grad = YorhalGradient.pickForId(item.colorKey, item.id)
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = cs.surfaceContainerHigh,
                    contentColor = cs.onSurface,
                    modifier = Modifier.fillMaxWidth().clickable { onOpenItem(item) },
                ) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        YorhalGradientIconTile(
                            icon = when (item.type) {
                                ItemType.CARD -> Icons.Rounded.CreditCard
                                ItemType.LOGIN -> Icons.Rounded.VpnKey
                                ItemType.PIN -> Icons.Rounded.Pin
                                ItemType.KEY -> Icons.Rounded.Key
                                ItemType.NOTE -> Icons.Rounded.NoteAlt
                            },
                            gradient = grad,
                            size = 38.dp,
                            iconSize = 18.dp,
                            corner = 12.dp,
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(item.displayTitle(), style = MaterialTheme.typography.titleMedium, color = cs.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(item.type.singular, style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}
