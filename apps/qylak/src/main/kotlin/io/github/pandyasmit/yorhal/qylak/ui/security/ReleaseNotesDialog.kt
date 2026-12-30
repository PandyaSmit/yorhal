package io.github.pandyasmit.yorhal.qylak.ui.security

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.pandyasmit.yorhal.core.design.components.TacticalBadge
import io.github.pandyasmit.yorhal.core.design.components.TacticalButton
import io.github.pandyasmit.yorhal.core.design.components.TacticalTone
import io.github.pandyasmit.yorhal.core.design.theme.LocalYorhalTactical

const val CURRENT_QYLAK_VERSION = "1.1.5"

data class ReleaseNoteEntry(
    val version: String,
    val title: String,
    val items: List<String>,
)

val QYLAK_RELEASE_NOTES: List<ReleaseNoteEntry> = listOf(
    ReleaseNoteEntry(
        version = "1.1.5",
        title = "CURRENT RELEASE",
        items = listOf(
            "One-tap copy on the home screen (VAULT tab) and search results: tap any row to copy its PIN, password, card number, key, or note directly to the clipboard with haptic feedback and auto-clear.",
            "When filtered by the PINS chip, tapping a card row copies its Card PIN directly (respecting your Skip verification while unlocked setting).",
            "Tap the dedicated Edit button (pencil icon) on the right side of any row to open the editor.",
        ),
    ),
    ReleaseNoteEntry(
        version = "1.1.4",
        title = "CARD COPY & NOTES",
        items = listOf(
            "Tapping a card's CVV or CARD PIN now both copies it to the clipboard and reveals it for 20 seconds (tap again to hide early).",
            "Added in-app Release Notes accessible from SEC → MORE and About & Security, plus a one-time summary after updates.",
        ),
    ),
    ReleaseNoteEntry(
        version = "1.1.3",
        title = "BACKUP FIX",
        items = listOf(
            "Fixed encrypted .qylak.json backup imports falsely reporting a wrong passphrase when a LOGIN record was present.",
            "Added show/hide toggle and disabled autocorrect on backup passphrase fields.",
        ),
    ),
    ReleaseNoteEntry(
        version = "1.1.2",
        title = "PUBLIC READINESS",
        items = listOf(
            "Signed release builds with production keystore and hardened CI checks.",
            "Cleaned sample data and added clear backup/import error messages.",
        ),
    ),
    ReleaseNoteEntry(
        version = "1.1.1",
        title = "THEME & UX POLISH",
        items = listOf(
            "Added option to skip extra verification prompts while the vault is unlocked.",
            "Renamed theme and corner labels to Ocean, Compact/Grid, and Sharp/Rounded; tiles and cards now follow the active theme.",
            "Moved technical security and crypto specs into About & Security.",
        ),
    ),
)

@Composable
fun ReleaseNotesDialog(
    onDismiss: () -> Unit,
    isUpgradePrompt: Boolean = false,
) {
    val t = LocalYorhalTactical.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = t.bgSurface,
        titleContentColor = t.text,
        textContentColor = t.textMuted,
        shape = t.cardShape,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (isUpgradePrompt) "WHAT'S NEW" else "RELEASE NOTES",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp,
                )
                TacticalBadge("v$CURRENT_QYLAK_VERSION", tone = TacticalTone.OK)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                QYLAK_RELEASE_NOTES.forEach { entry ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(t.bgInset, t.chipShape)
                            .border(
                                width = 1.dp,
                                color = if (entry.version == CURRENT_QYLAK_VERSION) t.accentBorder else t.border,
                                shape = t.chipShape,
                            )
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "v${entry.version}",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = t.accent,
                            )
                            Text(
                                text = entry.title,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 8.5.sp,
                                letterSpacing = 0.7.sp,
                                color = t.textDim,
                            )
                        }
                        entry.items.forEach { line ->
                            Text(
                                text = "• $line",
                                fontSize = 11.5.sp,
                                lineHeight = 16.sp,
                                color = t.textMuted,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TacticalButton(
                text = if (isUpgradePrompt) "GOT IT" else "CLOSE",
                tone = TacticalTone.PRIMARY,
                onClick = onDismiss,
            )
        },
    )
}
