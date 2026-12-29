package io.github.pandyasmit.yorhal.siqor.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.pandyasmit.yorhal.core.design.components.TacticalBadge
import io.github.pandyasmit.yorhal.core.design.components.TacticalButton
import io.github.pandyasmit.yorhal.core.design.components.TacticalCard
import io.github.pandyasmit.yorhal.core.design.components.TacticalChip
import io.github.pandyasmit.yorhal.core.design.components.TacticalSectionHeader
import io.github.pandyasmit.yorhal.core.design.components.TacticalSwitch
import io.github.pandyasmit.yorhal.core.design.components.TacticalTone
import io.github.pandyasmit.yorhal.core.design.theme.LocalYorhalTactical
import io.github.pandyasmit.yorhal.core.design.theme.tabularMono
import io.github.pandyasmit.yorhal.siqor.domain.ChannelAnalyzer
import io.github.pandyasmit.yorhal.siqor.model.Band
import io.github.pandyasmit.yorhal.siqor.model.ScanFilter
import io.github.pandyasmit.yorhal.siqor.model.SecurityType
import io.github.pandyasmit.yorhal.siqor.model.Severity
import io.github.pandyasmit.yorhal.siqor.model.WifiNetwork
import io.github.pandyasmit.yorhal.siqor.state.SiqorUiState

