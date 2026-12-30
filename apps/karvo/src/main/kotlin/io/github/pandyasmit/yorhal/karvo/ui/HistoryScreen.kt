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
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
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
import io.github.pandyasmit.yorhal.karvo.model.TransferRecord
import io.github.pandyasmit.yorhal.karvo.model.TransferStatus
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryScreen(
    records: List<TransferRecord>,
    onClear: () -> Unit,
) {
    val t = LocalYorhalTactical.current
    val fmt = remember { SimpleDateFormat("dd MMM · HH:mm", Locale.getDefault()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "hist_hdr") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                TacticalSectionHeader("TRANSFER LOG", "${records.size}")
            }
        }
        if (records.isEmpty()) {
            item(key = "hist_empty") {
                TacticalCard {
                    Text(
                        "Completed, stopped, and failed transfers will appear here. Everything stays stored locally on your phone.",
                        fontSize = 12.sp,
                        color = t.textMuted,
                    )
                }
            }
        } else {
            item(key = "hist_clear") {
                TacticalButton(
                    text = "CLEAR LOG",
                    leadingIcon = Icons.Rounded.DeleteOutline,
                    onClick = onClear,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            items(records, key = { "h_${it.id}_${it.timestampMs}" }) { r ->
                val time = fmt.format(Date(r.timestampMs))
                val tone = when (r.status) {
                    TransferStatus.COMPLETED -> TacticalTone.OK
                    TransferStatus.ABORTED, TransferStatus.FAILED -> TacticalTone.WARN
                    TransferStatus.ACTIVE -> TacticalTone.INFO
                }
                TacticalItemRow(
                    title = r.fileName,
                    subtitle = "${r.direction.label} · ${SafePath.formatBytes(r.sizeBytes)} · ${r.deviceName} · $time",
                ) {
                    TacticalBadge(r.status.label, tone = tone)
                }
            }
        }
    }
}
