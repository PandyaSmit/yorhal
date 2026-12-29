package io.github.pandyasmit.yorhal.siqor.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.outlined.Router
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.pandyasmit.yorhal.core.design.components.TacticalBadge
import io.github.pandyasmit.yorhal.core.design.components.TacticalButton
import io.github.pandyasmit.yorhal.core.design.components.TacticalCard
import io.github.pandyasmit.yorhal.core.design.components.TacticalSectionHeader
import io.github.pandyasmit.yorhal.core.design.components.TacticalSegmentBar
import io.github.pandyasmit.yorhal.core.design.components.TacticalTone
import io.github.pandyasmit.yorhal.core.design.theme.LocalYorhalTactical
import io.github.pandyasmit.yorhal.core.design.theme.tabularMono
import io.github.pandyasmit.yorhal.siqor.domain.ChannelAnalyzer
import io.github.pandyasmit.yorhal.siqor.model.Severity
import io.github.pandyasmit.yorhal.siqor.model.SiqorTab
import io.github.pandyasmit.yorhal.siqor.service.formatBytes
import io.github.pandyasmit.yorhal.siqor.service.formatDuration
import io.github.pandyasmit.yorhal.siqor.state.SiqorUiState

@Composable
fun HomeScreen(
    state: SiqorUiState,
    onRequestPermissions: () -> Unit,
    onScanNow: () -> Unit,
    onOpenTab: (SiqorTab) -> Unit,
    onRunSpeedTest: () -> Unit,
    onOpenSpeedTab: () -> Unit,
    onPingGateway: (String) -> Unit,
    onSaveWifiCredential: (String, String, io.github.pandyasmit.yorhal.siqor.model.SecurityType) -> Unit,
    onDeleteWifiCredential: (String) -> Unit,
    onToggleTechDetails: (Boolean) -> Unit,
    onToast: (String) -> Unit,
) {
    val t = LocalYorhalTactical.current
    val context = LocalContext.current
    var showQr by remember { mutableStateOf(false) }
    var showFinder by remember { mutableStateOf(false) }
    var showScoreBreakdown by remember { mutableStateOf(false) }
    val link = state.connected
    val health = state.health
    val scoreTone = when {
        !link.isConnected -> TacticalTone.DEFAULT
        health.score >= 80 -> TacticalTone.OK
        health.score >= 55 -> TacticalTone.WARN
        else -> TacticalTone.ERR
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (!state.hasLocationPermission) {
            TacticalCard(borderColor = t.warnBorder, backgroundColor = t.warnSoft) {
                Text("LOCATION PERMISSION NEEDED", fontFamily = FontFamily.Monospace, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = t.warn)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Android requires Location access to show network names, scan nearby Wi-Fi channels, and start Local-Only Hotspot.",
                    fontSize = 12.sp,
                    color = t.text,
                    lineHeight = 16.sp,
                )
                Spacer(Modifier.height(8.dp))
                TacticalButton("Grant Access", onClick = onRequestPermissions, tone = TacticalTone.WARN, modifier = Modifier.fillMaxWidth())
            }
        } else if (!state.isLocationEnabled) {
            TacticalCard(borderColor = t.warnBorder, backgroundColor = t.warnSoft) {
                Text("TURN ON OS LOCATION", fontFamily = FontFamily.Monospace, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = t.warn)
                Spacer(Modifier.height(4.dp))
                Text("Permission is granted, but Android returns empty scan lists while Location is switched off.", fontSize = 12.sp, color = t.text)
                Spacer(Modifier.height(8.dp))
                TacticalButton("Open Location Settings", onClick = { SystemShortcuts.openLocationSettings(context) }, tone = TacticalTone.WARN, modifier = Modifier.fillMaxWidth())
            }
        }

        // Wi-Fi Health Hero Card (tap for score breakdown)
        TacticalCard(
            borderColor = if (link.isConnected) t.accentBorder else t.border,
            onClick = { showScoreBreakdown = true },
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                    Text("LINK HEALTH · TAP FOR INFO", fontFamily = FontFamily.Monospace, fontSize = 9.5.sp, letterSpacing = 0.9.sp, color = t.textDim)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = if (link.isConnected) link.ssid else "No Wi-Fi Link",
                        style = MaterialTheme.typography.headlineSmall,
                        color = t.text,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = health.summary,
                        fontSize = 12.sp,
                        color = t.textMuted,
                        lineHeight = 16.sp,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = if (link.isConnected) "${health.score}" else "—",
                        style = MaterialTheme.typography.displaySmall.tabularMono(),
                        color = if (link.isConnected) t.accent else t.textDim,
                    )
                    TacticalBadge(text = health.grade, tone = scoreTone)
                }
            }
            Spacer(Modifier.height(10.dp))
            TacticalSegmentBar(
                activeCount = if (link.isConnected) ((health.score * 15) / 100).coerceIn(1, 15) else 0,
                tone = scoreTone,
            )
            if (link.isConnected) {
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SignalBars(link.rssiDbm)
                        Text(
                            text = "${link.rssiDbm} dBm · ${ChannelAnalyzer.signalQualityLabel(link.rssiDbm)}",
                            style = MaterialTheme.typography.bodyMedium.tabularMono(),
                            color = t.text,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Text(
                        text = "${link.band.label} · CH ${link.channel}",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.5.sp,
                        color = t.accent,
                    )
                }
                Spacer(Modifier.height(6.dp))
                RssiSparkline(samples = state.rssiHistory)
            }
        }

        // Handy Speed Test Card (always 1 tap away)
        val latestSpeed = state.speedHistory.firstOrNull()
        TacticalCard(
            borderColor = if (state.isRunningSpeedTest) t.accentBorder else t.border,
            onClick = onOpenSpeedTab,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text("SPEED TEST", fontFamily = FontFamily.Monospace, fontSize = 9.5.sp, letterSpacing = 0.9.sp, color = t.textDim)
                    if (state.isRunningSpeedTest) {
                        Text(
                            "${state.speedStage} · ${"%.1f".format(state.speedLiveMbps)} Mbps",
                            style = MaterialTheme.typography.titleMedium.tabularMono(),
                            color = t.accent,
                        )
                    } else if (latestSpeed != null) {
                        Text(
                            "↓ ${"%.1f".format(latestSpeed.downloadMbps)}  ↑ ${"%.1f".format(latestSpeed.uploadMbps)} Mbps",
                            style = MaterialTheme.typography.titleMedium.tabularMono(),
                            color = t.text,
                        )
                        Text(
                            "Last: ${latestSpeed.latencyMs} ms · ${latestSpeed.networkLabel}",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            color = t.textDim,
                        )
                    } else {
                        Text("Check real throughput", style = MaterialTheme.typography.titleMedium, color = t.text)
                    }
                }
                TacticalButton(
                    text = if (state.isRunningSpeedTest) "Live" else "Run",
                    leadingIcon = Icons.Outlined.Speed,
                    tone = TacticalTone.PRIMARY,
                    onClick = if (state.isRunningSpeedTest) onOpenSpeedTab else onRunSpeedTest,
                )
            }
            if (state.isRunningSpeedTest) {
                Spacer(Modifier.height(6.dp))
                TacticalSegmentBar(activeCount = (state.speedProgress * 15).toInt().coerceIn(1, 15), tone = TacticalTone.PRIMARY)
            }
        }

        // Plain-English Tips
        if (health.tips.isNotEmpty()) {
            TacticalSectionHeader("Health Tips", "${health.tips.size} NOTE${if (health.tips.size == 1) "" else "S"}")
            TacticalCard {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    health.tips.forEach { tip ->
                        Text("• $tip", fontSize = 12.sp, color = t.textMuted, lineHeight = 16.sp)
                    }
                }
            }
        }

        // Quick Actions (2x2)
        TacticalSectionHeader("Quick Actions")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TacticalButton(
                text = "Scan Wi-Fi",
                leadingIcon = Icons.Outlined.Radar,
                tone = TacticalTone.PRIMARY,
                onClick = {
                    onOpenTab(SiqorTab.SCAN)
                    onScanNow()
                },
                modifier = Modifier.weight(1f),
            )
            TacticalButton(
                text = if (state.watchdogRunning) "Hotspot ON" else "Hotspot",
                leadingIcon = Icons.Outlined.Router,
                tone = if (state.watchdogRunning) TacticalTone.OK else TacticalTone.DEFAULT,
                onClick = { onOpenTab(SiqorTab.HOTSPOT) },
                modifier = Modifier.weight(1f),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TacticalButton(
                text = "Share QR",
                leadingIcon = Icons.Outlined.QrCode2,
                onClick = { showQr = true },
                modifier = Modifier.weight(1f),
            )
            TacticalButton(
                text = "Signal Finder",
                leadingIcon = Icons.Outlined.TrackChanges,
                onClick = { showFinder = true },
                modifier = Modifier.weight(1f),
            )
        }

        // Active Hotspot Watchdog Snapshot
        if (state.hotspot.isActive || state.watchdogRunning) {
            TacticalSectionHeader("Hotspot Live", if (state.watchdogRunning) "WATCHDOG" else "DETECTED")
            TacticalCard(
                borderColor = t.ok,
                onClick = { onOpenTab(SiqorTab.HOTSPOT) },
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(state.hotspot.sourceLabel, style = MaterialTheme.typography.titleMedium, color = t.text)
                    TacticalBadge(text = if (state.watchdogRunning) formatDuration(state.hotspot.uptimeSeconds) else "ACTIVE", tone = TacticalTone.OK)
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${formatBytes(state.hotspot.txBytesSession + state.hotspot.rxBytesSession)} · " +
                        "${state.hotspot.batteryPct}% · ${"%.1f".format(state.hotspot.tempCelsius)}°C",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    color = t.textMuted,
                )
            }
        }

        // Security warning teaser
        val highFindings = state.findings.filter { it.severity == Severity.ERR || it.severity == Severity.WARN }
        if (highFindings.isNotEmpty()) {
            TacticalCard(
                borderColor = if (highFindings.any { it.severity == Severity.ERR }) t.err else t.warnBorder,
                onClick = { onOpenTab(SiqorTab.SCAN) },
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "${highFindings.size} Security Notice${if (highFindings.size == 1) "" else "s"}",
                        style = MaterialTheme.typography.titleMedium,
                        color = t.text,
                    )
                    TacticalBadge("INSPECT", tone = if (highFindings.any { it.severity == Severity.ERR }) TacticalTone.ERR else TacticalTone.WARN)
                }
                Spacer(Modifier.height(2.dp))
                Text(highFindings.first().title, fontSize = 11.5.sp, color = t.textMuted)
            }
        }

        // Connection Details w/ collapsible Technical Details
        if (link.isConnected) {
            TacticalSectionHeader("Connection Details")
            TacticalCard {
                KeyValueRow("Standard", link.wifiStandard)
                KeyValueRow("Security", link.security.label)
                KeyValueRow("Link Speed", if (link.linkSpeedMbps > 0) "${link.linkSpeedMbps} Mbps" else "—")
                KeyValueRow("Band / Width", "${link.band.label} · ${link.channelWidthMhz} MHz")
                KeyValueRow("Access Type", if (link.isMetered) "Metered" else "Unmetered")
                val savedForLink = state.savedWifiCredentials.firstOrNull {
                    it.ssid.equals(link.ssid, ignoreCase = true)
                }
                if (savedForLink != null && savedForLink.password.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                SystemShortcuts.copySensitive(context, "Wi-Fi Password", savedForLink.password)
                                onToast("Password copied (marked sensitive).")
                            }
                            .padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "SAVED PASSWORD",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            letterSpacing = 0.6.sp,
                            color = t.textDim,
                        )
                        Text(
                            savedForLink.password,
                            style = MaterialTheme.typography.bodyMedium.tabularMono(),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = t.accent,
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggleTechDetails(!state.prefs.showTechnicalDetails) }
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "TECHNICAL DETAILS",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        color = t.accent,
                    )
                    Icon(
                        if (state.prefs.showTechnicalDetails) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                        contentDescription = null,
                        tint = t.accent,
                    )
                }
                AnimatedVisibility(visible = state.prefs.showTechnicalDetails) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.padding(top = 4.dp)) {
                        KeyValueRow("BSSID", link.bssid.ifBlank { "Redacted" })
                        KeyValueRow("Vendor", link.vendor)
                        KeyValueRow("Frequency", "${link.frequencyMhz} MHz")
                        KeyValueRow("Tx / Rx", "${link.txLinkSpeedMbps} / ${link.rxLinkSpeedMbps} Mbps")
                        KeyValueRow("IPv4", if (link.subnetPrefix > 0) "${link.ipv4}/${link.subnetPrefix}" else link.ipv4)
                        KeyValueRow("Gateway", link.gateway)
                        KeyValueRow("DNS", link.dnsServers.joinToString(", ").ifBlank { "—" })
                        KeyValueRow("Interface", link.interfaceName.ifBlank { "—" })
                        if (link.gateway != "—") {
                            Spacer(Modifier.height(6.dp))
                            TacticalButton(
                                text = "Ping Gateway (${link.gateway})",
                                onClick = { onPingGateway(link.gateway) },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }

    if (showQr) {
        val validCurrentSsid = if (link.isConnected && link.ssid != "Hidden / Unknown" && link.ssid != "Location Needed" && link.ssid != "Turn On Location") link.ssid else ""
        ShareWifiQrDialog(
            initialSsid = validCurrentSsid,
            initialSecurity = link.security,
            savedCredentials = state.savedWifiCredentials,
            onSave = onSaveWifiCredential,
            onDelete = onDeleteWifiCredential,
            onDismiss = { showQr = false },
            onToast = onToast,
        )
    }
    if (showFinder) {
        SignalFinderDialog(
            ssid = link.ssid,
            rssiDbm = link.rssiDbm,
            history = state.rssiHistory,
            onDismiss = { showFinder = false },
        )
    }
    if (showScoreBreakdown) {
        LinkHealthBreakdownDialog(
            link = link,
            health = health,
            onDismiss = { showScoreBreakdown = false },
        )
    }
}
