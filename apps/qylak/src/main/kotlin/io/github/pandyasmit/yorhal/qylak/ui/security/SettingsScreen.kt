package io.github.pandyasmit.yorhal.qylak.ui.security

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.pandyasmit.yorhal.core.crypto.android.KeySecurityLevel
import io.github.pandyasmit.yorhal.core.design.components.TacticalBadge
import io.github.pandyasmit.yorhal.core.design.components.TacticalButton
import io.github.pandyasmit.yorhal.core.design.components.TacticalCard
import io.github.pandyasmit.yorhal.core.design.components.TacticalChip
import io.github.pandyasmit.yorhal.core.design.components.TacticalHeaderIconButton
import io.github.pandyasmit.yorhal.core.design.components.TacticalSectionHeader
import io.github.pandyasmit.yorhal.core.design.components.TacticalSwitch
import io.github.pandyasmit.yorhal.core.design.components.TacticalTone
import io.github.pandyasmit.yorhal.core.design.motion.ExpressiveMotion
import io.github.pandyasmit.yorhal.core.design.theme.CornerStyle
import io.github.pandyasmit.yorhal.core.design.theme.HomeSectionsLayout
import io.github.pandyasmit.yorhal.core.design.theme.LocalYorhalTactical
import io.github.pandyasmit.yorhal.core.design.theme.TacticalTheme
import io.github.pandyasmit.yorhal.qylak.crypto.VaultAuditReport
import io.github.pandyasmit.yorhal.qylak.model.AppPrefs
import io.github.pandyasmit.yorhal.qylak.model.AutoLockOption
import io.github.pandyasmit.yorhal.qylak.model.ClipboardTimeoutOption
import io.github.pandyasmit.yorhal.qylak.model.ConflictMode
import io.github.pandyasmit.yorhal.qylak.model.ExportFormat
import io.github.pandyasmit.yorhal.qylak.model.MergePreview
import io.github.pandyasmit.yorhal.qylak.ui.backup.BackupInteropSection

private data class AuditFindingRow(
    val title: String,
    val count: Int,
    val ids: Set<String>,
    val tone: TacticalTone,
)

