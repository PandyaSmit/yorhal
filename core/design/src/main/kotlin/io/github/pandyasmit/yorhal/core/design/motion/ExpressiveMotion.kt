package io.github.pandyasmit.yorhal.core.design.motion

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring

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
