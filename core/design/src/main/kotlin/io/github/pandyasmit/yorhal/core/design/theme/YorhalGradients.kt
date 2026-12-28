package io.github.pandyasmit.yorhal.core.design.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

@Immutable
data class YorhalGradientSpec(
    val start: Color,
    val end: Color,
    val ink: Color = Color.White,
    val chipContainer: Color = Color.White.copy(alpha = 0.22f),
    val pastelLight: Color,
    val pastelLightInk: Color,
    val pastelDark: Color,
    val pastelDarkInk: Color,
) {
    fun brush(): Brush = Brush.linearGradient(colors = listOf(start, end))
}

/**
 * 12 curated high-contrast gradient presets shared across Yorhal apps.
 * Vibrant stops pair with white ink (>=4.5:1); pastel variants support light/dark note cards.
 */
enum class YorhalGradient(val key: String, val label: String, val spec: YorhalGradientSpec) {
    LAGOON(
        "lagoon", "Lagoon",
        YorhalGradientSpec(
            start = Color(0xFF006D87), end = Color(0xFF0B8FAC),
            pastelLight = Color(0xFFD6F1F7), pastelLightInk = Color(0xFF082E38),
            pastelDark = Color(0xFF14353E), pastelDarkInk = Color(0xFFD5F1F7),
        ),
    ),
    CORAL(
        "coral", "Coral",
        YorhalGradientSpec(
            start = Color(0xFFC23B4B), end = Color(0xFFDF5C4B),
            pastelLight = Color(0xFFFCE2DF), pastelLightInk = Color(0xFF441318),
            pastelDark = Color(0xFF421F21), pastelDarkInk = Color(0xFFFBE1DE),
        ),
    ),
    MANGO(
        "mango", "Mango",
        YorhalGradientSpec(
            start = Color(0xFFAD5200), end = Color(0xFFD4740A),
            pastelLight = Color(0xFFFFEBD1), pastelLightInk = Color(0xFF3E2100),
            pastelDark = Color(0xFF402910), pastelDarkInk = Color(0xFFFFEBD1),
        ),
    ),
    BERRY(
        "berry", "Berry",
        YorhalGradientSpec(
            start = Color(0xFF962467), end = Color(0xFFC23E86),
            pastelLight = Color(0xFFF9DFEE), pastelLightInk = Color(0xFF3D0C2A),
            pastelDark = Color(0xFF3C192E), pastelDarkInk = Color(0xFFF8DFEE),
        ),
    ),
    IRIS(
        "iris", "Iris",
        YorhalGradientSpec(
            start = Color(0xFF5339B8), end = Color(0xFF7B5BE0),
            pastelLight = Color(0xFFE7E2FF), pastelLightInk = Color(0xFF21134D),
            pastelDark = Color(0xFF261E45), pastelDarkInk = Color(0xFFE7E2FF),
        ),
    ),
    MINT(
        "mint", "Mint",
        YorhalGradientSpec(
            start = Color(0xFF0E765E), end = Color(0xFF1A9679),
            pastelLight = Color(0xFFD6F5EC), pastelLightInk = Color(0xFF083227),
            pastelDark = Color(0xFF13382F), pastelDarkInk = Color(0xFFD6F5EC),
        ),
    ),
    COBALT(
        "cobalt", "Cobalt",
        YorhalGradientSpec(
            start = Color(0xFF174A9C), end = Color(0xFF2B6BD1),
            pastelLight = Color(0xFFDDE8FF), pastelLightInk = Color(0xFF0C234B),
            pastelDark = Color(0xFF182947), pastelDarkInk = Color(0xFFDDE8FF),
        ),
    ),
    PLUM(
        "plum", "Plum",
        YorhalGradientSpec(
            start = Color(0xFF6B2A8C), end = Color(0xFF9444BA),
            pastelLight = Color(0xFFF0DFF8), pastelLightInk = Color(0xFF2E0D3D),
            pastelDark = Color(0xFF321A3D), pastelDarkInk = Color(0xFFF0DFF8),
        ),
    ),
    SUNSET(
        "sunset", "Sunset",
        YorhalGradientSpec(
            start = Color(0xFFB54122), end = Color(0xFFD66A24),
            pastelLight = Color(0xFFFCE6DA), pastelLightInk = Color(0xFF421A0E),
            pastelDark = Color(0xFF422316), pastelDarkInk = Color(0xFFFCE6DA),
        ),
    ),
    MEADOW(
        "meadow", "Meadow",
        YorhalGradientSpec(
            start = Color(0xFF2E6F2D), end = Color(0xFF489440),
            pastelLight = Color(0xFFDEF2DA), pastelLightInk = Color(0xFF143313),
            pastelDark = Color(0xFF1C361B), pastelDarkInk = Color(0xFFDEF2DA),
        ),
    ),
    INDIGO(
        "indigo", "Indigo",
        YorhalGradientSpec(
            start = Color(0xFF2E3B96), end = Color(0xFF4F5AC4),
            pastelLight = Color(0xFFE0E3FA), pastelLightInk = Color(0xFF141A47),
            pastelDark = Color(0xFF1F2445), pastelDarkInk = Color(0xFFE0E3FA),
        ),
    ),
    HARBOR(
        "harbor", "Harbor",
        YorhalGradientSpec(
            start = Color(0xFF2A5470), end = Color(0xFF417494),
            pastelLight = Color(0xFFDCEBF4), pastelLightInk = Color(0xFF132735),
            pastelDark = Color(0xFF1B2E3B), pastelDarkInk = Color(0xFFDCEBF4),
        ),
    );

    companion object {
        fun fromKey(raw: String?): YorhalGradient? =
            raw?.takeIf { it.isNotBlank() }?.let { key ->
                entries.firstOrNull { it.key.equals(key, ignoreCase = true) }
            }

        fun pickForId(colorKey: String?, id: String): YorhalGradient {
            fromKey(colorKey)?.let { return it }
            val index = (id.hashCode() and 0x7FFFFFFF) % entries.size
            return entries[index]
        }

        /**
         * Assigns distinct gradients across auto-colored items before wrapping around.
         */
        fun assignDistinct(items: List<Pair<String, String?>>): Map<String, YorhalGradient> {
            val result = HashMap<String, YorhalGradient>(items.size)
            val used = mutableSetOf<YorhalGradient>()
            for ((id, colorKey) in items) {
                val explicit = fromKey(colorKey)
                if (explicit != null) {
                    result[id] = explicit
                    used.add(explicit)
                }
            }
            for ((id, _) in items) {
                if (id in result) continue
                val startIdx = (id.hashCode() and 0x7FFFFFFF) % entries.size
                var chosen = entries[startIdx]
                if (used.size < entries.size) {
                    for (offset in entries.indices) {
                        val candidate = entries[(startIdx + offset) % entries.size]
                        if (candidate !in used) {
                            chosen = candidate
                            break
                        }
                    }
                }
                result[id] = chosen
                used.add(chosen)
            }
            return result
        }
    }
}
