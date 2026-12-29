package io.github.pandyasmit.yorhal.qylak.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.pandyasmit.yorhal.core.design.components.TacticalBadge
import io.github.pandyasmit.yorhal.core.design.components.TacticalButton
import io.github.pandyasmit.yorhal.core.design.components.TacticalCard
import io.github.pandyasmit.yorhal.core.design.components.TacticalSegmentBar
import io.github.pandyasmit.yorhal.core.design.components.TacticalTone
import io.github.pandyasmit.yorhal.core.design.theme.LocalYorhalTactical
import io.github.pandyasmit.yorhal.core.design.theme.YorhalGradient
import io.github.pandyasmit.yorhal.qylak.crypto.TotpGenerator
import io.github.pandyasmit.yorhal.qylak.model.CardBranding
import io.github.pandyasmit.yorhal.qylak.model.CardHelpers
import io.github.pandyasmit.yorhal.qylak.model.SensitiveField
import io.github.pandyasmit.yorhal.qylak.model.VaultItem
import io.github.pandyasmit.yorhal.qylak.state.RevealedSecret
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun BankBadge(bankKey: String, modifier: Modifier = Modifier) {
    val bank = CardBranding.findBank(bankKey) ?: return
    val t = LocalYorhalTactical.current
    Box(
        modifier = modifier
            .background(t.bgInset, t.chipShape)
            .border(1.dp, t.borderStrong, t.chipShape)
            .padding(horizontal = 6.dp, vertical = 3.dp),
    ) {
        Text(
            text = bank.shortName.uppercase(),
            fontFamily = FontFamily.Monospace,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            color = t.text,
            maxLines = 1,
        )
    }
}

@Composable
fun EmvChip(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(width = 36.dp, height = 25.dp)) {
        val stroke = Color.White.copy(alpha = 0.55f)
        drawRoundRect(
            color = Color.White.copy(alpha = 0.14f),
            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
        )
        drawRoundRect(
            color = stroke,
            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
            style = Stroke(1.dp.toPx()),
        )
        drawLine(stroke, Offset(size.width * 0.34f, 0f), Offset(size.width * 0.34f, size.height), 0.9.dp.toPx())
        drawLine(stroke, Offset(size.width * 0.66f, 0f), Offset(size.width * 0.66f, size.height), 0.9.dp.toPx())
        drawLine(stroke, Offset(0f, size.height * 0.5f), Offset(size.width, size.height * 0.5f), 0.9.dp.toPx())
        drawRect(stroke, Offset(size.width * 0.34f, size.height * 0.25f), Size(size.width * 0.32f, size.height * 0.5f), style = Stroke(0.9.dp.toPx()))
    }
}

/**
 * Scramble-reveal helper for crisp Tactical card numbers, CVVs, and PINs.
 */
@Composable
private fun rememberScrambledText(target: String, triggerKey: Any): String {
    var displayed by remember(target) { mutableStateOf(target) }
    var initialized by remember { mutableStateOf(false) }

    LaunchedEffect(triggerKey, target) {
        if (!initialized) {
            initialized = true
            displayed = target
            return@LaunchedEffect
        }
        val glyphs = "0123456789ABCDEF#X*"
        for (tick in 1..6) {
            val revealLen = (tick * target.length) / 6
            val sb = StringBuilder(target.length)
            for (i in target.indices) {
                val ch = target[i]
                sb.append(if (ch == ' ' || ch == '•' || i < revealLen) ch else glyphs[(i * 7 + tick * 3) % glyphs.length])
            }
            displayed = sb.toString()
            delay(26L)
        }
        displayed = target
    }
    return displayed
}

