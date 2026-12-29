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
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.pandyasmit.yorhal.core.design.components.TacticalBadge
import io.github.pandyasmit.yorhal.core.design.components.TacticalButton
import io.github.pandyasmit.yorhal.core.design.components.TacticalTone
import io.github.pandyasmit.yorhal.core.design.theme.LocalYorhalTactical

/**
 * Technical details dialog keeping low-level security, crypto, and permission specs
 * accessible without cluttering day-to-day screens.
 */
@Composable
fun AboutPrivacyDialog(
    onDismiss: () -> Unit,
    onOpenReleaseNotes: (() -> Unit)? = null,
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
            ) {
                Text(
                    text = "ABOUT & SECURITY",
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
                InfoBlock(
                    title = "OFFLINE ONLY",
                    body = "Zero internet access. INTERNET, ACCESS_NETWORK_STATE, and CAMERA permissions are removed from the app manifest. No analytics, cloud sync, or telemetry.",
                )
                InfoBlock(
                    title = "ENCRYPTION",
                    body = "Master passphrase derives a key using Argon2id. Vault records are encrypted locally with AES-256-GCM using a random per-vault Data Encryption Key (DEK). Changing your passphrase rotates the key with a fresh salt.",
                )
                InfoBlock(
                    title = "HARDWARE PROTECTION",
                    body = "Optional biometric unlock binds your vault key to Android Keystore (StrongBox / TEE). Screenshot blocking uses FLAG_SECURE to protect open screens and app-switcher previews.",
                )
                InfoBlock(
                    title = "STANDARDS & AUTO-CLEAR",
                    body = "Generated passwords use SecureRandom. Live 2FA codes follow RFC 6238 TOTP. Card previews follow ISO/IEC 7810 ID-1 (1.586:1). Revealed PINs/CVVs auto-hide after 20s and copied secrets clear from clipboard on timer.",
                )
                InfoBlock(
                    title = "PACKAGE",
                    body = "io.github.pandyasmit.yorhal.qylak\nPart of the Yorhal personal utility suite.",
                )
            }
        },
        confirmButton = {
            TacticalButton(text = "CLOSE", tone = TacticalTone.PRIMARY, onClick = onDismiss)
        },
        dismissButton = if (onOpenReleaseNotes != null) {
            {
                TacticalButton(
                    text = "WHAT'S NEW",
                    onClick = {
                        onDismiss()
                        onOpenReleaseNotes()
                    },
                )
            }
        } else null,
    )
}

@Composable
private fun InfoBlock(title: String, body: String) {
    val t = LocalYorhalTactical.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(t.bgInset, t.chipShape)
            .border(1.dp, t.border, t.chipShape)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = title,
            fontFamily = FontFamily.Monospace,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp,
            color = t.accent,
        )
        Text(
            text = body,
            fontSize = 11.5.sp,
            lineHeight = 16.sp,
            color = t.textMuted,
        )
    }
}
