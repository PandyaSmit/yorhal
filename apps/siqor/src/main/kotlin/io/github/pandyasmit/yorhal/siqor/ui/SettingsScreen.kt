package io.github.pandyasmit.yorhal.siqor.ui

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Share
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.pandyasmit.yorhal.core.design.components.TacticalButton
import io.github.pandyasmit.yorhal.core.design.components.TacticalCard
import io.github.pandyasmit.yorhal.core.design.components.TacticalChip
import io.github.pandyasmit.yorhal.core.design.components.TacticalSectionHeader
import io.github.pandyasmit.yorhal.core.design.components.TacticalSwitch
import io.github.pandyasmit.yorhal.core.design.components.TacticalTone
import io.github.pandyasmit.yorhal.core.design.theme.CornerStyle
import io.github.pandyasmit.yorhal.core.design.theme.LocalYorhalTactical
import io.github.pandyasmit.yorhal.core.design.theme.TacticalTheme
import io.github.pandyasmit.yorhal.siqor.model.SiqorPrefs

@Composable
fun SettingsScreen(
    prefs: SiqorPrefs,
    onUpdatePrefs: ((SiqorPrefs) -> SiqorPrefs) -> Unit,
    onExportReport: () -> String,
    onClearHistory: () -> Unit,
    onToast: (String) -> Unit,
) {
    val t = LocalYorhalTactical.current
    val context = LocalContext.current
    var showAbout by remember { mutableStateOf(false) }
    var showNotes by remember { mutableStateOf(false) }

    val reportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(onExportReport().toByteArray(Charsets.UTF_8))
                }
            }.onSuccess { onToast("Diagnostics report saved.") }
                .onFailure { onToast("Could not save report.") }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Shared Yorhal Tactical UI v2 Theme Picker (4x2 grid)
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
                                    .clickable { onUpdatePrefs { it.copy(tacticalTheme = theme) } }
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
                        onClick = { onUpdatePrefs { it.copy(cornerStyle = style) } },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            ToggleRow(
                title = "Status highlight colors",
                subtitle = "Color signal warnings green/amber/red",
                checked = prefs.semanticSignals,
                onCheckedChange = { v -> onUpdatePrefs { it.copy(semanticSignals = v) } },
            )
            ToggleRow(
                title = "Subtle scanlines",
                subtitle = "Dark themes only",
                checked = prefs.scanlines,
                enabled = prefs.tacticalTheme.isDark,
                onCheckedChange = { v -> onUpdatePrefs { it.copy(scanlines = v) } },
            )
        }

        // Hotspot Watchdog Alert Thresholds
        TacticalSectionHeader("Hotspot Alerts")
        TacticalCard {
            ToggleRow(
                title = "Watchdog alert notifications",
                subtitle = "Cap, low battery, heat, and idle warnings",
                checked = prefs.alertsEnabled,
                onCheckedChange = { v -> onUpdatePrefs { it.copy(alertsEnabled = v) } },
            )
            Spacer(Modifier.height(6.dp))
            OptionRow("DATA CAP", listOf(512 to "512M", 1024 to "1G", 2048 to "2G", 5120 to "5G"), prefs.dataCapMb) { v ->
                onUpdatePrefs { it.copy(dataCapMb = v) }
            }
            Spacer(Modifier.height(6.dp))
            OptionRow("LOW BATTERY", listOf(10 to "10%", 20 to "20%", 30 to "30%", 40 to "40%"), prefs.lowBatteryAlertPct) { v ->
                onUpdatePrefs { it.copy(lowBatteryAlertPct = v) }
            }
            Spacer(Modifier.height(6.dp))
            OptionRow("HIGH TEMP", listOf(38 to "38°C", 40 to "40°C", 42 to "42°C", 45 to "45°C"), prefs.highTempAlertC) { v ->
                onUpdatePrefs { it.copy(highTempAlertC = v) }
            }
            Spacer(Modifier.height(6.dp))
            OptionRow("IDLE ALERT", listOf(0 to "OFF", 5 to "5M", 15 to "15M", 30 to "30M"), prefs.idleAlertMinutes) { v ->
                onUpdatePrefs { it.copy(idleAlertMinutes = v) }
            }
        }

        // Telemetry Poll Rate
        TacticalSectionHeader("Live Refresh")
        TacticalCard {
            OptionRow("POLL INTERVAL", listOf(2 to "2S", 5 to "5S", 10 to "10S", 20 to "20S"), prefs.autoPollSeconds) { v ->
                onUpdatePrefs { it.copy(autoPollSeconds = v) }
            }
        }

        // System Shortcuts
        TacticalSectionHeader("Android Shortcuts")
        TacticalCard {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TacticalButton("Wi-Fi Panel", onClick = { SystemShortcuts.openWifiPanel(context) }, modifier = Modifier.weight(1f))
                    TacticalButton("Wi-Fi Settings", onClick = { SystemShortcuts.openWifiSettings(context) }, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TacticalButton("Tethering", onClick = { SystemShortcuts.openTetheringSettings(context) }, modifier = Modifier.weight(1f))
                    TacticalButton("Dev Options", onClick = { SystemShortcuts.openDeveloperOptions(context) }, modifier = Modifier.weight(1f))
                }
            }
        }

        // Diagnostics Report, Data & About
        TacticalSectionHeader("Data & Info")
        TacticalCard {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TacticalButton(
                        text = "Export Report",
                        leadingIcon = Icons.Outlined.Download,
                        onClick = { reportLauncher.launch("siqor-diagnostics.txt") },
                        modifier = Modifier.weight(1f),
                    )
                    TacticalButton(
                        text = "Share",
                        leadingIcon = Icons.Outlined.Share,
                        onClick = {
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "Siqor Diagnostics Report")
                                putExtra(Intent.EXTRA_TEXT, onExportReport())
                            }
                            runCatching { context.startActivity(Intent.createChooser(send, "Share diagnostics report")) }
                        },
                        modifier = Modifier.weight(0.65f),
                    )
                }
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
                    text = "Clear Hotspot Session History",
                    tone = TacticalTone.ERR,
                    onClick = onClearHistory,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        Spacer(Modifier.height(12.dp))
    }

    if (showAbout) {
        AboutPermissionsDialog(onDismiss = { showAbout = false })
    }
    if (showNotes) {
        ReleaseNotesDialog(onDismiss = { showNotes = false })
    }
}