@Composable
fun ScanScreen(
    state: SiqorUiState,
    onSelectFilter: (ScanFilter) -> Unit,
    onSelectGraphBand: (Band) -> Unit,
    onToggleHideWeak: (Boolean) -> Unit,
    onScanNow: () -> Unit,
    onSaveSnapshot: () -> Unit,
    onClearSnapshots: () -> Unit,
    onClearRoamingLog: () -> Unit,
    onRequestPermissions: () -> Unit,
    onSelectNetwork: (WifiNetwork?) -> Unit,
    onToast: (String) -> Unit,
) {
    val t = LocalYorhalTactical.current
    val context = LocalContext.current
    val filtered = remember(state.networks, state.scanFilter) {
        state.networks.filter { ap ->
            when (state.scanFilter) {
                ScanFilter.ALL -> true
                ScanFilter.BAND_2_4 -> ap.band == Band.GHZ_2_4
                ScanFilter.BAND_5 -> ap.band == Band.GHZ_5
                ScanFilter.BAND_6 -> ap.band == Band.GHZ_6
                ScanFilter.OPEN -> ap.ie.security == SecurityType.OPEN || ap.ie.security == SecurityType.WEP
                ScanFilter.HIDDEN -> ap.isHidden
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (!state.hasLocationPermission) {
            item {
                TacticalCard(borderColor = t.warnBorder, backgroundColor = t.warnSoft) {
                    Text("LOCATION PERMISSION REQUIRED", fontFamily = FontFamily.Monospace, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = t.warn)
                    Spacer(Modifier.height(4.dp))
                    Text("Grant Location access so Android returns nearby Wi-Fi networks.", fontSize = 12.sp, color = t.text)
                    Spacer(Modifier.height(8.dp))
                    TacticalButton("Grant Permission", onClick = onRequestPermissions, tone = TacticalTone.WARN, modifier = Modifier.fillMaxWidth())
                }
            }
        }

        // Scan budget & trigger row
        item {
            TacticalCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "SCAN BUDGET: ${state.throttle.usedInWindow} / ${state.throttle.maxPerWindow}",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (state.throttle.usedInWindow >= state.throttle.maxPerWindow) t.warn else t.text,
                        )
                        val sub = if (state.throttle.nextSlotInSeconds > 0) {
                            "Next slot in ${state.throttle.nextSlotInSeconds}s · Dev Options lifts limit"
                        } else {
                            "${state.networks.size} network(s) cached"
                        }
                        Text(sub, fontSize = 10.5.sp, color = t.textDim)
                    }
                    TacticalButton(
                        text = if (state.isScanning) "Scanning" else "Scan",
                        leadingIcon = Icons.Outlined.Radar,
                        tone = TacticalTone.PRIMARY,
                        onClick = onScanNow,
                    )
                }
                if (state.throttle.usedInWindow >= state.throttle.maxPerWindow) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Open Developer Options → Wi-Fi scan throttling",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        color = t.accent,
                        modifier = Modifier.clickable { SystemShortcuts.openDeveloperOptions(context) },
                    )
                }
            }
        }

        // Channel Overlap Graph + Band selector
        item {
            TacticalSectionHeader("Channel Spectrum", state.graphBand.label)
            Spacer(Modifier.height(4.dp))
            TacticalCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(Band.GHZ_2_4, Band.GHZ_5, Band.GHZ_6).forEach { band ->
                            TacticalChip(
                                label = band.key,
                                selected = state.graphBand == band,
                                onClick = { onSelectGraphBand(band) },
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("HIDE WEAK", fontFamily = FontFamily.Monospace, fontSize = 9.sp, color = t.textDim)
                        TacticalSwitch(checked = state.prefs.hideWeakOnGraph, onCheckedChange = onToggleHideWeak)
                    }
                }
                Spacer(Modifier.height(10.dp))
                ChannelOverlapGraph(
                    band = state.graphBand,
                    networks = state.networks,
                    connectedBssid = state.connected.bssid,
                    hideWeak = state.prefs.hideWeakOnGraph,
                )
                state.overlapStats?.let { stats ->
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text("BEST CHANNEL", fontFamily = FontFamily.Monospace, fontSize = 9.5.sp, color = t.textDim)
                            val best = stats.bestChannel
                            Text(
                                text = if (best != null) "CH ${best.channel} (${best.score}/100)" else "—",
                                style = MaterialTheme.typography.titleMedium.tabularMono(),
                                color = t.ok,
                            )
                        }
                        if (stats.connectedChannel != null) {
                            Column(horizontalAlignment = Alignment.End) {
                                Text("CURRENT CH ${stats.connectedChannel}", fontFamily = FontFamily.Monospace, fontSize = 9.5.sp, color = t.textDim)
                                Text(
                                    text = "${stats.coChannelCount} same · ${stats.adjacentCount} overlap",
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.5.sp,
                                    color = if (stats.coChannelCount > 2) t.warn else t.textMuted,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    TacticalButton(
                        text = "Save Snapshot (${state.channelSnapshots.size})",
                        onClick = onSaveSnapshot,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        // Security & Roaming Audit (compact card)
        if (state.findings.isNotEmpty()) {
            item {
                TacticalSectionHeader("Security & Roaming", "${state.findings.size} FINDINGS")
                Spacer(Modifier.height(4.dp))
                TacticalCard {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        state.findings.take(4).forEach { f ->
                            val tone = when (f.severity) {
                                Severity.ERR -> TacticalTone.ERR
                                Severity.WARN -> TacticalTone.WARN
                                Severity.INFO -> TacticalTone.INFO
                                Severity.OK -> TacticalTone.OK
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                TacticalBadge(text = f.severity.name, tone = tone)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(f.title, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = t.text)
                                    Text(f.detail, fontSize = 11.sp, color = t.textDim, lineHeight = 14.sp)
                                }
                            }
                        }
                    }
                }
            }
        }

        // BSSID Roaming Event Log
        if (state.roamingEvents.isNotEmpty()) {
            item {
                TacticalSectionHeader("Roaming Log", "${state.roamingEvents.size} EVENTS")
                Spacer(Modifier.height(4.dp))
                TacticalCard {
                    val df = remember { java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.US) }
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        state.roamingEvents.take(5).forEach { ev ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(ev.note, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = t.text)
                                    Text(
                                        "${df.format(java.util.Date(ev.timestampMs))} · ${ev.fromBand}/CH${ev.fromChannel} (${ev.fromRssiDbm}) → ${ev.toBand}/CH${ev.toChannel} (${ev.toRssiDbm})",
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 9.5.sp,
                                        color = t.textDim,
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        TacticalButton("Clear Log", tone = TacticalTone.ERR, onClick = onClearRoamingLog, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }

        // Channel Congestion Snapshots
        if (state.channelSnapshots.isNotEmpty()) {
            item {
                TacticalSectionHeader("Channel History", "${state.channelSnapshots.size} SAVED")
                Spacer(Modifier.height(4.dp))
                TacticalCard {
                    val df = remember { java.text.SimpleDateFormat("MMM dd HH:mm", java.util.Locale.US) }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        state.channelSnapshots.take(5).forEach { s ->
                            KeyValueRow(
                                "${df.format(java.util.Date(s.timestampMs))} · ${s.band.label}",
                                "${s.apCount} APs · Best CH ${s.bestChannel} (${s.bestScore})",
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        TacticalButton("Clear Snapshots", tone = TacticalTone.ERR, onClick = onClearSnapshots, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }

        // Filter Chips
        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ScanFilter.entries.forEach { f ->
                    TacticalChip(
                        label = f.label,
                        selected = state.scanFilter == f,
                        onClick = { onSelectFilter(f) },
                    )
                }
            }
        }

        item {
            TacticalSectionHeader("Nearby Access Points", "${filtered.size} SHOWN")
        }

        if (filtered.isEmpty()) {
            item {
                TacticalCard {
                    Text(
                        text = if (state.networks.isEmpty()) "Tap Scan to discover nearby Wi-Fi networks." else "No networks match this filter.",
                        fontSize = 12.sp,
                        color = t.textMuted,
                    )
                }
            }
        } else {
            items(filtered, key = { it.bssid }) { ap ->
                val isCurrent = state.connected.bssid.isNotBlank() && ap.bssid.equals(state.connected.bssid, ignoreCase = true)
                TacticalCard(
                    borderColor = if (isCurrent) t.accentBorder else t.border,
                    onClick = { onSelectNetwork(ap) },
                    contentPadding = 10.dp,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = ap.ssid,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (isCurrent) t.accent else t.text,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (isCurrent) TacticalBadge("LINKED", TacticalTone.PRIMARY)
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "${ap.band.label} · CH ${ap.channel} (${ap.channelWidthMhz}MHz) · ${ap.vendor}",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                color = t.textDim,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(4.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                val secTone = when (ap.ie.security) {
                                    SecurityType.OPEN, SecurityType.WEP -> TacticalTone.ERR
                                    SecurityType.WPA -> TacticalTone.WARN
                                    SecurityType.WPA3, SecurityType.OWE -> TacticalTone.OK
                                    else -> TacticalTone.DEFAULT
                                }
                                TacticalBadge(ap.ie.security.label, secTone)
                                if (ap.isDfs) TacticalBadge("DFS", TacticalTone.WARN)
                                if (ap.isPsc6Ghz) TacticalBadge("PSC", TacticalTone.INFO)
                                if (ap.ie.wpsEnabled) TacticalBadge("WPS", TacticalTone.WARN)
                                if (ap.ie.supports11r || ap.ie.supports11k || ap.ie.supports11v) {
                                    val r = buildString {
                                        if (ap.ie.supports11r) append("r")
                                        if (ap.ie.supports11k) append("k")
                                        if (ap.ie.supports11v) append("v")
                                    }
                                    TacticalBadge("11$r", TacticalTone.INFO)
                                }
                            }
                        }
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            SignalBars(ap.rssiDbm)
                            Text(
                                text = "${ap.rssiDbm} dBm",
                                style = MaterialTheme.typography.bodyMedium.tabularMono(),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = t.text,
                            )
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }

    state.selectedNetwork?.let { ap ->
        NetworkDetailDialog(
            ap = ap,
            onDismiss = { onSelectNetwork(null) },
            onToast = onToast,
        )
    }
}

@Composable
private fun NetworkDetailDialog(
    ap: WifiNetwork,
    onDismiss: () -> Unit,
    onToast: (String) -> Unit,
) {
    val t = LocalYorhalTactical.current
    val context = LocalContext.current
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        TacticalCard(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            borderColor = t.accentBorder,
            contentPadding = 16.dp,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(ap.ssid, style = MaterialTheme.typography.titleLarge, color = t.text, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Icon(Icons.Outlined.Close, "Close", tint = t.textMuted, modifier = Modifier.size(20.dp).clickable { onDismiss() })
            }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TacticalBadge(ap.ie.security.label, if (ap.ie.security == SecurityType.OPEN || ap.ie.security == SecurityType.WEP) TacticalTone.ERR else TacticalTone.OK)
                if (ap.isRandomizedMac) TacticalBadge("LOCAL MAC", TacticalTone.WARN)
                if (ap.ie.pmfRequired) TacticalBadge("PMF REQ", TacticalTone.OK)
                else if (ap.ie.pmfCapable) TacticalBadge("PMF CAP", TacticalTone.INFO)
            }
            Spacer(Modifier.height(10.dp))
            KeyValueRow("BSSID", ap.bssid)
            KeyValueRow("Vendor (OUI)", ap.vendor)
            KeyValueRow("Signal", "${ap.rssiDbm} dBm (${ChannelAnalyzer.signalQualityLabel(ap.rssiDbm)})")
            KeyValueRow("Band / Channel", "${ap.band.label} · CH ${ap.channel}")
            KeyValueRow("Frequency / Width", "${ap.frequencyMhz} MHz · ${ap.channelWidthMhz} MHz")
            KeyValueRow("Standard", ap.wifiStandard)
            if (ap.ie.cipherSummary.isNotBlank()) KeyValueRow("Ciphers", ap.ie.cipherSummary)
            val roam = buildList {
                if (ap.ie.supports11r) add("802.11r (FT)")
                if (ap.ie.supports11k) add("802.11k (RRM)")
                if (ap.ie.supports11v) add("802.11v (BTM)")
            }.joinToString(", ").ifBlank { "Not advertised" }
            KeyValueRow("Fast Roaming", roam)
            KeyValueRow("WPS", if (ap.ie.wpsEnabled) (if (ap.ie.wpsConfigured) "Enabled (Configured)" else "Enabled") else "Off")
            ap.ie.bssStationCount?.let { KeyValueRow("BSS Clients", "$it station(s)") }
            ap.ie.bssChannelUtilizationPct?.let { KeyValueRow("Airtime Load", "$it%") }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TacticalButton(
                    text = "Copy BSSID",
                    leadingIcon = Icons.Outlined.ContentCopy,
                    onClick = {
                        SystemShortcuts.copyPlain(context, "BSSID", ap.bssid)
                        onToast("BSSID copied.")
                    },
                    modifier = Modifier.weight(1f),
                )
                TacticalButton("Close", onClick = onDismiss, tone = TacticalTone.PRIMARY, modifier = Modifier.weight(0.7f))
            }
        }
    }
}