@Composable
fun SettingsScreen(
    prefs: AppPrefs,
    audit: VaultAuditReport,
    itemCount: Int,
    hasBiometric: Boolean,
    keySecurityLevel: KeySecurityLevel,
    biometricReady: Boolean,
    hasStepUpPin: Boolean,
    pendingImport: MergePreview?,
    isEncryptedBackupText: (String) -> Boolean,
    onFilterVaultByIds: (Set<String>) -> Unit,
    onSetTacticalTheme: (TacticalTheme) -> Unit,
    onSetCornerStyle: (CornerStyle) -> Unit,
    onSetSemanticSignals: (Boolean) -> Unit,
    onSetScanlines: (Boolean) -> Unit,
    onSetHomeSectionsLayout: (HomeSectionsLayout) -> Unit,
    onToggleBiometric: (Boolean) -> Unit,
    onSetSkipStepUpWhenUnlocked: (Boolean) -> Unit,
    onSetScreenshotBlock: (Boolean) -> Unit,
    onSetClipboardClear: (Boolean) -> Unit,
    onSetClipboardTimeout: (Int) -> Unit,
    onSetAutoLock: (AutoLockOption) -> Unit,
    onRequestSetStepUpPin: () -> Unit,
    onRequestRemoveStepUpPin: () -> Unit,
    onRequestChangePassphrase: () -> Unit,
    onRequestPassphraseGate: (String, String, () -> Unit) -> Unit,
    onBuildExport: (ExportFormat, CharArray?, (Result<String>) -> Unit) -> Unit,
    onMarkExported: (String) -> Unit,
    onPreviewPlainImport: (String, String, (String) -> Unit) -> Unit,
    onDecryptEncryptedImport: (String, String, CharArray, (String?) -> Unit) -> Unit,
    onCommitImport: (ConflictMode) -> Unit,
    onDismissImportPreview: () -> Unit,
    onShowError: (String) -> Unit,
    onLoadSamples: () -> Unit,
    onLockNow: () -> Unit,
    onWipeVault: () -> Unit,
    contentPadding: PaddingValues,
) {
    val t = LocalYorhalTactical.current
    var showWipeConfirm by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }
    var showReleaseNotes by remember { mutableStateOf(false) }

    val findings = remember(audit) {
        listOf(
            AuditFindingRow("Empty login passwords", audit.emptyPasswordIds.size, audit.emptyPasswordIds.toSet(), TacticalTone.ERR),
            AuditFindingRow("Weak login passwords", audit.weakPasswordIds.size, audit.weakPasswordIds.toSet(), TacticalTone.ERR),
            AuditFindingRow("Reused passwords", audit.reusedPasswordIds.size, audit.reusedPasswordIds.toSet(), TacticalTone.WARN),
            AuditFindingRow("Insecure http:// URLs", audit.insecureHttpIds.size, audit.insecureHttpIds.toSet(), TacticalTone.WARN),
            AuditFindingRow("Weak or reused PINs", audit.weakOrReusedPinIds.size, audit.weakOrReusedPinIds.toSet(), TacticalTone.ERR),
            AuditFindingRow("Expired cards", audit.expiredCardIds.size, audit.expiredCardIds.toSet(), TacticalTone.ERR),
            AuditFindingRow("Cards expiring soon", audit.expiringSoonCardIds.size, audit.expiringSoonCardIds.toSet(), TacticalTone.WARN),
            AuditFindingRow("Logins without 2FA", audit.missing2faIds.size, audit.missing2faIds.toSet(), TacticalTone.INFO),
        ).filter { it.count > 0 }
    }

    val ringSweep by animateFloatAsState(
        targetValue = (audit.score.coerceIn(0, 100) / 100f) * 360f,
        animationSpec = ExpressiveMotion.slowSpatial(),
        label = "healthRing",
    )
    val ringColor = when {
        audit.score >= 85 -> t.ok
        audit.score >= 60 -> t.warn
        else -> t.err
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 14.dp,
            end = 14.dp,
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Header
        item(key = "sec_hdr") {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "SECURITY",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 2.4.sp,
                            color = t.text,
                        )
                        Text(
                            text = "QYLAK v1.1.3 · PRIVATE & LOCAL",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.sp,
                            letterSpacing = 0.8.sp,
                            color = t.textDim,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        TacticalBadge(
                            text = if (audit.totalIssues > 0) "${audit.totalIssues} ALERT" else "CLEAN",
                            tone = if (audit.totalIssues > 0) TacticalTone.WARN else TacticalTone.OK,
                        )
                        TacticalHeaderIconButton(Icons.Rounded.Info, "About & security details", { showAbout = true })
                    }
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(t.border))
            }
        }

        // Audit Ring Hero
        item(key = "audit_ring") {
            TacticalCard {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Box(Modifier.size(74.dp), contentAlignment = Alignment.Center) {
                        Canvas(Modifier.fillMaxSize()) {
                            drawCircle(t.border, style = Stroke(6.dp.toPx()))
                            drawArc(
                                color = ringColor,
                                startAngle = -90f,
                                sweepAngle = ringSweep,
                                useCenter = false,
                                style = Stroke(6.dp.toPx(), cap = StrokeCap.Butt),
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                "${audit.score}",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = t.text,
                            )
                            Text("SCORE", fontFamily = FontFamily.Monospace, fontSize = 7.5.sp, color = t.textDim)
                        }
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = when {
                                audit.score >= 85 -> "Strong vault hygiene"
                                audit.score >= 60 -> "Action suggested"
                                else -> "Hardening required"
                            },
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = t.text,
                        )
                        Text(
                            text = if (findings.isEmpty()) "Zero issues detected across $itemCount local records."
                            else "${findings.size} finding group(s) — tap a row below to filter VAULT.",
                            fontSize = 11.5.sp,
                            color = t.textMuted,
                        )
                    }
                }
            }
        }

        if (findings.isNotEmpty()) {
            item(key = "audit_findings") {
                TacticalCard {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        TacticalSectionHeader("AUDIT FINDINGS", "TAP TO FILTER")
                        findings.forEach { f ->
                            val dotColor = when (f.tone) {
                                TacticalTone.ERR -> t.err
                                TacticalTone.WARN -> t.warn
                                TacticalTone.INFO -> t.info
                                else -> t.accent
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(t.bgInset, t.chipShape)
                                    .border(1.dp, t.border, t.chipShape)
                                    .clickable { onFilterVaultByIds(f.ids) }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Box(Modifier.size(7.dp).background(dotColor))
                                    Text(f.title, fontSize = 12.sp, color = t.text)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("${f.count}", fontFamily = FontFamily.Monospace, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = dotColor)
                                    Icon(Icons.Rounded.ChevronRight, null, modifier = Modifier.size(16.dp), tint = t.textDim)
                                }
                            }
                        }
                    }
                }
            }
        }

        // APPEARANCE & TACTICAL CONFIG
        item(key = "sec_theme_hdr") {
            TacticalSectionHeader("DISPLAY & TACTICAL CONFIG", prefs.tacticalTheme.label)
        }
        item(key = "appearance_card") {
            TacticalCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // 4x2 Theme Grid (8 presets: 5 Tactical + 3 Ecosystem Comparison)
                    Text("COLOR MODE (8 PRESETS)", fontFamily = FontFamily.Monospace, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp, color = t.textDim)
                    val themeRows = TacticalTheme.entries.chunked(4)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        themeRows.forEach { row ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                row.forEach { theme ->
                                    val active = prefs.tacticalTheme == theme
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(t.chipShape)
                                            .background(if (active) t.accentSoft else t.bgInset, t.chipShape)
                                            .border(1.dp, if (active) t.accent else t.border, t.chipShape)
                                            .clickable { onSetTacticalTheme(theme) }
                                            .padding(horizontal = 4.dp, vertical = 7.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Box(
                                            Modifier
                                                .size(14.dp)
                                                .background(theme.swatch)
                                                .border(1.dp, if (theme.isDark) Color.White.copy(alpha = 0.35f) else Color.Black.copy(alpha = 0.35f)),
                                        )
                                        Text(
                                            text = theme.shortLabel,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 8.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (active) t.accent else t.textMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Corner Style
                    Text("CORNER GEOMETRY", fontFamily = FontFamily.Monospace, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp, color = t.textDim)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CornerStyle.entries.forEach { style ->
                            TacticalChip(
                                label = style.label,
                                selected = prefs.cornerStyle == style,
                                onClick = { onSetCornerStyle(style) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    // Home Sections Layout Switcher (COMPACT vs GRID)
                    Text("HOME LAYOUT", fontFamily = FontFamily.Monospace, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp, color = t.textDim)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        HomeSectionsLayout.entries.forEach { layout ->
                            TacticalChip(
                                label = layout.label,
                                selected = prefs.homeSectionsLayout == layout,
                                onClick = { onSetHomeSectionsLayout(layout) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    Box(Modifier.fillMaxWidth().height(1.dp).background(t.border))

                    // Semantic Signal Colors toggle
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f).padding(end = 10.dp)) {
                            Text("Status highlight colors", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = t.text)
                            Text("Show green, amber & red alerts inside monochrome themes", fontFamily = FontFamily.Monospace, fontSize = 9.5.sp, color = t.textDim)
                        }
                        TacticalSwitch(checked = prefs.semanticSignals, onCheckedChange = onSetSemanticSignals)
                    }

                    // Scanline Overlay toggle
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f).padding(end = 10.dp)) {
                            Text("Subtle scanline texture", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = t.text)
                            Text(
                                if (t.isDark) "Fine horizontal lines on dark themes" else "Off on light themes",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 9.5.sp,
                                color = t.textDim,
                            )
                        }
                        TacticalSwitch(checked = prefs.scanlines, enabled = t.isDark, onCheckedChange = onSetScanlines)
                    }
                }
            }
        }

        // BIOMETRICS & CREDENTIALS
        item(key = "sec_auth_hdr") {
            TacticalSectionHeader("UNLOCK & PASSWORDS", if (hasBiometric) "BIOMETRICS ON" else "PASSPHRASE")
        }
        item(key = "auth_card") {
            TacticalCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f).padding(end = 10.dp)) {
                            Text("Fingerprint or face unlock", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = t.text)
                            Text(
                                when {
                                    hasBiometric -> "Enabled on this device"
                                    biometricReady -> "Available on this device"
                                    else -> "Set up fingerprint or face in phone Settings"
                                },
                                fontFamily = FontFamily.Monospace,
                                fontSize = 9.5.sp,
                                color = t.textDim,
                            )
                        }
                        TacticalSwitch(checked = hasBiometric, enabled = biometricReady || hasBiometric, onCheckedChange = onToggleBiometric)
                    }

                    Box(Modifier.fillMaxWidth().height(1.dp).background(t.border))

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f).padding(end = 10.dp)) {
                            Text("Skip verification while unlocked", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = t.text)
                            Text(
                                "View, copy & edit CVVs and PINs directly once the app is open",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 9.5.sp,
                                color = t.textDim,
                            )
                        }
                        TacticalSwitch(checked = prefs.skipStepUpWhenUnlocked, onCheckedChange = onSetSkipStepUpWhenUnlocked)
                    }

                    Box(Modifier.fillMaxWidth().height(1.dp).background(t.border))

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Quick PIN for CVV & PINs", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = t.text)
                        Text(
                            if (hasStepUpPin) "6-digit PIN required before showing CVVs or PINs" else "Optional 6-digit PIN (otherwise uses master passphrase)",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.5.sp,
                            color = t.textDim,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TacticalButton(
                                text = if (hasStepUpPin) "CHANGE PIN" else "SET 6-DIGIT PIN",
                                tone = TacticalTone.PRIMARY,
                                onClick = onRequestSetStepUpPin,
                            )
                            if (hasStepUpPin) {
                                TacticalButton(text = "REMOVE", tone = TacticalTone.ERR, onClick = onRequestRemoveStepUpPin)
                            }
                        }
                    }

                    TacticalButton(
                        text = "CHANGE MASTER PASSPHRASE",
                        leadingIcon = Icons.Rounded.Key,
                        onClick = onRequestChangePassphrase,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        // PROTECTION
        item(key = "sec_prot_hdr") {
            TacticalSectionHeader("PRIVACY & AUTO-LOCK")
        }
        item(key = "prot_card") {
            TacticalCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f).padding(end = 10.dp)) {
                            Text("Block screenshots", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = t.text)
                            Text("Hide screens from screenshots & app switcher", fontFamily = FontFamily.Monospace, fontSize = 9.5.sp, color = t.textDim)
                        }
                        TacticalSwitch(checked = prefs.blockScreenshots, onCheckedChange = onSetScreenshotBlock)
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("AUTO-LOCK TIMEOUT", fontFamily = FontFamily.Monospace, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = t.textDim)
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            for (opt in AutoLockOption.entries) {
                                TacticalChip(opt.label, prefs.autoLock == opt, { onSetAutoLock(opt) })
                            }
                        }
                    }

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f).padding(end = 10.dp)) {
                            Text("Auto-clear clipboard", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = t.text)
                            Text("Clear copied secrets after a timer", fontFamily = FontFamily.Monospace, fontSize = 9.5.sp, color = t.textDim)
                        }
                        TacticalSwitch(checked = prefs.clipboardClear, onCheckedChange = onSetClipboardClear)
                    }
                    if (prefs.clipboardClear) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            for (opt in ClipboardTimeoutOption.entries) {
                                TacticalChip(opt.label, prefs.clipboardTimeoutSec == opt.seconds, { onSetClipboardTimeout(opt.seconds) })
                            }
                        }
                    }
                }
            }
        }

        // BACKUP & INTEROP (Integrated directly inside SEC)
        item(key = "sec_backup_hdr") {
            TacticalSectionHeader("BACKUP & IMPORT", "LOCAL FILES")
        }
        item(key = "backup_section") {
            BackupInteropSection(
                itemCount = itemCount,
                lastBackupEpochMs = prefs.lastBackupEpochMs,
                pendingImport = pendingImport,
                isEncryptedBackupText = isEncryptedBackupText,
                onRequestPassphraseGate = onRequestPassphraseGate,
                onBuildExport = onBuildExport,
                onMarkExported = onMarkExported,
                onPreviewPlainImport = onPreviewPlainImport,
                onDecryptEncryptedImport = onDecryptEncryptedImport,
                onCommitImport = onCommitImport,
                onDismissImportPreview = onDismissImportPreview,
                onShowError = onShowError,
            )
        }

        // ACTIONS
        item(key = "sec_actions_hdr") {
            TacticalSectionHeader("MORE")
        }
        item(key = "actions_card") {
            TacticalCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TacticalButton(
                        text = "ABOUT & SECURITY DETAILS",
                        leadingIcon = Icons.Rounded.Info,
                        onClick = { showAbout = true },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    TacticalButton(
                        text = "RELEASE NOTES (v$CURRENT_QYLAK_VERSION)",
                        onClick = { showReleaseNotes = true },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    TacticalButton(
                        text = "LOAD SAMPLE ITEMS",
                        leadingIcon = Icons.Rounded.AutoAwesome,
                        onClick = onLoadSamples,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    TacticalButton(
                        text = "LOCK VAULT NOW",
                        leadingIcon = Icons.Rounded.Lock,
                        onClick = onLockNow,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    TacticalButton(
                        text = "WIPE VAULT & RESET",
                        leadingIcon = Icons.Rounded.DeleteForever,
                        tone = TacticalTone.ERR,
                        onClick = { showWipeConfirm = true },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }

    if (showAbout) {
        AboutPrivacyDialog(
            onDismiss = { showAbout = false },
            onOpenReleaseNotes = { showReleaseNotes = true },
        )
    }

    if (showReleaseNotes) {
        ReleaseNotesDialog(onDismiss = { showReleaseNotes = false })
    }

    if (showWipeConfirm) {
        AlertDialog(
            onDismissRequest = { showWipeConfirm = false },
            containerColor = t.bgSurface,
            titleContentColor = t.text,
            textContentColor = t.textMuted,
            shape = t.cardShape,
            title = { Text("WIPE ENTIRE VAULT?", fontFamily = FontFamily.Monospace, fontSize = 14.sp, fontWeight = FontWeight.Bold) },
            text = { Text("Overwrites and deletes vault.enc.json and removes all biometric keys permanently.", fontSize = 12.sp, color = t.textMuted) },
            confirmButton = { TacticalButton("WIPE", tone = TacticalTone.ERR, onClick = { showWipeConfirm = false; onWipeVault() }) },
            dismissButton = { TextButton(onClick = { showWipeConfirm = false }) { Text("CANCEL", fontFamily = FontFamily.Monospace, fontSize = 10.5.sp, color = t.textMuted) } },
        )
    }
}

@Composable
fun SetStepUpPinDialog(onSave: (CharArray, (String?) -> Unit) -> Unit, onDismiss: () -> Unit) {
    val t = LocalYorhalTactical.current
    var pin1 by remember { mutableStateOf("") }
    var pin2 by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = t.accent,
        unfocusedBorderColor = t.borderStrong,
        focusedTextColor = t.text,
        unfocusedTextColor = t.text,
        cursorColor = t.accent,
        focusedContainerColor = t.bgInset,
        unfocusedContainerColor = t.bgInset,
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = t.bgSurface,
        titleContentColor = t.text,
        textContentColor = t.textMuted,
        shape = t.cardShape,
        title = { Text("SET 6-DIGIT REVEAL PIN", fontFamily = FontFamily.Monospace, fontSize = 14.sp, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Protects CVVs and PINs only — cannot unlock the full vault.", fontSize = 12.sp, color = t.textMuted)
                OutlinedTextField(pin1, { pin1 = it.filter { c -> c in '0'..'9' }.take(6); error = null }, label = { Text("New 6-digit PIN") }, singleLine = true, shape = t.chipShape, colors = fieldColors, visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(pin2, { pin2 = it.filter { c -> c in '0'..'9' }.take(6); error = null }, label = { Text("Confirm PIN") }, singleLine = true, shape = t.chipShape, colors = fieldColors, visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), modifier = Modifier.fillMaxWidth())
                if (!error.isNullOrBlank()) Text(error!!, color = t.err, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
            }
        },
        confirmButton = {
            TacticalButton(
                text = "SAVE PIN",
                tone = TacticalTone.PRIMARY,
                onClick = {
                    when {
                        pin1.length != 6 -> error = "PIN must be exactly 6 digits."
                        pin1 != pin2 -> error = "PINs do not match."
                        else -> {
                            val c = pin1.toCharArray(); pin1 = ""; pin2 = ""
                            onSave(c) { err -> if (err == null) onDismiss() else error = err }
                        }
                    }
                },
            )
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("CANCEL", fontFamily = FontFamily.Monospace, fontSize = 10.5.sp, color = t.textMuted) } },
    )
}

@Composable
fun ChangePassphraseDialog(onSave: (CharArray, (String?) -> Unit) -> Unit, onDismiss: () -> Unit) {
    val t = LocalYorhalTactical.current
    var p1 by remember { mutableStateOf("") }
    var p2 by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = t.accent,
        unfocusedBorderColor = t.borderStrong,
        focusedTextColor = t.text,
        unfocusedTextColor = t.text,
        cursorColor = t.accent,
        focusedContainerColor = t.bgInset,
        unfocusedContainerColor = t.bgInset,
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = t.bgSurface,
        titleContentColor = t.text,
        textContentColor = t.textMuted,
        shape = t.cardShape,
        title = { Text("CHANGE MASTER PASSPHRASE", fontFamily = FontFamily.Monospace, fontSize = 14.sp, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Updates your master passphrase. Turn on fingerprint or face unlock again afterward.", fontSize = 12.sp, color = t.textMuted)
                OutlinedTextField(p1, { p1 = it; error = null }, label = { Text("New passphrase (8+ chars)") }, singleLine = true, shape = t.chipShape, colors = fieldColors, visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(p2, { p2 = it; error = null }, label = { Text("Confirm new passphrase") }, singleLine = true, shape = t.chipShape, colors = fieldColors, visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), modifier = Modifier.fillMaxWidth())
                if (!error.isNullOrBlank()) Text(error!!, color = t.err, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
            }
        },
        confirmButton = {
            TacticalButton(
                text = "ROTATE KEY",
                tone = TacticalTone.PRIMARY,
                onClick = {
                    when {
                        p1.length < 8 -> error = "Use at least 8 characters."
                        p1 != p2 -> error = "Passphrases don't match."
                        else -> {
                            val c = p1.toCharArray(); p1 = ""; p2 = ""
                            onSave(c) { err -> if (err == null) onDismiss() else error = err }
                        }
                    }
                },
            )
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("CANCEL", fontFamily = FontFamily.Monospace, fontSize = 10.5.sp, color = t.textMuted) } },
    )
}
