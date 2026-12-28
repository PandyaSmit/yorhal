package io.github.pandyasmit.yorhal.qylak.ui.auth

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.pandyasmit.yorhal.core.crypto.android.BiometricCapability
import io.github.pandyasmit.yorhal.core.design.backdrop.AuroraCanvasBackdrop
import io.github.pandyasmit.yorhal.core.design.backdrop.AuroraMood
import io.github.pandyasmit.yorhal.core.design.motion.ExpressiveMotion
import io.github.pandyasmit.yorhal.core.design.theme.LocalYorhalExtraColors
import io.github.pandyasmit.yorhal.core.design.theme.tabular
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
internal fun QylakBrandEmblem(
    sizeDp: Int = 78,
    withHalo: Boolean = true,
) {
    val context = LocalContext.current
    val reducedMotion = remember(context) { ExpressiveMotion.isReducedMotion(context) }
    val pulseState = if (withHalo && !reducedMotion) {
        rememberInfiniteTransition(label = "shieldHalo").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Reverse),
            label = "halo",
        )
    } else null

    var bounced by remember { mutableStateOf(false) }
    val bounce by animateFloatAsState(
        targetValue = if (bounced) 1.07f else 1f,
        animationSpec = ExpressiveMotion.fastSpatial(),
        label = "shieldBounce",
    )

    Box(modifier = Modifier.size((if (withHalo) sizeDp + 36 else sizeDp).dp), contentAlignment = Alignment.Center) {
        if (withHalo) {
            Canvas(Modifier.fillMaxSize()) {
                val p = pulseState?.value ?: 0.5f
                val r = size.minDimension * (0.40f + p * 0.10f)
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Color(0xFF5339B8).copy(alpha = 0.30f - p * 0.12f), Color.Transparent),
                    ),
                    radius = r,
                )
            }
        }
        Box(
            modifier = Modifier
                .size(sizeDp.dp)
                .scale(bounce)
                .clip(RoundedCornerShape((sizeDp * 0.31f).dp))
                .background(Brush.linearGradient(listOf(Color(0xFF006D87), Color(0xFF5339B8))))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                    bounced = !bounced
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Shield,
                contentDescription = "Qylak",
                tint = Color.White,
                modifier = Modifier.size((sizeDp * 0.54f).dp),
            )
        }
    }
}

