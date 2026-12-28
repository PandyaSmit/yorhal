package io.github.pandyasmit.yorhal.qylak.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.pandyasmit.yorhal.core.design.components.YorhalFrostedPill
import io.github.pandyasmit.yorhal.core.design.motion.ExpressiveMotion
import io.github.pandyasmit.yorhal.core.design.theme.YorhalGradient
import io.github.pandyasmit.yorhal.core.design.theme.tabular
import io.github.pandyasmit.yorhal.core.design.theme.tabularMono
import io.github.pandyasmit.yorhal.qylak.crypto.TotpGenerator
import io.github.pandyasmit.yorhal.qylak.model.CardBranding
import io.github.pandyasmit.yorhal.qylak.model.CardHelpers
import io.github.pandyasmit.yorhal.qylak.model.SensitiveField
import io.github.pandyasmit.yorhal.qylak.model.VaultItem
import io.github.pandyasmit.yorhal.qylak.state.RevealedSecret
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * High-contrast offline vector logo plate for major Indian & global banks.
 */
@Composable
fun BankBadge(
    bankKey: String,
    size: Dp = 36.dp,
    modifier: Modifier = Modifier,
) {
    val bank = CardBranding.findBank(bankKey) ?: return
    val plateBg = when (bank.key) {
        "onecard" -> Color(0xFF14181F)
        "amex" -> Color(0xFF006FCF)
        else -> Color.White
    }
    val borderColor = when (bank.key) {
        "onecard" -> Color(0xFF64748B).copy(alpha = 0.6f)
        "amex" -> Color.White.copy(alpha = 0.65f)
        else -> Color(0xFFCBD5E1).copy(alpha = 0.7f)
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(10.dp))
            .background(plateBg)
            .border(1.dp, borderColor, RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center,
    ) {
        when (bank.key) {
            "hdfc" -> Canvas(Modifier.fillMaxSize().padding(6.dp)) {
                drawRect(Color(0xFFED232A))
                val inner = size.toPx() * 0.16f
                drawRect(Color.White, Offset(inner, inner), Size(this.size.width - inner * 2, this.size.height - inner * 2))
                drawRect(Color(0xFF004C8F), Offset(inner * 1.65f, inner * 1.65f), Size(this.size.width - inner * 3.3f, this.size.height - inner * 3.3f))
                drawLine(Color.White, Offset(this.size.width / 2f, 0f), Offset(this.size.width / 2f, this.size.height), strokeWidth = 2.dp.toPx())
                drawLine(Color.White, Offset(0f, this.size.height / 2f), Offset(this.size.width, this.size.height / 2f), strokeWidth = 2.dp.toPx())
            }
            "sbi" -> Canvas(Modifier.fillMaxSize().padding(6.dp)) {
                val r = this.size.minDimension / 2f
                drawCircle(Color(0xFF1A589C), radius = r)
                drawCircle(Color.White, radius = r * 0.28f)
                drawRect(
                    Color.White,
                    topLeft = Offset(this.size.width / 2f - r * 0.11f, this.size.height / 2f),
                    size = Size(r * 0.22f, r * 0.96f),
                )
            }
            "axis" -> Canvas(Modifier.fillMaxSize().padding(6.dp)) {
                val path = Path().apply {
                    moveTo(this@Canvas.size.width * 0.5f, 0f)
                    lineTo(this@Canvas.size.width, this@Canvas.size.height)
                    lineTo(this@Canvas.size.width * 0.72f, this@Canvas.size.height)
                    lineTo(this@Canvas.size.width * 0.5f, this@Canvas.size.height * 0.44f)
                    lineTo(this@Canvas.size.width * 0.28f, this@Canvas.size.height)
                    lineTo(0f, this@Canvas.size.height)
                    close()
                }
                drawPath(path, Color(0xFF97144D))
            }
            "icici" -> Canvas(Modifier.fillMaxSize().padding(6.dp)) {
                val r = this.size.minDimension / 2f
                drawCircle(Color(0xFFF37E20), radius = r)
                drawCircle(Color(0xFF9C2E1B), radius = r * 0.68f, center = Offset(center.x + r * 0.22f, center.y - r * 0.18f))
                drawCircle(Color.White, radius = r * 0.24f, center = Offset(center.x - r * 0.12f, center.y + r * 0.16f))
            }
            "kotak" -> Canvas(Modifier.fillMaxSize().padding(5.dp)) {
                val c = Color(0xFFED1C24)
                val sw = 2.6.dp.toPx()
                drawCircle(c, radius = this.size.minDimension * 0.24f, center = Offset(this.size.width * 0.31f, center.y), style = Stroke(sw))
                drawCircle(c, radius = this.size.minDimension * 0.24f, center = Offset(this.size.width * 0.69f, center.y), style = Stroke(sw))
            }
            "hsbc" -> Canvas(Modifier.fillMaxSize().padding(6.dp)) {
                val red = Color(0xFFDB0011)
                val w = this.size.width
                val h = this.size.height
                drawPath(Path().apply { moveTo(0f, 0f); lineTo(w * 0.36f, h * 0.5f); lineTo(0f, h); close() }, red)
                drawPath(Path().apply { moveTo(w, 0f); lineTo(w * 0.64f, h * 0.5f); lineTo(w, h); close() }, red)
                drawPath(Path().apply { moveTo(w * 0.36f, h * 0.5f); lineTo(w * 0.5f, h * 0.25f); lineTo(w * 0.64f, h * 0.5f); lineTo(w * 0.5f, h * 0.75f); close() }, red)
            }
            "citi" -> Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Canvas(Modifier.size(width = size * 0.44f, height = size * 0.14f)) {
                    drawArc(
                        color = Color(0xFFEE1C25),
                        startAngle = 195f,
                        sweepAngle = 150f,
                        useCenter = false,
                        topLeft = Offset.Zero,
                        size = Size(this.size.width, this.size.height * 2.1f),
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
                    )
                }
                Text("citi", color = Color(0xFF003B70), fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 9.sp)
            }
            else -> Text(
                text = bank.shortName.take(4),
                style = MaterialTheme.typography.labelSmall,
                fontSize = if (bank.shortName.length >= 4) 8.5.sp else 10.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (bank.key == "onecard" || bank.key == "amex") bank.badgeInk else bank.badgeBg,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun NetworkBadge(network: String, modifier: Modifier = Modifier) {
    if (network.isBlank()) return
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color.White.copy(alpha = 0.24f))
            .padding(horizontal = 9.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        when (network.lowercase()) {
            "mastercard" -> Canvas(Modifier.size(width = 24.dp, height = 15.dp)) {
                drawCircle(Color(0xFFEB001B), radius = 7.dp.toPx(), center = Offset(8.dp.toPx(), 7.5.dp.toPx()))
                drawCircle(Color(0xFFF79E1B).copy(alpha = 0.9f), radius = 7.dp.toPx(), center = Offset(16.dp.toPx(), 7.5.dp.toPx()))
            }
            "visa" -> Text(
                text = "VISA",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Black,
                fontStyle = FontStyle.Italic,
                letterSpacing = 1.sp,
                color = Color.White,
            )
            "rupay" -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("RuPay", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold, fontStyle = FontStyle.Italic, color = Color.White)
                Canvas(Modifier.size(width = 6.dp, height = 10.dp)) {
                    drawPath(Path().apply { moveTo(0f, 0f); lineTo(size.width, size.height * 0.5f); lineTo(0f, size.height); close() }, Color(0xFF28B463))
                }
            }
            else -> Text(
                text = network.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.ExtraBold,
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
            .background(tier.bg.copy(alpha = 0.94f))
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
    Canvas(modifier = modifier.size(width = 36.dp, height = 25.dp)) {
        drawRoundRect(
            brush = Brush.linearGradient(listOf(Color(0xFFF6E6A9), Color(0xFFC59E3F))),
            cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx()),
        )
        drawRoundRect(
            color = Color(0xFF6E5314).copy(alpha = 0.45f),
            cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx()),
            style = Stroke(width = 1.dp.toPx()),
        )
        val line = Color(0xFF6E5314).copy(alpha = 0.42f)
        drawLine(line, Offset(size.width * 0.34f, 0f), Offset(size.width * 0.34f, size.height), 1.dp.toPx())
        drawLine(line, Offset(size.width * 0.66f, 0f), Offset(size.width * 0.66f, size.height), 1.dp.toPx())
        drawLine(line, Offset(0f, size.height * 0.5f), Offset(size.width, size.height * 0.5f), 1.dp.toPx())
        drawRect(line, Offset(size.width * 0.34f, size.height * 0.25f), Size(size.width * 0.32f, size.height * 0.5f), style = Stroke(1.dp.toPx()))
    }
}

/**
 * Live RFC 6238 TOTP 2FA chip with animated countdown ring and haptic checkmark copy.
 */
@Composable
fun TotpLiveChip(
    secret: String,
    onCopy: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var nowSec by remember { mutableLongStateOf(System.currentTimeMillis() / 1000L) }
    var copied by remember { mutableStateOf(false) }

    LaunchedEffect(secret) {
        while (true) {
            nowSec = System.currentTimeMillis() / 1000L
            delay(1000L)
        }
    }

    val totp = remember(secret, nowSec) { TotpGenerator.generate(secret, nowSec) } ?: return
    val sweep by animateFloatAsState(totp.progress * 360f, ExpressiveMotion.defaultEffects(), label = "totpSweep")
    val ringColor by animateColorAsState(
        if (totp.remainingSeconds <= 5) Color(0xFFFFB4AB) else Color.White,
        ExpressiveMotion.fastEffects(),
        label = "totpRingColor",
    )

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (copied) Color(0xFFD6FBE2) else Color.White.copy(alpha = 0.22f))
            .clickable {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onCopy(totp.code)
                copied = true
                scope.launch { delay(1200L); copied = false }
            }
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Canvas(Modifier.size(18.dp)) {
            drawCircle(Color.White.copy(alpha = 0.28f), style = Stroke(2.2.dp.toPx()))
            drawArc(
                color = if (copied) Color(0xFF0A6630) else ringColor,
                startAngle = -90f,
                sweepAngle = sweep,
                useCenter = false,
                style = Stroke(2.2.dp.toPx(), cap = StrokeCap.Round),
            )
        }
        Text(
            text = totp.formatted,
            style = MaterialTheme.typography.labelLarge.tabularMono(),
            fontWeight = FontWeight.Bold,
            color = if (copied) Color(0xFF06391C) else Color.White,
        )
        AnimatedContent(
            targetState = copied,
            transitionSpec = { (scaleIn(ExpressiveMotion.fastSpatial()) + fadeIn()) togetherWith (scaleOut() + fadeOut()) },
            label = "totpCopyIcon",
        ) { done ->
            Icon(
                imageVector = if (done) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                contentDescription = "Copy 2FA code",
                tint = if (done) Color(0xFF06391C) else Color.White,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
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
            .clip(RoundedCornerShape(26.dp))
            .background(gradient.spec.brush())
            .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(26.dp)),
    ) {
        // Glass sheen & geometric arcs
        Canvas(modifier = Modifier.matchParentSize()) {
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(Color.White.copy(alpha = 0.14f), Color.Transparent, Color.Black.copy(alpha = 0.10f)),
                    start = Offset.Zero,
                    end = Offset(size.width, size.height),
                ),
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.08f),
                radius = size.height * 0.92f,
                center = Offset(size.width * 0.95f, size.height * 0.08f),
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.05f),
                radius = size.height * 0.62f,
                center = Offset(size.width * 0.04f, size.height * 0.98f),
            )
        }

        Column(modifier = Modifier.fillMaxWidth().padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    BankBadge(item.bankKey)
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = item.displayTitle(),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (item.isFavorite) {
                                Icon(Icons.Rounded.Star, "Pinned", tint = Color(0xFFFFE066), modifier = Modifier.size(16.dp))
                            }
                        }
                        if (item.cardTier.isNotBlank()) {
                            Spacer(Modifier.height(3.dp))
                            TierPill(item.cardTier)
                        }
                    }
                }
                Spacer(Modifier.width(8.dp))
                NetworkBadge(item.network)
            }

            Spacer(Modifier.height(16.dp))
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
                letterSpacing = 1.1.sp,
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
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text("EXP", style = MaterialTheme.typography.labelSmall, fontSize = 9.sp, color = Color.White.copy(alpha = 0.72f))
                        Text(item.expiry.ifBlank { "—" }, style = MaterialTheme.typography.bodyMedium.tabular(), fontWeight = FontWeight.SemiBold, color = Color.White)
                    }
                    if (item.billDate.isNotBlank() || item.dueDate.isNotBlank()) {
                        Column(horizontalAlignment = Alignment.End) {
                            Text("BILL / DUE", style = MaterialTheme.typography.labelSmall, fontSize = 9.sp, color = Color.White.copy(alpha = 0.72f))
                            Text("${item.billDate.ifBlank { "–" }} / ${item.dueDate.ifBlank { "–" }}", style = MaterialTheme.typography.bodyMedium.tabular(), fontWeight = FontWeight.SemiBold, color = Color.White)
                        }
                    }
                }
            }

            if (!previewOnly) {
                Spacer(Modifier.height(14.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (item.number.isNotBlank()) {
                        YorhalFrostedPill(label = "Copy #", icon = Icons.Rounded.ContentCopy, morphOnCopy = true, onClick = onCopyNumber)
                    }
                    if (item.cvv.isNotBlank()) {
                        YorhalFrostedPill(
                            label = if (cvvState != null) "CVV ${item.cvv} (${cvvState.secondsLeft}s)" else "CVV •••",
                            icon = if (cvvState != null) Icons.Rounded.VisibilityOff else Icons.Rounded.Lock,
                            onClick = { if (cvvState != null) onHideSecret() else onRevealCvv() },
                        )
                        if (cvvState != null) {
                            YorhalFrostedPill(label = "Copy CVV", icon = Icons.Rounded.ContentCopy, morphOnCopy = true, onClick = onCopyCvv)
                        }
                    }
                    if (item.pin.isNotBlank()) {
                        YorhalFrostedPill(
                            label = if (pinState != null) "PIN ${item.pin} (${pinState.secondsLeft}s)" else "PIN ••••",
                            icon = if (pinState != null) Icons.Rounded.VisibilityOff else Icons.Rounded.Lock,
                            onClick = { if (pinState != null) onHideSecret() else onRevealPin() },
                        )
                        if (pinState != null) {
                            YorhalFrostedPill(label = "Copy PIN", icon = Icons.Rounded.ContentCopy, morphOnCopy = true, onClick = onCopyPin)
                        }
                    }
                    YorhalFrostedPill(label = "Edit", onClick = onClick)
                }
            }
        }
    }
}
