package io.github.pandyasmit.yorhal.siqor.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.pandyasmit.yorhal.core.design.components.TacticalBadge
import io.github.pandyasmit.yorhal.core.design.components.TacticalButton
import io.github.pandyasmit.yorhal.core.design.components.TacticalCard
import io.github.pandyasmit.yorhal.core.design.components.TacticalChip
import io.github.pandyasmit.yorhal.core.design.components.TacticalSectionHeader
import io.github.pandyasmit.yorhal.core.design.components.TacticalSegmentBar
import io.github.pandyasmit.yorhal.core.design.components.TacticalTone
import io.github.pandyasmit.yorhal.core.design.theme.LocalYorhalTactical
import io.github.pandyasmit.yorhal.core.design.theme.tabularMono
import io.github.pandyasmit.yorhal.siqor.domain.QrCodeEncoder
import io.github.pandyasmit.yorhal.siqor.model.HOTSPOT_SESSION_TAGS
import io.github.pandyasmit.yorhal.siqor.model.SecurityType
import io.github.pandyasmit.yorhal.siqor.service.formatBytes
import io.github.pandyasmit.yorhal.siqor.service.formatDuration
import io.github.pandyasmit.yorhal.siqor.service.formatRate
import io.github.pandyasmit.yorhal.siqor.state.SiqorUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HotspotScreen(
    state: SiqorUiState,
    onSelectTag: (String) -> Unit,
    onStartWatchdog: () -> Unit,
    onStopWatchdog: () -> Unit,
    onStartLocalHotspot: () -> Unit,
    onStopLocalHotspot: () -> Unit,
    onProbeClients: () -> Unit,
    onSaveCredentials: (String, String, SecurityType) -> Unit,
    onRevealPassword: () -> String,
    onHidePassword: () -> Unit,
    onClearCredentials: () -> Unit,
    onExportCsv: () -> String,
    onClearSessions: () -> Unit,
    onSaveDeviceLabel: (String, String, String, io.github.pandyasmit.yorhal.siqor.model.DeviceTrust) -> Unit,
    onDeleteDeviceLabel: (String) -> Unit,
    onToast: (String) -> Unit,
) {
    val t = LocalYorhalTactical.current
    val context = LocalContext.current
    val hs = state.hotspot
    val lo = state.localHotspot

    var editCreds by remember { mutableStateOf(false) }
    var credSsid by remember(state.savedProfile.ssid) { mutableStateOf(state.savedProfile.ssid) }
    var credPass by remember { mutableStateOf("") }
    var credSec by remember(state.savedProfile.security) { mutableStateOf(state.savedProfile.security) }
    var showSavedQr by remember { mutableStateOf(false) }
    var showLocalPass by remember { mutableStateOf(false) }
    var selectedClient by remember { mutableStateOf<io.github.pandyasmit.yorhal.siqor.model.HotspotClient?>(null) }

    val csvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(onExportCsv().toByteArray(Charsets.UTF_8))
                }
            }.onSuccess { onToast("Session history exported as CSV.") }
                .onFailure { onToast("Could not write CSV file.") }
        }
    }

    val totalSessionBytes = hs.txBytesSession + hs.rxBytesSession
    val capBytes = state.prefs.dataCapMb.toLong() * 1024L * 1024L
    val capProgress = if (capBytes > 0L) ((totalSessionBytes.toDouble() / capBytes.toDouble()) * 15.0).toInt().coerceIn(0, 15) else 0
    val capTone = when {
        capProgress >= 14 -> TacticalTone.ERR
        capProgress >= 11 -> TacticalTone.WARN
        else -> TacticalTone.OK
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // MODE A: System Internet Hotspot Monitor & Watchdog
        TacticalSectionHeader("Mode A · System Hotspot", if (hs.isActive) "LIVE" else "STANDBY")
        TacticalCard(borderColor = if (hs.isActive || state.watchdogRunning) t.ok else t.border) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (hs.isActive) "Internet Hotspot Active" else "System Hotspot Standby",
                        style = MaterialTheme.typography.titleMedium,
                        color = t.text,
                    )
                    Text(
                        text = if (hs.subnetCidr.isNotBlank()) "${hs.interfaceName} · ${hs.subnetCidr}" else "Tap Tethering to turn on your phone's hotspot",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        color = t.textDim,
                    )
                }
                TacticalBadge(
                    text = if (state.watchdogRunning) "WATCHING" else if (hs.isActive) "ACTIVE" else "OFF",
                    tone = if (hs.isActive || state.watchdogRunning) TacticalTone.OK else TacticalTone.DEFAULT,
                )
            }

            if (hs.alertActive.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                TacticalBadge(hs.alertActive, TacticalTone.WARN)
            }

            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                HOTSPOT_SESSION_TAGS.forEach { tag ->
                    TacticalChip(
                        label = tag,
                        selected = state.selectedHotspotTag == tag,
                        onClick = { onSelectTag(tag) },
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TacticalButton(
                    text = "Tethering",
                    leadingIcon = Icons.Outlined.Settings,
                    onClick = { SystemShortcuts.openTetheringSettings(context) },
                    modifier = Modifier.weight(1f),
                )
                TacticalButton(
                    text = if (state.watchdogRunning) "Stop Watchdog" else "Start Watchdog",
                    leadingIcon = if (state.watchdogRunning) Icons.Outlined.Stop else Icons.Outlined.PlayArrow,
                    tone = if (state.watchdogRunning) TacticalTone.ERR else TacticalTone.PRIMARY,
                    onClick = { if (state.watchdogRunning) onStopWatchdog() else onStartWatchdog() },
                    modifier = Modifier.weight(1.2f),
                )
            }

            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatCell("UPTIME", if (state.watchdogRunning) formatDuration(hs.uptimeSeconds) else "00:00", Modifier.weight(1f))
                StatCell("SESSION", formatBytes(totalSessionBytes), Modifier.weight(1f))
                StatCell("BATTERY", if (hs.batteryPct >= 0) "${hs.batteryPct}%${if (hs.isCharging) "+" else ""}" else "—", Modifier.weight(1f))
                StatCell("TEMP", if (hs.tempCelsius > 0f) "${"%.1f".format(hs.tempCelsius)}°" else "—", Modifier.weight(1f))
            }
            if (state.watchdogRunning) {
                Spacer(Modifier.height(8.dp))
                KeyValueRow("Live Rate", "↑ ${formatRate(hs.txRateBps)}   ↓ ${formatRate(hs.rxRateBps)}")
                KeyValueRow("Session Cap", "${formatBytes(totalSessionBytes)} / ${state.prefs.dataCapMb} MB")
                Spacer(Modifier.height(4.dp))
                TacticalSegmentBar(activeCount = capProgress, tone = capTone)
                if (state.hotspotRateHistory.size >= 2) {
                    Spacer(Modifier.height(8.dp))
                    HotspotThroughputSparkline(state.hotspotRateHistory)
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Note: TrafficStats counts total device bytes while the watchdog runs. Alerts trigger at 75/90/100% cap, low battery, high temp, or idle.",
                fontSize = 10.5.sp,
                color = t.textDim,
                lineHeight = 14.sp,
            )
        }

        // Saved Hotspot Credentials + QR
        TacticalSectionHeader("Saved Hotspot QR", "KEYSTORE ENCRYPTED")
        TacticalCard {
            if (!editCreds) {
                if (state.savedProfile.ssid.isBlank()) {
                    Text(
                        "Save your system hotspot name & password once (encrypted locally with Android Keystore) for instant QR sharing.",
                        fontSize = 12.sp,
                        color = t.textMuted,
                        lineHeight = 16.sp,
                    )
                    Spacer(Modifier.height(8.dp))
                    TacticalButton("Save Hotspot Profile", onClick = { editCreds = true }, tone = TacticalTone.PRIMARY, modifier = Modifier.fillMaxWidth())
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(state.savedProfile.ssid, style = MaterialTheme.typography.titleMedium, color = t.text)
                            Text(
                                text = "${state.savedProfile.security.label} · ${if (state.savedProfile.hasPassword) "Password stored" else "Open"}",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                color = t.textDim,
                            )
                        }
                        Icon(
                            Icons.Outlined.DeleteOutline,
                            contentDescription = "Clear profile",
                            tint = t.textDim,
                            modifier = Modifier.size(19.dp).clickable { onClearCredentials() },
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TacticalButton(
                            text = if (showSavedQr) "Hide QR" else "Show QR",
                            leadingIcon = Icons.Outlined.QrCode2,
                            tone = TacticalTone.PRIMARY,
                            onClick = {
                                if (!showSavedQr) {
                                    onRevealPassword()
                                    showSavedQr = true
                                } else {
                                    onHidePassword()
                                    showSavedQr = false
                                }
                            },
                            modifier = Modifier.weight(1f),
                        )
                        TacticalButton(
                            text = "Copy Pass",
                            leadingIcon = Icons.Outlined.ContentCopy,
                            enabled = state.savedProfile.hasPassword,
                            onClick = {
                                val p = onRevealPassword()
                                if (p.isNotEmpty()) {
                                    SystemShortcuts.copySensitive(context, "Hotspot Password", p)
                                    onToast("Hotspot password copied (sensitive).")
                                }
                            },
                            modifier = Modifier.weight(1f),
                        )
                        TacticalButton(
                            text = "Edit",
                            onClick = { editCreds = true },
                            modifier = Modifier.weight(0.6f),
                        )
                    }
                    if (showSavedQr) {
                        val payload = QrCodeEncoder.buildWifiPayload(
                            ssid = state.savedProfile.ssid,
                            password = state.revealedHotspotPassword,
                            security = state.savedProfile.security,
                        )
                        Spacer(Modifier.height(10.dp))
                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            QrMatrixView(payload, modifier = Modifier.size(180.dp))
                        }
                    }
                }
            } else {
                OutlinedTextField(
                    value = credSsid,
                    onValueChange = { credSsid = it },
                    label = { Text("Hotspot Name (SSID)", fontSize = 12.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(SecurityType.WPA2, SecurityType.WPA3, SecurityType.OPEN).forEach { sec ->
                        TacticalBadge(
                            sec.label,
                            tone = if (credSec == sec) TacticalTone.PRIMARY else TacticalTone.DEFAULT,
                            modifier = Modifier.clickable { credSec = sec },
                        )
                    }
                }
                if (credSec != SecurityType.OPEN) {
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = credPass,
                        onValueChange = { credPass = it },
                        label = { Text("Password", fontSize = 12.sp) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TacticalButton("Cancel", onClick = { editCreds = false }, modifier = Modifier.weight(1f))
                    TacticalButton(
                        "Save",
                        tone = TacticalTone.PRIMARY,
                        onClick = {
                            onSaveCredentials(credSsid, credPass, credSec)
                            credPass = ""
                            editCreds = false
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // Best-effort Connected Clients
        TacticalSectionHeader("Connected Devices", "BEST EFFORT")
        TacticalCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("${state.clients.size} responder(s) found", style = MaterialTheme.typography.titleMedium, color = t.text)
                TacticalButton(
                    text = if (state.isProbingClients) "Probing..." else "Probe LAN",
                    leadingIcon = Icons.Outlined.Radar,
                    enabled = !state.isProbingClients && hs.isActive,
                    onClick = onProbeClients,
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Android 10+ hides the ARP table from non-root apps, so Siqor discovers active clients via ping, common ports, and mDNS. Silent devices may not appear.",
                fontSize = 10.5.sp,
                color = t.textDim,
                lineHeight = 14.sp,
            )
            if (state.clients.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    state.clients.forEach { c ->
                        val saved = state.savedDeviceLabels.firstOrNull { it.key == "hotspot|${c.ip}" }
                        val displayName = saved?.nickname?.ifBlank { c.hostName } ?: c.hostName
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedClient = c }
                                .padding(vertical = 3.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(displayName, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = t.text)
                                    when (saved?.trust) {
                                        io.github.pandyasmit.yorhal.siqor.model.DeviceTrust.TRUSTED -> TacticalBadge("TRUSTED", TacticalTone.OK)
                                        io.github.pandyasmit.yorhal.siqor.model.DeviceTrust.WATCH -> TacticalBadge("WATCH", TacticalTone.ERR)
                                        else -> TacticalBadge("NEW", TacticalTone.WARN)
                                    }
                                }
                                Text(
                                    text = buildString {
                                        append(c.ip)
                                        if (c.serviceHint.isNotBlank()) append(" · ${c.serviceHint}")
                                    },
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.sp,
                                    color = t.textDim,
                                )
                            }
                            if (c.latencyMs != null) TacticalBadge("${c.latencyMs}ms", TacticalTone.INFO)
                        }
                    }
                }
            }
        }

        // MODE B: Local-Only Offline Hotspot
        TacticalSectionHeader("Mode B · Local-Only Hotspot", "NO INTERNET")
        TacticalCard(borderColor = if (lo.isRunning) t.accentBorder else t.border) {
            Text(
                text = if (lo.isRunning) "Offline Hotspot Running" else "1-Tap Local LAN Hotspot",
                style = MaterialTheme.typography.titleMedium,
                color = t.text,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Starts a genuine native Android offline Wi-Fi network for local testing, LAN transfers, or connecting nearby devices — no root required.",
                fontSize = 11.5.sp,
                color = t.textMuted,
                lineHeight = 15.sp,
            )
            if (lo.error.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(lo.error, fontSize = 11.sp, color = t.err)
            }
            Spacer(Modifier.height(10.dp))
            TacticalButton(
                text = when {
                    lo.isStarting -> "Starting..."
                    lo.isRunning -> "Stop Offline Hotspot"
                    else -> "Start Offline Hotspot"
                },
                leadingIcon = if (lo.isRunning) Icons.Outlined.Stop else Icons.Outlined.PlayArrow,
                tone = if (lo.isRunning) TacticalTone.ERR else TacticalTone.PRIMARY,
                enabled = !lo.isStarting,
                onClick = { if (lo.isRunning) onStopLocalHotspot() else onStartLocalHotspot() },
                modifier = Modifier.fillMaxWidth(),
            )
            if (lo.isRunning && lo.ssid.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                KeyValueRow("SSID", lo.ssid)
                KeyValueRow("Band", lo.bandLabel.ifBlank { "2.4 GHz" })
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("PASSWORD", fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = t.textDim)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = if (showLocalPass) lo.passphrase else "•".repeat(lo.passphrase.length.coerceIn(6, 12)),
                            style = MaterialTheme.typography.bodyMedium.tabularMono(),
                            color = t.text,
                        )
                        Icon(
                            if (showLocalPass) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = "Toggle password",
                            tint = t.textMuted,
                            modifier = Modifier.size(16.dp).clickable { showLocalPass = !showLocalPass },
                        )
                        Icon(
                            Icons.Outlined.ContentCopy,
                            contentDescription = "Copy password",
                            tint = t.accent,
                            modifier = Modifier.size(16.dp).clickable {
                                SystemShortcuts.copySensitive(context, "Offline Hotspot Password", lo.passphrase)
                                onToast("Passphrase copied (sensitive).")
                            },
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    QrMatrixView(
                        payload = QrCodeEncoder.buildWifiPayload(lo.ssid, lo.passphrase, SecurityType.WPA2),
                        modifier = Modifier.size(176.dp),
                    )
                }
            }
        }

        // Session History
        TacticalSectionHeader("Session History", "${state.sessions.size} SAVED")
        TacticalCard {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TacticalButton(
                    text = "Export CSV",
                    leadingIcon = Icons.Outlined.Download,
                    enabled = state.sessions.isNotEmpty(),
                    onClick = { csvLauncher.launch("siqor-hotspot-sessions.csv") },
                    modifier = Modifier.weight(1f),
                )
                TacticalButton(
                    text = "Clear",
                    leadingIcon = Icons.Outlined.DeleteOutline,
                    tone = TacticalTone.ERR,
                    enabled = state.sessions.isNotEmpty(),
                    onClick = onClearSessions,
                    modifier = Modifier.weight(0.7f),
                )
            }
            Spacer(Modifier.height(8.dp))
            if (state.sessions.isEmpty()) {
                Text("No watchdog sessions logged yet.", fontSize = 12.sp, color = t.textDim)
            } else {
                val df = remember { SimpleDateFormat("MMM dd HH:mm", Locale.US) }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    state.sessions.take(10).forEach { s ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${df.format(Date(s.startedAtMs))} · ${s.tag}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = t.text)
                                Text(
                                    buildString {
                                        append("${formatDuration(s.durationSeconds)} · ${s.interfaceName} · peak ${formatRate(s.peakRateBps)}")
                                        if (s.peakTempCelsius > 0f) append(" · ${"%.1f".format(s.peakTempCelsius)}°C")
                                        if (s.minBatteryPct in 0..100) append(" · min ${s.minBatteryPct}%")
                                    },
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.sp,
                                    color = t.textDim,
                                )
                            }
                            TacticalBadge(formatBytes(s.txBytes + s.rxBytes), TacticalTone.DEFAULT)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }

    selectedClient?.let { client ->
        val existing = state.savedDeviceLabels.firstOrNull { it.key == "hotspot|${client.ip}" }
        DeviceManageDialog(
            ip = client.ip,
            detectedName = client.hostName,
            scope = "hotspot",
            existingLabel = existing,
            isHotspotMode = true,
            gatewayIp = "",
            serviceHint = client.serviceHint,
            latencyMs = client.latencyMs,
            onSaveLabel = onSaveDeviceLabel,
            onDeleteLabel = onDeleteDeviceLabel,
            onDismiss = { selectedClient = null },
            onToast = onToast,
        )
    }
}

