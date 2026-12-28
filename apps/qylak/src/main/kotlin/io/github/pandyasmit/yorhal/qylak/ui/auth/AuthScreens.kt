package io.github.pandyasmit.yorhal.qylak.ui.auth

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import io.github.pandyasmit.yorhal.core.crypto.android.BiometricCapability
import io.github.pandyasmit.yorhal.core.design.components.TacticalBackdrop
import io.github.pandyasmit.yorhal.core.design.components.TacticalBadge
import io.github.pandyasmit.yorhal.core.design.components.TacticalButton
import io.github.pandyasmit.yorhal.core.design.components.TacticalCard
import io.github.pandyasmit.yorhal.core.design.components.TacticalTone
import io.github.pandyasmit.yorhal.core.design.theme.LocalYorhalTactical
import io.github.pandyasmit.yorhal.qylak.ui.security.AboutPrivacyDialog
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
internal fun QylakBrandEmblem(
    sizeDp: Int = 66,
    @Suppress("UNUSED_PARAMETER") withHalo: Boolean = false,
) {
    val t = LocalYorhalTactical.current
    val shape = t.cardShape
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(shape)
            .background(t.accentSoft, shape)
            .border(1.5.dp, t.accent, shape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.Shield,
            contentDescription = "Qylak",
            tint = t.accent,
            modifier = Modifier.size((sizeDp * 0.5f).dp),
        )
    }
}

@Composable
fun CreateVaultScreen(
    busy: Boolean,
    error: String?,
    onCreate: (CharArray) -> Unit,
    onClearError: () -> Unit,
) {
    val t = LocalYorhalTactical.current
    var pass by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var showPass by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }
    var showAbout by remember { mutableStateOf(false) }

    fun submit() {
        when {
            pass.length < 8 || pass.isBlank() -> localError = "Use at least 8 characters."
            pass != confirm -> localError = "Passphrases don't match."
            else -> {
                val chars = pass.toCharArray()
                pass = ""
                confirm = ""
                onCreate(chars)
            }
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = t.accent,
        unfocusedBorderColor = t.border,
        focusedContainerColor = t.bgInset,
        unfocusedContainerColor = t.bgInset,
        focusedTextColor = t.text,
        unfocusedTextColor = t.text,
        cursorColor = t.accent,
        focusedLabelColor = t.accent,
        unfocusedLabelColor = t.textDim,
    )

    Box(Modifier.fillMaxSize()) {
        TacticalBackdrop()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .imePadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            QylakBrandEmblem(sizeDp = 64)
            Spacer(Modifier.height(14.dp))
            Text(
                text = "CREATE QYLAK",
                fontFamily = FontFamily.Monospace,
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 2.sp,
                color = t.text,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Your private vault on this device",
                fontFamily = FontFamily.Monospace,
                fontSize = 10.5.sp,
                color = t.textDim,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(22.dp))

            TacticalCard(contentPadding = 16.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = pass,
                        onValueChange = { pass = it; localError = null; onClearError() },
                        label = { Text("Master passphrase (min 8)", fontFamily = FontFamily.Monospace, fontSize = 11.sp) },
                        singleLine = true,
                        visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false, imeAction = ImeAction.Next),
                        trailingIcon = {
                            IconButton(onClick = { showPass = !showPass }) {
                                Icon(if (showPass) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, "Toggle visibility", tint = t.textMuted)
                            }
                        },
                        shape = t.chipShape,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = confirm,
                        onValueChange = { confirm = it; localError = null },
                        label = { Text("Confirm passphrase", fontFamily = FontFamily.Monospace, fontSize = 11.sp) },
                        singleLine = true,
                        visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { if (!busy) submit() }),
                        shape = t.chipShape,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    val shownError = localError ?: error
                    AnimatedVisibility(visible = !shownError.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(t.errSoft, t.chipShape)
                                .border(1.dp, t.err, t.chipShape)
                                .padding(10.dp),
                        ) {
                            Text(shownError.orEmpty(), fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = t.err)
                        }
                    }
                    if (busy) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = t.accent)
                            Spacer(Modifier.size(10.dp))
                            Text("ENCRYPTING...", fontFamily = FontFamily.Monospace, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = t.accent)
                        }
                    } else {
                        TacticalButton(
                            text = "CREATE VAULT",
                            onClick = ::submit,
                            tone = TacticalTone.PRIMARY,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = "You can turn on fingerprint or face unlock right after setup.",
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                color = t.textDim,
                textAlign = TextAlign.Center,
            )
            TextButton(onClick = { showAbout = true }) {
                Icon(Icons.Rounded.Info, contentDescription = null, tint = t.textMuted, modifier = Modifier.size(14.dp))
                Spacer(Modifier.size(6.dp))
                Text("ABOUT & SECURITY", fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = t.textMuted)
            }
        }
    }
    if (showAbout) AboutPrivacyDialog(onDismiss = { showAbout = false })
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
    val t = LocalYorhalTactical.current
    val haptics = LocalHapticFeedback.current
    val canUseBio = hasBiometric && biometricReady

    var pass by remember { mutableStateOf("") }
    var showPass by remember { mutableStateOf(false) }
    var showPassForm by remember(canUseBio) { mutableStateOf(!canUseBio) }
    var autoPrompted by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }
    val shakeX = remember { Animatable(0f) }
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(error) {
        if (!error.isNullOrBlank()) {
            showPassForm = true
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            for (x in listOf(-14f, 12f, -9f, 7f, -4f, 0f)) {
                shakeX.animateTo(x, tween(42))
            }
        }
    }

    // Auto-launch BiometricPrompt only once the window is actually RESUMED.
    LaunchedEffect(canUseBio, lockoutSec, lifecycleOwner) {
        if (!autoPrompted && canUseBio && lockoutSec == 0) {
            lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                if (!autoPrompted) {
                    delay(120L)
                    if (!autoPrompted && canUseBio && lockoutSec == 0) {
                        autoPrompted = true
                        onUnlockBiometric()
                    }
                }
            }
        }
    }

    fun submit() {
        if (pass.isEmpty() || busy || lockoutSec > 0) return
        val chars = pass.toCharArray()
        pass = ""
        onUnlockPassphrase(chars)
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = t.accent,
        unfocusedBorderColor = t.border,
        focusedContainerColor = t.bgInset,
        unfocusedContainerColor = t.bgInset,
        focusedTextColor = t.text,
        unfocusedTextColor = t.text,
        cursorColor = t.accent,
        focusedLabelColor = t.accent,
        unfocusedLabelColor = t.textDim,
    )

    Box(Modifier.fillMaxSize()) {
        TacticalBackdrop()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .imePadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 24.dp)
                .offset { IntOffset(shakeX.value.roundToInt(), 0) },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            QylakBrandEmblem(sizeDp = 68)
            Spacer(Modifier.height(14.dp))
            Text(
                text = "UNLOCK QYLAK",
                fontFamily = FontFamily.Monospace,
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 2.sp,
                color = t.text,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (canUseBio) "Locked · Fingerprint or face ready" else "Locked on this device",
                fontFamily = FontFamily.Monospace,
                fontSize = 10.5.sp,
                color = t.textDim,
            )
            Spacer(Modifier.height(22.dp))

            TacticalCard(contentPadding = 16.dp) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (canUseBio) {
                        TacticalButton(
                            text = "UNLOCK WITH BIOMETRICS",
                            onClick = onUnlockBiometric,
                            enabled = !busy && lockoutSec == 0,
                            tone = TacticalTone.PRIMARY,
                            leadingIcon = Icons.Rounded.Fingerprint,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        TextButton(onClick = { showPassForm = !showPassForm }) {
                            Text(
                                text = if (showPassForm) "HIDE PASSPHRASE" else "USE MASTER PASSPHRASE INSTEAD",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = t.textMuted,
                            )
                        }
                    }

                    AnimatedVisibility(visible = showPassForm) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = pass,
                                onValueChange = { pass = it; onClearError() },
                                label = { Text("Master passphrase", fontFamily = FontFamily.Monospace, fontSize = 11.sp) },
                                enabled = !busy && lockoutSec == 0,
                                isError = !error.isNullOrBlank(),
                                singleLine = true,
                                visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false, imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(onDone = { submit() }),
                                trailingIcon = {
                                    IconButton(onClick = { showPass = !showPass }) {
                                        Icon(if (showPass) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, "Toggle visibility", tint = t.textMuted)
                                    }
                                },
                                shape = t.chipShape,
                                colors = fieldColors,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            AnimatedVisibility(visible = lockoutSec > 0 || !error.isNullOrBlank()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(t.errSoft, t.chipShape)
                                        .border(1.dp, t.err, t.chipShape)
                                        .padding(10.dp),
                                ) {
                                    Text(
                                        text = if (lockoutSec > 0) "Too many attempts. Wait ${lockoutSec}s." else error.orEmpty(),
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.sp,
                                        color = t.err,
                                    )
                                }
                            }
                            if (busy) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = t.accent)
                                    Spacer(Modifier.size(10.dp))
                                    Text("DECRYPTING...", fontFamily = FontFamily.Monospace, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = t.accent)
                                }
                            } else {
                                TacticalButton(
                                    text = "UNLOCK VAULT",
                                    onClick = ::submit,
                                    enabled = pass.isNotEmpty() && lockoutSec == 0,
                                    tone = if (canUseBio) TacticalTone.DEFAULT else TacticalTone.PRIMARY,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            TextButton(onClick = { showAbout = true }) {
                Icon(Icons.Rounded.Info, contentDescription = null, tint = t.textMuted, modifier = Modifier.size(14.dp))
                Spacer(Modifier.size(6.dp))
                Text("ABOUT & SECURITY", fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = t.textMuted)
            }
        }
    }
    if (showAbout) AboutPrivacyDialog(onDismiss = { showAbout = false })
}

