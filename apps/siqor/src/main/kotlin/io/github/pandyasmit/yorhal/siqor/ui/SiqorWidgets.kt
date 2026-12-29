package io.github.pandyasmit.yorhal.siqor.ui

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PersistableBundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.pandyasmit.yorhal.core.design.components.TacticalBadge
import io.github.pandyasmit.yorhal.core.design.components.TacticalButton
import io.github.pandyasmit.yorhal.core.design.components.TacticalCard
import io.github.pandyasmit.yorhal.core.design.components.TacticalSwitch
import io.github.pandyasmit.yorhal.core.design.components.TacticalTone
import io.github.pandyasmit.yorhal.core.design.theme.LocalYorhalTactical
import io.github.pandyasmit.yorhal.core.design.theme.tabularMono
import io.github.pandyasmit.yorhal.siqor.domain.ChannelAnalyzer
import io.github.pandyasmit.yorhal.siqor.domain.QrCodeEncoder
import io.github.pandyasmit.yorhal.siqor.model.Band
import io.github.pandyasmit.yorhal.siqor.model.SecurityType
import io.github.pandyasmit.yorhal.siqor.model.WifiNetwork

object SystemShortcuts {
    fun openWifiPanel(context: Context) {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            Intent(Settings.Panel.ACTION_WIFI)
        } else {
            Intent(Settings.ACTION_WIFI_SETTINGS)
        }
        startSafe(context, intent, Intent(Settings.ACTION_WIFI_SETTINGS))
    }

    fun openWifiSettings(context: Context) {
        startSafe(context, Intent(Settings.ACTION_WIFI_SETTINGS))
    }

    fun openTetheringSettings(context: Context) {
        val primary = Intent().apply {
            setClassName("com.android.settings", "com.android.settings.TetherSettings")
        }
        startSafe(context, primary, Intent(Settings.ACTION_WIRELESS_SETTINGS))
    }

    fun openLocationSettings(context: Context) {
        startSafe(context, Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
    }

    fun openDeveloperOptions(context: Context) {
        startSafe(
            context,
            Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS),
            Intent(Settings.ACTION_SETTINGS),
        )
    }

    fun openAppSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = android.net.Uri.fromParts("package", context.packageName, null)
        }
        startSafe(context, intent)
    }

    fun openRouterAdmin(context: Context, gatewayIp: String) {
        val safe = gatewayIp.trim().filter { it.isDigit() || it == '.' }
        if (safe.isBlank()) return
        val intent = Intent(Intent.ACTION_VIEW, android.net.Uri.parse("http://$safe"))
        startSafe(context, intent)
    }

    fun copySensitive(context: Context, label: String, text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = ClipData.newPlainText(label, text)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            clip.description.extras = PersistableBundle().apply {
                putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
            }
        }
        cm.setPrimaryClip(clip)
    }

    fun copyPlain(context: Context, label: String, text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    fun vibratePing(context: Context, strength01: Float) {
        runCatching {
            val ms = (18L + (strength01.coerceIn(0f, 1f) * 32L)).toLong()
            val amp = (60 + (strength01.coerceIn(0f, 1f) * 190)).toInt().coerceIn(1, 255)
            val vib: Vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
            vib.vibrate(VibrationEffect.createOneShot(ms, amp))
        }
    }

    private fun startSafe(context: Context, primary: Intent, fallback: Intent? = null) {
        primary.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (runCatching { context.startActivity(primary) }.isFailure && fallback != null) {
            fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(fallback) }
        }
    }
}

@Composable
fun KeyValueRow(key: String, value: String, valueColor: Color? = null) {
    val t = LocalYorhalTactical.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = key.uppercase(),
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp,
            letterSpacing = 0.6.sp,
            color = t.textDim,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.tabularMono(),
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = valueColor ?: t.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun SignalBars(rssiDbm: Int, modifier: Modifier = Modifier) {
    val t = LocalYorhalTactical.current
    val bars = ChannelAnalyzer.signalBars(rssiDbm)
    val activeColor = when {
        bars >= 3 -> t.ok
        bars == 2 -> t.warn
        else -> t.err
    }
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        for (i in 1..4) {
            Box(
                Modifier
                    .width(4.dp)
                    .height((5 + i * 4).dp)
                    .background(if (i <= bars) activeColor else t.border),
            )
        }
    }
}

