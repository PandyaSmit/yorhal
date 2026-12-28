package io.github.pandyasmit.yorhal.qylak.ui.security

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pin
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import io.github.pandyasmit.yorhal.core.crypto.android.KeySecurityLevel
import io.github.pandyasmit.yorhal.core.design.components.YorhalGradientIconTile
import io.github.pandyasmit.yorhal.core.design.motion.ExpressiveMotion
import io.github.pandyasmit.yorhal.core.design.motion.expressiveEntrance
import io.github.pandyasmit.yorhal.core.design.theme.SeedPalette
import io.github.pandyasmit.yorhal.core.design.theme.ThemeMode
import io.github.pandyasmit.yorhal.core.design.theme.YorhalGradient
import io.github.pandyasmit.yorhal.core.design.theme.tabular
import io.github.pandyasmit.yorhal.qylak.crypto.VaultAuditReport
import io.github.pandyasmit.yorhal.qylak.model.AppPrefs
import io.github.pandyasmit.yorhal.qylak.model.AutoLockOption
import io.github.pandyasmit.yorhal.qylak.model.ClipboardTimeoutOption

private data class AuditFindingRow(
    val title: String,
    val count: Int,
    val ids: Set<String>,
    val color: Color,
)

@Composable
fun SettingsScreen(
    prefs: AppPrefs,
    audit: VaultAuditReport,
    hasBiometric: Boolean,
    keySecurityLevel: KeySecurityLevel,
    biometricReady: Boolean,
    hasStepUpPin: Boolean,
    onFilterVaultByIds: (Set<String>) -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetPalette: (SeedPalette) -> Unit,
    onToggleBiometric: (Boolean) -> Unit,
    onSetScreenshotBlock: (Boolean) -> Unit,
    onSetClipboardClear: (Boolean) -> Unit,
    onSetClipboardTimeout: (Int) -> Unit,
    onSetAutoLock: (AutoLockOption) -> Unit,
    onRequestSetStepUpPin: () -> Unit,
    onRequestRemoveStepUpPin: () -> Unit,
    onRequestChangePassphrase: () -> Unit,
    onLoadSamples: () -> Unit,
    onLockNow: () -> Unit,
    onWipeVault: () -> Unit,
    contentPadding: PaddingValues,
) {
    var showWipeConfirm by remember { mutableStateOf(false) }

    val findings = remember(audit) {
        listOf(
            AuditFindingRow("Empty login passwords", audit.emptyPasswordIds.size, audit.emptyPasswordIds.toSet(), Color(0xFFC23B4B)),
            AuditFindingRow("Weak login passwords", audit.weakPasswordIds.size, audit.weakPasswordIds.toSet(), Color(0xFFC23B4B)),
            AuditFindingRow("Reused passwords", audit.reusedPasswordIds.size, audit.reusedPasswordIds.toSet(), Color(0xFFAD5200)),
            AuditFindingRow("Insecure http:// URLs", audit.insecureHttpIds.size, audit.insecureHttpIds.toSet(), Color(0xFFAD5200)),
            AuditFindingRow("Weak or reused PINs", audit.weakOrReusedPinIds.size, audit.weakOrReusedPinIds.toSet(), Color(0xFF962467)),
            AuditFindingRow("Expired cards", audit.expiredCardIds.size, audit.expiredCardIds.toSet(), Color(0xFFC23B4B)),
            AuditFindingRow("Cards expiring soon", audit.expiringSoonCardIds.size, audit.expiringSoonCardIds.toSet(), Color(0xFFAD5200)),
            AuditFindingRow("Logins without 2FA", audit.missing2faIds.size, audit.missing2faIds.toSet(), Color(0xFF006D87)),
        ).filter { it.count > 0 }
    }

    val ringSweep by animateFloatAsState(
        targetValue = (audit.score.coerceIn(0, 100) / 100f) * 360f,
        animationSpec = ExpressiveMotion.slowSpatial(),
        label = "healthRing",
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 120.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column(Modifier.expressiveEntrance(0)) {
                Text("Security", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onBackground)
                Text("Qylak v1.0.1 · Offline-only · Zero INTERNET", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        // Sweep-gradient health score ring
        item {
            Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth().expressiveEntrance(1)) {
                Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    Box(Modifier.size(86.dp), contentAlignment = Alignment.Center) {
                        Canvas(Modifier.fillMaxSize()) {
                            drawCircle(Color.Gray.copy(alpha = 0.2f), style = Stroke(10.dp.toPx()))
                            drawArc(
                                brush = Brush.sweepGradient(
                                    listOf(Color(0xFF0E765E), Color(0xFF006D87), Color(0xFF5339B8), Color(0xFFC23B4B), Color(0xFF0E765E)),
                                ),
                                startAngle = -90f,
                                sweepAngle = ringSweep,
                                useCenter = false,
                                style = Stroke(10.dp.toPx(), cap = StrokeCap.Round),
                            )
                        }
                        Text("${audit.score}", style = MaterialTheme.typography.headlineSmall.tabular(), fontWeight = FontWeight.ExtraBold)
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            when {
                                audit.score >= 85 -> "Strong vault hygiene"
                                audit.score >= 60 -> "Room to tighten up"
                                else -> "Action recommended"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            if (findings.isEmpty()) "Zero security issues detected." else "${findings.size} finding group(s) — tap below to filter Vault.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        // Tappable audit findings
        if (findings.isNotEmpty()) {
            item {
                SettingsCard {
                    Text("Health Audit Findings", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    findings.forEach { f ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onFilterVaultByIds(f.ids) }
                                .padding(vertical = 8.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Box(Modifier.size(10.dp).clip(CircleShape).background(f.color))
                                Text(f.title, style = MaterialTheme.typography.bodyMedium)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("${f.count}", style = MaterialTheme.typography.labelLarge.tabular(), color = f.color, fontWeight = FontWeight.Bold)
                                Icon(Icons.Rounded.ChevronRight, null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }

        // Appearance
        item {
            SettingsCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    YorhalGradientIconTile(Icons.Rounded.Palette, YorhalGradient.IRIS, size = 40.dp, iconSize = 20.dp)
                    Text("Appearance", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (mode in ThemeMode.entries) {
                        FilterChip(selected = prefs.themeMode == mode, onClick = { onSetThemeMode(mode) }, label = { Text(mode.label) })
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    for (pal in SeedPalette.entries) {
                        FilterChip(
                            selected = prefs.palette == pal,
                            onClick = { onSetPalette(pal) },
                            leadingIcon = { Box(Modifier.size(14.dp).clip(CircleShape).background(pal.lightPreview)) },
                            label = { Text(pal.label) },
                        )
                    }
                }
            }
        }

        // Biometrics & Reveal Lock
        item {
            SettingsCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.weight(1f)) {
                        YorhalGradientIconTile(Icons.Rounded.Fingerprint, YorhalGradient.LAGOON, size = 40.dp, iconSize = 20.dp)
                        Column {
                            Text("Biometric unlock", style = MaterialTheme.typography.titleMedium)
                            Text(
                                when {
                                    hasBiometric -> keySecurityLevel.label
                                    biometricReady -> "Class 3 StrongBox / TEE ready"
                                    else -> "Enroll a strong biometric in Settings"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Switch(checked = hasBiometric, enabled = biometricReady || hasBiometric, onCheckedChange = onToggleBiometric)
                }
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    YorhalGradientIconTile(Icons.Rounded.Pin, YorhalGradient.SUNSET, size = 40.dp, iconSize = 20.dp)
                    Column(Modifier.weight(1f)) {
                        Text("Reveal Lock PIN", style = MaterialTheme.typography.titleMedium)
                        Text(
                            if (hasStepUpPin) "6-digit Argon2id PIN protects CVV & PINs" else "Optional 6-digit PIN (falls back to passphrase)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onRequestSetStepUpPin) { Text(if (hasStepUpPin) "Change PIN" else "Set 6-digit PIN") }
                    if (hasStepUpPin) OutlinedButton(onClick = onRequestRemoveStepUpPin) { Text("Remove") }
                }
                Spacer(Modifier.height(12.dp))
                OutlinedButton(onClick = onRequestChangePassphrase, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.Key, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(8.dp))
                    Text("Change Master Passphrase (Rotates DEK)")
                }
            }
        }

        // Protection controls
        item {
            SettingsCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.weight(1f)) {
                        YorhalGradientIconTile(Icons.Rounded.Screenshot, YorhalGradient.MINT, size = 40.dp, iconSize = 20.dp)
                        Column {
                            Text("Block screenshots", style = MaterialTheme.typography.titleMedium)
                            Text("FLAG_SECURE protection", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Switch(checked = prefs.blockScreenshots, onCheckedChange = onSetScreenshotBlock)
                }
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    YorhalGradientIconTile(Icons.Rounded.Timer, YorhalGradient.COBALT, size = 40.dp, iconSize = 20.dp)
                    Text("Auto-lock after leaving app", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(8.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (opt in AutoLockOption.entries) {
                        FilterChip(selected = prefs.autoLock == opt, onClick = { onSetAutoLock(opt) }, label = { Text(opt.label) })
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Auto-clear clipboard", style = MaterialTheme.typography.titleMedium)
                    Switch(checked = prefs.clipboardClear, onCheckedChange = onSetClipboardClear)
                }
                if (prefs.clipboardClear) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (opt in ClipboardTimeoutOption.entries) {
                            FilterChip(selected = prefs.clipboardTimeoutSec == opt.seconds, onClick = { onSetClipboardTimeout(opt.seconds) }, label = { Text(opt.label) })
                        }
                    }
                }
            }
        }

        // Actions
        item {
            SettingsCard {
                Row(Modifier.fillMaxWidth().clickable { onLoadSamples() }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    YorhalGradientIconTile(Icons.Rounded.AutoAwesome, YorhalGradient.BERRY, size = 38.dp, iconSize = 20.dp)
                    Text("Load sample items", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth().clickable { onLockNow() }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    YorhalGradientIconTile(Icons.Rounded.Lock, YorhalGradient.HARBOR, size = 38.dp, iconSize = 20.dp)
                    Text("Lock vault now", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth().clickable { showWipeConfirm = true }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    YorhalGradientIconTile(Icons.Rounded.DeleteForever, YorhalGradient.CORAL, size = 38.dp, iconSize = 20.dp)
                    Text("Wipe vault & reset", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }

    if (showWipeConfirm) {
        AlertDialog(
            onDismissRequest = { showWipeConfirm = false },
            title = { Text("Wipe entire vault?") },
            text = { Text("Overwrites and deletes vault.enc.json and removes all biometric keys permanently.") },
            confirmButton = { Button(onClick = { showWipeConfirm = false; onWipeVault() }) { Text("Wipe") } },
            dismissButton = { TextButton(onClick = { showWipeConfirm = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) { content() }
    }
}

@Composable
fun SetStepUpPinDialog(onSave: (CharArray, (String?) -> Unit) -> Unit, onDismiss: () -> Unit) {
    var pin1 by remember { mutableStateOf("") }
    var pin2 by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Set 6-digit Reveal Lock PIN") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Protects CVVs and PINs only — cannot unlock the full vault.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(pin1, { pin1 = it.filter { c -> c in '0'..'9' }.take(6); error = null }, label = { Text("New 6-digit PIN") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(pin2, { pin2 = it.filter { c -> c in '0'..'9' }.take(6); error = null }, label = { Text("Confirm PIN") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), modifier = Modifier.fillMaxWidth())
                if (!error.isNullOrBlank()) Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            }
        },
        confirmButton = {
            Button(onClick = {
                when {
                    pin1.length != 6 -> error = "PIN must be exactly 6 digits."
                    pin1 != pin2 -> error = "PINs do not match."
                    else -> { val c = pin1.toCharArray(); pin1 = ""; pin2 = ""; onSave(c) { err -> if (err == null) onDismiss() else error = err } }
                }
            }) { Text("Save PIN") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun ChangePassphraseDialog(onSave: (CharArray, (String?) -> Unit) -> Unit, onDismiss: () -> Unit) {
    var p1 by remember { mutableStateOf("") }
    var p2 by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Change Master Passphrase") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Rotates your vault DEK with fresh Argon2id salt. You'll need to re-enable biometric unlock afterward.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(p1, { p1 = it; error = null }, label = { Text("New passphrase (8+ chars)") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(p2, { p2 = it; error = null }, label = { Text("Confirm new passphrase") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), modifier = Modifier.fillMaxWidth())
                if (!error.isNullOrBlank()) Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            }
        },
        confirmButton = {
            Button(onClick = {
                when {
                    p1.length < 8 -> error = "Use at least 8 characters."
                    p1 != p2 -> error = "Passphrases don't match."
                    else -> { val c = p1.toCharArray(); p1 = ""; p2 = ""; onSave(c) { err -> if (err == null) onDismiss() else error = err } }
                }
            }) { Text("Rotate Key") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