@Composable
fun CorruptVaultScreen(reason: String, onWipe: () -> Unit) {
    val t = LocalYorhalTactical.current
    var confirmWipe by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize()) {
        TacticalBackdrop()
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                Modifier.size(64.dp).background(t.errSoft, t.cardShape).border(1.dp, t.err, t.cardShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Warning, null, tint = t.err, modifier = Modifier.size(30.dp))
            }
            Spacer(Modifier.height(16.dp))
            Text("VAULT UNREADABLE", fontFamily = FontFamily.Monospace, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = t.text)
            Spacer(Modifier.height(8.dp))
            Text(reason, fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = t.textMuted, textAlign = TextAlign.Center)
            Spacer(Modifier.height(20.dp))
            if (!confirmWipe) {
                TacticalButton("RESET & CREATE NEW VAULT", onClick = { confirmWipe = true }, tone = TacticalTone.ERR)
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TacticalButton("CANCEL", onClick = { confirmWipe = false })
                    TacticalButton("CONFIRM WIPE", onClick = onWipe, tone = TacticalTone.ERR)
                }
            }
        }
    }
}

@Composable
fun PrivacyVeilOverlay() {
    val t = LocalYorhalTactical.current
    Box(
        modifier = Modifier.fillMaxSize().background(t.bgCanvas),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            QylakBrandEmblem(sizeDp = 64)
            Text("QYLAK // LOCKED", fontFamily = FontFamily.Monospace, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp, color = t.text)
        }
    }
}

fun BiometricCapability.isReady(): Boolean = this == BiometricCapability.READY
