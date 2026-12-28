package io.github.pandyasmit.yorhal.core.design.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

enum class ThemeMode(val key: String, val label: String) {
    SYSTEM("system", "System"),
    LIGHT("light", "Light"),
    DARK("dark", "Dark");

    companion object {
        fun fromKey(raw: String?): ThemeMode =
            entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: SYSTEM
    }
}

enum class SeedPalette(val key: String, val label: String, val lightPreview: Color, val darkPreview: Color) {
    OCEAN("ocean", "Ocean", Color(0xFF00637A), Color(0xFF7CD4EC)),
    COBALT("cobalt", "Cobalt", Color(0xFF1B56B3), Color(0xFFADC6FF)),
    TERRACOTTA("terracotta", "Terracotta", Color(0xFF9C4223), Color(0xFFFFB59B)),
    SAGE("sage", "Sage", Color(0xFF2E6A44), Color(0xFF96D5A9));

    companion object {
        fun fromKey(raw: String?): SeedPalette =
            entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: OCEAN
    }
}

@Immutable
data class YorhalExtraColors(
    val cardSurface: Color,
    val cardSurfaceAlt: Color,
    val success: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val warning: Color,
    val danger: Color,
    val isDark: Boolean,
)

val LocalYorhalExtraColors = staticCompositionLocalOf {
    YorhalExtraColors(
        cardSurface = Color.White,
        cardSurfaceAlt = Color(0xFFEDF2F4),
        success = Color(0xFF146C2E),
        successContainer = Color(0xFFC4EED0),
        onSuccessContainer = Color(0xFF072711),
        warning = Color(0xFF8C5300),
        danger = Color(0xFFB3261E),
        isDark = false,
    )
}

private val OceanLight = lightColorScheme(
    primary = Color(0xFF00637A), onPrimary = Color.White,
    primaryContainer = Color(0xFFB8EAFA), onPrimaryContainer = Color(0xFF001F28),
    secondary = Color(0xFF4A626A), onSecondary = Color.White,
    secondaryContainer = Color(0xFFCDE7F0), onSecondaryContainer = Color(0xFF061F26),
    tertiary = Color(0xFF8A5600), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFDDB0), onTertiaryContainer = Color(0xFF2C1800),
    background = Color(0xFFF1F5F7), onBackground = Color(0xFF141D20),
    surface = Color(0xFFF1F5F7), onSurface = Color(0xFF141D20),
    surfaceVariant = Color(0xFFDCE5E9), onSurfaceVariant = Color(0xFF3F4C51),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFEAF0F3),
    surfaceContainer = Color(0xFFE2EAEE), surfaceContainerHigh = Color(0xFFDCE5E9),
    surfaceContainerHighest = Color(0xFFD3DEE3),
    outline = Color(0xFF6B787D), outlineVariant = Color(0xFFBCC7CC),
    error = Color(0xFFB3261E), onError = Color.White,
    errorContainer = Color(0xFFF9DEDC), onErrorContainer = Color(0xFF410E0B),
    inverseSurface = Color(0xFF243035), inverseOnSurface = Color(0xFFEBF2F5),
    inversePrimary = Color(0xFF8CD9F0),
)

private val OceanDark = darkColorScheme(
    primary = Color(0xFF7CD4EC), onPrimary = Color(0xFF003543),
    primaryContainer = Color(0xFF004E61), onPrimaryContainer = Color(0xFFB8EAFA),
    secondary = Color(0xFFB1CBD3), onSecondary = Color(0xFF1C343B),
    secondaryContainer = Color(0xFF304750), onSecondaryContainer = Color(0xFFCDE7F0),
    tertiary = Color(0xFFF7BC65), onTertiary = Color(0xFF492900),
    tertiaryContainer = Color(0xFF683E00), onTertiaryContainer = Color(0xFFFFDDB0),
    background = Color(0xFF0D1416), onBackground = Color(0xFFE2ECEF),
    surface = Color(0xFF0D1416), onSurface = Color(0xFFE2ECEF),
    surfaceVariant = Color(0xFF202E33), onSurfaceVariant = Color(0xFFADBEC4),
    surfaceContainerLowest = Color(0xFF090E10), surfaceContainerLow = Color(0xFF141E22),
    surfaceContainer = Color(0xFF1A262B), surfaceContainerHigh = Color(0xFF223136),
    surfaceContainerHighest = Color(0xFF2C3C42),
    outline = Color(0xFF78888E), outlineVariant = Color(0xFF3B4B51),
    error = Color(0xFFFFB4AB), onError = Color(0xFF690005),
    errorContainer = Color(0xFF7E201B), onErrorContainer = Color(0xFFFFDAD6),
    inverseSurface = Color(0xFFE2ECEF), inverseOnSurface = Color(0xFF1C272B),
    inversePrimary = Color(0xFF005C72),
)

