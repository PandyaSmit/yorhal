package io.github.pandyasmit.yorhal.qylak.ui.generator

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.pandyasmit.yorhal.core.design.components.YorhalFrostedPill
import io.github.pandyasmit.yorhal.core.design.motion.ExpressiveMotion
import io.github.pandyasmit.yorhal.core.design.motion.expressiveEntrance
import io.github.pandyasmit.yorhal.core.design.theme.tabular
import io.github.pandyasmit.yorhal.core.design.theme.tabularMono
import io.github.pandyasmit.yorhal.qylak.crypto.GeneratorConfig
import io.github.pandyasmit.yorhal.qylak.crypto.GeneratorMode
import io.github.pandyasmit.yorhal.qylak.crypto.PasswordGenerator
import io.github.pandyasmit.yorhal.qylak.crypto.PasswordStrength
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GeneratorScreen(
    onCopy: (String, String, Boolean) -> Unit,
    onUseInLogin: (String) -> Unit,
    contentPadding: PaddingValues,
) {
    val haptics = LocalHapticFeedback.current
    var config by remember { mutableStateOf(GeneratorConfig()) }
    var secret by remember { mutableStateOf(PasswordGenerator.generate(config)) }
    var diceAngle by remember { mutableFloatStateOf(0f) }

    val spin by animateFloatAsState(diceAngle, ExpressiveMotion.defaultSpatial(), label = "diceSpin")

    fun regenerate(next: GeneratorConfig = config) {
        config = next
        secret = PasswordGenerator.generate(next)
        diceAngle += 360f
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    val (targetStart, targetEnd) = when (secret.strength) {
        PasswordStrength.WEAK -> Color(0xFFB3261E) to Color(0xFFD9534F)
        PasswordStrength.FAIR -> Color(0xFFAD5200) to Color(0xFFD97E18)
        PasswordStrength.STRONG -> Color(0xFF006D87) to Color(0xFF1A8FAD)
        PasswordStrength.EXCELLENT -> Color(0xFF0D755C) to Color(0xFF1E9B7D)
    }
    val heroStart by animateColorAsState(targetStart, ExpressiveMotion.defaultEffects(), label = "genS")
    val heroEnd by animateColorAsState(targetEnd, ExpressiveMotion.defaultEffects(), label = "genE")

    val styledSecret: AnnotatedString = remember(secret.value) {
        buildAnnotatedString {
            for (ch in secret.value) {
                val color = when {
                    ch.isDigit() -> Color(0xFFFFE57F)
                    !ch.isLetterOrDigit() -> Color(0xFFA7FFEB)
                    else -> Color.White
                }
                withStyle(SpanStyle(color = color, fontWeight = FontWeight.Bold)) { append(ch) }
            }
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
            Column(Modifier.expressiveEntrance(0)) {
                Text("Generator", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onBackground)
                Text("Offline SecureRandom · zero telemetry", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        // Strength-reactive gradient hero card
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .expressiveEntrance(1)
                    .clip(RoundedCornerShape(26.dp))
                    .background(Brush.linearGradient(listOf(heroStart, heroEnd)))
                    .padding(20.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "${secret.strength.label} · ${secret.entropyBits} bits",
                            style = MaterialTheme.typography.labelLarge.tabular(),
                            color = Color.White.copy(alpha = 0.92f),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            for (i in 1..4) {
                                Box(
                                    Modifier
                                        .size(width = 18.dp, height = 6.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(if (i <= secret.strength.bars) Color.White else Color.White.copy(alpha = 0.25f)),
                                )
                            }
                        }
                    }

                    Text(
                        text = styledSecret,
                        style = MaterialTheme.typography.headlineSmall.tabularMono(),
                        lineHeight = 30.sp,
                        letterSpacing = 0.8.sp,
                    )

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        YorhalFrostedPill(
                            label = "Regenerate",
                            icon = Icons.Rounded.Casino,
                            onClick = { regenerate() },
                            modifier = Modifier.rotate(0f),
                        )
                        YorhalFrostedPill(
                            label = "Copy",
                            icon = Icons.Rounded.ContentCopy,
                            morphOnCopy = true,
                            onClick = { onCopy("Generated password", secret.value, true) },
                        )
                        YorhalFrostedPill(
                            label = "Use in Login",
                            icon = Icons.Rounded.VpnKey,
                            onClick = { onUseInLogin(secret.value) },
                        )
                    }
                }
            }
        }

        // Mode switcher
        item {
            Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth().expressiveEntrance(2)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (mode in GeneratorMode.entries) {
                            FilterChip(
                                selected = config.mode == mode,
                                onClick = { regenerate(config.copy(mode = mode)) },
                                label = { Text(mode.label) },
                            )
                        }
                    }

                    when (config.mode) {
                        GeneratorMode.RANDOM -> {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Length", style = MaterialTheme.typography.titleMedium)
                                Text("${config.length} chars", style = MaterialTheme.typography.titleMedium.tabular(), color = MaterialTheme.colorScheme.primary)
                            }
                            Slider(
                                value = config.length.toFloat(),
                                onValueChange = { regenerate(config.copy(length = it.roundToInt())) },
                                valueRange = 8f..64f,
                                steps = 55,
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(config.includeUpper, { regenerate(config.copy(includeUpper = !config.includeUpper)) }, { Text("A-Z") })
                                FilterChip(config.includeLower, { regenerate(config.copy(includeLower = !config.includeLower)) }, { Text("a-z") })
                                FilterChip(config.includeDigits, { regenerate(config.copy(includeDigits = !config.includeDigits)) }, { Text("0-9") })
                                FilterChip(config.includeSymbols, { regenerate(config.copy(includeSymbols = !config.includeSymbols)) }, { Text("!@#") })
                                FilterChip(config.avoidAmbiguous, { regenerate(config.copy(avoidAmbiguous = !config.avoidAmbiguous)) }, { Text("No O/0/l/1") })
                            }
                        }
                        GeneratorMode.PASSPHRASE -> {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Words", style = MaterialTheme.typography.titleMedium)
                                Text("${config.wordCount} words", style = MaterialTheme.typography.titleMedium.tabular(), color = MaterialTheme.colorScheme.primary)
                            }
                            Slider(
                                value = config.wordCount.toFloat(),
                                onValueChange = { regenerate(config.copy(wordCount = it.roundToInt())) },
                                valueRange = 4f..8f,
                                steps = 3,
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(config.capitalizeWords, { regenerate(config.copy(capitalizeWords = !config.capitalizeWords)) }, { Text("Capitalize") })
                                FilterChip(config.includeWordNumber, { regenerate(config.copy(includeWordNumber = !config.includeWordNumber)) }, { Text("+ Number") })
                                for (sep in listOf("-", ".", "_")) {
                                    FilterChip(config.separator == sep, { regenerate(config.copy(separator = sep)) }, { Text("Sep: \"$sep\"") })
                                }
                            }
                        }
                        GeneratorMode.PIN -> {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Digits", style = MaterialTheme.typography.titleMedium)
                                Text("${config.pinLength} digits", style = MaterialTheme.typography.titleMedium.tabular(), color = MaterialTheme.colorScheme.primary)
                            }
                            Slider(
                                value = config.pinLength.toFloat(),
                                onValueChange = { regenerate(config.copy(pinLength = it.roundToInt())) },
                                valueRange = 4f..12f,
                                steps = 7,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.Casino, null, modifier = Modifier.size(18.dp).rotate(spin), tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(6.dp))
                        Text("Tap Regenerate or adjust sliders for fresh entropy", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