/**
 * Full ISO/IEC 7810 ID-1 (1.586:1) Tactical card face with scramble-reveal 16-digit toggle
 * and attached 3-column CVV / CARD PIN / 1-TAP COPY footer.
 */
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
    val t = LocalYorhalTactical.current
    val shape = t.cardShape
    val cvvState = revealedSecret?.takeIf { it.itemId == item.id && it.field == SensitiveField.CVV }
    val pinState = revealedSecret?.takeIf { it.itemId == item.id && it.field == SensitiveField.PIN }
    val expiring = remember(item.expiry) { CardHelpers.isExpiringSoonOrExpired(item.expiry) }

    val useOceanColors = t.theme == io.github.pandyasmit.yorhal.core.design.theme.TacticalTheme.OCEAN
    val cardBrush = if (useOceanColors) {
        Brush.linearGradient(listOf(gradient.spec.start, gradient.spec.end))
    } else {
        Brush.linearGradient(
            if (item.isFavorite) listOf(t.cardGrad1Start, t.cardGrad1End)
            else listOf(t.cardGrad2Start, t.cardGrad2End),
        )
    }
    val expiringColor = if (t.semanticSignals) Color(0xFFFBBF24) else Color.White

    val rawNumberText = if (numberRevealed && item.number.isNotBlank()) {
        CardHelpers.formatCardFours(item.number)
    } else {
        CardHelpers.maskCardNumber(item.number, item.last4)
    }
    val displayNumber = rememberScrambledText(rawNumberText, numberRevealed)
    val cvvText = rememberScrambledText(cvvState?.let { item.cvv } ?: "•••", cvvState != null)
    val pinText = rememberScrambledText(pinState?.let { item.pin } ?: "••••", pinState != null)
    val bankLabel = CardBranding.findBank(item.bankKey)?.displayName?.uppercase() ?: "LOCAL CARD"

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(t.bgSurface, shape)
            .border(1.dp, t.borderStrong, shape),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1.586f)
                .background(cardBrush)
                .clickable(enabled = !previewOnly, onClick = onClick)
                .padding(14.dp),
        ) {
            Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                // Top Row
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = bankLabel,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.sp,
                            letterSpacing = 1.sp,
                            color = Color.White.copy(alpha = 0.72f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = item.displayTitle(),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .border(1.dp, if (expiring) expiringColor else Color.White.copy(alpha = 0.45f))
                            .background(if (expiring) expiringColor.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.12f))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = when {
                                expiring -> "EXPIRING"
                                item.cardTier.isNotBlank() -> item.cardTier.uppercase()
                                item.isFavorite -> "PINNED"
                                else -> "ACTIVE"
                            },
                            fontFamily = FontFamily.Monospace,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.7.sp,
                            color = if (expiring) expiringColor else Color.White,
                        )
                    }
                }

                // Middle Row: EMV chip + scramble reveal toggle
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    EmvChip()
                    if (!previewOnly && item.number.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .border(1.dp, Color.White.copy(alpha = 0.5f))
                                .background(Color.White.copy(alpha = 0.12f))
                                .clickable(onClick = onToggleNumber)
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = if (numberRevealed) "HIDE" else "REVEAL",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                            )
                        }
                    }
                }

                // Number
                Text(
                    text = displayNumber,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.6.sp,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                // Bottom Row
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                    Column(Modifier.weight(1f)) {
                        Text("HOLDER", fontFamily = FontFamily.Monospace, fontSize = 8.sp, color = Color.White.copy(alpha = 0.65f))
                        Text(
                            text = item.name.ifBlank { "—" }.uppercase(),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Column(Modifier.padding(horizontal = 12.dp)) {
                        Text("EXP", fontFamily = FontFamily.Monospace, fontSize = 8.sp, color = Color.White.copy(alpha = 0.65f))
                        Text(
                            text = item.expiry.ifBlank { "--/--" },
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (expiring) expiringColor else Color.White,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .border(1.dp, Color.White.copy(alpha = 0.45f))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = item.network.ifBlank { "CARD" }.uppercase(),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                        )
                    }
                }
            }
        }

        if (!previewOnly) {
            Box(Modifier.fillMaxWidth().height(1.dp).background(t.border))
            Row(Modifier.fillMaxWidth()) {
                // CVV (tap to copy + reveal for 20s; tap again while shown to hide)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable {
                            if (item.cvv.isBlank()) return@clickable
                            if (cvvState != null) onHideSecret() else onCopyCvv()
                        }
                        .padding(vertical = 9.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = if (cvvState != null) "CVV (${cvvState.secondsLeft}s)" else "CVV",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 8.5.sp,
                        color = t.textDim,
                    )
                    Text(
                        text = if (item.cvv.isBlank()) "—" else cvvText,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (cvvState != null) t.accent else t.text,
                    )
                }
                Box(Modifier.width(1.dp).height(44.dp).background(t.border))
                // CARD PIN (tap to copy + reveal for 20s; tap again while shown to hide)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable {
                            if (item.pin.isBlank()) return@clickable
                            if (pinState != null) onHideSecret() else onCopyPin()
                        }
                        .padding(vertical = 9.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = if (pinState != null) "PIN (${pinState.secondsLeft}s)" else "CARD PIN",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 8.5.sp,
                        color = t.textDim,
                    )
                    Text(
                        text = if (item.pin.isBlank()) "—" else pinText,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (pinState != null) t.accent else t.text,
                    )
                }
                Box(Modifier.width(1.dp).height(44.dp).background(t.border))
                // 1-TAP COPY
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClick = onCopyNumber)
                        .padding(vertical = 9.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("1-TAP", fontFamily = FontFamily.Monospace, fontSize = 8.5.sp, color = t.textDim)
                    Text(
                        text = "COPY",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = t.accent,
                    )
                }
            }
        }
    }
}

/**
 * Live RFC 6238 TOTP card with 15-segment Tactical countdown bar (used on Vault Hub & Logins).
 */
@Composable
fun TotpLiveChip(
    secret: String,
    onCopy: (String) -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    subtitle: String? = null,
    onCardClick: (() -> Unit)? = null,
) {
    val t = LocalYorhalTactical.current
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
    val isWarn = totp.remainingSeconds <= 6
    val activeSegs = ((totp.remainingSeconds / 30f) * 15f).toInt().coerceIn(1, 15)
    val secStr = if (totp.remainingSeconds < 10) "0${totp.remainingSeconds}" else "${totp.remainingSeconds}"

    TacticalCard(
        modifier = modifier,
        onClick = {
            if (onCardClick != null) {
                onCardClick()
            } else {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onCopy(totp.code)
                copied = true
                scope.launch { delay(1200L); copied = false }
            }
        },
        borderColor = if (copied) t.ok else if (isWarn) t.warnBorder else t.border,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (title != null) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(title, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = t.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (!subtitle.isNullOrBlank()) {
                            Text(subtitle, fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = t.textDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    TacticalBadge(text = if (copied) "COPIED" else "2FA LIVE", tone = TacticalTone.OK)
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(t.bgInset, t.chipShape)
                    .border(1.dp, t.border, t.chipShape)
                    .clickable {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onCopy(totp.code)
                        copied = true
                        scope.launch { delay(1200L); copied = false }
                    }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = totp.formatted,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.4.sp,
                    color = if (copied) t.ok else if (isWarn) t.warn else t.accent,
                )
                Text(
                    text = "T-${secStr}S",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = t.textMuted,
                )
            }
            TacticalSegmentBar(
                activeCount = activeSegs,
                totalCount = 15,
                tone = if (isWarn) TacticalTone.WARN else TacticalTone.PRIMARY,
            )
        }
    }
}
