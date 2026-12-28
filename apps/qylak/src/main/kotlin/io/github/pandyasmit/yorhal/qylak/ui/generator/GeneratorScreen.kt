package io.github.pandyasmit.yorhal.qylak.ui.generator

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.pandyasmit.yorhal.core.design.components.TacticalBadge
import io.github.pandyasmit.yorhal.core.design.components.TacticalButton
import io.github.pandyasmit.yorhal.core.design.components.TacticalCard
import io.github.pandyasmit.yorhal.core.design.components.TacticalChip
import io.github.pandyasmit.yorhal.core.design.components.TacticalSegmentBar
import io.github.pandyasmit.yorhal.core.design.components.TacticalTone
import io.github.pandyasmit.yorhal.core.design.theme.LocalYorhalTactical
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
    val t = LocalYorhalTactical.current
    val haptics = LocalHapticFeedback.current
    var config by remember { mutableStateOf(GeneratorConfig()) }
    var secret by remember { mutableStateOf(PasswordGenerator.generate(config)) }

    fun regenerate(next: GeneratorConfig = config) {
        config = next
        secret = PasswordGenerator.generate(next)
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    val tone = when (secret.strength) {
        PasswordStrength.WEAK -> TacticalTone.ERR
        PasswordStrength.FAIR -> TacticalTone.WARN
        PasswordStrength.STRONG -> TacticalTone.INFO
        PasswordStrength.EXCELLENT -> TacticalTone.OK
    }
    val activeSegs = ((secret.entropyBits / 128f) * 15f).toInt().coerceIn(1, 15)

    val styledSecret: AnnotatedString = remember(secret.value, t.accent, t.warn, t.text) {
        buildAnnotatedString {
            for (ch in secret.value) {
                val color = when {
                    ch.isDigit() -> t.accent
                    !ch.isLetterOrDigit() -> t.warn
                    else -> t.text
                }
                withStyle(SpanStyle(color = color, fontWeight = FontWeight.Bold)) { append(ch) }
            }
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
        item(key = "gen_hdr") {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "GENERATOR",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 2.4.sp,
                            color = t.text,
                        )
                        Text(
                            text = "RANDOM & OFFLINE",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.sp,
                            letterSpacing = 0.8.sp,
                            color = t.textDim,
                        )
                    }
                    TacticalBadge(secret.strength.label, tone = tone)
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(t.border))
            }
        }

        // Output well + 15-segment entropy bar
        item(key = "gen_output") {
            TacticalCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("ENTROPY OUTPUT", fontFamily = FontFamily.Monospace, fontSize = 9.sp, letterSpacing = 1.sp, color = t.textDim)
                        Text(
                            text = "${secret.entropyBits} BITS",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = when (tone) {
                                TacticalTone.OK -> t.ok
                                TacticalTone.WARN -> t.warn
                                TacticalTone.ERR -> t.err
                                TacticalTone.INFO -> t.info
                                else -> t.accent
                            },
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(t.bgInset, t.chipShape)
                            .border(1.dp, t.borderStrong, t.chipShape)
                            .padding(horizontal = 12.dp, vertical = 14.dp),
                    ) {
                        Text(
                            text = styledSecret,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 18.sp,
                            lineHeight = 25.sp,
                            letterSpacing = 1.sp,
                        )
                    }

                    TacticalSegmentBar(activeCount = activeSegs, totalCount = 15, tone = tone)

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TacticalButton(
                            text = "REGEN",
                            leadingIcon = Icons.Rounded.Casino,
                            onClick = { regenerate() },
                            modifier = Modifier.weight(1f),
                        )
                        TacticalButton(
                            text = "COPY",
                            leadingIcon = Icons.Rounded.ContentCopy,
                            tone = TacticalTone.PRIMARY,
                            onClick = { onCopy("Generated password", secret.value, true) },
                            modifier = Modifier.weight(1f),
                        )
                        TacticalButton(
                            text = "USE LOGIN",
                            leadingIcon = Icons.Rounded.VpnKey,
                            onClick = { onUseInLogin(secret.value) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        // Mode & parameters
        item(key = "gen_config") {
            TacticalCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (mode in GeneratorMode.entries) {
                            val label = when (mode) {
                                GeneratorMode.RANDOM -> "RANDOM"
                                GeneratorMode.PASSPHRASE -> "WORDS"
                                GeneratorMode.PIN -> "PIN"
                            }
                            TacticalChip(
                                label = label,
                                selected = config.mode == mode,
                                onClick = { regenerate(config.copy(mode = mode)) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    val sliderColors = SliderDefaults.colors(
                        thumbColor = t.accent,
                        activeTrackColor = t.accent,
                        inactiveTrackColor = t.borderStrong,
                    )

                    when (config.mode) {
                        GeneratorMode.RANDOM -> {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("LENGTH", fontFamily = FontFamily.Monospace, fontSize = 10.sp, letterSpacing = 1.sp, color = t.textDim)
                                Text("${config.length} CHARS", fontFamily = FontFamily.Monospace, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = t.accent)
                            }
                            Slider(
                                value = config.length.toFloat(),
                                onValueChange = { regenerate(config.copy(length = it.roundToInt())) },
                                valueRange = 8f..64f,
                                steps = 55,
                                colors = sliderColors,
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                TacticalChip("A-Z", config.includeUpper, { regenerate(config.copy(includeUpper = !config.includeUpper)) })
                                TacticalChip("a-z", config.includeLower, { regenerate(config.copy(includeLower = !config.includeLower)) })
                                TacticalChip("0-9", config.includeDigits, { regenerate(config.copy(includeDigits = !config.includeDigits)) })
                                TacticalChip("!@#", config.includeSymbols, { regenerate(config.copy(includeSymbols = !config.includeSymbols)) })
                                TacticalChip("NO O/0/l/1", config.avoidAmbiguous, { regenerate(config.copy(avoidAmbiguous = !config.avoidAmbiguous)) })
                            }
                        }
                        GeneratorMode.PASSPHRASE -> {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("WORDS", fontFamily = FontFamily.Monospace, fontSize = 10.sp, letterSpacing = 1.sp, color = t.textDim)
                                Text("${config.wordCount} WORDS", fontFamily = FontFamily.Monospace, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = t.accent)
                            }
                            Slider(
                                value = config.wordCount.toFloat(),
                                onValueChange = { regenerate(config.copy(wordCount = it.roundToInt())) },
                                valueRange = 4f..8f,
                                steps = 3,
                                colors = sliderColors,
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                TacticalChip("CAPS", config.capitalizeWords, { regenerate(config.copy(capitalizeWords = !config.capitalizeWords)) })
                                TacticalChip("+ NUM", config.includeWordNumber, { regenerate(config.copy(includeWordNumber = !config.includeWordNumber)) })
                                for (sep in listOf("-", ".", "_")) {
                                    TacticalChip("SEP '$sep'", config.separator == sep, { regenerate(config.copy(separator = sep)) })
                                }
                            }
                        }
                        GeneratorMode.PIN -> {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("DIGITS", fontFamily = FontFamily.Monospace, fontSize = 10.sp, letterSpacing = 1.sp, color = t.textDim)
                                Text("${config.pinLength} DIGITS", fontFamily = FontFamily.Monospace, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = t.accent)
                            }
                            Slider(
                                value = config.pinLength.toFloat(),
                                onValueChange = { regenerate(config.copy(pinLength = it.roundToInt())) },
                                valueRange = 4f..12f,
                                steps = 7,
                                colors = sliderColors,
                            )
                        }
                    }
                }
            }
        }
    }
}
