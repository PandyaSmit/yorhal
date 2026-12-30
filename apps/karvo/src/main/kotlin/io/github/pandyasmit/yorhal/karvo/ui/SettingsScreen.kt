package io.github.pandyasmit.yorhal.karvo.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import io.github.pandyasmit.yorhal.core.design.components.TacticalBadge
import io.github.pandyasmit.yorhal.core.design.components.TacticalButton
import io.github.pandyasmit.yorhal.core.design.components.TacticalCard
import io.github.pandyasmit.yorhal.core.design.components.TacticalChip
import io.github.pandyasmit.yorhal.core.design.components.TacticalSectionHeader
import io.github.pandyasmit.yorhal.core.design.components.TacticalSwitch
import io.github.pandyasmit.yorhal.core.design.components.TacticalTone
import io.github.pandyasmit.yorhal.core.design.theme.CornerStyle
import io.github.pandyasmit.yorhal.core.design.theme.LocalYorhalTactical
import io.github.pandyasmit.yorhal.core.design.theme.TacticalTheme
import io.github.pandyasmit.yorhal.karvo.model.KarvoPrefs

@Composable
fun SettingsScreen(
    prefs: KarvoPrefs,
    permCheckTick: Int,
    onRequestPermissions: () -> Unit,
    onSetDeviceName: (String) -> Unit,
    onSetPort: (String) -> Unit,
    onSetAutoApprove: (Boolean) -> Unit,
    onSetTheme: (TacticalTheme) -> Unit,
    onSetCorner: (CornerStyle) -> Unit,
    onSetSemantic: (Boolean) -> Unit,
    onSetScanlines: (Boolean) -> Unit,
    onClearHistory: () -> Unit,
) {
    val t = LocalYorhalTactical.current
    val context = LocalContext.current
    var nameDraft by remember(prefs.deviceName) { mutableStateOf(prefs.deviceName) }
    var portDraft by remember(prefs.port) { mutableStateOf(prefs.port.toString()) }
    var showAbout by remember { mutableStateOf(false) }
    var showNotes by remember { mutableStateOf(false) }

    val hasHotspotPerm = remember(permCheckTick) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.NEARBY_WIFI_DEVICES) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        }
    }
    val hasNotifPerm = remember(permCheckTick) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    val openAppSettings = {
        runCatching {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
            }
            context.startActivity(intent)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Shared Yorhal Tactical UI v2 Theme Picker (4x2 swatch grid matching Qylak & Siqor)
        TacticalSectionHeader("Appearance", prefs.tacticalTheme.shortLabel)
        TacticalCard {
            val rows = TacticalTheme.entries.chunked(4)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                rows.forEach { row ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        row.forEach { theme ->
                            val selected = prefs.tacticalTheme == theme
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(t.chipShape)
                                    .background(if (selected) t.accentSoft else t.bgInset, t.chipShape)
                                    .border(1.dp, if (selected) t.accent else t.border, t.chipShape)
                                    .clickable { onSetTheme(theme) }
                                    .padding(vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Box(
                                    Modifier
                                        .size(16.dp)
                                        .background(theme.swatch)
                                        .border(1.dp, t.borderStrong),
                                )
                                Text(
                                    theme.shortLabel,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) t.accent else t.textMuted,
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Text("CORNER STYLE", fontFamily = FontFamily.Monospace, fontSize = 9.5.sp, color = t.textDim)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CornerStyle.entries.forEach { style ->
                    TacticalChip(
                        label = style.label,
                        selected = prefs.cornerStyle == style,
                        onClick = { onSetCorner(style) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            KarvoToggleRow(
                title = "Status highlight colors",
                subtitle = "Color live/warning/error states green/amber/red",
                checked = prefs.semanticSignals,
                onCheckedChange = onSetSemantic,
            )
            KarvoToggleRow(
                title = "Subtle scanlines",
                subtitle = "Dark themes only",
                checked = prefs.scanlines,
                enabled = prefs.tacticalTheme.isDark,
                onCheckedChange = onSetScanlines,
            )
        }

        // Live Permissions Status Card (matching Siqor pattern)
        val allGranted = hasHotspotPerm && hasNotifPerm
        TacticalSectionHeader("Permissions", if (allGranted) "READY" else "ACTION NEEDED")
        TacticalCard(borderColor = if (allGranted) t.border else t.warnBorder) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PermissionStatusRow(
                    title = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) "Nearby Wi-Fi Devices" else "Location (Android 8–12)",
                    subtitle = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        "Required for Local-Only Hotspot (neverForLocation)."
                    } else {
                        "Required by Android 8–12 to start Local-Only Hotspot."
                    },
                    granted = hasHotspotPerm,
                )
                PermissionStatusRow(
                    title = "Notifications",
                    subtitle = "Shows ongoing server status & quick Stop button.",
                    granted = hasNotifPerm,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!allGranted) {
                        TacticalButton(
                            text = "Grant Access",
                            tone = TacticalTone.WARN,
                            onClick = onRequestPermissions,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    TacticalButton(
                        text = "App Settings",
                        onClick = { openAppSettings() },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // Server & Identity
        TacticalSectionHeader("Server & Identity")
        TacticalCard {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("DEVICE NAME", fontFamily = FontFamily.Monospace, fontSize = 9.5.sp, color = t.textDim)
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
                    TacticalButton("Save", tone = TacticalTone.PRIMARY, onClick = { onSetDeviceName(nameDraft) })
                }

                Text("HTTP PORT (DEFAULT 8443)", fontFamily = FontFamily.Monospace, fontSize = 9.5.sp, color = t.textDim)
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
                    TacticalButton("Apply", onClick = { onSetPort(portDraft) })
                }

                KarvoToggleRow(
                    title = "Auto-approve paired links",
                    subtitle = "Skip the 4-digit Approve tap when a device opens your QR link",
                    checked = prefs.autoApproveSameDevice,
                    onCheckedChange = onSetAutoApprove,
                )
            }
        }

        // Android Shortcuts (matching Siqor)
        TacticalSectionHeader("Android Shortcuts")
        TacticalCard {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TacticalButton(
                        text = "Wi-Fi Settings",
                        onClick = { runCatching { context.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS)) } },
                        modifier = Modifier.weight(1f),
                    )
                    TacticalButton(
                        text = "Tethering",
                        onClick = {
                            runCatching {
                                context.startActivity(Intent("android.settings.TETHER_SETTINGS"))
                            }.onFailure {
                                runCatching { context.startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS)) }
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // Data & Info (matching Siqor)
        TacticalSectionHeader("Data & Info")
        TacticalCard {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TacticalButton(
                        text = "About & Info",
                        leadingIcon = Icons.Outlined.Info,
                        tone = TacticalTone.PRIMARY,
                        onClick = { showAbout = true },
                        modifier = Modifier.weight(1f),
                    )
                    TacticalButton(
                        text = "What's New",
                        onClick = { showNotes = true },
                        modifier = Modifier.weight(0.85f),
                    )
                }
                TacticalButton(
                    text = "Clear Transfer History",
                    tone = TacticalTone.ERR,
                    onClick = onClearHistory,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        Spacer(Modifier.height(12.dp))
    }

    if (showAbout) {
        KarvoAboutDialog(onDismiss = { showAbout = false })
    }
    if (showNotes) {
        KarvoReleaseNotesDialog(onDismiss = { showNotes = false })
    }
}

@Composable
private fun PermissionStatusRow(
    title: String,
    subtitle: String,
    granted: Boolean,
) {
    val t = LocalYorhalTactical.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontSize = 13.sp, color = t.text)
            Text(subtitle, fontSize = 11.sp, color = t.textDim, lineHeight = 14.sp)
        }
        TacticalBadge(
            text = if (granted) "GRANTED" else "MISSING",
            tone = if (granted) TacticalTone.OK else TacticalTone.WARN,
        )
    }
}

@Composable
private fun KarvoToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
) {
    val t = LocalYorhalTactical.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontSize = 13.sp, color = t.text)
            Text(subtitle, fontSize = 11.sp, color = t.textDim)
        }
        TacticalSwitch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
    }
}

