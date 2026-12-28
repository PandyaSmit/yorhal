package io.github.pandyasmit.yorhal.qylak.ui.auth

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.pandyasmit.yorhal.core.crypto.android.BiometricCapability
import io.github.pandyasmit.yorhal.core.design.backdrop.AuroraCanvasBackdrop
import io.github.pandyasmit.yorhal.core.design.backdrop.AuroraMood
import io.github.pandyasmit.yorhal.core.design.motion.ExpressiveMotion
import io.github.pandyasmit.yorhal.core.design.motion.expressiveEntrance
import io.github.pandyasmit.yorhal.core.design.theme.YorhalGradient
import io.github.pandyasmit.yorhal.core.design.theme.tabular

@Composable
private fun BreathingShieldMark() {
    val context = LocalContext.current
    val reducedMotion = remember(context) { ExpressiveMotion.isReducedMotion(context) }
    val pulseState = if (!reducedMotion) {
        rememberInfiniteTransition(label = "shieldHalo").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Reverse),
            label = "halo",
        )
    } else null

    var bounced by remember { mutableStateOf(false) }
    val bounce by animateFloatAsState(
        targetValue = if (bounced) 1.09f else 1f,
        animationSpec = ExpressiveMotion.fastSpatial(),
        label = "shieldBounce",
    )

    Box(modifier = Modifier.size(116.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val p = pulseState?.value ?: 0.5f
            val r = size.minDimension * (0.40f + p * 0.10f)
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(Color(0xFF5339B8).copy(alpha = 0.34f - p * 0.14f), Color.Transparent),
                ),
                radius = r,
            )
        }
        Box(
            modifier = Modifier
                .size(82.dp)
                .scale(bounce)
                .clip(RoundedCornerShape(26.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF006D87), Color(0xFF5339B8))))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                    bounced = !bounced
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.Shield, contentDescription = "Qylak", tint = Color.White, modifier = Modifier.size(44.dp))
        }
    }
}