private val CobaltLight = lightColorScheme(
    primary = Color(0xFF1B56B3), onPrimary = Color.White,
    primaryContainer = Color(0xFFD8E2FF), onPrimaryContainer = Color(0xFF001A43),
    secondary = Color(0xFF535E78), onSecondary = Color.White,
    secondaryContainer = Color(0xFFD8E2F9), onSecondaryContainer = Color(0xFF101B32),
    tertiary = Color(0xFF8C4E12), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFDBC4), onTertiaryContainer = Color(0xFF321500),
    background = Color(0xFFF3F5FC), onBackground = Color(0xFF161B26),
    surface = Color(0xFFF3F5FC), onSurface = Color(0xFF161B26),
    surfaceVariant = Color(0xFFDFE4F0), onSurfaceVariant = Color(0xFF424A5C),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFECEFF8),
    surfaceContainer = Color(0xFFE5EAF4), surfaceContainerHigh = Color(0xFFDFE4F0),
    surfaceContainerHighest = Color(0xFFD5DCE9),
    outline = Color(0xFF70788B), outlineVariant = Color(0xFFC1C7D7),
    error = Color(0xFFB3261E), onError = Color.White,
    errorContainer = Color(0xFFF9DEDC), onErrorContainer = Color(0xFF410E0B),
    inverseSurface = Color(0xFF282F3E), inverseOnSurface = Color(0xFFEEF1F9),
    inversePrimary = Color(0xFFADC6FF),
)

private val CobaltDark = darkColorScheme(
    primary = Color(0xFFADC6FF), onPrimary = Color(0xFF002E6D),
    primaryContainer = Color(0xFF0A4494), onPrimaryContainer = Color(0xFFD8E2FF),
    secondary = Color(0xFFBCC7DF), onSecondary = Color(0xFF253048),
    secondaryContainer = Color(0xFF38435B), onSecondaryContainer = Color(0xFFD8E2F9),
    tertiary = Color(0xFFFFB686), onTertiary = Color(0xFF522300),
    tertiaryContainer = Color(0xFF733500), onTertiaryContainer = Color(0xFFFFDBC4),
    background = Color(0xFF0F131B), onBackground = Color(0xFFE4E8F2),
    surface = Color(0xFF0F131B), onSurface = Color(0xFFE4E8F2),
    surfaceVariant = Color(0xFF232A38), onSurfaceVariant = Color(0xFFB0B8CC),
    surfaceContainerLowest = Color(0xFF0A0D14), surfaceContainerLow = Color(0xFF161C27),
    surfaceContainer = Color(0xFF1C2331), surfaceContainerHigh = Color(0xFF252D3D),
    surfaceContainerHighest = Color(0xFF2F384A),
    outline = Color(0xFF7A8398), outlineVariant = Color(0xFF3F475A),
    error = Color(0xFFFFB4AB), onError = Color(0xFF690005),
    errorContainer = Color(0xFF7E201B), onErrorContainer = Color(0xFFFFDAD6),
    inverseSurface = Color(0xFFE4E8F2), inverseOnSurface = Color(0xFF1E2430),
    inversePrimary = Color(0xFF1B56B3),
)