@Composable
fun RssiSparkline(
    samples: List<Int>,
    modifier: Modifier = Modifier,
) {
    val t = LocalYorhalTactical.current
    val lineColor = t.accent
    val guideColor = t.border
    val okColor = t.ok
    val warnColor = t.warn

    Canvas(modifier = modifier.fillMaxWidth().height(76.dp)) {
        val minDbm = -95f
        val maxDbm = -30f
        fun yFor(dbm: Float): Float {
            val norm = ((dbm - minDbm) / (maxDbm - minDbm)).coerceIn(0f, 1f)
            return size.height - (norm * (size.height - 8.dp.toPx())) - 4.dp.toPx()
        }

        // Reference dashed hairlines at -50, -70, -85 dBm
        val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
        drawLine(okColor.copy(alpha = 0.25f), Offset(0f, yFor(-50f)), Offset(size.width, yFor(-50f)), 1f, pathEffect = dash)
        drawLine(warnColor.copy(alpha = 0.25f), Offset(0f, yFor(-70f)), Offset(size.width, yFor(-70f)), 1f, pathEffect = dash)
        drawLine(guideColor.copy(alpha = 0.45f), Offset(0f, yFor(-85f)), Offset(size.width, yFor(-85f)), 1f, pathEffect = dash)

        if (samples.isEmpty()) return@Canvas
        val step = if (samples.size == 1) 0f else size.width / (samples.size - 1).coerceAtLeast(1)
        val path = Path()
        val fill = Path()
        samples.forEachIndexed { idx, dbm ->
            val x = if (samples.size == 1) size.width else idx * step
            val y = yFor(dbm.toFloat())
            if (idx == 0) {
                path.moveTo(x, y)
                fill.moveTo(x, size.height)
                fill.lineTo(x, y)
            } else {
                path.lineTo(x, y)
                fill.lineTo(x, y)
            }
        }
        val lastX = if (samples.size == 1) size.width else (samples.size - 1) * step
        val lastY = yFor(samples.last().toFloat())
        fill.lineTo(lastX, size.height)
        fill.close()

        drawPath(fill, color = lineColor.copy(alpha = 0.14f))
        drawPath(path, color = lineColor, style = Stroke(width = 2.dp.toPx()))
        drawCircle(color = lineColor, radius = 3.5.dp.toPx(), center = Offset(lastX, lastY))
    }
}

