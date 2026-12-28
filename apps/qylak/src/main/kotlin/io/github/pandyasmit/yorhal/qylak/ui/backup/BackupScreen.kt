package io.github.pandyasmit.yorhal.qylak.ui.backup

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import io.github.pandyasmit.yorhal.core.design.components.YorhalGradientIconTile
import io.github.pandyasmit.yorhal.core.design.motion.expressiveEntrance
import io.github.pandyasmit.yorhal.core.design.theme.YorhalGradient
import io.github.pandyasmit.yorhal.core.design.theme.tabular
import io.github.pandyasmit.yorhal.qylak.data.InteropCodecs
import io.github.pandyasmit.yorhal.qylak.model.ConflictMode
import io.github.pandyasmit.yorhal.qylak.model.ExportFormat
import io.github.pandyasmit.yorhal.qylak.model.MergePreview
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun BackupScreen(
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
    contentPadding: PaddingValues,
) {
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
        if (lastBackupEpochMs <= 0L) "Never backed up"
        else SimpleDateFormat("dd MMM yyyy · HH:mm", Locale.getDefault()).format(Date(lastBackupEpochMs))
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 120.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column(Modifier.expressiveEntrance(0)) {
                Text("Backup & Sync", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onBackground)
                Text("Local files only · zero cloud uploads", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        // Hero status card
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .expressiveEntrance(1)
                    .clip(RoundedCornerShape(26.dp))
                    .background(Brush.linearGradient(listOf(YorhalGradient.LAGOON.spec.start, YorhalGradient.IRIS.spec.end)))
                    .padding(20.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Box(Modifier.size(50.dp).clip(RoundedCornerShape(15.dp)).background(Color.White.copy(alpha = 0.22f)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.CloudDone, null, tint = Color.White, modifier = Modifier.size(26.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        Text("$itemCount items ready", style = MaterialTheme.typography.titleMedium.tabular(), fontWeight = FontWeight.Bold, color = Color.White)
                        Text("Last backup: $lastBackupLabel", style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.88f))
                    }
                }
            }
        }

        // Encrypted export
        item {
            Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth().expressiveEntrance(2)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        YorhalGradientIconTile(Icons.Rounded.Lock, YorhalGradient.MINT, size = 40.dp, iconSize = 20.dp)
                        Column(Modifier.weight(1f)) {
                            Text("Encrypted Backup (Recommended)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("Fresh Argon2id salt & AES-256-GCM DEK. Preserves PINs, colors, 2FA & history.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Button(
                        onClick = {
                            onRequestPassphraseGate("Verify to Export", "Enter master passphrase to export encrypted backup") {
                                showEncryptPassDialog = true
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(Icons.Rounded.FileUpload, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Export .qylak.json")
                    }
                }
            }
        }

        // Interop Import
        item {
            Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth().expressiveEntrance(3)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        YorhalGradientIconTile(Icons.Rounded.FileDownload, YorhalGradient.COBALT, size = 40.dp, iconSize = 20.dp)
                        Column(Modifier.weight(1f)) {
                            Text("Import Backup or Passwords", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("Auto-detects .qylak.json, Bitwarden JSON, or Chrome/Edge/Brave CSV (smart dedup).", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    OutlinedButton(
                        onClick = { openLauncher.launch(arrayOf("*/*")) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(Icons.Rounded.FileDownload, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Choose File to Import")
                    }
                }
            }
        }

        // Portable unencrypted exports
        item {
            Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth().expressiveEntrance(4)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        YorhalGradientIconTile(Icons.Rounded.Warning, YorhalGradient.CORAL, size = 40.dp, iconSize = 20.dp)
                        Column(Modifier.weight(1f)) {
                            Text("Unencrypted Interop Exports", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("Contains readable secrets — delete immediately after importing into another manager.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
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
                        ) { Text("Bitwarden JSON") }

                        OutlinedButton(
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
                        ) { Text("Browser CSV") }
                    }
                }
            }
        }
    }

    if (showEncryptPassDialog) {
        var bp by remember { mutableStateOf("") }
        var bpConfirm by remember { mutableStateOf("") }
        var bpErr by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showEncryptPassDialog = false },
            title = { Text("Backup Passphrase") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Set a passphrase for this encrypted .qylak.json file (8+ chars).", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedTextField(bp, { bp = it; bpErr = null }, label = { Text("Backup passphrase") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(bpConfirm, { bpConfirm = it; bpErr = null }, label = { Text("Confirm passphrase") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), modifier = Modifier.fillMaxWidth())
                    if (!bpErr.isNullOrBlank()) Text(bpErr!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                }
            },
            confirmButton = {
                Button(onClick = {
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
                }) { Text("Save Backup") }
            },
            dismissButton = { TextButton(onClick = { showEncryptPassDialog = false }) { Text("Cancel") } },
        )
    }

    pendingEncImportPair?.let { (fileName, rawJson) ->
        AlertDialog(
            onDismissRequest = { pendingEncImportPair = null },
            title = { Text("Decrypt Backup") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Enter the passphrase used when exporting $fileName.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedTextField(importPass, { importPass = it; importPassErr = null }, label = { Text("Backup passphrase") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), modifier = Modifier.fillMaxWidth())
                    if (!importPassErr.isNullOrBlank()) Text(importPassErr!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val chars = importPass.toCharArray()
                    importPass = ""
                    onDecryptEncryptedImport(fileName, rawJson, chars) { err ->
                        if (err == null) pendingEncImportPair = null else importPassErr = err
                    }
                }) { Text("Decrypt") }
            },
            dismissButton = { TextButton(onClick = { pendingEncImportPair = null }) { Text("Cancel") } },
        )
    }

    pendingImport?.let { preview ->
        AlertDialog(
            onDismissRequest = onDismissImportPreview,
            title = { Text("Import Preview") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${preview.formatLabel} · ${preview.fileName}", style = MaterialTheme.typography.labelLarge)
                    Text("• New items: ${preview.addCount}", style = MaterialTheme.typography.bodyMedium)
                    Text("• Updates matched: ${preview.updateCount}", style = MaterialTheme.typography.bodyMedium)
                    if (preview.olderConflictCount > 0) {
                        Text("• Older conflicts: ${preview.olderConflictCount}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.tertiary)
                    }
                    if (preview.skippedCount > 0) {
                        Text("• Skipped entries: ${preview.skippedCount}", style = MaterialTheme.typography.bodyMedium)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("Conflict policy", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (m in ConflictMode.entries) {
                            FilterChip(selected = conflictMode == m, onClick = { conflictMode = m }, label = { Text(m.label) })
                        }
                    }
                }
            },
            confirmButton = { Button(onClick = { onCommitImport(conflictMode) }) { Text("Merge Items") } },
            dismissButton = { TextButton(onClick = onDismissImportPreview) { Text("Cancel") } },
        )
    }
}