private val TerracottaLight = lightColorScheme(
    primary = Color(0xFF9C4223), onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDBD0), onPrimaryContainer = Color(0xFF380C00),
    secondary = Color(0xFF72574F), onSecondary = Color.White,
    secondaryContainer = Color(0xFFFCDCD2), onSecondaryContainer = Color(0xFF2A1610),
    tertiary = Color(0xFF326656), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFB5EDD9), onTertiaryContainer = Color(0xFF002117),
    background = Color(0xFFFBF4F1), onBackground = Color(0xFF231916),
    surface = Color(0xFFFBF4F1), onSurface = Color(0xFF231916),
    surfaceVariant = Color(0xFFF0DFD9), onSurfaceVariant = Color(0xFF54433E),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF7ECE8),
    surfaceContainer = Color(0xFFF2E4DF), surfaceContainerHigh = Color(0xFFECDBD5),
    surfaceContainerHighest = Color(0xFFE5D2CB),
    outline = Color(0xFF83716B), outlineVariant = Color(0xFFD5C1BA),
    error = Color(0xFFB3261E), onError = Color.White,
    errorContainer = Color(0xFFF9DEDC), onErrorContainer = Color(0xFF410E0B),
    inverseSurface = Color(0xFF392E2A), inverseOnSurface = Color(0xFFFBEFE9),
    inversePrimary = Color(0xFFFFB59B),
)

private val TerracottaDark = darkColorScheme(
    primary = Color(0xFFFFB59B), onPrimary = Color(0xFF5E1B02),
    primaryContainer = Color(0xFF7D2E12), onPrimaryContainer = Color(0xFFFFDBD0),
    secondary = Color(0xFFE0BFB5), onSecondary = Color(0xFF412B24),
    secondaryContainer = Color(0xFF594039), onSecondaryContainer = Color(0xFFFCDCD2),
    tertiary = Color(0xFF9AD2BE), onTertiary = Color(0xFF003829),
    tertiaryContainer = Color(0xFF1A4F40), onTertiaryContainer = Color(0xFFB5EDD9),
    background = Color(0xFF17110F), onBackground = Color(0xFFF0E1DC),
    surface = Color(0xFF17110F), onSurface = Color(0xFFF0E1DC),
    surfaceVariant = Color(0xFF2E2320), onSurfaceVariant = Color(0xFFD0BCB5),
    surfaceContainerLowest = Color(0xFF110C0A), surfaceContainerLow = Color(0xFF1F1715),
    surfaceContainer = Color(0xFF261D1A), surfaceContainerHigh = Color(0xFF312622),
    surfaceContainerHighest = Color(0xFF3D302B),
    outline = Color(0xFF97847E), outlineVariant = Color(0xFF4E403B),
    error = Color(0xFFFFB4AB), onError = Color(0xFF690005),
    errorContainer = Color(0xFF7E201B), onErrorContainer = Color(0xFFFFDAD6),
    inverseSurface = Color(0xFFF0E1DC), inverseOnSurface = Color(0xFF2D221F),
    inversePrimary = Color(0xFF9C4223),
)

private val SageLight = lightColorScheme(
    primary = Color(0xFF2E6A44), onPrimary = Color.White,
    primaryContainer = Color(0xFFB6F0C5), onPrimaryContainer = Color(0xFF00210E),
    secondary = Color(0xFF4F6354), onSecondary = Color.White,
    secondaryContainer = Color(0xFFD1E8D5), onSecondaryContainer = Color(0xFF0C1F13),
    tertiary = Color(0xFF815615), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFDCAE), onTertiaryContainer = Color(0xFF2A1800),
    background = Color(0xFFF2F7F3), onBackground = Color(0xFF151E17),
    surface = Color(0xFFF2F7F3), onSurface = Color(0xFF151E17),
    surfaceVariant = Color(0xFFDCE7DE), onSurfaceVariant = Color(0xFF3E4B41),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFEAF2EC),
    surfaceContainer = Color(0xFFE2ECE4), surfaceContainerHigh = Color(0xFFDBE6DD),
    surfaceContainerHighest = Color(0xFFD1DFD4),
    outline = Color(0xFF6C7A6F), outlineVariant = Color(0xFFBBC9BD),
    error = Color(0xFFB3261E), onError = Color.White,
    errorContainer = Color(0xFFF9DEDC), onErrorContainer = Color(0xFF410E0B),
    inverseSurface = Color(0xFF263329), inverseOnSurface = Color(0xFFECF4ED),
    inversePrimary = Color(0xFF96D5A9),
)

