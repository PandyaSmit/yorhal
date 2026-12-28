package io.github.pandyasmit.yorhal.core.design.motion

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * Dual spring motion physics for Material 3 Expressive:
 * - Spatial springs allow gentle controlled motion (scale, position, corners, layout).
 * - Effects springs are critically damped with zero overshoot (color, alpha, elevation).
 */
object ExpressiveMotion {
    fun <T> fastSpatial() = spring<T>(dampingRatio = 0.72f, stiffness = 700f)
    fun <T> defaultSpatial() = spring<T>(dampingRatio = 0.85f, stiffness = 420f)
    fun <T> slowSpatial() = spring<T>(dampingRatio = 0.88f, stiffness = 240f)

    fun <T> fastEffects() = spring<T>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 2800f)
    fun <T> defaultEffects() = spring<T>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 1400f)

    /**
     * Smooth, non-rubbery shared-axis tab/screen transition with zero scale jitter.
     */
    fun screenTransition(direction: Int): ContentTransform {
        val slideSpec = tween<IntOffset>(durationMillis = 220)
        val fadeInSpec = tween<Float>(durationMillis = 200)
        val fadeOutSpec = tween<Float>(durationMillis = 120)
        return (slideInHorizontally(slideSpec) { w -> (direction * w * 0.08f).toInt() } +
            fadeIn(fadeInSpec)) togetherWith
            (slideOutHorizontally(slideSpec) { w -> (-direction * w * 0.06f).toInt() } +
                fadeOut(fadeOutSpec))
    }

    fun isReducedMotion(context: Context): Boolean = runCatching {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        ) == 0f
    }.getOrDefault(false)
}

/**
 * Subtle staggered entrance driven strictly via `graphicsLayer` (no scale clash, zero layout thrash).
 */
fun Modifier.expressiveEntrance(index: Int, maxStagger: Int = 5): Modifier = composed {
    val context = LocalContext.current
    val reducedMotion = remember(context) { ExpressiveMotion.isReducedMotion(context) }
    val density = LocalDensity.current
    val progress = remember { Animatable(if (reducedMotion) 1f else 0f) }

    LaunchedEffect(Unit) {
        if (!reducedMotion) {
            delay(index.coerceAtMost(maxStagger) * 24L)
            progress.animateTo(1f, tween(durationMillis = 240))
        }
    }

    graphicsLayer {
        val p = progress.value
        alpha = p.coerceIn(0f, 1f)
        translationY = with(density) { ((1f - p) * 10.dp.toPx()) }
    }
}
