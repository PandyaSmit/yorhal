package io.github.pandyasmit.yorhal.qylak.ui.backup

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.pandyasmit.yorhal.core.design.components.TacticalBadge
import io.github.pandyasmit.yorhal.core.design.components.TacticalButton
import io.github.pandyasmit.yorhal.core.design.components.TacticalCard
import io.github.pandyasmit.yorhal.core.design.components.TacticalChip
import io.github.pandyasmit.yorhal.core.design.components.TacticalTone
import io.github.pandyasmit.yorhal.core.design.theme.LocalYorhalTactical
import io.github.pandyasmit.yorhal.qylak.data.InteropCodecs
import io.github.pandyasmit.yorhal.qylak.model.ConflictMode
import io.github.pandyasmit.yorhal.qylak.model.ExportFormat
import io.github.pandyasmit.yorhal.qylak.model.MergePreview
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Reusable Tactical Backup & Interop panel embedded directly inside the SEC tab
 * (supports encrypted .qylak.json export, auto-detected import, Bitwarden JSON, and Chrome CSV).
 */
@Composable
fun BackupInteropSection(
    itemCount: Int,
    lastBackupEpochMs: Long,
    pendingImport: MergePreview?,
    isEncryptedBackupText: (String) -> Boolean,
    onRequestPassphraseGate: (title: String, subtitle: String, onVerified: () -> Unit) -> Unit,
    onBuildExport: (ExportFormat, CharArray?, (Result<String>) -> Unit) -> Unit,
    onMarkExported: (String) -> Unit,
    onPreviewPlainImport: (String, String, (String) -> Unit) -> Unit,
    onDecryptEncryptedImport: (String, String, CharArray, (String?) -> Unit) -> Unit,
    onCommitImport: (ConflictMode) -> Unit,
    onDismissImportPreview: () -> Unit,
    onShowError: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = LocalYorhalTactical.current
    val context = LocalContext.current
    var pendingExportFormat by remember { mutableStateOf<ExportFormat?>(null) }
    var pendingExportContent by remember { mutableStateOf<String?>(null) }
    var showEncryptPassDialog by remember { mutableStateOf(false) }

    var pendingEncImportPair by remember { mutableStateOf<Pair<String, String>?>(null) }
    var importPass by remember { mutableStateOf("") }
    var importPassErr by remember { mutableStateOf<String?>(null) }
    var conflictMode by remember { mutableStateOf(ConflictMode.KEEP_NEWER) }

    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri: Uri? ->
        val content = pendingExportContent
        val fmt = pendingExportFormat
        pendingExportContent = null
        pendingExportFormat = null
        if (uri != null && content != null && fmt != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
                    out.write(content.toByteArray(StandardCharsets.UTF_8))
                    out.flush()
                } ?: error("Unable to open output file.")
            }.onSuccess {
                onMarkExported(fmt.label)
            }.onFailure {
                onShowError(it.message ?: "Export failed.")
            }
        }
    }

    val openLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            val resolver = context.contentResolver
            val name = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            } ?: "import"
            val bytes = resolver.openInputStream(uri)?.use { stream ->
                val buffer = stream.readNBytes((InteropCodecs.MAX_IMPORT_BYTES + 1).toInt())
                if (buffer.size > InteropCodecs.MAX_IMPORT_BYTES) {
                    error("Import file exceeds 16 MB safety limit.")
                }
                buffer
            } ?: error("Unable to read selected file.")
            name to String(bytes, StandardCharsets.UTF_8)
        }.onSuccess { (fileName, text) ->
            if (isEncryptedBackupText(text)) {
                pendingEncImportPair = fileName to text
                importPass = ""
                importPassErr = null
            } else {
                onPreviewPlainImport(fileName, text) { err -> onShowError(err) }
            }
        }.onFailure {
            onShowError(it.message ?: "Could not open file.")
        }
    }

    val lastBackupLabel = remember(lastBackupEpochMs) {
        if (lastBackupEpochMs <= 0L) "NEVER"
        else SimpleDateFormat("dd MMM · HH:mm", Locale.getDefault()).format(Date(lastBackupEpochMs)).uppercase()
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = t.accent,
        unfocusedBorderColor = t.borderStrong,
        focusedTextColor = t.text,
        unfocusedTextColor = t.text,
        cursorColor = t.accent,
        focusedContainerColor = t.bgInset,
        unfocusedContainerColor = t.bgInset,
    )

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TacticalCard {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text("LOCAL BACKUP", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = t.text)
                        Text("$itemCount ITEMS · LAST: $lastBackupLabel", fontFamily = FontFamily.Monospace, fontSize = 9.5.sp, color = t.textDim)
                    }
                    TacticalBadge("OFFLINE", tone = TacticalTone.OK)
                }
                Text(
                    "Saves an encrypted backup file on your device. Keeps PINs, 2FA & history.",
                    fontSize = 11.5.sp,
                    color = t.textMuted,
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TacticalButton(
                        text = "EXPORT .QYLAK.JSON",
                        leadingIcon = Icons.Rounded.FileUpload,
                        tone = TacticalTone.PRIMARY,
                        onClick = {
                            onRequestPassphraseGate("Verify to Export", "Enter master passphrase to export encrypted backup") {
                                showEncryptPassDialog = true
                            }
                        },
                        modifier = Modifier.weight(1.3f),
                    )
                    TacticalButton(
                        text = "IMPORT",
                        leadingIcon = Icons.Rounded.FileDownload,
                        onClick = { openLauncher.launch(arrayOf("*/*")) },
                        modifier = Modifier.weight(0.7f),
                    )
                }
            }
        }

        TacticalCard {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.Warning, null, tint = t.warn, modifier = Modifier.size(16.dp))
                    Text("UNENCRYPTED INTEROP", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = t.text)
                }
                Text(
                    "Readable secrets — delete immediately after migrating to another manager.",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    color = t.textDim,
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TacticalButton(
                        text = "BITWARDEN JSON",
                        tone = TacticalTone.WARN,
                        onClick = {
                            onRequestPassphraseGate("Unencrypted Export", "Re-enter master passphrase to export Bitwarden JSON") {
                                onBuildExport(ExportFormat.BITWARDEN_JSON, null) { res ->
                                    res.onSuccess { text ->
                                        pendingExportFormat = ExportFormat.BITWARDEN_JSON
                                        pendingExportContent = text
                                        saveLauncher.launch("qylak-export.bitwarden.json")
                                    }.onFailure { onShowError(it.message ?: "Export failed") }
                                }
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                    TacticalButton(
                        text = "CHROME CSV",
                        tone = TacticalTone.WARN,
                        onClick = {
                            onRequestPassphraseGate("Unencrypted Export", "Re-enter master passphrase to export Browser CSV") {
                                onBuildExport(ExportFormat.CHROME_LOGIN_CSV, null) { res ->
                                    res.onSuccess { text ->
                                        pendingExportFormat = ExportFormat.CHROME_LOGIN_CSV
                                        pendingExportContent = text
                                        saveLauncher.launch("qylak-logins.csv")
                                    }.onFailure { onShowError(it.message ?: "Export failed") }
                                }
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }

    if (showEncryptPassDialog) {
        var bp by remember { mutableStateOf("") }
        var bpConfirm by remember { mutableStateOf("") }
        var showBp by remember { mutableStateOf(false) }
        var bpErr by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showEncryptPassDialog = false },
            containerColor = t.bgSurface,
            titleContentColor = t.text,
            textContentColor = t.textMuted,
            shape = t.cardShape,
            title = { Text("BACKUP PASSPHRASE", fontFamily = FontFamily.Monospace, fontSize = 14.sp, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Set a passphrase for this encrypted .qylak.json file (8+ chars).", fontSize = 12.sp, color = t.textMuted)
                    OutlinedTextField(
                        value = bp,
                        onValueChange = { bp = it; bpErr = null },
                        label = { Text("Backup passphrase") },
                        singleLine = true,
                        shape = t.chipShape,
                        colors = fieldColors,
                        visualTransformation = if (showBp) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
                        trailingIcon = {
                            IconButton(onClick = { showBp = !showBp }) {
                                Icon(if (showBp) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, "Toggle visibility", tint = t.textMuted)
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = bpConfirm,
                        onValueChange = { bpConfirm = it; bpErr = null },
                        label = { Text("Confirm passphrase") },
                        singleLine = true,
                        shape = t.chipShape,
                        colors = fieldColors,
                        visualTransformation = if (showBp) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (!bpErr.isNullOrBlank()) Text(bpErr!!, color = t.err, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                }
            },
            confirmButton = {
                TacticalButton(
                    text = "SAVE BACKUP",
                    tone = TacticalTone.PRIMARY,
                    onClick = {
                        when {
                            bp.length < 8 -> bpErr = "Use at least 8 characters."
                            bp != bpConfirm -> bpErr = "Passphrases don't match."
                            else -> {
                                val chars = bp.toCharArray()
                                bp = ""; bpConfirm = ""; showEncryptPassDialog = false
                                onBuildExport(ExportFormat.QYLAK_ENCRYPTED, chars) { res ->
                                    res.onSuccess { text ->
                                        pendingExportFormat = ExportFormat.QYLAK_ENCRYPTED
                                        pendingExportContent = text
                                        saveLauncher.launch("qylak-backup.qylak.json")
                                    }.onFailure { onShowError(it.message ?: "Backup failed.") }
                                }
                            }
                        }
                    },
                )
            },
            dismissButton = { TextButton(onClick = { showEncryptPassDialog = false }) { Text("CANCEL", fontFamily = FontFamily.Monospace, fontSize = 10.5.sp, color = t.textMuted) } },
        )
    }

    pendingEncImportPair?.let { (fileName, rawJson) ->
        var showImportPass by remember(fileName) { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { pendingEncImportPair = null },
            containerColor = t.bgSurface,
            titleContentColor = t.text,
            textContentColor = t.textMuted,
            shape = t.cardShape,
            title = { Text("DECRYPT BACKUP", fontFamily = FontFamily.Monospace, fontSize = 14.sp, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Enter the passphrase used when exporting $fileName.", fontSize = 12.sp, color = t.textMuted)
                    OutlinedTextField(
                        value = importPass,
                        onValueChange = { importPass = it; importPassErr = null },
                        label = { Text("Backup passphrase") },
                        singleLine = true,
                        shape = t.chipShape,
                        colors = fieldColors,
                        visualTransformation = if (showImportPass) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
                        trailingIcon = {
                            IconButton(onClick = { showImportPass = !showImportPass }) {
                                Icon(if (showImportPass) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, "Toggle visibility", tint = t.textMuted)
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (!importPassErr.isNullOrBlank()) Text(importPassErr!!, color = t.err, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                }
            },
            confirmButton = {
                TacticalButton(
                    text = "DECRYPT",
                    tone = TacticalTone.PRIMARY,
                    onClick = {
                        val chars = importPass.toCharArray()
                        importPass = ""
                        onDecryptEncryptedImport(fileName, rawJson, chars) { err ->
                            if (err == null) pendingEncImportPair = null else importPassErr = err
                        }
                    },
                )
            },
            dismissButton = { TextButton(onClick = { pendingEncImportPair = null }) { Text("CANCEL", fontFamily = FontFamily.Monospace, fontSize = 10.5.sp, color = t.textMuted) } },
        )
    }

    pendingImport?.let { preview ->
        AlertDialog(
            onDismissRequest = onDismissImportPreview,
            containerColor = t.bgSurface,
            titleContentColor = t.text,
            textContentColor = t.textMuted,
            shape = t.cardShape,
            title = { Text("IMPORT PREVIEW", fontFamily = FontFamily.Monospace, fontSize = 14.sp, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${preview.formatLabel} · ${preview.fileName}", fontFamily = FontFamily.Monospace, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = t.accent)
                    Text("• New items: ${preview.addCount}", fontSize = 12.sp, color = t.text)
                    Text("• Updates matched: ${preview.updateCount}", fontSize = 12.sp, color = t.text)
                    if (preview.olderConflictCount > 0) {
                        Text("• Older conflicts: ${preview.olderConflictCount}", fontSize = 12.sp, color = t.warn)
                    }
                    if (preview.skippedCount > 0) {
                        Text("• Skipped entries: ${preview.skippedCount}", fontSize = 12.sp, color = t.textMuted)
                    }
                    Text("CONFLICT POLICY", fontFamily = FontFamily.Monospace, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = t.textDim)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (m in ConflictMode.entries) {
                            TacticalChip(label = m.label, selected = conflictMode == m, onClick = { conflictMode = m })
                        }
                    }
                }
            },
            confirmButton = {
                TacticalButton(text = "MERGE ITEMS", tone = TacticalTone.PRIMARY, onClick = { onCommitImport(conflictMode) })
            },
            dismissButton = { TextButton(onClick = onDismissImportPreview) { Text("CANCEL", fontFamily = FontFamily.Monospace, fontSize = 10.5.sp, color = t.textMuted) } },
        )
    }
}