private val SageDark = darkColorScheme(
    primary = Color(0xFF96D5A9), onPrimary = Color(0xFF00391B),
    primaryContainer = Color(0xFF12512D), onPrimaryContainer = Color(0xFFB6F0C5),
    secondary = Color(0xFFB5CCB9), onSecondary = Color(0xFF213527),
    secondaryContainer = Color(0xFF374C3D), onSecondaryContainer = Color(0xFFD1E8D5),
    tertiary = Color(0xFFF5BC6E), onTertiary = Color(0xFF472A00),
    tertiaryContainer = Color(0xFF653F00), onTertiaryContainer = Color(0xFFFFDCAE),
    background = Color(0xFF0E1410), onBackground = Color(0xFFE0ECE2),
    surface = Color(0xFF0E1410), onSurface = Color(0xFFE0ECE2),
    surfaceVariant = Color(0xFF222E25), onSurfaceVariant = Color(0xFFAEBEAF),
    surfaceContainerLowest = Color(0xFF090E0B), surfaceContainerLow = Color(0xFF151E17),
    surfaceContainer = Color(0xFF1B261E), surfaceContainerHigh = Color(0xFF243228),
    surfaceContainerHighest = Color(0xFF2E3E32),
    outline = Color(0xFF79897C), outlineVariant = Color(0xFF3C4B3F),
    error = Color(0xFFFFB4AB), onError = Color(0xFF690005),
    errorContainer = Color(0xFF7E201B), onErrorContainer = Color(0xFFFFDAD6),
    inverseSurface = Color(0xFFE0ECE2), inverseOnSurface = Color(0xFF1D281F),
    inversePrimary = Color(0xFF2E6A44),
)

val YorhalShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

val YorhalTypography = Typography(
    displaySmall = TextStyle(fontSize = 32.sp, lineHeight = 38.sp, fontWeight = FontWeight.Bold),
    headlineMedium = TextStyle(fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold),
    headlineSmall = TextStyle(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold),
    titleLarge = TextStyle(fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.Normal),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Normal),
    labelLarge = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium),
)

fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = "tnum")
fun TextStyle.tabularMono(): TextStyle = copy(fontFamily = FontFamily.Monospace, fontFeatureSettings = "tnum")

@Composable
fun YorhalTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    palette: SeedPalette = SeedPalette.OCEAN,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val context = LocalContext.current
    val colorScheme: ColorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        palette == SeedPalette.OCEAN -> if (isDark) OceanDark else OceanLight
        palette == SeedPalette.COBALT -> if (isDark) CobaltDark else CobaltLight
        palette == SeedPalette.TERRACOTTA -> if (isDark) TerracottaDark else TerracottaLight
        else -> if (isDark) SageDark else SageLight
    }

    val extraColors = YorhalExtraColors(
        cardSurface = if (isDark) colorScheme.surfaceContainerHigh else Color.White,
        cardSurfaceAlt = colorScheme.surfaceContainerLow,
        success = if (isDark) Color(0xFF7EDBA0) else Color(0xFF146C2E),
        successContainer = if (isDark) Color(0xFF0E4D24) else Color(0xFFC4EED0),
        onSuccessContainer = if (isDark) Color(0xFFB7F4C8) else Color(0xFF072711),
        warning = if (isDark) Color(0xFFFFCA74) else Color(0xFF8C5300),
        danger = if (isDark) Color(0xFFFFB4AB) else Color(0xFFB3261E),
        isDark = isDark,
    )

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !isDark
            controller.isAppearanceLightNavigationBars = !isDark
        }
    }

    // Explicitly provide LocalContentColor so Text/Icon inside transparent Boxes/Scaffolds
    // NEVER falls back to pure Color.Black on dark themes across any Yorhal app.
    CompositionLocalProvider(
        LocalYorhalExtraColors provides extraColors,
        LocalContentColor provides colorScheme.onBackground,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            shapes = YorhalShapes,
            typography = YorhalTypography,
            content = content,
        )
    }
}
