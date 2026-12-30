package io.github.pandyasmit.yorhal.karvo.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.pandyasmit.yorhal.core.design.components.TacticalButton
import io.github.pandyasmit.yorhal.core.design.components.TacticalCard
import io.github.pandyasmit.yorhal.core.design.components.TacticalChip
import io.github.pandyasmit.yorhal.core.design.components.TacticalTone
import io.github.pandyasmit.yorhal.core.design.theme.CornerStyle
import io.github.pandyasmit.yorhal.core.design.theme.LocalYorhalTactical
import io.github.pandyasmit.yorhal.core.design.theme.TacticalTheme
import io.github.pandyasmit.yorhal.karvo.model.KarvoPrefs

@Composable
fun SettingsScreen(
    prefs: KarvoPrefs,
    onSetDeviceName: (String) -> Unit,
    onSetPort: (String) -> Unit,
    onSetAutoApprove: (Boolean) -> Unit,
    onSetTheme: (TacticalTheme) -> Unit,
    onSetCorner: (CornerStyle) -> Unit,
    onSetSemantic: (Boolean) -> Unit,
    onSetScanlines: (Boolean) -> Unit,
) {
    val t = LocalYorhalTactical.current
    var nameDraft by remember(prefs.deviceName) { mutableStateOf(prefs.deviceName) }
    var portDraft by remember(prefs.port) { mutableStateOf(prefs.port.toString()) }
    var showAbout by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "server_cfg") {
            TacticalCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("SERVER & IDENTITY", fontFamily = FontFamily.Monospace, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, color = t.textDim)

                    Text("DEVICE NAME", fontFamily = FontFamily.Monospace, fontSize = 9.sp, color = t.textDim)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .background(t.bgInset, t.chipShape)
                                .border(1.dp, t.border, t.chipShape)
                                .padding(horizontal = 10.dp, vertical = 9.dp),
                        ) {
                            BasicTextField(
                                value = nameDraft,
                                onValueChange = { nameDraft = it },
                                singleLine = true,
                                textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = t.text),
                                cursorBrush = SolidColor(t.accent),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        TacticalButton("SAVE", tone = TacticalTone.PRIMARY, onClick = { onSetDeviceName(nameDraft) })
                    }

                    Text("HTTP PORT (DEFAULT 8443)", fontFamily = FontFamily.Monospace, fontSize = 9.sp, color = t.textDim)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .background(t.bgInset, t.chipShape)
                                .border(1.dp, t.border, t.chipShape)
                                .padding(horizontal = 10.dp, vertical = 9.dp),
                        ) {
                            BasicTextField(
                                value = portDraft,
                                onValueChange = { portDraft = it.filter(Char::isDigit).take(5) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = t.text),
                                cursorBrush = SolidColor(t.accent),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        TacticalButton("APPLY", onClick = { onSetPort(portDraft) })
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f).padding(end = 10.dp)) {
                            Text("Auto-approve paired links", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = t.text)
                            Text("Off by default. Skip the 4-digit Approve tap when someone opens your QR link.", fontSize = 11.sp, color = t.textMuted)
                        }
                        Switch(checked = prefs.autoApproveSameDevice, onCheckedChange = onSetAutoApprove)
                    }
                }
            }
        }

        item(key = "appearance") {
            TacticalCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("APPEARANCE", fontFamily = FontFamily.Monospace, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, color = t.textDim)
                    Text("COLOR THEME", fontFamily = FontFamily.Monospace, fontSize = 9.sp, color = t.textDim)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        TacticalTheme.entries.forEach { theme ->
                            TacticalChip(
                                label = theme.shortLabel,
                                selected = prefs.tacticalTheme == theme,
                                onClick = { onSetTheme(theme) },
                            )
                        }
                    }

                    Text("CORNER STYLE", fontFamily = FontFamily.Monospace, fontSize = 9.sp, color = t.textDim)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CornerStyle.entries.forEach { style ->
                            TacticalChip(
                                label = style.label,
                                selected = prefs.cornerStyle == style,
                                onClick = { onSetCorner(style) },
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Semantic status colors", fontSize = 13.sp, color = t.text)
                        Switch(checked = prefs.semanticSignals, onCheckedChange = onSetSemantic)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Subtle scanlines", fontSize = 13.sp, color = t.text)
                        Switch(checked = prefs.scanlines, onCheckedChange = onSetScanlines)
                    }
                }
            }
        }

        item(key = "about") {
            TacticalCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("ABOUT KARVO", fontFamily = FontFamily.Monospace, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, color = t.textDim)
                    Text("Karvo v0.1.0 · Local file transfer for Windows, iPhone, and Android.", fontSize = 12.5.sp, color = t.text)
                    TacticalButton("ABOUT & PERMISSIONS", onClick = { showAbout = true }, modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }

    if (showAbout) {
        AlertDialog(
            onDismissRequest = { showAbout = false },
            containerColor = t.bgSurface,
            titleContentColor = t.text,
            textContentColor = t.textMuted,
            shape = t.cardShape,
            title = {
                Text("ABOUT & PERMISSIONS", fontFamily = FontFamily.Monospace, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            },
            text = {
                Text(
                    "Karvo v0.1.0 · Yorhal Ecosystem\n" +
                        "Package: io.github.pandyasmit.yorhal.karvo\n\n" +
                        "• Local-only HTTP/1.1 streaming server (256 KB buffers, 512 KB TCP buffers, HTTP 206 resume).\n" +
                        "• Pairing secret stays in the URL fragment (/#pair=...) and uses HttpOnly SameSite=Strict session cookies with explicit Android approval.\n" +
                        "• Storage Access Framework only — no broad storage permissions.\n" +
                        "• Note: Local HTTP is unencrypted at the app layer; use trusted home Wi-Fi or WPA2/WPA3 Hotspot.\n\n" +
                        "Permissions:\n" +
                        "• INTERNET / Wi-Fi / Nearby Wi-Fi (neverForLocation): local server & Hotspot.\n" +
                        "• WAKE_LOCK & FOREGROUND_SERVICE_DATA_SYNC: keeps transfers fast while screen is off.\n" +
                        "• POST_NOTIFICATIONS: ongoing server status & Stop button.\n" +
                        "• Location (Android 8–12 only): required by OS for Local-Only Hotspot.",
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                )
            },
            confirmButton = {
                TacticalButton("CLOSE", tone = TacticalTone.PRIMARY, onClick = { showAbout = false })
            },
        )
    }
}
