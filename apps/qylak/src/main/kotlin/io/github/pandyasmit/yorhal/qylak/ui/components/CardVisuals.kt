package io.github.pandyasmit.yorhal.qylak.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.pandyasmit.yorhal.core.design.components.YorhalFrostedPill
import io.github.pandyasmit.yorhal.core.design.theme.YorhalGradient
import io.github.pandyasmit.yorhal.core.design.theme.tabular
import io.github.pandyasmit.yorhal.core.design.theme.tabularMono
import io.github.pandyasmit.yorhal.qylak.model.CardBranding
import io.github.pandyasmit.yorhal.qylak.model.CardHelpers
import io.github.pandyasmit.yorhal.qylak.model.SensitiveField
import io.github.pandyasmit.yorhal.qylak.model.VaultItem
import io.github.pandyasmit.yorhal.qylak.state.RevealedSecret

@Composable
fun BankBadge(bankKey: String, modifier: Modifier = Modifier) {
    val bank = CardBranding.findBank(bankKey) ?: return
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bank.badgeBg.copy(alpha = 0.92f))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = bank.shortName,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.ExtraBold,
            color = bank.badgeInk,
            letterSpacing = 0.6.sp,
        )
    }
}

@Composable
fun NetworkBadge(network: String, modifier: Modifier = Modifier) {
    if (network.isBlank()) return
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color.White.copy(alpha = 0.22f))
            .padding(horizontal = 9.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        when (network.lowercase()) {
            "mastercard" -> Row(verticalAlignment = Alignment.CenterVertically) {
                Canvas(Modifier.size(width = 22.dp, height = 14.dp)) {
                    drawCircle(Color(0xFFEB001B), radius = 7.dp.toPx(), center = Offset(7.dp.toPx(), 7.dp.toPx()))
                    drawCircle(Color(0xFFF79E1B).copy(alpha = 0.9f), radius = 7.dp.toPx(), center = Offset(15.dp.toPx(), 7.dp.toPx()))
                }
            }
            "visa" -> Text(
                text = "VISA",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.sp,
                color = Color.White,
            )
            "rupay" -> Text(
                text = "RuPay",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
            )
            else -> Text(
                text = network.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.5.sp,
                color = Color.White,
            )
        }
    }
}

@Composable
fun TierPill(tierKey: String, modifier: Modifier = Modifier) {
    val tier = CardBranding.findTier(tierKey) ?: return
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(tier.bg.copy(alpha = 0.92f))
            .padding(horizontal = 7.dp, vertical = 2.dp),
    ) {
        Text(
            text = tier.label,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 9.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.7.sp,
            color = tier.ink,
        )
    }
}

@Composable
fun EmvChip(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(width = 34.dp, height = 24.dp)) {
        drawRoundRect(
            brush = Brush.linearGradient(listOf(Color(0xFFF4E1A1), Color(0xFFCBA64C))),
            cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx()),
        )
        drawRoundRect(
            color = Color(0xFF7D5F1A).copy(alpha = 0.5f),
            cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx()),
            style = Stroke(width = 1.dp.toPx()),
        )
        val lineColor = Color(0xFF7D5F1A).copy(alpha = 0.45f)
        drawLine(lineColor, Offset(size.width * 0.34f, 0f), Offset(size.width * 0.34f, size.height), 1.dp.toPx())
        drawLine(lineColor, Offset(size.width * 0.66f, 0f), Offset(size.width * 0.66f, size.height), 1.dp.toPx())
        drawLine(lineColor, Offset(0f, size.height * 0.5f), Offset(size.width, size.height * 0.5f), 1.dp.toPx())
        drawRect(
            color = lineColor,
            topLeft = Offset(size.width * 0.34f, size.height * 0.25f),
            size = Size(size.width * 0.32f, size.height * 0.5f),
            style = Stroke(width = 1.dp.toPx()),
        )
    }
}

