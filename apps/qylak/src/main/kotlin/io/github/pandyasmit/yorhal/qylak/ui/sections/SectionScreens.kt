package io.github.pandyasmit.yorhal.qylak.ui.sections

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.pandyasmit.yorhal.core.design.components.YorhalFrostedPill
import io.github.pandyasmit.yorhal.core.design.theme.LocalYorhalExtraColors
import io.github.pandyasmit.yorhal.core.design.theme.YorhalGradient
import io.github.pandyasmit.yorhal.core.design.theme.tabularMono
import io.github.pandyasmit.yorhal.qylak.model.CardHelpers
import io.github.pandyasmit.yorhal.qylak.model.ItemType
import io.github.pandyasmit.yorhal.qylak.model.SensitiveField
import io.github.pandyasmit.yorhal.qylak.model.VaultItem
import io.github.pandyasmit.yorhal.qylak.model.VaultSection
import io.github.pandyasmit.yorhal.qylak.state.RevealedSecret
import io.github.pandyasmit.yorhal.qylak.ui.components.BankBadge
import io.github.pandyasmit.yorhal.qylak.ui.components.GradientCreditCard

@Composable
fun SectionScreen(
    section: VaultSection,
    allItems: List<VaultItem>,
    revealedSecret: RevealedSecret?,
    onBack: () -> Unit,
    onEditItem: (VaultItem) -> Unit,
    onCopy: (String, String, Boolean) -> Unit,
    onRevealSensitive: (String, SensitiveField) -> Unit,
    onCopySensitive: (String, SensitiveField, String) -> Unit,
    onHideSecret: () -> Unit,
    contentPadding: PaddingValues,
) {
    val items = remember(allItems, section) {
        when (section) {
            VaultSection.CARDS -> allItems.filter { it.type == ItemType.CARD }
            VaultSection.PINS -> allItems.filter { it.type == ItemType.PIN || (it.type == ItemType.CARD && it.pin.isNotBlank()) }
            VaultSection.LOGINS -> allItems.filter { it.type == ItemType.LOGIN }
            VaultSection.KEYS -> allItems.filter { it.type == ItemType.KEY }
            VaultSection.NOTES -> allItems.filter { it.type == ItemType.NOTE }
            VaultSection.PINNED -> allItems.filter { it.isFavorite }
        }.sortedWith(compareByDescending<VaultItem> { it.isFavorite }.thenBy { it.displayTitle().lowercase() })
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
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 112.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Spacer(Modifier.width(4.dp))
                Column {
                    Text(section.label, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text("${items.size} item(s)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        if (items.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                ) {
                    Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Nothing in ${section.label} yet", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text("Tap + below to add an encrypted entry.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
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
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(20.dp))
                                .background(bg)
                                .clickable { onEditItem(item) }
                                .padding(14.dp),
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
                            Text(
                                text = if (pinState != null) item.pin else masked,
                                style = MaterialTheme.typography.headlineSmall.tabularMono(),
                                color = Color.White,
                            )
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (item.username.isNotBlank()) {
                                    YorhalFrostedPill(label = "User", icon = Icons.Rounded.ContentCopy, onClick = { onCopy("Username", item.username, false) })
                                }
                                if (item.password.isNotBlank()) {
                                    YorhalFrostedPill(label = "Pass", icon = Icons.Rounded.ContentCopy, onClick = { onCopy("Password", item.password, true) })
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
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                YorhalFrostedPill(label = "Copy key", icon = Icons.Rounded.ContentCopy, onClick = { onCopy("Key", item.value, true) })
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
                        Box(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(bg).clickable { onEditItem(item) }.padding(16.dp),
                        ) {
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
            .clip(RoundedCornerShape(22.dp))
            .background(gradient.spec.brush())
            .clickable(onClick = onClick)
            .padding(16.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                BankBadge(bankKey)
                Column {
                    Text(title, style = MaterialTheme.typography.titleMedium, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (subtitle.isNotBlank()) {
                        Text(subtitle, style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.82f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            if (favorite) Icon(Icons.Rounded.Star, contentDescription = "Pinned", tint = Color(0xFFFFE066), modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.height(10.dp))
        body()
    }
}
