package io.github.pandyasmit.yorhal.qylak.ui.security

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import io.github.pandyasmit.yorhal.core.design.theme.tabular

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
    var usePassphrase by remember(requirePassphraseOnly, hasStepUpPin) {
        mutableStateOf(requirePassphraseOnly || !hasStepUpPin)
    }
    var input by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var verifying by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

                if (hasBiometric && !requirePassphraseOnly) {
                    OutlinedButton(
                        onClick = { onBiometric { msg -> error = msg } },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.Fingerprint, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Use Biometric")
                    }
                }

                OutlinedTextField(
                    value = input,
                    onValueChange = {
                        input = if (usePassphrase) it else it.filter { ch -> ch in '0'..'9' }.take(6)
                        error = null
                    },
                    label = { Text(if (usePassphrase) "Master passphrase" else "6-digit Security PIN") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (usePassphrase) KeyboardType.Password else KeyboardType.NumberPassword,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )

                if (!usePassphrase && stepUpLockoutSec > 0) {
                    Text(
                        "PIN locked — wait ${stepUpLockoutSec}s",
                        style = MaterialTheme.typography.labelLarge.tabular(),
                        color = MaterialTheme.colorScheme.error,
                    )
                } else if (!error.isNullOrBlank()) {
                    Text(error!!, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                }

                if (hasStepUpPin && !requirePassphraseOnly) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = {
                            usePassphrase = !usePassphrase
                            input = ""
                            error = null
                        }) {
                            Text(if (usePassphrase) "Use 6-digit PIN" else "Use master passphrase")
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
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
            ) {
                Text("Verify")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