@Composable
private fun StatCell(label: String, value: String, modifier: Modifier = Modifier) {
    val t = LocalYorhalTactical.current
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, fontFamily = FontFamily.Monospace, fontSize = 9.sp, color = t.textDim)
        Text(
            value,
            style = MaterialTheme.typography.titleMedium.tabularMono(),
            fontSize = 13.sp,
            color = t.text,
            maxLines = 1,
        )
    }
}

@Composable
private fun HotspotThroughputSparkline(samples: List<io.github.pandyasmit.yorhal.siqor.model.HotspotRateSample>) {
    val t = LocalYorhalTactical.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(58.dp)
            .background(t.bgInset, t.chipShape)
            .border(1.dp, t.border, t.chipShape)
            .padding(4.dp),
    ) {
        androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
            val peak = samples.maxOf { maxOf(it.txBps, it.rxBps) }.coerceAtLeast(10_240L).toFloat()
            val step = size.width / (samples.size - 1).coerceAtLeast(1)
            val rxPath = androidx.compose.ui.graphics.Path()
            val txPath = androidx.compose.ui.graphics.Path()
            samples.forEachIndexed { idx, s ->
                val x = idx * step
                val rxY = size.height - ((s.rxBps / peak).coerceIn(0f, 1f) * (size.height - 4.dp.toPx())) - 2.dp.toPx()
                val txY = size.height - ((s.txBps / peak).coerceIn(0f, 1f) * (size.height - 4.dp.toPx())) - 2.dp.toPx()
                if (idx == 0) {
                    rxPath.moveTo(x, rxY)
                    txPath.moveTo(x, txY)
                } else {
                    rxPath.lineTo(x, rxY)
                    txPath.lineTo(x, txY)
                }
            }
            drawPath(rxPath, t.info, style = androidx.compose.ui.graphics.drawscope.Stroke(1.8.dp.toPx()))
            drawPath(txPath, t.ok, style = androidx.compose.ui.graphics.drawscope.Stroke(1.8.dp.toPx()))
        }
    }
}