@Composable
fun CreateVaultScreen(
    busy: Boolean,
    error: String?,
    onCreate: (CharArray, Boolean) -> Unit,
    onClearError: () -> Unit,
) {
    var pass by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var showPass by remember { mutableStateOf(false) }
    var includeSamples by remember { mutableStateOf(true) }
    var localError by remember { mutableStateOf<String?>(null) }

    Box(Modifier.fillMaxSize()) {
        AuroraCanvasBackdrop(AuroraMood.AUTH)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            BreathingShieldMark()
            Spacer(Modifier.height(10.dp))
            Text("Welcome to Qylak", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold, modifier = Modifier.expressiveEntrance(0))
            Spacer(Modifier.height(6.dp))
            Text(
                "Offline-only encrypted vault.\nZero cloud. Zero INTERNET permission.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.expressiveEntrance(1),
            )
            Spacer(Modifier.height(24.dp))

            Surface(
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f),
                tonalElevation = 4.dp,
                shadowElevation = 8.dp,
                modifier = Modifier.fillMaxWidth().expressiveEntrance(2),
            ) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = pass,
                        onValueChange = { pass = it; localError = null; onClearError() },
                        label = { Text("Master passphrase") },
                        singleLine = true,
                        visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        trailingIcon = {
                            IconButton(onClick = { showPass = !showPass }) {
                                Icon(if (showPass) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, "Toggle visibility")
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = confirm,
                        onValueChange = { confirm = it; localError = null },
                        label = { Text("Confirm passphrase") },
                        singleLine = true,
                        visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Include sample items", style = MaterialTheme.typography.labelLarge)
                            Text("Demo card, live 2FA login, UPI PIN & note", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = includeSamples, onCheckedChange = { includeSamples = it })
                    }
                    val shownError = localError ?: error
                    if (!shownError.isNullOrBlank()) {
                        Text(shownError, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                    }
                    Button(
                        onClick = {
                            when {
                                pass.length < 8 -> localError = "Use at least 8 characters."
                                pass != confirm -> localError = "Passphrases don't match."
                                else -> {
                                    val chars = pass.toCharArray()
                                    pass = ""
                                    confirm = ""
                                    onCreate(chars, includeSamples)
                                }
                            }
                        },
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        if (busy) {
                            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                            Spacer(Modifier.width(10.dp))
                            Text("Encrypting with Argon2id…")
                        } else {
                            Text("Create Encrypted Vault", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun UnlockVaultScreen(
    busy: Boolean,
    error: String?,
    lockoutSec: Int,
    hasBiometric: Boolean,
    biometricReady: Boolean,
    onUnlockPassphrase: (CharArray) -> Unit,
    onUnlockBiometric: () -> Unit,
    onClearError: () -> Unit,
) {
    var pass by remember { mutableStateOf("") }
    var showPass by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize()) {
        AuroraCanvasBackdrop(AuroraMood.AUTH)
        Column(
            modifier = Modifier.fillMaxSize().statusBarsPadding().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            BreathingShieldMark()
            Spacer(Modifier.height(8.dp))
            Text("Qylak", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold, modifier = Modifier.expressiveEntrance(0))
            Text("Encrypted offline vault", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.expressiveEntrance(1))
            Spacer(Modifier.height(24.dp))

            Surface(
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f),
                tonalElevation = 4.dp,
                shadowElevation = 8.dp,
                modifier = Modifier.fillMaxWidth().expressiveEntrance(2),
            ) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = pass,
                        onValueChange = { pass = it; onClearError() },
                        label = { Text("Master passphrase") },
                        singleLine = true,
                        visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        trailingIcon = {
                            IconButton(onClick = { showPass = !showPass }) {
                                Icon(if (showPass) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, "Toggle visibility")
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (lockoutSec > 0) {
                        Text("Locked out — try again in ${lockoutSec}s", style = MaterialTheme.typography.labelLarge.tabular(), color = MaterialTheme.colorScheme.error)
                    } else if (!error.isNullOrBlank()) {
                        Text(error, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                    }
                    Button(
                        onClick = {
                            val chars = pass.toCharArray()
                            pass = ""
                            onUnlockPassphrase(chars)
                        },
                        enabled = !busy && pass.isNotEmpty() && lockoutSec == 0,
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        if (busy) {
                            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                            Spacer(Modifier.width(10.dp))
                            Text("Unlocking…")
                        } else {
                            Text("Unlock Vault")
                        }
                    }
                    if (hasBiometric && biometricReady) {
                        OutlinedButton(
                            onClick = onUnlockBiometric,
                            enabled = !busy,
                            modifier = Modifier.fillMaxWidth().height(50.dp),
                            shape = RoundedCornerShape(16.dp),
                        ) {
                            Icon(Icons.Rounded.Fingerprint, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Unlock with Biometric")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CorruptVaultScreen(reason: String, onWipe: () -> Unit) {
    var confirmWipe by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize()) {
        AuroraCanvasBackdrop(AuroraMood.CORAL)
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(Modifier.size(72.dp).clip(CircleShape).background(MaterialTheme.colorScheme.errorContainer), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Warning, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(36.dp))
            }
            Spacer(Modifier.height(16.dp))
            Text("Vault file cannot be read", style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(8.dp))
            Text(reason, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            Spacer(Modifier.height(24.dp))
            if (!confirmWipe) {
                Button(onClick = { confirmWipe = true }) { Text("Reset & Create New Vault") }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TextButton(onClick = { confirmWipe = false }) { Text("Cancel") }
                    Button(onClick = onWipe) { Text("Confirm Wipe") }
                }
            }
        }
    }
}

@Composable
fun PrivacyVeilOverlay() {
    Box(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            BreathingShieldMark()
            Spacer(Modifier.height(8.dp))
            Text("Qylak Protected", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
    }
}

fun BiometricCapability.isReady(): Boolean = this == BiometricCapability.READY
