package io.github.pandyasmit.yorhal.core.design.motion

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * Dual spring motion physics for Material 3 Expressive:
 * - Spatial springs allow gentle overshoot (scale, position, corners, layout).
 * - Effects springs are critically damped with zero overshoot (color, alpha, elevation).
 */
object ExpressiveMotion {
    fun <T> fastSpatial() = spring<T>(dampingRatio = 0.65f, stiffness = 750f)
    fun <T> defaultSpatial() = spring<T>(dampingRatio = 0.8f, stiffness = 380f)
    fun <T> slowSpatial() = spring<T>(dampingRatio = 0.82f, stiffness = 200f)

    fun <T> fastEffects() = spring<T>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 3200f)
    fun <T> defaultEffects() = spring<T>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 1400f)

    fun isReducedMotion(context: Context): Boolean = runCatching {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        ) == 0f
    }.getOrDefault(false)
}

/**
 * Lightweight staggered spring entrance driven strictly via `graphicsLayer` (zero layout thrash).
 */
fun Modifier.expressiveEntrance(index: Int, maxStagger: Int = 7): Modifier = composed {
    val context = LocalContext.current
    val reducedMotion = remember(context) { ExpressiveMotion.isReducedMotion(context) }
    val density = LocalDensity.current
    val progress = remember { Animatable(if (reducedMotion) 1f else 0f) }

    LaunchedEffect(Unit) {
        if (!reducedMotion) {
            delay(index.coerceAtMost(maxStagger) * 38L)
            progress.animateTo(1f, ExpressiveMotion.defaultSpatial())
        }
    }

    graphicsLayer {
        val p = progress.value
        alpha = p.coerceIn(0f, 1f)
        translationY = with(density) { ((1f - p) * 20.dp.toPx()) }
        val s = 0.96f + 0.04f * p
        scaleX = s
        scaleY = s
    }
}
