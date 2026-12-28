package io.github.pandyasmit.yorhal.core.design.backdrop

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.pandyasmit.yorhal.core.design.motion.ExpressiveMotion
import io.github.pandyasmit.yorhal.core.design.theme.LocalYorhalExtraColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Context-aware ambient palette moods for Yorhal's living aurora backdrop. */
enum class AuroraMood {
    AUTH,
    HOME,
    BLUE,
    INDIGO,
    BERRY,
    AMBER,
    MINT,
    CORAL,
    IRIS,
    TEAL,
}

@Immutable
private data class AuroraPalette(
    val orbA: Color,
    val orbB: Color,
    val orbC: Color,
    val orbD: Color,
)

private fun paletteFor(mood: AuroraMood): AuroraPalette = when (mood) {
    AuroraMood.AUTH -> AuroraPalette(Color(0xFF19A7CE), Color(0xFF6B5CE0), Color(0xFFF4845F), Color(0xFF2CB58B))
    AuroraMood.HOME -> AuroraPalette(Color(0xFF19A7CE), Color(0xFF6B5CE0), Color(0xFFF4845F), Color(0xFF2CB58B))
    AuroraMood.BLUE -> AuroraPalette(Color(0xFF2567D1), Color(0xFF19A7CE), Color(0xFF5CE1E6), Color(0xFF3E4EB0))
    AuroraMood.INDIGO -> AuroraPalette(Color(0xFF3E4EB0), Color(0xFF0E88A8), Color(0xFF6B5CE0), Color(0xFF5CE1E6))
    AuroraMood.BERRY -> AuroraPalette(Color(0xFF6B5CE0), Color(0xFFC23676), Color(0xFF8F3BAD), Color(0xFF19A7CE))
    AuroraMood.AMBER -> AuroraPalette(Color(0xFFD96B16), Color(0xFFF2992E), Color(0xFFC95134), Color(0xFFF7BC65))
    AuroraMood.MINT -> AuroraPalette(Color(0xFF13866B), Color(0xFF2E8540), Color(0xFF2CB58B), Color(0xFF19A7CE))
    AuroraMood.CORAL -> AuroraPalette(Color(0xFFD95843), Color(0xFFC23676), Color(0xFFF2992E), Color(0xFF6B5CE0))
    AuroraMood.IRIS -> AuroraPalette(Color(0xFF5B4BDB), Color(0xFFC23676), Color(0xFF19A7CE), Color(0xFF8F3BAD))
    AuroraMood.TEAL -> AuroraPalette(Color(0xFF0E88A8), Color(0xFF4536B8), Color(0xFF2CB58B), Color(0xFFC23676))
}

/**
 * Zero-recomposition sibling Canvas aurora backdrop:
 * - Reads animation phases strictly inside the Canvas draw lambda (smooth 60–120 fps).
 * - Uses 4 organic Lissajous-drifting radial orbs + 6 floating bokeh particles.
 * - Cross-fades smoothly between moods on navigation.
 * - Automatically stays static when Android Reduced Motion is enabled.
 */
@Composable
fun AuroraCanvasBackdrop(
    mood: AuroraMood,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val reducedMotion = remember(context) { ExpressiveMotion.isReducedMotion(context) }
    val isDark = LocalYorhalExtraColors.current.isDark
    val baseBg = MaterialTheme.colorScheme.background

    val target = paletteFor(mood)
    val cA by animateColorAsState(target.orbA, ExpressiveMotion.defaultEffects(), label = "orbA")
    val cB by animateColorAsState(target.orbB, ExpressiveMotion.defaultEffects(), label = "orbB")
    val cC by animateColorAsState(target.orbC, ExpressiveMotion.defaultEffects(), label = "orbC")
    val cD by animateColorAsState(target.orbD, ExpressiveMotion.defaultEffects(), label = "orbD")

    // Store State<Float> without delegating via `by` so per-frame ticks NEVER recompose parents!
    val slowState = if (!reducedMotion) {
        rememberInfiniteTransition(label = "auroraSlow").animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 18_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "slowPhase",
        )
    } else null

    val driftState = if (!reducedMotion) {
        rememberInfiniteTransition(label = "auroraDrift").animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 26_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "driftPhase",
        )
    } else null

    val orbAlpha = if (isDark) 0.24f else 0.16f
    val bokehAlpha = if (isDark) 0.10f else 0.08f

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(baseBg),
    ) {
        val t1 = slowState?.value ?: 0.5f
        val t2 = driftState?.value ?: 1.2f
        val w = size.width
        val h = size.height

        fun softOrb(color: Color, center: Offset, radius: Float, alpha: Float) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(color.copy(alpha = alpha), color.copy(alpha = alpha * 0.35f), Color.Transparent),
                    center = center,
                    radius = radius,
                ),
                radius = radius,
                center = center,
            )
        }

        softOrb(cA, Offset(w * (0.14f + 0.16f * sin(t1)), h * (0.12f + 0.08f * cos(t2))), w * 0.72f, orbAlpha)
        softOrb(cB, Offset(w * (0.88f - 0.15f * cos(t1 + 0.8f)), h * (0.20f + 0.12f * sin(t2 + 1.1f))), w * 0.68f, orbAlpha * 0.95f)
        softOrb(cC, Offset(w * (0.76f + 0.14f * sin(t2 + 2.2f)), h * (0.82f - 0.10f * cos(t1 + 0.5f))), w * 0.62f, orbAlpha * 0.78f)
        softOrb(cD, Offset(w * (0.18f + 0.12f * cos(t2 + 1.9f)), h * (0.76f + 0.09f * sin(t1 + 1.4f))), w * 0.58f, orbAlpha * 0.75f)

        val seeds = arrayOf(
            floatArrayOf(0.22f, 0.34f, 22f, 1.0f),
            floatArrayOf(0.78f, 0.42f, 16f, 2.1f),
            floatArrayOf(0.46f, 0.16f, 14f, 3.2f),
            floatArrayOf(0.12f, 0.60f, 18f, 4.4f),
            floatArrayOf(0.86f, 0.68f, 20f, 5.0f),
            floatArrayOf(0.58f, 0.88f, 15f, 0.6f),
        )
        for (i in seeds.indices) {
            val s = seeds[i]
            val col = when (i % 3) {
                0 -> cA
                1 -> cB
                else -> cD
            }
            drawCircle(
                color = col.copy(alpha = bokehAlpha),
                radius = s[2].dp.toPx(),
                center = Offset(
                    x = w * s[0] + sin(t2 + s[3]) * 26.dp.toPx(),
                    y = h * s[1] + cos(t1 + s[3]) * 22.dp.toPx(),
                ),
            )
        }
    }
}
