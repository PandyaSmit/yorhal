package io.github.pandyasmit.yorhal.qylak.ui.hub

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NoteAlt
import androidx.compose.material.icons.rounded.Pin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.pandyasmit.yorhal.core.design.components.YorhalGradientIconTile
import io.github.pandyasmit.yorhal.core.design.components.yorhalPressBounce
import io.github.pandyasmit.yorhal.core.design.theme.YorhalGradient
import io.github.pandyasmit.yorhal.core.design.theme.tabular
import io.github.pandyasmit.yorhal.qylak.model.ItemType
import io.github.pandyasmit.yorhal.qylak.model.VaultItem
import io.github.pandyasmit.yorhal.qylak.model.VaultSection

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
    query: String,
    hasStepUpPin: Boolean,
    hasBiometric: Boolean,
    onQueryChange: (String) -> Unit,
    onOpenSection: (VaultSection) -> Unit,
    onOpenItem: (VaultItem) -> Unit,
    onLockNow: () -> Unit,
    contentPadding: PaddingValues,
) {
    val cardCount = items.count { it.type == ItemType.CARD }
    val cardPinCount = items.count { it.type == ItemType.CARD && it.pin.isNotBlank() }
    val standalonePinCount = items.count { it.type == ItemType.PIN }
    val loginCount = items.count { it.type == ItemType.LOGIN }
    val keyCount = items.count { it.type == ItemType.KEY }
    val noteCount = items.count { it.type == ItemType.NOTE }
    val pinnedCount = items.count { it.isFavorite }

    val tiles = listOf(
        BentoTileSpec(VaultSection.CARDS, Icons.Rounded.CreditCard, YorhalGradient.COBALT, cardCount, "Bank & network cards"),
        BentoTileSpec(VaultSection.PINS, Icons.Rounded.Pin, YorhalGradient.SUNSET, standalonePinCount + cardPinCount, "UPI, ATM & card PINs"),
        BentoTileSpec(VaultSection.LOGINS, Icons.Rounded.VpnKey, YorhalGradient.BERRY, loginCount, "Apps & websites"),
        BentoTileSpec(VaultSection.KEYS, Icons.Rounded.Key, YorhalGradient.MANGO, keyCount, "API & recovery keys"),
        BentoTileSpec(VaultSection.NOTES, Icons.Rounded.NoteAlt, YorhalGradient.MINT, noteCount, "Private freeform notes"),
        BentoTileSpec(VaultSection.PINNED, Icons.Rounded.Star, YorhalGradient.IRIS, pinnedCount, "Quick-access favorites"),
    )

    val filtered = remember(items, query) {
        if (query.isBlank()) emptyList() else items.filter { it.matchesQuery(query) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 112.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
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
                IconButton(onClick = onLockNow) {
                    Icon(Icons.Rounded.Lock, contentDescription = "Lock vault")
                }
            }
        }

        item {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = { Text("Search titles, banks, sites…") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (query.isNotBlank()) {
            item {
                Text(
                    "${filtered.size} matching item(s)",
                    style = MaterialTheme.typography.labelLarge.tabular(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            items(filtered.size) { idx ->
                val item = filtered[idx]
                val grad = YorhalGradient.pickForId(item.colorKey, item.id)
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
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
                            Text(item.displayTitle(), style = MaterialTheme.typography.titleMedium)
                            Text(item.type.singular, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        } else {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(YorhalGradient.LAGOON.spec.brush())
                        .padding(18.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Box(
                            Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.22f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Shield, contentDescription = null, tint = Color.White)
                        }
                        Column(Modifier.weight(1f)) {
                            Text("AES-256-GCM + Argon2id", style = MaterialTheme.typography.titleMedium, color = Color.White)
                            Text(
                                buildString {
                                    append("Reveal Lock: ")
                                    append(if (hasStepUpPin) "6-digit PIN" else "Passphrase")
                                    if (hasBiometric) append(" + Biometric")
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.88f),
                            )
                        }
                    }
                }
            }

            items(tiles.chunked(2).size) { rowIdx ->
                val pair = tiles.chunked(2)[rowIdx]
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    for (tile in pair) {
                        BentoSectionCard(
                            spec = tile,
                            onClick = { onOpenSection(tile.section) },
                            modifier = Modifier.weight(1f),
                        )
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
            .clip(RoundedCornerShape(22.dp))
            .background(spec.gradient.spec.brush())
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(16.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(spec.icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                }
                Text(
                    text = spec.count.toString(),
                    style = MaterialTheme.typography.headlineSmall.tabular(),
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                )
            }
            Spacer(Modifier.height(2.dp))
            Text(spec.section.label, style = MaterialTheme.typography.titleMedium, color = Color.White)
            Text(spec.subtitle, style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.84f), maxLines = 1)
        }
    }
}