@Composable
fun GradientCreditCard(
    item: VaultItem,
    gradient: YorhalGradient,
    numberRevealed: Boolean,
    revealedSecret: RevealedSecret?,
    onToggleNumber: () -> Unit,
    onRevealCvv: () -> Unit,
    onRevealPin: () -> Unit,
    onHideSecret: () -> Unit,
    onCopyNumber: () -> Unit,
    onCopyCvv: () -> Unit,
    onCopyPin: () -> Unit,
    onClick: () -> Unit,
    previewOnly: Boolean = false,
) {
    val cvvState = revealedSecret?.takeIf { it.itemId == item.id && it.field == SensitiveField.CVV }
    val pinState = revealedSecret?.takeIf { it.itemId == item.id && it.field == SensitiveField.PIN }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(gradient.spec.brush()),
    ) {
        // Subtle geometric sheen
        Canvas(modifier = Modifier.matchParentSize()) {
            drawCircle(
                color = Color.White.copy(alpha = 0.08f),
                radius = size.height * 0.9f,
                center = Offset(size.width * 0.95f, size.height * 0.08f),
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.05f),
                radius = size.height * 0.6f,
                center = Offset(size.width * 0.05f, size.height * 0.98f),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BankBadge(item.bankKey)
                    Text(
                        text = item.displayTitle(),
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (item.isFavorite) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = "Pinned",
                            tint = Color(0xFFFFE066),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
                NetworkBadge(item.network)
            }

            if (item.cardTier.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                TierPill(item.cardTier)
            }

            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                EmvChip()
                if (!previewOnly) {
                    IconButton(onClick = onToggleNumber, modifier = Modifier.size(36.dp)) {
                        Icon(
                            imageVector = if (numberRevealed) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = "Toggle card number",
                            tint = Color.White,
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Text(
                text = if (numberRevealed && item.number.isNotBlank()) {
                    CardHelpers.formatCardFours(item.number)
                } else {
                    CardHelpers.maskCardNumber(item.number, item.last4)
                },
                style = MaterialTheme.typography.titleLarge.tabularMono(),
                fontSize = 18.sp,
                letterSpacing = 1.sp,
                color = Color.White,
            )

            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("HOLDER", style = MaterialTheme.typography.labelSmall, fontSize = 9.sp, color = Color.White.copy(alpha = 0.72f))
                    Text(
                        text = item.name.ifBlank { "—" },
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.Bottom) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text("EXP", style = MaterialTheme.typography.labelSmall, fontSize = 9.sp, color = Color.White.copy(alpha = 0.72f))
                        Text(
                            text = item.expiry.ifBlank { "—" },
                            style = MaterialTheme.typography.bodyMedium.tabular(),
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                        )
                    }
                    if (item.billDate.isNotBlank() || item.dueDate.isNotBlank()) {
                        Column(horizontalAlignment = Alignment.End) {
                            Text("BILL / DUE", style = MaterialTheme.typography.labelSmall, fontSize = 9.sp, color = Color.White.copy(alpha = 0.72f))
                            Text(
                                text = "${item.billDate.ifBlank { "–" }} / ${item.dueDate.ifBlank { "–" }}",
                                style = MaterialTheme.typography.bodyMedium.tabular(),
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                            )
                        }
                    }
                }
            }

            if (!previewOnly) {
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (item.number.isNotBlank()) {
                        YorhalFrostedPill(label = "Copy #", icon = Icons.Rounded.ContentCopy, onClick = onCopyNumber)
                    }
                    if (item.cvv.isNotBlank()) {
                        YorhalFrostedPill(
                            label = if (cvvState != null) "CVV ${item.cvv} (${cvvState.secondsLeft}s)" else "CVV •••",
                            icon = if (cvvState != null) Icons.Rounded.VisibilityOff else Icons.Rounded.Lock,
                            onClick = { if (cvvState != null) onHideSecret() else onRevealCvv() },
                        )
                        if (cvvState != null) {
                            YorhalFrostedPill(label = "Copy", icon = Icons.Rounded.ContentCopy, onClick = onCopyCvv)
                        }
                    }
                    if (item.pin.isNotBlank()) {
                        YorhalFrostedPill(
                            label = if (pinState != null) "PIN ${item.pin} (${pinState.secondsLeft}s)" else "PIN ••••",
                            icon = if (pinState != null) Icons.Rounded.VisibilityOff else Icons.Rounded.Lock,
                            onClick = { if (pinState != null) onHideSecret() else onRevealPin() },
                        )
                        if (pinState != null) {
                            Spacer(Modifier.width(0.dp))
                            YorhalFrostedPill(label = "Copy", icon = Icons.Rounded.ContentCopy, onClick = onCopyPin)
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    YorhalFrostedPill(label = "Edit", onClick = onClick)
                }
            }
        }
    }
}
