package io.github.pandyasmit.yorhal.core.design.backdrop

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import io.github.pandyasmit.yorhal.core.design.motion.ExpressiveMotion
import io.github.pandyasmit.yorhal.core.design.theme.LocalYorhalExtraColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * GPU draw-phase drifting radial aurora backdrop that honors system reduced-motion settings.
 */
@Composable
fun AuroraBackdrop(
    modifier: Modifier = Modifier,
    primaryOrb: Color = MaterialTheme.colorScheme.primary,
    secondaryOrb: Color = MaterialTheme.colorScheme.tertiary,
    tertiaryOrb: Color = Color(0xFF7B5BE0),
    content: @Composable BoxScope.() -> Unit,
) {
    val context = LocalContext.current
    val reducedMotion = remember(context) { ExpressiveMotion.isReducedMotion(context) }
    val isDark = LocalYorhalExtraColors.current.isDark
    val baseColor = MaterialTheme.colorScheme.background

    val phase = if (reducedMotion) {
        0f
    } else {
        val transition = rememberInfiniteTransition(label = "aurora")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 18_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "aurora_phase",
        )
        value
    }

    val orbAlpha = if (isDark) 0.22f else 0.14f

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(baseColor),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val maxDim = maxOf(w, h)

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(primaryOrb.copy(alpha = orbAlpha), Color.Transparent),
                    center = Offset(
                        x = w * (0.20f + 0.08f * sin(phase)),
                        y = h * (0.16f + 0.06f * cos(phase)),
                    ),
                    radius = maxDim * 0.55f,
                ),
                center = Offset(
                    x = w * (0.20f + 0.08f * sin(phase)),
                    y = h * (0.16f + 0.06f * cos(phase)),
                ),
                radius = maxDim * 0.55f,
            )

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(secondaryOrb.copy(alpha = orbAlpha * 0.85f), Color.Transparent),
                    center = Offset(
                        x = w * (0.82f + 0.07f * cos(phase * 1.15f)),
                        y = h * (0.28f + 0.08f * sin(phase * 1.15f)),
                    ),
                    radius = maxDim * 0.48f,
                ),
                center = Offset(
                    x = w * (0.82f + 0.07f * cos(phase * 1.15f)),
                    y = h * (0.28f + 0.08f * sin(phase * 1.15f)),
                ),
                radius = maxDim * 0.48f,
            )

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(tertiaryOrb.copy(alpha = orbAlpha * 0.7f), Color.Transparent),
                    center = Offset(
                        x = w * (0.48f + 0.10f * sin(phase * 0.8f + 1.4f)),
                        y = h * (0.84f + 0.05f * cos(phase * 0.8f + 1.4f)),
                    ),
                    radius = maxDim * 0.52f,
                ),
                center = Offset(
                    x = w * (0.48f + 0.10f * sin(phase * 0.8f + 1.4f)),
                    y = h * (0.84f + 0.05f * cos(phase * 0.8f + 1.4f)),
                ),
                radius = maxDim * 0.52f,
            )
        }
        content()
    }
}