@Composable
fun ChannelOverlapGraph(
    band: Band,
    networks: List<WifiNetwork>,
    connectedBssid: String,
    hideWeak: Boolean,
    modifier: Modifier = Modifier,
) {
    val t = LocalYorhalTactical.current
    val palette = listOf(
        t.info, t.warn, t.err, t.ok, Color(0xFFA78BFA), Color(0xFFF472B6), Color(0xFF38BDF8),
    )
    val filtered = remember(band, networks, hideWeak, connectedBssid) {
        networks.filter {
            it.band == band &&
                (!hideWeak || it.rssiDbm >= -85 || it.bssid.equals(connectedBssid, ignoreCase = true))
        }.sortedByDescending { it.rssiDbm }.take(18)
    }

    val axisLabels = when (band) {
        Band.GHZ_2_4 -> listOf(1, 6, 11)
        Band.GHZ_5 -> listOf(36, 48, 64, 100, 128, 149, 165)
        Band.GHZ_6 -> listOf(5, 37, 69, 101, 133, 165, 197, 229)
        Band.UNKNOWN -> emptyList()
    }
    val range = ChannelAnalyzer.bandRangeMhz(band)
    val span = (range.endInclusive - range.start).coerceAtLeast(1f)

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .background(t.bgInset, t.chipShape)
                .border(1.dp, t.border, t.chipShape)
                .padding(horizontal = 8.dp, vertical = 10.dp),
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val minDbm = -98f
                val maxDbm = -30f
                val h = size.height
                val w = size.width

                // Subtle horizontal gridlines
                for (dbm in listOf(-40f, -60f, -80f)) {
                    val norm = ((dbm - minDbm) / (maxDbm - minDbm)).coerceIn(0f, 1f)
                    val gy = h - norm * h
                    drawLine(t.border.copy(alpha = 0.6f), Offset(0f, gy), Offset(w, gy), 1f)
                }

                // Vertical ticks for reference channels
                for (ch in axisLabels) {
                    val freq = ChannelAnalyzer.frequencyFromChannel(band, ch).toFloat()
                    val x = ((freq - range.start) / span).coerceIn(0f, 1f) * w
                    drawLine(t.border.copy(alpha = 0.45f), Offset(x, 0f), Offset(x, h), 1f)
                }

                // Draw non-connected AP curves first, then connected AP on top
                val ordered = filtered.sortedBy { it.bssid.equals(connectedBssid, ignoreCase = true) }
                ordered.forEachIndexed { idx, ap ->
                    val isConn = connectedBssid.isNotBlank() && ap.bssid.equals(connectedBssid, ignoreCase = true)
                    val color = if (isConn) t.accent else palette[idx % palette.size]
                    val center = ChannelAnalyzer.effectiveCenterFreqMhz(ap).toFloat()
                    val peakNorm = ((ap.rssiDbm.coerceIn(-98, -30) - minDbm) / (maxDbm - minDbm))
                    val peakHeight = peakNorm * (h - 6.dp.toPx())
                    val widthMhz = ap.channelWidthMhz.coerceAtLeast(20)
                    val startFreq = center - widthMhz / 2f
                    val endFreq = center + widthMhz / 2f
                    val steps = 28

                    val stroke = Path()
                    val fill = Path()
                    for (s in 0..steps) {
                        val f = startFreq + (endFreq - startFreq) * (s.toFloat() / steps)
                        val curve = ChannelAnalyzer.spectrumCurveY(f, center, widthMhz)
                        val x = ((f - range.start) / span).coerceIn(0f, 1f) * w
                        val y = h - curve * peakHeight
                        if (s == 0) {
                            stroke.moveTo(x, y)
                            fill.moveTo(x, h)
                            fill.lineTo(x, y)
                        } else {
                            stroke.lineTo(x, y)
                            fill.lineTo(x, y)
                        }
                    }
                    val endX = ((endFreq - range.start) / span).coerceIn(0f, 1f) * w
                    fill.lineTo(endX, h)
                    fill.close()

                    drawPath(fill, color.copy(alpha = if (isConn) 0.22f else 0.10f))
                    drawPath(stroke, color, style = Stroke(width = if (isConn) 2.5.dp.toPx() else 1.4.dp.toPx()))
                }
            }
            if (filtered.isEmpty()) {
                Text(
                    text = "NO APS IN ${band.label.uppercase()}",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    color = t.textDim,
                    modifier = Modifier.align(Alignment.Center),
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            axisLabels.forEach { ch ->
                Text(
                    text = "CH $ch",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.sp,
                    color = t.textDim,
                )
            }
        }
    }
}

