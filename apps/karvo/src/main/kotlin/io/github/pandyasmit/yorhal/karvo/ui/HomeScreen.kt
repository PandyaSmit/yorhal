package io.github.pandyasmit.yorhal.karvo.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.pandyasmit.yorhal.core.design.components.TacticalBadge
import io.github.pandyasmit.yorhal.core.design.components.TacticalButton
import io.github.pandyasmit.yorhal.core.design.components.TacticalCard
import io.github.pandyasmit.yorhal.core.design.components.TacticalChip
import io.github.pandyasmit.yorhal.core.design.components.TacticalSectionHeader
import io.github.pandyasmit.yorhal.core.design.components.TacticalTone
import io.github.pandyasmit.yorhal.core.design.theme.LocalYorhalTactical
import io.github.pandyasmit.yorhal.karvo.domain.QrCodeEncoder
import io.github.pandyasmit.yorhal.karvo.domain.SafePath
import io.github.pandyasmit.yorhal.karvo.model.HotspotMode
import io.github.pandyasmit.yorhal.karvo.model.KarvoUiState
import io.github.pandyasmit.yorhal.karvo.model.NetworkMode
import io.github.pandyasmit.yorhal.karvo.model.SessionStatus
import io.github.pandyasmit.yorhal.karvo.model.TransferDirection

