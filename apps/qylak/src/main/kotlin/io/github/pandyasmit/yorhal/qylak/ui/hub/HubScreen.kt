package io.github.pandyasmit.yorhal.qylak.ui.hub

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import io.github.pandyasmit.yorhal.core.design.components.YorhalGradientIconTile
import io.github.pandyasmit.yorhal.core.design.components.YorhalSearchPill
import io.github.pandyasmit.yorhal.core.design.components.yorhalPressBounce
import io.github.pandyasmit.yorhal.core.design.motion.expressiveEntrance
import io.github.pandyasmit.yorhal.core.design.theme.YorhalGradient
import io.github.pandyasmit.yorhal.core.design.theme.tabular
import io.github.pandyasmit.yorhal.qylak.crypto.VaultAuditReport
import io.github.pandyasmit.yorhal.qylak.model.CardBranding
import io.github.pandyasmit.yorhal.qylak.model.ItemType
import io.github.pandyasmit.yorhal.qylak.model.VaultItem
import io.github.pandyasmit.yorhal.qylak.model.VaultSection
import io.github.pandyasmit.yorhal.qylak.state.ClipboardCountdown

private data class BentoTileSpec(
    val section: VaultSection,
    val icon: ImageVector,
    val gradient: YorhalGradient,
    val count: Int,
    val subtitle: String,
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
    onOpenSecurity: () -> Unit,
    onLockNow: () -> Unit,
    contentPadding: PaddingValues,
) {
    val cards = remember(items) { items.filter { it.type == ItemType.CARD } }
    val logins = remember(items) { items.filter { it.type == ItemType.LOGIN } }
    val standalonePins = remember(items) { items.filter { it.type == ItemType.PIN } }
    val cardPins = remember(cards) { cards.filter { it.pin.isNotBlank() } }
    val keys = remember(items) { items.filter { it.type == ItemType.KEY } }
    val notes = remember(items) { items.filter { it.type == ItemType.NOTE } }
    val pinned = remember(items) { items.filter { it.isFavorite } }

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
            BentoTileSpec(VaultSection.CARDS, Icons.Rounded.CreditCard, YorhalGradient.COBALT, cards.size, cardsSub),
            BentoTileSpec(VaultSection.PINS, Icons.Rounded.Pin, YorhalGradient.SUNSET, standalonePins.size + cardPins.size, pinsSub),
            BentoTileSpec(VaultSection.LOGINS, Icons.Rounded.VpnKey, YorhalGradient.BERRY, logins.size, loginsSub),
            BentoTileSpec(VaultSection.KEYS, Icons.Rounded.Key, YorhalGradient.MANGO, keys.size, if (keys.isEmpty()) "API & recovery keys" else "Masked 1-tap copy"),
            BentoTileSpec(VaultSection.NOTES, Icons.Rounded.NoteAlt, YorhalGradient.MINT, notes.size, if (notes.isEmpty()) "Private freeform notes" else "Pastel note grid"),
            BentoTileSpec(VaultSection.PINNED, Icons.Rounded.Star, YorhalGradient.IRIS, pinned.size, if (pinned.isEmpty()) "Star favorites" else "Quick access"),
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
            bottom = contentPadding.calculateBottomPadding() + 120.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().expressiveEntrance(0),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text("Qylak", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
                    Text(
                        "${items.size} encrypted items · offline",
                        style = MaterialTheme.typography.bodyMedium.tabular(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                FilledTonalIconButton(onClick = onLockNow) {
                    Icon(Icons.Rounded.Lock, contentDescription = "Lock vault")
                }
            }
        }

        if (clipboardCountdown != null) {
            item {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Timer, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(16.dp))
                            Text(
                                "${clipboardCountdown.label} clears in ${clipboardCountdown.remainingSec}s",
                                style = MaterialTheme.typography.labelLarge.tabular(),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                        TextButton(onClick = onClearClipboard, contentPadding = PaddingValues(horizontal = 8.dp)) {
                            Text("Clear now")
                        }
                    }
                }
            }
        }

        item {
            YorhalSearchPill(
                query = query,
                placeholder = "Search cards, banks, logins, PINs…",
                onQueryChange = onQueryChange,
                modifier = Modifier.expressiveEntrance(1),
            )
        }

        if (auditFilterIds != null) {
            item {
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.errorContainer) {
                    Row(
                        modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "Showing ${filtered.size} flagged item(s)",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = "Clear filter",
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(20.dp).clickable(onClick = onClearAuditFilter).padding(2.dp),
                        )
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
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth().expressiveEntrance(idx).clickable { onOpenItem(item) },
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
                            Text(item.displayTitle(), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(item.type.singular, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        } else {
            item {
                val heroGrad = when {
                    audit.score >= 85 -> YorhalGradient.MINT
                    audit.score >= 60 -> YorhalGradient.LAGOON
                    else -> YorhalGradient.SUNSET
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .expressiveEntrance(2)
                        .clip(RoundedCornerShape(24.dp))
                        .background(heroGrad.spec.brush())
                        .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(24.dp))
                        .clickable(onClick = onOpenSecurity),
                ) {
                    Canvas(Modifier.matchParentSize()) {
                        drawRect(
                            Brush.linearGradient(
                                listOf(Color.White.copy(alpha = 0.15f), Color.Transparent),
                                start = Offset.Zero,
                                end = Offset(size.width, size.height),
                            ),
                        )
                    }
                    Row(
                        modifier = Modifier.padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Box(
                            Modifier.size(50.dp).clip(RoundedCornerShape(15.dp)).background(Color.White.copy(alpha = 0.22f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Shield, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp))
                        }
                        Column(Modifier.weight(1f)) {
                            Text("Vault Health · ${audit.score}/100", style = MaterialTheme.typography.titleMedium.tabular(), fontWeight = FontWeight.Bold, color = Color.White)
                            Text(
                                buildString {
                                    append("Reveal Lock: ")
                                    append(if (hasStepUpPin) "6-digit PIN" else "Passphrase")
                                    if (hasBiometric) append(" + Bio")
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.88f),
                            )
                        }
                        Text("Inspect", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            }

            items(tiles.chunked(2).size) { rowIdx ->
                val pair = tiles.chunked(2)[rowIdx]
                Row(
                    modifier = Modifier.fillMaxWidth().expressiveEntrance(rowIdx + 3),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    for (tile in pair) {
                        BentoSectionCard(spec = tile, onClick = { onOpenSection(tile.section) }, modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun BentoSectionCard(
    spec: BentoTileSpec,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .yorhalPressBounce(interaction, pressedScale = 0.96f)
            .clip(RoundedCornerShape(24.dp))
            .background(spec.gradient.spec.brush())
            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(24.dp))
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(16.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(spec.icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                }
                Text(spec.count.toString(), style = MaterialTheme.typography.headlineSmall.tabular(), fontWeight = FontWeight.ExtraBold, color = Color.White)
            }
            Spacer(Modifier.height(2.dp))
            Text(spec.section.label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color.White)
            Text(spec.subtitle, style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.85f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
