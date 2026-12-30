package io.github.pandyasmit.yorhal.karvo.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.pandyasmit.yorhal.core.design.components.TacticalBadge
import io.github.pandyasmit.yorhal.core.design.components.TacticalButton
import io.github.pandyasmit.yorhal.core.design.components.TacticalCard
import io.github.pandyasmit.yorhal.core.design.components.TacticalItemRow
import io.github.pandyasmit.yorhal.core.design.components.TacticalSectionHeader
import io.github.pandyasmit.yorhal.core.design.components.TacticalTone
import io.github.pandyasmit.yorhal.core.design.theme.LocalYorhalTactical
import io.github.pandyasmit.yorhal.karvo.domain.SafePath
import io.github.pandyasmit.yorhal.karvo.model.KarvoUiState

@Composable
fun FilesScreen(
    state: KarvoUiState,
    onPickFiles: () -> Unit,
    onPickSharedFolder: () -> Unit,
    onClearSharedFolder: () -> Unit,
    onPickReceivedFolder: () -> Unit,
    onClearReceivedFolder: () -> Unit,
    onRemovePickedFile: (String) -> Unit,
    onClearPickedFiles: () -> Unit,
    onRefresh: () -> Unit,
) {
    val t = LocalYorhalTactical.current
    val prefs = state.prefs

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "share_actions") {
            TacticalCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "SHARE FROM ANDROID",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                        color = t.textDim,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TacticalButton(
                            text = "ADD FILES",
                            leadingIcon = Icons.Rounded.Add,
                            tone = TacticalTone.PRIMARY,
                            onClick = onPickFiles,
                            modifier = Modifier.weight(1f),
                        )
                        TacticalButton(
                            text = "SHARED FOLDER",
                            leadingIcon = Icons.Rounded.FolderOpen,
                            onClick = onPickSharedFolder,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (prefs.sharedFolderLabel.isNotBlank()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                "Folder: ${prefs.sharedFolderLabel}",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                color = t.accent,
                            )
                            TacticalButton("CLEAR", onClick = onClearSharedFolder)
                        }
                    }
                }
            }
        }

        item(key = "recv_folder") {
            TacticalCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "SAVE INCOMING UPLOADS TO",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                        color = t.textDim,
                    )
                    Text(
                        text = prefs.receivedFolderLabel.ifBlank { "App folder (Android/data/.../files/received)" },
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.5.sp,
                        color = t.text,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TacticalButton(
                            text = "CHOOSE FOLDER",
                            leadingIcon = Icons.Rounded.CreateNewFolder,
                            onClick = onPickReceivedFolder,
                            modifier = Modifier.weight(1f),
                        )
                        if (prefs.receivedFolderUri.isNotBlank()) {
                            TacticalButton(
                                text = "RESET",
                                onClick = onClearReceivedFolder,
                            )
                        }
                    }
                }
            }
        }

        item(key = "shared_hdr") {
            TacticalSectionHeader("SHARED FILES", "${state.sharedFiles.size}")
        }

        if (state.sharedFiles.isEmpty()) {
            item(key = "shared_empty") {
                TacticalCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "No files shared yet. Tap Add Files or choose a Shared Folder so connected devices can download them.",
                            fontSize = 12.sp,
                            color = t.textMuted,
                        )
                        TacticalButton("REFRESH", leadingIcon = Icons.Rounded.Refresh, onClick = onRefresh)
                    }
                }
            }
        } else {
            val hasPicked = state.sharedFiles.any { !it.fromFolder }
            if (hasPicked) {
                item(key = "clear_picked") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TacticalButton(
                            text = "REFRESH",
                            leadingIcon = Icons.Rounded.Refresh,
                            onClick = onRefresh,
                            modifier = Modifier.weight(1f),
                        )
                        TacticalButton(
                            text = "CLEAR PICKED",
                            leadingIcon = Icons.Rounded.Close,
                            onClick = onClearPickedFiles,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
            items(state.sharedFiles, key = { "sf_${it.id}" }) { file ->
                TacticalItemRow(
                    title = file.name,
                    subtitle = "${SafePath.formatBytes(file.sizeBytes)}${if (file.fromFolder) " · FOLDER" else ""}",
                ) {
                    if (file.fromFolder) {
                        TacticalBadge("FOLDER")
                    } else {
                        TacticalButton("REMOVE", onClick = { onRemovePickedFile(file.id) })
                    }
                }
            }
        }
    }
}