@Composable
fun HomeScreen(
    state: KarvoUiState,
    onSelectMode: (NetworkMode) -> Unit,
    onStartWifi: () -> Unit,
    onStartLocalHotspot: () -> Unit,
    onStartExistingHotspot: () -> Unit,
    onStop: () -> Unit,
    onSelectIp: (String) -> Unit,
    onRefreshIps: () -> Unit,
    onCopy: (String, String) -> Unit,
    onRotatePair: () -> Unit,
    onApproveSession: (String) -> Unit,
    onRevokeSession: (String) -> Unit,
    onAbortTransfer: (String) -> Unit,
) {
    val t = LocalYorhalTactical.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Mode & Start/Stop Control Card
        item(key = "controls") {
            TacticalCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "CONNECTION MODE",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                            color = t.textDim,
                        )
                        TacticalBadge(
                            text = if (state.freeBytes >= 0L) "FREE ${SafePath.formatBytes(state.freeBytes)}" else "LOCAL",
                            tone = TacticalTone.DEFAULT,
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TacticalChip(
                            label = "WI-FI",
                            selected = state.networkMode == NetworkMode.WIFI,
                            onClick = { onSelectMode(NetworkMode.WIFI) },
                        )
                        TacticalChip(
                            label = "HOTSPOT",
                            selected = state.networkMode == NetworkMode.HOTSPOT,
                            onClick = { onSelectMode(NetworkMode.HOTSPOT) },
                        )
                    }

                    if (!state.serverRunning) {
                        if (state.networkMode == NetworkMode.WIFI) {
                            TacticalButton(
                                text = "START WI-FI SERVER",
                                leadingIcon = Icons.Rounded.PlayArrow,
                                tone = TacticalTone.PRIMARY,
                                onClick = onStartWifi,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Text(
                                "Connect your PC or iPhone to the same Wi-Fi network, then scan the QR code below.",
                                fontSize = 12.sp,
                                color = t.textMuted,
                            )
                        } else {
                            TacticalButton(
                                text = "START LOCAL HOTSPOT",
                                leadingIcon = Icons.Rounded.WifiTethering,
                                tone = TacticalTone.PRIMARY,
                                onClick = onStartLocalHotspot,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            TacticalButton(
                                text = "HOTSPOT ALREADY ON? START",
                                leadingIcon = Icons.Rounded.Wifi,
                                onClick = onStartExistingHotspot,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Text(
                                "Use Hotspot mode on guest/corporate Wi-Fi with client isolation or when offline.",
                                fontSize = 12.sp,
                                color = t.textMuted,
                            )
                        }
                    } else {
                        TacticalButton(
                            text = "STOP SERVER",
                            leadingIcon = Icons.Rounded.Stop,
                            tone = TacticalTone.WARN,
                            onClick = onStop,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }

        // Hotspot Starting / Error Status
        if (state.networkMode == NetworkMode.HOTSPOT && state.hotspot.mode == HotspotMode.STARTING) {
            item(key = "hotspot_starting") {
                TacticalCard(borderColor = t.accentBorder) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        TacticalBadge("STARTING HOTSPOT…", tone = TacticalTone.INFO)
                        Text(
                            "Asking Android to open a Local-Only Hotspot and waiting for its IP address.",
                            fontSize = 12.sp,
                            color = t.textMuted,
                        )
                    }
                }
            }
        } else if (state.networkMode == NetworkMode.HOTSPOT && state.hotspot.mode == HotspotMode.ERROR) {
            item(key = "hotspot_error") {
                TacticalCard(borderColor = t.warnBorder, backgroundColor = t.warnSoft) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        TacticalBadge("HOTSPOT UNAVAILABLE", tone = TacticalTone.WARN)
                        Text(
                            state.hotspot.errorMessage.ifBlank { "Android blocked Local-Only Hotspot." },
                            fontSize = 12.sp,
                            color = t.text,
                        )
                        Text(
                            "Tip: Turn on your phone's Personal Hotspot manually, then tap below.",
                            fontSize = 11.5.sp,
                            color = t.textMuted,
                        )
                        TacticalButton(
                            text = "HOTSPOT ALREADY ON? START",
                            leadingIcon = Icons.Rounded.Wifi,
                            tone = TacticalTone.WARN,
                            onClick = onStartExistingHotspot,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }

        // Hotspot Credentials Card (LocalOnlyHotspot) with optional Join QR
        if (state.hotspot.mode == HotspotMode.LOCAL_ONLY && state.hotspot.ssid.isNotBlank()) {
            item(key = "hotspot_creds") {
                var showJoinQr by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
                val wifiQrPayload = remember(state.hotspot.ssid, state.hotspot.password) {
                    val escS = state.hotspot.ssid.replace("\\", "\\\\").replace(";", "\\;").replace(":", "\\:")
                    val escP = state.hotspot.password.replace("\\", "\\\\").replace(";", "\\;").replace(":", "\\:")
                    if (escP.isNotBlank()) "WIFI:T:WPA;S:$escS;P:$escP;;" else "WIFI:T:nopass;S:$escS;;"
                }
                TacticalCard(borderColor = t.ok.copy(alpha = 0.5f)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TacticalBadge("STEP 1 · JOIN HOTSPOT", tone = TacticalTone.OK)
                            TacticalChip(
                                label = if (showJoinQr) "HIDE QR" else "JOIN QR",
                                selected = showJoinQr,
                                onClick = { showJoinQr = !showJoinQr },
                            )
                        }
                        Text(
                            "Connect your PC or iPhone to this hotspot first (no internet needed):",
                            fontSize = 12.sp,
                            color = t.textMuted,
                        )
                        if (showJoinQr) {
                            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                QrMatrixView(
                                    payload = wifiQrPayload,
                                    modifier = Modifier
                                        .size(180.dp)
                                        .background(Color.White, t.chipShape)
                                        .border(1.dp, t.borderStrong, t.chipShape)
                                        .padding(10.dp),
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("NETWORK", fontFamily = FontFamily.Monospace, fontSize = 9.sp, color = t.textDim)
                                Text(state.hotspot.ssid, fontFamily = FontFamily.Monospace, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = t.text)
                            }
                            TacticalButton("COPY", onClick = { onCopy("Hotspot SSID", state.hotspot.ssid) })
                        }
                        if (state.hotspot.password.isNotBlank()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text("PASSWORD", fontFamily = FontFamily.Monospace, fontSize = 9.sp, color = t.textDim)
                                    Text(state.hotspot.password, fontFamily = FontFamily.Monospace, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = t.accent)
                                }
                                TacticalButton("COPY", onClick = { onCopy("Hotspot password", state.hotspot.password) })
                            }
                        }
                    }
                }
            }
        }

        // QR Code & URL Card when running
        if (state.serverRunning) {
            item(key = "qr_card") {
                val activeIface = state.interfaces.firstOrNull { it.ip == state.selectedIp }
                val waitingForApIp = state.networkMode == NetworkMode.HOTSPOT &&
                    (activeIface == null || !activeIface.isHotspotLikely)
                TacticalCard(borderColor = if (waitingForApIp) t.warnBorder else t.border) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (state.networkMode == NetworkMode.HOTSPOT) "STEP 2 · OPEN IN BROWSER" else "SCAN TO CONNECT",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp,
                                color = t.textDim,
                            )
                            val ifaceLabel = activeIface?.let {
                                if (it.isHotspotLikely) "AP · ${it.iface}" else it.iface.uppercase()
                            } ?: "NO IP"
                            TacticalBadge(
                                text = ifaceLabel,
                                tone = if (waitingForApIp) TacticalTone.WARN else TacticalTone.OK,
                            )
                        }

                        if (waitingForApIp && state.selectedIp.isNotBlank()) {
                            Text(
                                "This looks like a Wi-Fi IP, not your Hotspot IP yet. If the other device can't open it, tap Refresh IP or pick the Hotspot interface below.",
                                fontSize = 11.5.sp,
                                color = t.warn,
                            )
                        }

                        if (state.pairingUrl.isNotBlank()) {
                            QrMatrixView(
                                payload = state.pairingUrl,
                                modifier = Modifier
                                    .size(210.dp)
                                    .background(Color.White, t.chipShape)
                                    .border(1.dp, t.borderStrong, t.chipShape)
                                    .padding(12.dp),
                            )
                            Text(
                                text = state.activeUrl,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = t.text,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                TacticalButton(
                                    text = "COPY LINK",
                                    leadingIcon = Icons.Rounded.ContentCopy,
                                    tone = TacticalTone.PRIMARY,
                                    onClick = { onCopy("Pairing link", state.pairingUrl) },
                                    modifier = Modifier.weight(1f),
                                )
                                TacticalButton(
                                    text = "NEW CODE",
                                    leadingIcon = Icons.Rounded.Refresh,
                                    onClick = onRotatePair,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        } else {
                            Text(
                                "Waiting for a local IP address... Turn on Wi-Fi or Hotspot, then tap Refresh IP.",
                                fontSize = 12.sp,
                                color = t.textMuted,
                            )
                            TacticalButton(
                                text = "REFRESH IP",
                                leadingIcon = Icons.Rounded.Refresh,
                                onClick = onRefreshIps,
                            )
                        }

                        if (state.interfaces.size > 1 || state.networkMode == NetworkMode.HOTSPOT) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        "NETWORK INTERFACES",
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 9.sp,
                                        color = t.textDim,
                                    )
                                    TacticalButton("REFRESH IP", onClick = onRefreshIps)
                                }
                                if (state.interfaces.isNotEmpty()) {
                                    Row(
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        state.interfaces.forEach { addr ->
                                            val tag = if (addr.isHotspotLikely) "AP · ${addr.iface}" else addr.iface
                                            TacticalChip(
                                                label = "$tag · ${addr.ip}",
                                                selected = addr.ip == state.selectedIp,
                                                onClick = { onSelectIp(addr.ip) },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Connected & Pending Devices (updated in place with stable keys)
        if (state.sessions.isNotEmpty()) {
            item(key = "devices_hdr") {
                TacticalSectionHeader("DEVICES", "${state.sessions.size}")
            }
            items(state.sessions, key = { "sess_${it.id}" }) { session ->
                TacticalCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = session.deviceName,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = t.text,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = session.remoteIp.ifBlank { "LAN browser" },
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.sp,
                                    color = t.textDim,
                                )
                            }
                            if (session.status == SessionStatus.PENDING) {
                                TacticalBadge("CODE ${session.verifyCode}", tone = TacticalTone.WARN)
                            } else {
                                TacticalBadge("APPROVED", tone = TacticalTone.OK)
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (session.status == SessionStatus.PENDING) {
                                TacticalButton(
                                    text = "APPROVE",
                                    leadingIcon = Icons.Rounded.Check,
                                    tone = TacticalTone.PRIMARY,
                                    onClick = { onApproveSession(session.id) },
                                    modifier = Modifier.weight(1f),
                                )
                                TacticalButton(
                                    text = "DENY",
                                    leadingIcon = Icons.Rounded.Close,
                                    tone = TacticalTone.WARN,
                                    onClick = { onRevokeSession(session.id) },
                                    modifier = Modifier.weight(1f),
                                )
                            } else {
                                TacticalButton(
                                    text = "DISCONNECT",
                                    leadingIcon = Icons.Rounded.Close,
                                    onClick = { onRevokeSession(session.id) },
                                )
                            }
                        }
                    }
                }
            }
        }

        // Active Transfers
        if (state.activeTransfers.isNotEmpty()) {
            item(key = "tx_hdr") {
                TacticalSectionHeader("ACTIVE TRANSFERS", "${state.activeTransfers.size}")
            }
            items(state.activeTransfers, key = { "tx_${it.id}" }) { tx ->
                val pct = if (tx.totalBytes > 0L) {
                    (tx.transferredBytes.toFloat() / tx.totalBytes.toFloat()).coerceIn(0f, 1f)
                } else {
                    0f
                }
                TacticalCard {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = tx.fileName,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = t.text,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${if (tx.direction == TransferDirection.SEND) "OUT" else "IN"} · ${SafePath.formatBytes(tx.transferredBytes)} / ${SafePath.formatBytes(tx.totalBytes)} · ${SafePath.formatSpeed(tx.bytesPerSec)}",
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.sp,
                                    color = t.textDim,
                                )
                            }
                            TacticalButton(
                                text = "STOP",
                                tone = TacticalTone.WARN,
                                onClick = { onAbortTransfer(tx.id) },
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .background(t.border),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(pct)
                                    .height(4.dp)
                                    .background(t.accent),
                            )
                        }
                    }
                }
            }
        }

        if (!state.serverRunning) {
            item(key = "tips") {
                TacticalCard {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            "HOW IT WORKS",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                            color = t.textDim,
                        )
                        Text(
                            "1. Pick files or a folder in the FILES tab.\n" +
                                "2. Start Wi-Fi or Hotspot mode above.\n" +
                                "3. Open the QR link on your laptop or iPhone browser.\n" +
                                "4. Match the 4-digit code and tap Approve.",
                            fontSize = 12.sp,
                            color = t.textMuted,
                            lineHeight = 18.sp,
                        )
                    }
                }
            }
        }
        item { Spacer(Modifier.height(4.dp)) }
    }
}

@Composable
private fun QrMatrixView(
    payload: String,
    modifier: Modifier = Modifier,
) {
    val matrix = remember(payload) {
        runCatching { QrCodeEncoder.encode(payload) }.getOrNull()
    }
    if (matrix == null) return
    Box(modifier = modifier.aspectRatio(1f)) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val n = matrix.size
            val cellW = size.width / n
            val cellH = size.height / n
            for (r in 0 until n) {
                for (c in 0 until n) {
                    if (matrix[r][c]) {
                        drawRect(
                            color = Color.Black,
                            topLeft = Offset(c * cellW, r * cellH),
                            size = Size(cellW + 0.5f, cellH + 0.5f),
                        )
                    }
                }
            }
        }
    }
}
