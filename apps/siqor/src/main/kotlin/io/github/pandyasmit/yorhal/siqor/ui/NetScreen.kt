package io.github.pandyasmit.yorhal.siqor.ui

import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Lan
import androidx.compose.material.icons.outlined.NetworkPing
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.PowerSettingsNew
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Stop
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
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
import io.github.pandyasmit.yorhal.core.design.components.TacticalSegmentBar
import io.github.pandyasmit.yorhal.core.design.components.TacticalTone
import io.github.pandyasmit.yorhal.core.design.theme.LocalYorhalTactical
import io.github.pandyasmit.yorhal.core.design.theme.tabularMono
import io.github.pandyasmit.yorhal.siqor.domain.NetDiagnostics
import io.github.pandyasmit.yorhal.siqor.model.DnsRecordType
import io.github.pandyasmit.yorhal.siqor.model.LanHost
import io.github.pandyasmit.yorhal.siqor.model.NetTool
import io.github.pandyasmit.yorhal.siqor.model.PingSample
import io.github.pandyasmit.yorhal.siqor.model.WolDevice
import io.github.pandyasmit.yorhal.siqor.state.SiqorUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun NetScreen(
    state: SiqorUiState,
    onSelectTool: (NetTool) -> Unit,
    onScanLan: () -> Unit,
    onSelectHost: (LanHost?) -> Unit,
    onPingHost: (String) -> Unit,
    onSetPingTarget: (String) -> Unit,
    onStartPing: () -> Unit,
    onStopPing: () -> Unit,
    onStartTrace: () -> Unit,
    onStopTrace: () -> Unit,
    onRunSpeedTest: () -> Unit,
    onCancelSpeedTest: () -> Unit,
    onClearSpeedHistory: () -> Unit,
    onQueryDns: (String, DnsRecordType, String) -> Unit,
    onAddWol: (String, String, String, Int) -> Unit,
    onDeleteWol: (String) -> Unit,
    onSendWol: (WolDevice) -> Unit,
    onSaveDeviceLabel: (String, String, String, io.github.pandyasmit.yorhal.siqor.model.DeviceTrust) -> Unit,
    onDeleteDeviceLabel: (String) -> Unit,
    onToast: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Sub-tool chip bar
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            NetTool.entries.forEach { tool ->
                TacticalChip(
                    label = tool.label,
                    selected = state.selectedNetTool == tool,
                    onClick = { onSelectTool(tool) },
                )
            }
        }

        when (state.selectedNetTool) {
            NetTool.LAN -> LanScannerSection(state, onScanLan, onSelectHost)
            NetTool.PING -> PingSection(state, onSetPingTarget, onStartPing, onStopPing, onStartTrace, onStopTrace)
            NetTool.SPEED -> SpeedTestSection(state, onRunSpeedTest, onCancelSpeedTest, onClearSpeedHistory)
            NetTool.DNS -> DnsSection(state, onQueryDns, onToast)
            NetTool.WOL -> WolSection(state, onAddWol, onDeleteWol, onSendWol)
        }
        Spacer(Modifier.height(12.dp))
    }

    state.selectedLanHost?.let { host ->
        val scope = if (state.connected.isConnected) state.connected.ssid.ifBlank { "wifi" } else "hotspot"
        val label = state.savedDeviceLabels.firstOrNull { it.key == "$scope|${host.ip}" }
        val isHotspotOnly = !state.connected.isConnected && state.hotspot.isActive
        DeviceManageDialog(
            ip = host.ip,
            detectedName = host.hostName,
            scope = scope,
            existingLabel = label,
            isHotspotMode = isHotspotOnly,
            gatewayIp = state.connected.gateway,
            serviceHint = host.serviceHint,
            latencyMs = host.latencyMs,
            onSaveLabel = onSaveDeviceLabel,
            onDeleteLabel = onDeleteDeviceLabel,
            onDismiss = { onSelectHost(null) },
            onToast = onToast,
            extraContent = {
                val t = LocalYorhalTactical.current
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("TCP PORT PROBE", fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = t.textDim, letterSpacing = 0.8.sp)
                    if (host.isSelf) {
                        Text("Skipped for local device.", fontSize = 11.5.sp, color = t.textDim)
                    } else if (state.isProbingPorts) {
                        Text("Probing common service ports...", fontSize = 11.5.sp, color = t.textMuted)
                    } else {
                        val open = state.portProbeResults.filter { it.isOpen }
                        if (open.isEmpty()) {
                            Text("No common ports open.", fontSize = 11.sp, color = t.textDim)
                        } else {
                            open.forEach { pr ->
                                KeyValueRow("${pr.port} (${pr.service})", "OPEN · ${pr.latencyMs ?: 1}ms", valueColor = t.ok)
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    TacticalButton("Ping Host", leadingIcon = Icons.Outlined.NetworkPing, onClick = { onPingHost(host.ip) }, modifier = Modifier.fillMaxWidth())
                }
            },
        )
    }
}

@Composable
private fun LanScannerSection(
    state: SiqorUiState,
    onScanLan: () -> Unit,
    onSelectHost: (LanHost?) -> Unit,
) {
    val t = LocalYorhalTactical.current
    val scope = if (state.connected.isConnected) state.connected.ssid.ifBlank { "wifi" } else "hotspot"
    val subnetLabel = when {
        state.connected.isConnected && state.connected.ipv4 != "—" ->
            "${NetDiagnostics.scanPrefixBase(state.connected.ipv4) ?: state.connected.ipv4}.0/24"
        state.hotspot.isActive && state.hotspot.subnetCidr.isNotBlank() -> state.hotspot.subnetCidr
        else -> "No active subnet"
    }

    TacticalSectionHeader("Device Scanner", subnetLabel)
    TacticalCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    if (state.isScanningLan) "Scanning ${(state.lanScanProgress * 100).toInt()}%..." else "${state.lanHosts.size} host(s) found",
                    style = MaterialTheme.typography.titleMedium,
                    color = t.text,
                )
                Text("Tap any device to label, trust, or block", fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = t.textDim)
            }
            TacticalButton(
                text = if (state.isScanningLan) "Scanning" else "Scan LAN",
                leadingIcon = Icons.Outlined.Lan,
                tone = TacticalTone.PRIMARY,
                enabled = !state.isScanningLan,
                onClick = onScanLan,
            )
        }
        if (state.isScanningLan) {
            Spacer(Modifier.height(8.dp))
            TacticalSegmentBar(activeCount = (state.lanScanProgress * 15).toInt().coerceIn(1, 15), tone = TacticalTone.INFO)
        }
        if (state.lanHosts.isNotEmpty()) {
            val trustedCount = state.lanHosts.count { h ->
                state.savedDeviceLabels.any { it.key == "$scope|${h.ip}" && it.trust == io.github.pandyasmit.yorhal.siqor.model.DeviceTrust.TRUSTED }
            }
            val watchCount = state.lanHosts.count { h ->
                state.savedDeviceLabels.any { it.key == "$scope|${h.ip}" && it.trust == io.github.pandyasmit.yorhal.siqor.model.DeviceTrust.WATCH }
            }
            val newCount = state.lanHosts.count { h ->
                !h.isSelf && !h.isGateway && state.savedDeviceLabels.none { it.key == "$scope|${h.ip}" }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = "$trustedCount trusted · $newCount new · $watchCount watch",
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                color = if (watchCount > 0) t.err else t.textMuted,
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "Android 10+ hides the ARP table from non-root apps, so MAC addresses aren't exposed and silent devices may not reply.",
            fontSize = 10.5.sp,
            color = t.textDim,
            lineHeight = 14.sp,
        )
    }

    if (state.lanHosts.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            state.lanHosts.forEach { host ->
                val saved = state.savedDeviceLabels.firstOrNull { it.key == "$scope|${host.ip}" }
                val displayName = saved?.nickname?.ifBlank { host.hostName } ?: host.hostName
                TacticalCard(
                    borderColor = when {
                        saved?.trust == io.github.pandyasmit.yorhal.siqor.model.DeviceTrust.WATCH -> t.err
                        host.isGateway -> t.accentBorder
                        else -> t.border
                    },
                    onClick = { onSelectHost(host) },
                    contentPadding = 10.dp,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(displayName, style = MaterialTheme.typography.titleMedium, color = t.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (host.isGateway) TacticalBadge("GW", TacticalTone.PRIMARY)
                                if (host.isSelf) TacticalBadge("YOU", TacticalTone.INFO)
                                when (saved?.trust) {
                                    io.github.pandyasmit.yorhal.siqor.model.DeviceTrust.TRUSTED -> TacticalBadge("TRUSTED", TacticalTone.OK)
                                    io.github.pandyasmit.yorhal.siqor.model.DeviceTrust.WATCH -> TacticalBadge("WATCH", TacticalTone.ERR)
                                    else -> if (!host.isSelf && !host.isGateway) TacticalBadge("NEW", TacticalTone.WARN)
                                }
                            }
                            Text(
                                buildString {
                                    append(host.ip)
                                    if (!saved?.nickname.isNullOrBlank() && host.hostName != "LAN Host") append(" · ${host.hostName}")
                                },
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.5.sp,
                                color = t.textDim,
                            )
                            if (host.openPorts.isNotEmpty()) {
                                Spacer(Modifier.height(4.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    host.openPorts.take(5).forEach { p ->
                                        TacticalBadge(NetDiagnostics.serviceLabelForPort(p), TacticalTone.DEFAULT)
                                    }
                                }
                            }
                        }
                        if (host.latencyMs != null) {
                            TacticalBadge("${host.latencyMs}ms", if (host.latencyMs < 25) TacticalTone.OK else TacticalTone.WARN)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PingSection(
    state: SiqorUiState,
    onSetTarget: (String) -> Unit,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onStartTrace: () -> Unit,
    onStopTrace: () -> Unit,
) {
    val t = LocalYorhalTactical.current
    val stats = state.pingStats
    val gw = state.connected.gateway.takeIf { state.connected.isConnected && it != "—" }

    TacticalSectionHeader("Ping, Jitter & Trace", if (state.isPinging || state.isTracingRoute) "RUNNING" else "IDLE")
    TacticalCard {
        OutlinedTextField(
            value = state.pingTarget,
            onValueChange = onSetTarget,
            label = { Text("Host or IP", fontSize = 12.sp) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (gw != null) {
                TacticalChip("GW", selected = state.pingTarget == gw, onClick = { onSetTarget(gw) })
            }
            TacticalChip("1.1.1.1", selected = state.pingTarget == "1.1.1.1", onClick = { onSetTarget("1.1.1.1") })
            TacticalChip("8.8.8.8", selected = state.pingTarget == "8.8.8.8", onClick = { onSetTarget("8.8.8.8") })
            TacticalChip("9.9.9.9", selected = state.pingTarget == "9.9.9.9", onClick = { onSetTarget("9.9.9.9") })
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TacticalButton(
                text = if (state.isPinging) "Stop Ping" else "Ping (60s)",
                leadingIcon = if (state.isPinging) Icons.Outlined.Stop else Icons.Outlined.PlayArrow,
                tone = if (state.isPinging) TacticalTone.ERR else TacticalTone.PRIMARY,
                onClick = { if (state.isPinging) onStop() else onStart() },
                modifier = Modifier.weight(1f),
            )
            TacticalButton(
                text = if (state.isTracingRoute) "Stop Trace" else "Trace Route",
                tone = if (state.isTracingRoute) TacticalTone.ERR else TacticalTone.DEFAULT,
                onClick = { if (state.isTracingRoute) onStopTrace() else onStartTrace() },
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(10.dp))
        PingSparkline(state.pingSamples)
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            MiniStat("MIN", if (stats.received > 0) "${"%.1f".format(stats.minMs)}" else "—")
            MiniStat("AVG", if (stats.received > 0) "${"%.1f".format(stats.avgMs)}" else "—")
            MiniStat("MAX", if (stats.received > 0) "${"%.1f".format(stats.maxMs)}" else "—")
            MiniStat("JITTER", if (stats.received > 1) "${"%.1f".format(stats.jitterMs)}" else "—")
            MiniStat("LOSS", if (stats.sent > 0) "${"%.0f".format(stats.lossPct)}%" else "—")
        }
        state.pingSamples.lastOrNull()?.let { last ->
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Seq #${last.seq} · ${last.method} · ${last.rttMs?.let { "${"%.1f".format(it)} ms" } ?: "timeout"}",
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                color = t.textDim,
            )
        }
    }

    if (state.tracerouteHops.isNotEmpty() || state.isTracingRoute) {
        TacticalSectionHeader("Traceroute Hops", if (state.isTracingRoute) "PROBING..." else "${state.tracerouteHops.size} HOPS")
        TacticalCard {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                state.tracerouteHops.forEach { hop ->
                    val rttStr = hop.rttMs?.let { "${"%.1f".format(it)} ms" } ?: "—"
                    KeyValueRow(
                        "HOP ${hop.ttl}",
                        "${hop.responderIp} · $rttStr",
                        valueColor = if (hop.reachedTarget) t.ok else if (hop.responderIp == "*") t.textDim else t.text,
                    )
                }
            }
        }
    }
}

@Composable
private fun PingSparkline(samples: List<PingSample>) {
    val t = LocalYorhalTactical.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(92.dp)
            .background(t.bgInset, t.chipShape)
            .border(1.dp, t.border, t.chipShape)
            .padding(6.dp),
    ) {
        if (samples.isEmpty()) {
            Text("NO SAMPLES YET", fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = t.textDim, modifier = Modifier.align(Alignment.Center))
            return@Box
        }
        Canvas(modifier = Modifier.fillMaxSize()) {
            val valid = samples.mapNotNull { it.rttMs }
            val maxRtt = (valid.maxOrNull() ?: 50.0).coerceAtLeast(20.0) * 1.15
            val step = if (samples.size <= 1) 0f else size.width / (samples.size - 1).coerceAtLeast(1)
            val path = Path()
            var started = false
            samples.forEachIndexed { idx, s ->
                val x = if (samples.size <= 1) size.width else idx * step
                val rtt = s.rttMs
                if (rtt == null) {
                    drawLine(t.err.copy(alpha = 0.6f), Offset(x, 0f), Offset(x, size.height), 1.5.dp.toPx())
                    started = false
                } else {
                    val y = size.height - ((rtt / maxRtt).coerceIn(0.0, 1.0).toFloat() * (size.height - 6.dp.toPx())) - 3.dp.toPx()
                    if (!started) {
                        path.moveTo(x, y)
                        started = true
                    } else {
                        path.lineTo(x, y)
                    }
                    drawCircle(t.accent, 2.5.dp.toPx(), Offset(x, y))
                }
            }
            drawPath(path, t.accent, style = Stroke(2.dp.toPx()))
        }
    }
}

@Composable
private fun SpeedTestSection(
    state: SiqorUiState,
    onRun: () -> Unit,
    onCancel: () -> Unit,
    onClearHistory: () -> Unit,
) {
    val t = LocalYorhalTactical.current
    TacticalSectionHeader("Throughput Test", "HTTPS ONLY")
    TacticalCard(borderColor = if (state.isRunningSpeedTest) t.accentBorder else t.border) {
        Text("Cloudflare Edge Speed Test", style = MaterialTheme.typography.titleMedium, color = t.text)
        Spacer(Modifier.height(2.dp))
        Text(
            "Transfers ~10 MB down / 2 MB up over HTTPS only when you tap Run Test.",
            fontSize = 11.5.sp,
            color = t.textDim,
        )
        Spacer(Modifier.height(10.dp))
        if (state.isRunningSpeedTest) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                Text(state.speedStage, fontFamily = FontFamily.Monospace, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = t.accent)
                Text(
                    "${"%.1f".format(state.speedLiveMbps)} Mbps",
                    style = MaterialTheme.typography.headlineMedium.tabularMono(),
                    color = t.text,
                )
            }
            Spacer(Modifier.height(6.dp))
            TacticalSegmentBar(activeCount = (state.speedProgress * 15).toInt().coerceIn(1, 15), tone = TacticalTone.PRIMARY)
            Spacer(Modifier.height(10.dp))
            TacticalButton("Cancel", leadingIcon = Icons.Outlined.Stop, tone = TacticalTone.ERR, onClick = onCancel, modifier = Modifier.fillMaxWidth())
        } else {
            state.speedHistory.firstOrNull()?.let { latest ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    MiniStat("DOWN", "${"%.1f".format(latest.downloadMbps)} Mbps")
                    MiniStat("UP", "${"%.1f".format(latest.uploadMbps)} Mbps")
                    MiniStat("PING", "${latest.latencyMs} ms")
                }
                Spacer(Modifier.height(10.dp))
            }
            TacticalButton("Run Test", leadingIcon = Icons.Outlined.Speed, tone = TacticalTone.PRIMARY, onClick = onRun, modifier = Modifier.fillMaxWidth())
        }
    }

    if (state.speedHistory.isNotEmpty()) {
        TacticalSectionHeader("Recent Runs", "${state.speedHistory.size} SAVED")
        TacticalCard {
            val df = remember { SimpleDateFormat("MMM dd HH:mm", Locale.US) }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                state.speedHistory.take(8).forEach { r ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(r.networkLabel, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = t.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${df.format(Date(r.timestampMs))} · ${r.latencyMs} ms", fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = t.textDim)
                        }
                        Text(
                            "↓${"%.1f".format(r.downloadMbps)} ↑${"%.1f".format(r.uploadMbps)}",
                            style = MaterialTheme.typography.bodyMedium.tabularMono(),
                            fontSize = 11.5.sp,
                            color = t.accent,
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            TacticalButton("Clear History", leadingIcon = Icons.Outlined.DeleteOutline, tone = TacticalTone.ERR, onClick = onClearHistory, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun DnsSection(
    state: SiqorUiState,
    onQuery: (String, DnsRecordType, String) -> Unit,
    onToast: (String) -> Unit,
) {
    val t = LocalYorhalTactical.current
    val context = LocalContext.current
    var domain by remember { mutableStateOf("example.com") }
    var recType by remember { mutableStateOf(DnsRecordType.A) }
    var resolver by remember { mutableStateOf("1.1.1.1") }
    val sysDns = state.connected.dnsServers.firstOrNull()

    TacticalSectionHeader("DNS Lookup", "RAW UDP/53")
    TacticalCard {
        OutlinedTextField(
            value = domain,
            onValueChange = { domain = it },
            label = { Text("Domain", fontSize = 12.sp) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            DnsRecordType.entries.forEach { rt ->
                TacticalChip(rt.label, selected = recType == rt, onClick = { recType = rt })
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (sysDns != null) TacticalChip("SYS", selected = resolver == sysDns, onClick = { resolver = sysDns })
            TacticalChip("1.1.1.1", selected = resolver == "1.1.1.1", onClick = { resolver = "1.1.1.1" })
            TacticalChip("8.8.8.8", selected = resolver == "8.8.8.8", onClick = { resolver = "8.8.8.8" })
            TacticalChip("9.9.9.9", selected = resolver == "9.9.9.9", onClick = { resolver = "9.9.9.9" })
        }
        Spacer(Modifier.height(10.dp))
        TacticalButton(
            text = if (state.isQueryingDns) "Resolving..." else "Lookup",
            leadingIcon = Icons.Outlined.Dns,
            tone = TacticalTone.PRIMARY,
            enabled = !state.isQueryingDns,
            onClick = { onQuery(domain, recType, resolver) },
            modifier = Modifier.fillMaxWidth(),
        )
    }

    state.dnsQueryResult?.let { res ->
        TacticalCard {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("${res.domain} (${res.recordType.label})", style = MaterialTheme.typography.titleMedium, color = t.text)
                TacticalBadge(
                    text = if (res.error.isNotBlank()) "ERR" else "${NetDiagnostics.dnsRcodeLabel(res.rcode)} · ${res.rttMs}ms",
                    tone = if (res.error.isBlank() && res.rcode == 0) TacticalTone.OK else TacticalTone.ERR,
                )
            }
            Text("Resolver: ${res.server}", fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = t.textDim)
            Spacer(Modifier.height(6.dp))
            if (res.error.isNotBlank()) {
                Text(res.error, fontSize = 12.sp, color = t.err)
            } else if (res.records.isEmpty()) {
                Text("No answer records returned.", fontSize = 12.sp, color = t.textMuted)
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    res.records.forEach { rec ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    SystemShortcuts.copyPlain(context, "DNS Record", rec.value)
                                    onToast("Record copied.")
                                }
                                .padding(vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            TacticalBadge(rec.type, TacticalTone.INFO)
                            Text(
                                rec.value,
                                style = MaterialTheme.typography.bodyMedium.tabularMono(),
                                fontSize = 11.5.sp,
                                color = t.text,
                                modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                            )
                            Text("${rec.ttlSeconds}s", fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = t.textDim)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WolSection(
    state: SiqorUiState,
    onAdd: (String, String, String, Int) -> Unit,
    onDelete: (String) -> Unit,
    onSend: (WolDevice) -> Unit,
) {
    val t = LocalYorhalTactical.current
    var showForm by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var mac by remember { mutableStateOf("") }
    var broadcast by remember { mutableStateOf("") }

    TacticalSectionHeader("Wake-on-LAN", "${state.wolDevices.size} SAVED")
    TacticalCard {
        Text(
            "Sends a 102-byte UDP magic packet on your local network to wake sleeping PCs or servers.",
            fontSize = 11.5.sp,
            color = t.textMuted,
        )
        Spacer(Modifier.height(8.dp))
        if (!showForm) {
            TacticalButton("Add Device", leadingIcon = Icons.Outlined.Add, tone = TacticalTone.PRIMARY, onClick = { showForm = true }, modifier = Modifier.fillMaxWidth())
        } else {
            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Device Name", fontSize = 12.sp) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(value = mac, onValueChange = { mac = it }, label = { Text("MAC Address (AA:BB:CC:DD:EE:FF)", fontSize = 12.sp) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(value = broadcast, onValueChange = { broadcast = it }, label = { Text("Broadcast IP (optional)", fontSize = 12.sp) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TacticalButton("Cancel", onClick = { showForm = false }, modifier = Modifier.weight(1f))
                TacticalButton("Save", tone = TacticalTone.PRIMARY, onClick = {
                    onAdd(name, mac, broadcast, 9)
                    name = ""; mac = ""; broadcast = ""; showForm = false
                }, modifier = Modifier.weight(1f))
            }
        }
    }

    if (state.wolDevices.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            state.wolDevices.forEach { dev ->
                TacticalCard(contentPadding = 10.dp) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(dev.name, style = MaterialTheme.typography.titleMedium, color = t.text)
                            Text("${dev.mac} · ${dev.broadcastIp}:${dev.port}", fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = t.textDim)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.DeleteOutline, "Delete", tint = t.textDim, modifier = Modifier.size(18.dp).clickable { onDelete(dev.id) })
                            TacticalButton("Wake", leadingIcon = Icons.Outlined.PowerSettingsNew, tone = TacticalTone.OK, onClick = { onSend(dev) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniStat(label: String, value: String) {
    val t = LocalYorhalTactical.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, fontFamily = FontFamily.Monospace, fontSize = 9.sp, color = t.textDim)
        Text(value, style = MaterialTheme.typography.titleMedium.tabularMono(), fontSize = 13.sp, color = t.text)
    }
}