@Composable
fun CreateVaultScreen(
    busy: Boolean,
    error: String?,
    onCreate: (CharArray) -> Unit,
    onClearError: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val extras = LocalYorhalExtraColors.current
    var pass by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var showPass by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }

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

    Box(Modifier.fillMaxSize()) {
        AuroraCanvasBackdrop(AuroraMood.AUTH)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .imePadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            QylakBrandEmblem(sizeDp = 76, withHalo = true)
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Create Qylak",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.ExtraBold,
                color = cs.onBackground,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Offline encrypted vault · Zero cloud",
                style = MaterialTheme.typography.bodyMedium,
                color = cs.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(22.dp))

            Surface(
                shape = RoundedCornerShape(28.dp),
                color = extras.cardSurface,
                contentColor = cs.onSurface,
                tonalElevation = if (extras.isDark) 4.dp else 0.dp,
                shadowElevation = if (extras.isDark) 0.dp else 4.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = pass,
                        onValueChange = { pass = it; localError = null; onClearError() },
                        label = { Text("Master passphrase") },
                        singleLine = true,
                        visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false, imeAction = ImeAction.Next),
                        trailingIcon = {
                            IconButton(onClick = { showPass = !showPass }) {
                                Icon(if (showPass) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, "Toggle visibility")
                            }
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = confirm,
                        onValueChange = { confirm = it; localError = null },
                        label = { Text("Confirm passphrase") },
                        singleLine = true,
                        visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { if (!busy) submit() }),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    val shownError = localError ?: error
                    AnimatedVisibility(visible = !shownError.isNullOrBlank()) {
                        Surface(shape = RoundedCornerShape(12.dp), color = cs.errorContainer, contentColor = cs.onErrorContainer, modifier = Modifier.fillMaxWidth()) {
                            Text(shownError.orEmpty(), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(12.dp))
                        }
                    }
                    Button(
                        onClick = ::submit,
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth().height(54.dp),
                        shape = CircleShape,
                    ) {
                        if (busy) {
                            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.5.dp, color = cs.onPrimary)
                            Spacer(Modifier.width(10.dp))
                            Text("Encrypting…", fontWeight = FontWeight.Bold)
                        } else {
                            Text("Create vault", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = "You'll be offered biometric unlock right after setup.",
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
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
    val cs = MaterialTheme.colorScheme
    val extras = LocalYorhalExtraColors.current
    val haptics = LocalHapticFeedback.current
    val canUseBio = hasBiometric && biometricReady

    var pass by remember { mutableStateOf("") }
    var showPass by remember { mutableStateOf(false) }
    var showPassForm by remember(canUseBio) { mutableStateOf(!canUseBio) }
    var autoPrompted by remember { mutableStateOf(false) }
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

    // Automatically launch BiometricPrompt only once the window is actually RESUMED.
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

    Box(Modifier.fillMaxSize()) {
        AuroraCanvasBackdrop(AuroraMood.AUTH)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .imePadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 24.dp)
                .offset { IntOffset(shakeX.value.roundToInt(), 0) },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            QylakBrandEmblem(sizeDp = 76, withHalo = true)
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Unlock Qylak",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.ExtraBold,
                color = cs.onBackground,
            )
            Text(
                text = "Offline encrypted vault",
                style = MaterialTheme.typography.bodyMedium,
                color = cs.onSurfaceVariant,
            )
            Spacer(Modifier.height(26.dp))

            if (canUseBio) {
                Button(
                    onClick = onUnlockBiometric,
                    enabled = !busy && lockoutSec == 0,
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                ) {
                    Icon(Icons.Rounded.Fingerprint, contentDescription = null, modifier = Modifier.size(24.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Unlock with biometrics", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(10.dp))
                TextButton(onClick = { showPassForm = !showPassForm }) {
                    Text(
                        text = if (showPassForm) "Hide passphrase" else "Use master passphrase instead",
                        color = cs.primary,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Spacer(Modifier.height(8.dp))
            }

            AnimatedVisibility(visible = showPassForm) {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = extras.cardSurface,
                    contentColor = cs.onSurface,
                    tonalElevation = if (extras.isDark) 4.dp else 0.dp,
                    shadowElevation = if (extras.isDark) 0.dp else 4.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedTextField(
                            value = pass,
                            onValueChange = { pass = it; onClearError() },
                            label = { Text("Master passphrase") },
                            enabled = !busy && lockoutSec == 0,
                            isError = !error.isNullOrBlank(),
                            singleLine = true,
                            visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false, imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { submit() }),
                            trailingIcon = {
                                IconButton(onClick = { showPass = !showPass }) {
                                    Icon(if (showPass) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, "Toggle visibility")
                                }
                            },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        AnimatedVisibility(visible = lockoutSec > 0 || !error.isNullOrBlank()) {
                            Surface(shape = RoundedCornerShape(12.dp), color = cs.errorContainer, contentColor = cs.onErrorContainer, modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = if (lockoutSec > 0) "Too many attempts. Try again in ${lockoutSec}s." else error.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall.tabular(),
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(12.dp),
                                )
                            }
                        }
                        Button(
                            onClick = ::submit,
                            enabled = !busy && pass.isNotEmpty() && lockoutSec == 0,
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                            shape = CircleShape,
                        ) {
                            if (busy) {
                                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.5.dp, color = cs.onPrimary)
                                Spacer(Modifier.width(10.dp))
                                Text("Unlocking…", fontWeight = FontWeight.Bold)
                            } else {
                                Text("Unlock", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CorruptVaultScreen(reason: String, onWipe: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    var confirmWipe by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize()) {
        AuroraCanvasBackdrop(AuroraMood.CORAL)
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(Modifier.size(72.dp).clip(CircleShape).background(cs.errorContainer), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Warning, null, tint = cs.error, modifier = Modifier.size(36.dp))
            }
            Spacer(Modifier.height(16.dp))
            Text("Vault file cannot be read", style = MaterialTheme.typography.headlineSmall, color = cs.onBackground)
            Spacer(Modifier.height(8.dp))
            Text(reason, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, textAlign = TextAlign.Center)
            Spacer(Modifier.height(24.dp))
            if (!confirmWipe) {
                Button(onClick = { confirmWipe = true }, shape = CircleShape) { Text("Reset & Create New Vault") }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TextButton(onClick = { confirmWipe = false }) { Text("Cancel") }
                    Button(onClick = onWipe, shape = CircleShape) { Text("Confirm Wipe") }
                }
            }
        }
    }
}

@Composable
fun PrivacyVeilOverlay() {
    val cs = MaterialTheme.colorScheme
    Box(
        modifier = Modifier.fillMaxSize().background(cs.background),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            QylakBrandEmblem(sizeDp = 76, withHalo = true)
            Spacer(Modifier.height(8.dp))
            Text("Qylak Locked", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = cs.onBackground)
        }
    }
}

fun BiometricCapability.isReady(): Boolean = this == BiometricCapability.READY