@Composable
private fun ReleaseNotesDialog(onDismiss: () -> Unit) {
    val t = LocalYorhalTactical.current
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        TacticalCard(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            borderColor = t.accentBorder,
            contentPadding = 16.dp,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("WHAT'S NEW · SIQOR", fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = t.accent)
                Text("v0.3.0 — Phase 3", style = MaterialTheme.typography.titleMedium, color = t.text)
                Text(
                    "• Speed Test kept handy: 1-tap header icon, HOME card with live Mbps, and default tab inside NET.\n" +
                        "• Traceroute hops inside NET → PING.\n" +
                        "• BSSID Roaming Log & manual Channel Snapshots inside SCAN.\n" +
                        "• Hotspot session tags (Office/Travel/Backup/Gaming) with peak temp & min battery tracking.\n" +
                        "• Compact Tactical home-screen widget with 1-tap SPEED button.\n" +
                        "• Exportable plain-text Diagnostics Report.",
                    fontSize = 11.5.sp,
                    color = t.textMuted,
                    lineHeight = 16.sp,
                )
                Text("v0.2.0 — Phase 2", style = MaterialTheme.typography.titleMedium, color = t.text)
                Text(
                    "• NET tab: LAN scanner + TCP port probe, Ping/Jitter sparkline, HTTPS Speed Test, raw UDP DNS lookup, and Wake-on-LAN.\n" +
                        "• Live hotspot Tx/Rx throughput sparkline.",
                    fontSize = 11.5.sp,
                    color = t.textMuted,
                    lineHeight = 16.sp,
                )
                Text("v0.1.0 — Phase 1", style = MaterialTheme.typography.titleMedium, color = t.text)
                Text(
                    "• Wi-Fi Health Score, 2.4/5/6 GHz overlap graph, best-channel recommender, IE decoder, 150+ OUI vendor lookup, QR encoder, and Hotspot Watchdog + Local-Only Hotspot.",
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
private fun ToggleRow(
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
private fun OptionRow(
    label: String,
    options: List<Pair<Int, String>>,
    selected: Int,
    onSelect: (Int) -> Unit,
) {
    val t = LocalYorhalTactical.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, fontFamily = FontFamily.Monospace, fontSize = 9.5.sp, color = t.textDim)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            options.forEach { (value, text) ->
                TacticalChip(
                    label = text,
                    selected = selected == value,
                    onClick = { onSelect(value) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}