@Composable
fun QrMatrixView(
    payload: String,
    modifier: Modifier = Modifier,
) {
    val matrix = remember(payload) {
        runCatching { QrCodeEncoder.encode(payload) }.getOrNull()
    }
    if (matrix == null) {
        Text("QR too long to encode.", color = LocalYorhalTactical.current.err, fontSize = 12.sp)
        return
    }
    val quiet = 3
    val dim = matrix.size + quiet * 2
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .background(Color.White)
            .border(1.dp, LocalYorhalTactical.current.borderStrong)
            .padding(6.dp),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cellW = size.width / dim
            val cellH = size.height / dim
            for (y in matrix.indices) {
                for (x in matrix[y].indices) {
                    if (matrix[y][x]) {
                        drawRect(
                            color = Color.Black,
                            topLeft = Offset((x + quiet) * cellW, (y + quiet) * cellH),
                            size = Size(cellW + 0.5f, cellH + 0.5f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ShareWifiQrDialog(
    initialSsid: String,
    initialSecurity: SecurityType,
    savedCredentials: List<io.github.pandyasmit.yorhal.siqor.model.SavedWifiCredential>,
    onSave: (String, String, SecurityType) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit,
    onToast: (String) -> Unit,
) {
    val t = LocalYorhalTactical.current
    val context = LocalContext.current
    val initialMatch = remember(initialSsid, savedCredentials) {
        savedCredentials.firstOrNull { initialSsid.isNotBlank() && it.ssid.equals(initialSsid, ignoreCase = true) }
    }
    var ssid by remember { mutableStateOf(initialMatch?.ssid ?: initialSsid) }
    var password by remember { mutableStateOf(initialMatch?.password ?: "") }
    var security by remember { mutableStateOf(initialMatch?.security ?: initialSecurity) }
    var showPass by remember { mutableStateOf(initialMatch != null) }

    val matchingSaved = savedCredentials.firstOrNull {
        ssid.isNotBlank() && it.ssid.equals(ssid.trim(), ignoreCase = true)
    }

    val payload = remember(ssid, password, security) {
        QrCodeEncoder.buildWifiPayload(ssid.ifBlank { "Wi-Fi" }, password, security)
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        TacticalCard(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            borderColor = t.accentBorder,
            contentPadding = 16.dp,
        ) {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("SHARE WI-FI QR", fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = t.accent)
                    Icon(
                        Icons.Outlined.Close,
                        contentDescription = "Close",
                        tint = t.textMuted,
                        modifier = Modifier.size(20.dp).clickable { onDismiss() },
                    )
                }
                if (savedCredentials.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        savedCredentials.take(4).forEach { saved ->
                            val selected = ssid.equals(saved.ssid, ignoreCase = true)
                            TacticalBadge(
                                text = saved.ssid.take(12),
                                tone = if (selected) TacticalTone.PRIMARY else TacticalTone.DEFAULT,
                                modifier = Modifier.clickable {
                                    ssid = saved.ssid
                                    password = saved.password
                                    security = saved.security
                                    showPass = true
                                },
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    QrMatrixView(payload = payload, modifier = Modifier.size(188.dp))
                }
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = ssid,
                    onValueChange = { next ->
                        ssid = next
                        val hit = savedCredentials.firstOrNull { it.ssid.equals(next.trim(), ignoreCase = true) }
                        if (hit != null && password.isEmpty()) {
                            password = hit.password
                            security = hit.security
                            showPass = true
                        }
                    },
                    label = { Text("Network Name (SSID)", fontSize = 12.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(SecurityType.WPA2, SecurityType.WPA3, SecurityType.OPEN).forEach { sec ->
                            val active = security == sec
                            TacticalBadge(
                                text = sec.label,
                                tone = if (active) TacticalTone.PRIMARY else TacticalTone.DEFAULT,
                                modifier = Modifier.clickable { security = sec },
                            )
                        }
                    }
                    if (matchingSaved != null) {
                        Text(
                            text = "REMOVE",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = t.err,
                            modifier = Modifier.clickable {
                                onDelete(matchingSaved.ssid)
                                password = ""
                            },
                        )
                    }
                }
                if (security != SecurityType.OPEN) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Password", fontSize = 12.sp) },
                        singleLine = true,
                        visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            Icon(
                                if (showPass) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                contentDescription = "Toggle password visibility",
                                modifier = Modifier.clickable { showPass = !showPass },
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TacticalButton(
                        text = "Copy",
                        leadingIcon = Icons.Outlined.ContentCopy,
                        enabled = password.isNotBlank() && security != SecurityType.OPEN,
                        onClick = {
                            SystemShortcuts.copySensitive(context, "Wi-Fi Password", password)
                            onToast("Password copied (marked sensitive).")
                        },
                        modifier = Modifier.weight(0.9f),
                    )
                    TacticalButton(
                        text = "Save",
                        tone = TacticalTone.PRIMARY,
                        enabled = ssid.isNotBlank(),
                        onClick = {
                            onSave(ssid, password, security)
                            showPass = true
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (matchingSaved != null) {
                        "Saved locally (encrypted on device). Password stays visible here and in Connection Details."
                    } else {
                        "Android does not share saved Wi-Fi passwords with apps. Tap Save once to keep it encrypted on your phone."
                    },
                    fontSize = 10.5.sp,
                    color = t.textDim,
                    lineHeight = 14.sp,
                )
            }
        }
    }
}

@Composable
fun LinkHealthBreakdownDialog(
    link: io.github.pandyasmit.yorhal.siqor.model.ConnectedLink,
    health: io.github.pandyasmit.yorhal.siqor.model.HealthReport,
    onDismiss: () -> Unit,
) {
    val t = LocalYorhalTactical.current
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
                Text("LINK HEALTH SCORE", fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = t.accent)
                Icon(Icons.Outlined.Close, "Close", tint = t.textMuted, modifier = Modifier.size(20.dp).clickable { onDismiss() })
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (link.isConnected) "${health.score}/100 · ${health.grade}" else "Offline — no Wi-Fi link",
                style = MaterialTheme.typography.titleLarge.tabularMono(),
                color = t.text,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Starts at 100 and subtracts points for real issues on your current connection:",
                fontSize = 11.5.sp,
                color = t.textMuted,
            )
            Spacer(Modifier.height(8.dp))
            KeyValueRow("Signal (up to -40)", if (link.isConnected) "${link.rssiDbm} dBm" else "—")
            KeyValueRow("Band (up to -14)", if (link.isConnected) link.band.label else "—")
            KeyValueRow("Crowding (up to -22)", "Same / overlapping channels")
            KeyValueRow("Security (up to -25)", if (link.isConnected) link.security.label else "—")
            KeyValueRow("Link Speed (up to -12)", if (link.isConnected && link.linkSpeedMbps > 0) "${link.linkSpeedMbps} Mbps" else "—")
            KeyValueRow("Internet (up to -15)", if (link.hasInternet) "OK" else "No internet")
            Spacer(Modifier.height(10.dp))
            if (health.tips.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    health.tips.forEach { tip ->
                        Text("• $tip", fontSize = 11.5.sp, color = t.textMuted, lineHeight = 15.sp)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            TacticalButton("Close", onClick = onDismiss, tone = TacticalTone.PRIMARY, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
fun SignalFinderDialog(
    ssid: String,
    rssiDbm: Int,
    history: List<Int>,
    onDismiss: () -> Unit,
) {
    val t = LocalYorhalTactical.current
    val context = LocalContext.current
    var hapticsEnabled by remember { mutableStateOf(true) }

    LaunchedEffect(rssiDbm, hapticsEnabled) {
        if (hapticsEnabled && rssiDbm > -115) {
            val strength = ((rssiDbm + 95f) / 60f).coerceIn(0f, 1f)
            SystemShortcuts.vibratePing(context, strength)
        }
    }

    val quality = ChannelAnalyzer.signalQualityLabel(rssiDbm)
    val qTone = when {
        rssiDbm >= -60 -> TacticalTone.OK
        rssiDbm >= -75 -> TacticalTone.WARN
        else -> TacticalTone.ERR
    }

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
                Text("SIGNAL FINDER", fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = t.accent)
                Icon(Icons.Outlined.Close, "Close", tint = t.textMuted, modifier = Modifier.size(20.dp).clickable { onDismiss() })
            }
            Spacer(Modifier.height(6.dp))
            Text(ssid.ifBlank { "No Wi-Fi Connected" }, style = MaterialTheme.typography.titleMedium, color = t.text)
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Text(
                    text = if (rssiDbm > -120) "$rssiDbm dBm" else "— dBm",
                    style = MaterialTheme.typography.displaySmall.tabularMono(),
                    color = t.accent,
                )
                TacticalBadge(text = quality, tone = qTone)
            }
            Spacer(Modifier.height(10.dp))
            RssiSparkline(samples = history, modifier = Modifier.height(104.dp))
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Outlined.Vibration, null, tint = t.textMuted, modifier = Modifier.size(16.dp))
                    Text("Haptic ping on signal change", fontSize = 12.sp, color = t.text)
                }
                TacticalSwitch(checked = hapticsEnabled, onCheckedChange = { hapticsEnabled = it })
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Walk slowly around the room. Higher (less negative) dBm values mean stronger signal (e.g., -45 dBm is stronger than -75 dBm).",
                fontSize = 11.sp,
                color = t.textDim,
                lineHeight = 15.sp,
            )
            Spacer(Modifier.height(12.dp))
            TacticalButton("Close", onClick = onDismiss, tone = TacticalTone.PRIMARY, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
fun AboutPermissionsDialog(onDismiss: () -> Unit) {
    val t = LocalYorhalTactical.current
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        TacticalCard(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            borderColor = t.accentBorder,
            contentPadding = 16.dp,
        ) {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("ABOUT & PERMISSIONS", fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = t.accent)
                    Icon(Icons.Outlined.Close, "Close", tint = t.textMuted, modifier = Modifier.size(20.dp).clickable { onDismiss() })
                }
                Text("Siqor v0.3.2 · Yorhal Ecosystem", style = MaterialTheme.typography.titleMedium, color = t.text)
                Text(
                    "Local-first Wi-Fi analyzer, roaming & traceroute diagnostics, home-screen widget, and dependable hotspot workbench. Zero analytics, zero cloud sync, zero ads. The optional Speed Test contacts speed.cloudflare.com over HTTPS only when you tap Run.",
                    fontSize = 12.sp,
                    color = t.textMuted,
                    lineHeight = 17.sp,
                )
                KeyValueRow("Package", "io.github.pandyasmit.yorhal.siqor")
                KeyValueRow("Saved Hotspot Crypto", "Android Keystore AES-256-GCM")
                KeyValueRow("QR Generator", "Built-in ISO/IEC 18004 (ECC M)")
                KeyValueRow("Backup Policy", "Disabled (local device only)")
                Spacer(Modifier.height(4.dp))
                Text("WHY PERMISSIONS ARE NEEDED", fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = t.textDim, letterSpacing = 0.8.sp)
                Text(
                    "• Location & Nearby Wi-Fi: Required by Android to return real Wi-Fi scan results, BSSIDs, and start Local-Only Hotspot.\n" +
                        "• Foreground Service & Notifications: Used only when you start the Hotspot Watchdog for live stats and alerts.\n" +
                        "• Network / Multicast / Internet: Used strictly on your local LAN/hotspot subnet for best-effort device discovery (mDNS / ping).\n" +
                        "• Vibrate: Optional haptic ping inside Signal Finder.",
                    fontSize = 11.5.sp,
                    color = t.textMuted,
                    lineHeight = 16.sp,
                )
                Spacer(Modifier.height(4.dp))
                Text("ANDROID OS LIMITATIONS", fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = t.textDim, letterSpacing = 0.8.sp)
                Text(
                    "• Wi-Fi scanning is limited to 4 scans per 2 min unless you disable scan throttling in Developer Options.\n" +
                        "• Android 10+ blocks apps from reading /proc/net/arp, so silent hotspot clients that drop probes/mDNS cannot be listed without root.\n" +
                        "• Stock Android does not let normal apps toggle the system internet hotspot silently or kick another client directly — Siqor pairs 1-tap Router Admin / Tethering Settings with local labels & Watchdog.",
                    fontSize = 11.5.sp,
                    color = t.textMuted,
                    lineHeight = 16.sp,
                )
                Spacer(Modifier.height(6.dp))
                TacticalButton("Close", onClick = onDismiss, tone = TacticalTone.PRIMARY, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
fun DeviceManageDialog(
    ip: String,
    detectedName: String,
    scope: String,
    existingLabel: io.github.pandyasmit.yorhal.siqor.model.SavedDeviceLabel?,
    isHotspotMode: Boolean,
    gatewayIp: String,
    serviceHint: String = "",
    latencyMs: Int? = null,
    onSaveLabel: (String, String, String, io.github.pandyasmit.yorhal.siqor.model.DeviceTrust) -> Unit,
    onDeleteLabel: (String) -> Unit,
    onDismiss: () -> Unit,
    onToast: (String) -> Unit,
    extraContent: @Composable () -> Unit = {},
) {
    val t = LocalYorhalTactical.current
    val context = LocalContext.current
    var nickname by remember(existingLabel, detectedName) {
        mutableStateOf(existingLabel?.nickname ?: "")
    }
    var trust by remember(existingLabel) {
        mutableStateOf(existingLabel?.trust ?: io.github.pandyasmit.yorhal.siqor.model.DeviceTrust.UNKNOWN)
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        TacticalCard(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            borderColor = t.accentBorder,
            contentPadding = 16.dp,
        ) {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        existingLabel?.nickname?.ifBlank { detectedName } ?: detectedName,
                        style = MaterialTheme.typography.titleLarge,
                        color = t.text,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Icon(Icons.Outlined.Close, "Close", tint = t.textMuted, modifier = Modifier.size(20.dp).clickable { onDismiss() })
                }
                KeyValueRow("IPv4", ip)
                if (detectedName.isNotBlank()) KeyValueRow("Detected Name", detectedName)
                if (serviceHint.isNotBlank()) KeyValueRow("mDNS", serviceHint)
                latencyMs?.let { KeyValueRow("Latency", "$it ms") }

                OutlinedTextField(
                    value = nickname,
                    onValueChange = { nickname = it },
                    label = { Text("Nickname (e.g. Work Laptop, TV)", fontSize = 12.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        io.github.pandyasmit.yorhal.siqor.model.DeviceTrust.entries.forEach { st ->
                            val tone = when {
                                trust != st -> TacticalTone.DEFAULT
                                st == io.github.pandyasmit.yorhal.siqor.model.DeviceTrust.TRUSTED -> TacticalTone.OK
                                st == io.github.pandyasmit.yorhal.siqor.model.DeviceTrust.WATCH -> TacticalTone.ERR
                                else -> TacticalTone.PRIMARY
                            }
                            TacticalBadge(
                                text = st.label,
                                tone = tone,
                                modifier = Modifier.clickable { trust = st },
                            )
                        }
                    }
                    if (existingLabel != null) {
                        Text(
                            "CLEAR",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = t.err,
                            modifier = Modifier.clickable {
                                onDeleteLabel(existingLabel.key)
                                nickname = ""
                                trust = io.github.pandyasmit.yorhal.siqor.model.DeviceTrust.UNKNOWN
                            },
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TacticalButton(
                        text = "Copy IP",
                        leadingIcon = Icons.Outlined.ContentCopy,
                        onClick = {
                            SystemShortcuts.copyPlain(context, "Device IP", ip)
                            onToast("IP copied.")
                        },
                        modifier = Modifier.weight(0.85f),
                    )
                    TacticalButton(
                        text = "Save Label",
                        tone = TacticalTone.PRIMARY,
                        onClick = { onSaveLabel(scope, ip, nickname, trust) },
                        modifier = Modifier.weight(1f),
                    )
                }

                extraContent()

                // Real OS-supported removal / blocking paths (no fake kick button)
                if (isHotspotMode) {
                    TacticalButton(
                        text = "Open Tethering Settings",
                        tone = TacticalTone.WARN,
                        onClick = {
                            SystemShortcuts.copyPlain(context, "Hotspot Client IP", ip)
                            onToast("Copied $ip — block or pause device in Settings.")
                            SystemShortcuts.openTetheringSettings(context)
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else if (gatewayIp.isNotBlank() && gatewayIp != "—") {
                    TacticalButton(
                        text = "Block in Router ($gatewayIp)",
                        tone = TacticalTone.WARN,
                        onClick = {
                            SystemShortcuts.copyPlain(context, "LAN Device IP", ip)
                            onToast("Copied $ip — opening router admin.")
                            SystemShortcuts.openRouterAdmin(context, gatewayIp)
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Text(
                    text = if (isHotspotMode) {
                        "Android does not let non-root apps kick a single hotspot client directly. Copy the IP and manage/turn off hotspot in Tethering Settings."
                    } else {
                        "Only your router can kick or block Wi-Fi devices. Tap above to open the router panel with this IP copied."
                    },
                    fontSize = 10.5.sp,
                    color = t.textDim,
                    lineHeight = 14.sp,
                )
            }
        }
    }
}
