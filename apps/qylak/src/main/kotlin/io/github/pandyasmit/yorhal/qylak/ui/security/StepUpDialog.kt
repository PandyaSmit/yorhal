package io.github.pandyasmit.yorhal.qylak.ui.security

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.pandyasmit.yorhal.core.design.components.TacticalButton
import io.github.pandyasmit.yorhal.core.design.components.TacticalTone
import io.github.pandyasmit.yorhal.core.design.theme.LocalYorhalTactical

@Composable
fun StepUpDialog(
    title: String,
    subtitle: String,
    hasBiometric: Boolean,
    hasStepUpPin: Boolean,
    requirePassphraseOnly: Boolean = false,
    stepUpLockoutSec: Int,
    onBiometric: ((String) -> Unit) -> Unit,
    onVerifyPin: (CharArray, (Boolean, String?) -> Unit) -> Unit,
    onVerifyPassphrase: (CharArray, (Boolean, String?) -> Unit) -> Unit,
    onDismiss: () -> Unit,
) {
    val t = LocalYorhalTactical.current
    var usePassphrase by remember(requirePassphraseOnly, hasStepUpPin) {
        mutableStateOf(requirePassphraseOnly || !hasStepUpPin)
    }
    var input by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var verifying by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = t.bgSurface,
        titleContentColor = t.text,
        textContentColor = t.textMuted,
        shape = t.cardShape,
        title = {
            Text(
                text = title.uppercase(),
                fontFamily = FontFamily.Monospace,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(subtitle, fontSize = 12.sp, color = t.textMuted)

                if (hasBiometric && !requirePassphraseOnly) {
                    TacticalButton(
                        text = "USE BIOMETRIC",
                        leadingIcon = Icons.Rounded.Fingerprint,
                        onClick = { onBiometric { msg -> error = msg } },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                OutlinedTextField(
                    value = input,
                    onValueChange = {
                        input = if (usePassphrase) it else it.filter { ch -> ch in '0'..'9' }.take(6)
                        error = null
                    },
                    label = {
                        Text(
                            if (usePassphrase) "Master passphrase" else "6-digit Security PIN",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                        )
                    },
                    singleLine = true,
                    shape = t.chipShape,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = t.accent,
                        unfocusedBorderColor = t.borderStrong,
                        focusedTextColor = t.text,
                        unfocusedTextColor = t.text,
                        cursorColor = t.accent,
                        focusedContainerColor = t.bgInset,
                        unfocusedContainerColor = t.bgInset,
                    ),
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (usePassphrase) KeyboardType.Password else KeyboardType.NumberPassword,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )

                if (!usePassphrase && stepUpLockoutSec > 0) {
                    Text(
                        "PIN LOCKED — WAIT ${stepUpLockoutSec}S",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = t.err,
                    )
                } else if (!error.isNullOrBlank()) {
                    Text(error!!, fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = t.err)
                }

                if (hasStepUpPin && !requirePassphraseOnly) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = {
                            usePassphrase = !usePassphrase
                            input = ""
                            error = null
                        }) {
                            Text(
                                text = if (usePassphrase) "USE 6-DIGIT PIN" else "USE PASSPHRASE",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = t.accent,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TacticalButton(
                text = "VERIFY",
                tone = TacticalTone.PRIMARY,
                enabled = !verifying && input.isNotEmpty() && (usePassphrase || stepUpLockoutSec == 0),
                onClick = {
                    verifying = true
                    val chars = input.toCharArray()
                    input = ""
                    if (usePassphrase) {
                        onVerifyPassphrase(chars) { ok, err ->
                            verifying = false
                            if (!ok) error = err ?: "Verification failed."
                        }
                    } else {
                        onVerifyPin(chars) { ok, err ->
                            verifying = false
                            if (!ok) error = err ?: "Wrong PIN."
                        }
                    }
                },
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("CANCEL", fontFamily = FontFamily.Monospace, fontSize = 10.5.sp, color = t.textMuted)
            }
        },
    )
}