@Composable
private fun KarvoAboutDialog(onDismiss: () -> Unit) {
    val t = LocalYorhalTactical.current
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        TacticalCard(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            borderColor = t.accentBorder,
            contentPadding = 16.dp,
        ) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("ABOUT & PERMISSIONS", fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = t.accent)
                Text("Karvo v0.1.2 · Yorhal Ecosystem", style = MaterialTheme.typography.titleMedium, color = t.text)
                Text(
                    "Local-first cross-device file transfer between Android, Windows, and iPhone browsers. Zero cloud, zero accounts, zero analytics.",
                    fontSize = 12.sp,
                    color = t.textMuted,
                    lineHeight = 17.sp,
                )
                InfoRow("Package", "io.github.pandyasmit.yorhal.karvo")
                InfoRow("Server", "HTTP/1.1 · 256 KB stream · 512 KB TCP")
                InfoRow("Pairing", "URL fragment + 4-digit approve")
                InfoRow("Storage", "SAF only (no broad storage access)")
                InfoRow("Backup Policy", "Disabled (local device only)")
                Spacer(Modifier.height(4.dp))
                Text("WHY PERMISSIONS ARE NEEDED", fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = t.textDim, letterSpacing = 0.8.sp)
                Text(
                    "• INTERNET / Wi-Fi state: host the local transfer server on your Wi-Fi or Hotspot.\n" +
                        "• Nearby Wi-Fi Devices (neverForLocation) / Location (Android 8–12 only): required by Android to start Local-Only Hotspot.\n" +
                        "• WAKE_LOCK & Foreground Service (dataSync): keeps transfers fast while the screen turns off.\n" +
                        "• Notifications: ongoing server status with a quick Stop button.\n\n" +
                        "Note: Local HTTP is unencrypted at the app layer — use trusted home Wi-Fi or a WPA2/WPA3 Hotspot.",
                    fontSize = 11.5.sp,
                    color = t.textMuted,
                    lineHeight = 16.sp,
                )
                Spacer(Modifier.height(4.dp))
                TacticalButton("Close", tone = TacticalTone.PRIMARY, onClick = onDismiss, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun KarvoReleaseNotesDialog(onDismiss: () -> Unit) {
    val t = LocalYorhalTactical.current
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        TacticalCard(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            borderColor = t.accentBorder,
            contentPadding = 16.dp,
        ) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("WHAT'S NEW · KARVO", fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = t.accent)
                Text("v0.1.2 — Hotspot IP & Join QR Fix", style = MaterialTheme.typography.titleMedium, color = t.text)
                Text(
                    "• Fixed Hotspot mode keeping the old home Wi-Fi IP instead of switching to the new Hotspot AP IP.\n" +
                        "• Filtered out cellular/VPN/CGNAT interfaces (v4-rmnet, seth_lte, pdp, 100.64/10).\n" +
                        "• Faster 300ms AP IP detection, inline starting/error status, interface badge + warning when non-AP IP is selected, and Step 1 Wi-Fi Join QR.",
                    fontSize = 11.5.sp,
                    color = t.textMuted,
                    lineHeight = 16.sp,
                )
                Text("v0.1.1 — UI & Permissions Polish", style = MaterialTheme.typography.titleMedium, color = t.text)
                Text(
                    "• Aligned Settings tab with Qylak & Siqor (4×2 theme swatch grid, TacticalSwitch toggles, Android shortcuts, About & What's New dialogs).\n" +
                        "• Added live Permissions card with GRANTED/MISSING status, Grant Access, and App Settings buttons.\n" +
                        "• Redesigned Karvo launcher & notification icon to a unique dual-node relay emblem.",
                    fontSize = 11.5.sp,
                    color = t.textMuted,
                    lineHeight = 16.sp,
                )
                Text("v0.1.0 — Phase 1", style = MaterialTheme.typography.titleMedium, color = t.text)
                Text(
                    "• Embedded HTTP/1.1 streaming server (256 KB buffers, 512 KB TCP buffers, HTTP 206 resume), fragment pairing + 4-digit approve code, Wi-Fi & Hotspot modes, SAF storage, and transfer log.",
                    fontSize = 11.5.sp,
                    color = t.textMuted,
                    lineHeight = 16.sp,
                )
                Spacer(Modifier.height(4.dp))
                TacticalButton("Close", tone = TacticalTone.PRIMARY, onClick = onDismiss, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    val t = LocalYorhalTactical.current
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = t.textDim)
        Text(value, fontFamily = FontFamily.Monospace, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = t.text)
    }
}
