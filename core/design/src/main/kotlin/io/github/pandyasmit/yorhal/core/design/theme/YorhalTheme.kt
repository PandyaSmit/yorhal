package io.github.pandyasmit.yorhal.core.design.theme

import android.app.Activity
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

/** Legacy theme mode kept for cross-app compatibility. */
enum class ThemeMode(val key: String, val label: String) {
    SYSTEM("system", "System"),
    LIGHT("light", "Light"),
    DARK("dark", "Dark");

    companion object {
        fun fromKey(raw: String?): ThemeMode =
            entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: DARK
    }
}

/** Legacy seed palette kept for cross-app compatibility. */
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

/**
 * 8 Yorhal Tactical UI v2 themes (all WCAG AA+ verified across text, muted, dim, and accent pairs).
 * - Tactical presets: MONO (default), CYAN, AMBER, MINT, LIGHT
 * - Ecosystem comparison modes: OCEAN (Ocean Dark), STONE (Lux Light), TERRACOTTA (Dark)
 */
enum class TacticalTheme(
    val key: String,
    val label: String,
    val shortLabel: String,
    val isDark: Boolean,
    val swatch: Color,
) {
    MONO("mono", "B&W MONO", "MONO", true, Color(0xFFFFFFFF)),
    CYAN("cyan", "CYAN DARK", "CYAN", true, Color(0xFF00E5FF)),
    AMBER("amber", "SIGNAL AMBER", "AMBER", true, Color(0xFFFFB000)),
    MINT("mint", "PHOSPHOR MINT", "MINT", true, Color(0xFF00FF9C)),
    LIGHT("light", "PAPER MONO", "LIGHT", false, Color(0xFFF5F6F8)),
    OCEAN("ocean", "OCEAN DARK", "OCEAN", true, Color(0xFF7CD4EC)),
    STONE("stone", "WARM STONE", "LUX", false, Color(0xFF80572C)),
    TERRACOTTA("terracotta", "TERRACOTTA", "TERRA", true, Color(0xFFFFB59B));

    companion object {
        fun fromKey(raw: String?): TacticalTheme =
            entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: MONO
    }
}

enum class CornerStyle(val key: String, val label: String) {
    CHAMFER("chamfer", "CHAMFER"),
    CRISP("crisp", "SHARP"),
    TECH("tech", "ROUNDED");

    companion object {
        fun fromKey(raw: String?): CornerStyle =
            entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: CHAMFER
    }
}

enum class HomeSectionsLayout(val key: String, val label: String) {
    COMPACT("compact", "COMPACT"),
    GRID("grid", "GRID");

    companion object {
        fun fromKey(raw: String?): HomeSectionsLayout = when (raw?.lowercase()) {
            "grid", "bento" -> GRID
            "compact", "chips" -> COMPACT
            else -> COMPACT
        }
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

@Immutable
data class YorhalTacticalTokens(
    val theme: TacticalTheme,
    val isDark: Boolean,
    val bgCanvas: Color,
    val bgSurface: Color,
    val bgSurface2: Color,
    val bgInset: Color,
    val border: Color,
    val borderStrong: Color,
    val text: Color,
    val textMuted: Color,
    val textDim: Color,
    val accent: Color,
    val accentSoft: Color,
    val accentBorder: Color,
    val accentInk: Color,
    val ok: Color,
    val okSoft: Color,
    val warn: Color,
    val warnSoft: Color,
    val warnBorder: Color,
    val err: Color,
    val errSoft: Color,
    val info: Color,
    val infoSoft: Color,
    val cardGrad1Start: Color,
    val cardGrad1End: Color,
    val cardGrad2Start: Color,
    val cardGrad2End: Color,
    val gridLine: Color,
    val cornerStyle: CornerStyle,
    val cardShape: Shape,
    val buttonShape: Shape,
    val chipShape: Shape,
    val semanticSignals: Boolean,
    val scanlines: Boolean,
)

private fun rawTokensFor(
    theme: TacticalTheme,
    cornerStyle: CornerStyle,
    semanticSignals: Boolean,
    scanlines: Boolean,
): YorhalTacticalTokens {
    val cardShape: Shape = when (cornerStyle) {
        CornerStyle.CHAMFER -> CutCornerShape(topEnd = 10.dp, bottomStart = 10.dp)
        CornerStyle.CRISP -> RoundedCornerShape(0.dp)
        CornerStyle.TECH -> RoundedCornerShape(6.dp)
    }
    val buttonShape: Shape = when (cornerStyle) {
        CornerStyle.CHAMFER -> CutCornerShape(topEnd = 7.dp)
        CornerStyle.CRISP -> RoundedCornerShape(0.dp)
        CornerStyle.TECH -> RoundedCornerShape(6.dp)
    }
    val chipShape: Shape = when (cornerStyle) {
        CornerStyle.TECH -> RoundedCornerShape(5.dp)
        else -> RoundedCornerShape(0.dp)
    }

    data class RawPalette(
        val bgCanvas: Color, val bgSurface: Color, val bgSurface2: Color, val bgInset: Color,
        val border: Color, val borderStrong: Color,
        val text: Color, val textMuted: Color, val textDim: Color,
        val accent: Color, val accentSoft: Color, val accentBorder: Color, val accentInk: Color,
        val semOk: Color, val semOkSoft: Color,
        val semWarn: Color, val semWarnSoft: Color,
        val semErr: Color, val semErrSoft: Color,
        val semInfo: Color, val semInfoSoft: Color,
        val g1s: Color, val g1e: Color, val g2s: Color, val g2e: Color,
        val gridLine: Color,
    )

    val p = when (theme) {
        TacticalTheme.MONO -> RawPalette(
            bgCanvas = Color(0xFF000000), bgSurface = Color(0xFF0A0A0A), bgSurface2 = Color(0xFF141414), bgInset = Color(0xFF050505),
            border = Color(0xFF2E2E2E), borderStrong = Color(0xFF5E5E5E),
            text = Color(0xFFFFFFFF), textMuted = Color(0xFFADADAD), textDim = Color(0xFF858585),
            accent = Color(0xFFFFFFFF), accentSoft = Color(0x22FFFFFF), accentBorder = Color(0xB8FFFFFF), accentInk = Color(0xFF000000),
            semOk = Color(0xFF4ADE80), semOkSoft = Color(0x1F4ADE80),
            semWarn = Color(0xFFFBBF24), semWarnSoft = Color(0x1FFBBF24),
            semErr = Color(0xFFF87171), semErrSoft = Color(0x1FF87171),
            semInfo = Color(0xFF38BDF8), semInfoSoft = Color(0x1F38BDF8),
            g1s = Color(0xFF191919), g1e = Color(0xFF070707), g2s = Color(0xFF131313), g2e = Color(0xFF040404),
            gridLine = Color(0x09FFFFFF),
        )
        TacticalTheme.CYAN -> RawPalette(
            bgCanvas = Color(0xFF08090C), bgSurface = Color(0xFF111419), bgSurface2 = Color(0xFF171B22), bgInset = Color(0xFF090B0E),
            border = Color(0xFF232833), borderStrong = Color(0xFF3A4356),
            text = Color(0xFFF2F5F9), textMuted = Color(0xFF9AA5B8), textDim = Color(0xFF7F8B9E),
            accent = Color(0xFF00E5FF), accentSoft = Color(0x1F00E5FF), accentBorder = Color(0x7A00E5FF), accentInk = Color(0xFF031215),
            semOk = Color(0xFF4ADE80), semOkSoft = Color(0x1F4ADE80),
            semWarn = Color(0xFFFFB000), semWarnSoft = Color(0x1FFFB000),
            semErr = Color(0xFFF87171), semErrSoft = Color(0x1FF87171),
            semInfo = Color(0xFF00E5FF), semInfoSoft = Color(0x1F00E5FF),
            g1s = Color(0xFF16202C), g1e = Color(0xFF0B0E14), g2s = Color(0xFF181E27), g2e = Color(0xFF0B0D12),
            gridLine = Color(0x08FFFFFF),
        )
        TacticalTheme.AMBER -> RawPalette(
            bgCanvas = Color(0xFF0A0806), bgSurface = Color(0xFF14110D), bgSurface2 = Color(0xFF1C1812), bgInset = Color(0xFF080705),
            border = Color(0xFF2E271E), borderStrong = Color(0xFF4F4333),
            text = Color(0xFFF7F3EC), textMuted = Color(0xFFB8A994), textDim = Color(0xFF968773),
            accent = Color(0xFFFFB000), accentSoft = Color(0x1FFFB000), accentBorder = Color(0x7AFFB000), accentInk = Color(0xFF170F00),
            semOk = Color(0xFF4ADE80), semOkSoft = Color(0x1F4ADE80),
            semWarn = Color(0xFFFFB000), semWarnSoft = Color(0x21FFB000),
            semErr = Color(0xFFFB7185), semErrSoft = Color(0x1FFB7185),
            semInfo = Color(0xFF60A5FA), semInfoSoft = Color(0x1F60A5FA),
            g1s = Color(0xFF221B12), g1e = Color(0xFF0C0906), g2s = Color(0xFF1E1712), g2e = Color(0xFF0A0806),
            gridLine = Color(0x07FFFFFF),
        )
        TacticalTheme.MINT -> RawPalette(
            bgCanvas = Color(0xFF060A08), bgSurface = Color(0xFF0E1512), bgSurface2 = Color(0xFF141E1A), bgInset = Color(0xFF050807),
            border = Color(0xFF1E2E27), borderStrong = Color(0xFF324E41),
            text = Color(0xFFEEF7F3), textMuted = Color(0xFF98B8AA), textDim = Color(0xFF739485),
            accent = Color(0xFF00FF9C), accentSoft = Color(0x1C00FF9C), accentBorder = Color(0x7300FF9C), accentInk = Color(0xFF02170E),
            semOk = Color(0xFF00FF9C), semOkSoft = Color(0x1C00FF9C),
            semWarn = Color(0xFFFBBF24), semWarnSoft = Color(0x1FFBBF24),
            semErr = Color(0xFFF87171), semErrSoft = Color(0x1FF87171),
            semInfo = Color(0xFF38BDF8), semInfoSoft = Color(0x1F38BDF8),
            g1s = Color(0xFF11211B), g1e = Color(0xFF060B09), g2s = Color(0xFF131E1A), g2e = Color(0xFF050907),
            gridLine = Color(0x07FFFFFF),
        )
        TacticalTheme.LIGHT -> RawPalette(
            bgCanvas = Color(0xFFF5F6F8), bgSurface = Color(0xFFFFFFFF), bgSurface2 = Color(0xFFEAECEF), bgInset = Color(0xFFF1F3F5),
            border = Color(0xFFCFD5DD), borderStrong = Color(0xFF8F99A8),
            text = Color(0xFF0C0E12), textMuted = Color(0xFF47505E), textDim = Color(0xFF5D6777),
            accent = Color(0xFF0C0E12), accentSoft = Color(0x140C0E12), accentBorder = Color(0x8C0C0E12), accentInk = Color(0xFFFFFFFF),
            semOk = Color(0xFF15803D), semOkSoft = Color(0x1A15803D),
            semWarn = Color(0xFFB45309), semWarnSoft = Color(0x1AB45309),
            semErr = Color(0xFFB91C1C), semErrSoft = Color(0x1AB91C1C),
            semInfo = Color(0xFF0369A1), semInfoSoft = Color(0x1A0369A1),
            g1s = Color(0xFF1B2028), g1e = Color(0xFF0C0E12), g2s = Color(0xFF252B36), g2e = Color(0xFF11151B),
            gridLine = Color(0x0B0C0E12),
        )
        TacticalTheme.OCEAN -> RawPalette(
            bgCanvas = Color(0xFF0D1416), bgSurface = Color(0xFF141E22), bgSurface2 = Color(0xFF1A262B), bgInset = Color(0xFF090E10),
            border = Color(0xFF2C3C42), borderStrong = Color(0xFF3B4B51),
            text = Color(0xFFE2ECEF), textMuted = Color(0xFFADBEC4), textDim = Color(0xFF899CA3),
            accent = Color(0xFF7CD4EC), accentSoft = Color(0x247CD4EC), accentBorder = Color(0x857CD4EC), accentInk = Color(0xFF003543),
            semOk = Color(0xFF7EDBA0), semOkSoft = Color(0x247EDBA0),
            semWarn = Color(0xFFF7BC65), semWarnSoft = Color(0x24F7BC65),
            semErr = Color(0xFFFFB4AB), semErrSoft = Color(0x24FFB4AB),
            semInfo = Color(0xFF7CD4EC), semInfoSoft = Color(0x247CD4EC),
            g1s = Color(0xFF006D87), g1e = Color(0xFF5339B8), g2s = Color(0xFF174A9C), g2e = Color(0xFF0E88A8),
            gridLine = Color(0x0B7CD4EC),
        )
        TacticalTheme.STONE -> RawPalette(
            bgCanvas = Color(0xFFFBF9F4), bgSurface = Color(0xFFFFFFFF), bgSurface2 = Color(0xFFF3EFE7), bgInset = Color(0xFFF3EFE7),
            border = Color(0xFFE3DACB), borderStrong = Color(0xFFC7B9A5),
            text = Color(0xFF2A221B), textMuted = Color(0xFF635547), textDim = Color(0xFF6D5E4F),
            accent = Color(0xFF80572C), accentSoft = Color(0xFFEFE4D4), accentBorder = Color(0x7A80572C), accentInk = Color(0xFFFFFFFF),
            semOk = Color(0xFF2F683A), semOkSoft = Color(0x1A2F683A),
            semWarn = Color(0xFF9A4F07), semWarnSoft = Color(0x1A9A4F07),
            semErr = Color(0xFFA52822), semErrSoft = Color(0x1AA52822),
            semInfo = Color(0xFF1E5C75), semInfoSoft = Color(0x1A1E5C75),
            g1s = Color(0xFF3D3126), g1e = Color(0xFF211912), g2s = Color(0xFF5C4327), g2e = Color(0xFF2C2115),
            gridLine = Color(0x082A221B),
        )
        TacticalTheme.TERRACOTTA -> RawPalette(
            bgCanvas = Color(0xFF17110F), bgSurface = Color(0xFF1F1715), bgSurface2 = Color(0xFF2B201C), bgInset = Color(0xFF130E0C),
            border = Color(0xFF40332E), borderStrong = Color(0xFF614E47),
            text = Color(0xFFF0E1DC), textMuted = Color(0xFFD0BCB5), textDim = Color(0xFFA58E85),
            accent = Color(0xFFFFB59B), accentSoft = Color(0x24FFB59B), accentBorder = Color(0x80FFB59B), accentInk = Color(0xFF3B1204),
            semOk = Color(0xFF9AD2BE), semOkSoft = Color(0x219AD2BE),
            semWarn = Color(0xFFF7BC65), semWarnSoft = Color(0x21F7BC65),
            semErr = Color(0xFFFFB4AB), semErrSoft = Color(0x21FFB4AB),
            semInfo = Color(0xFF93C5FD), semInfoSoft = Color(0x2193C5FD),
            g1s = Color(0xFF4B281B), g1e = Color(0xFF1F120E), g2s = Color(0xFF5E3422), g2e = Color(0xFF24140F),
            gridLine = Color(0x09FFB59B),
        )
    }

    return YorhalTacticalTokens(
        theme = theme,
        isDark = theme.isDark,
        bgCanvas = p.bgCanvas,
        bgSurface = p.bgSurface,
        bgSurface2 = p.bgSurface2,
        bgInset = p.bgInset,
        border = p.border,
        borderStrong = p.borderStrong,
        text = p.text,
        textMuted = p.textMuted,
        textDim = p.textDim,
        accent = p.accent,
        accentSoft = p.accentSoft,
        accentBorder = p.accentBorder,
        accentInk = p.accentInk,
        ok = if (semanticSignals) p.semOk else p.accent,
        okSoft = if (semanticSignals) p.semOkSoft else p.accentSoft,
        warn = if (semanticSignals) p.semWarn else p.text,
        warnSoft = if (semanticSignals) p.semWarnSoft else p.accentSoft,
        warnBorder = if (semanticSignals) p.semWarn else p.borderStrong,
        err = if (semanticSignals) p.semErr else p.text,
        errSoft = if (semanticSignals) p.semErrSoft else p.accentSoft,
        info = if (semanticSignals) p.semInfo else p.textMuted,
        infoSoft = if (semanticSignals) p.semInfoSoft else p.accentSoft,
        cardGrad1Start = p.g1s,
        cardGrad1End = p.g1e,
        cardGrad2Start = p.g2s,
        cardGrad2End = p.g2e,
        gridLine = p.gridLine,
        cornerStyle = cornerStyle,
        cardShape = cardShape,
        buttonShape = buttonShape,
        chipShape = chipShape,
        semanticSignals = semanticSignals,
        scanlines = scanlines && theme.isDark,
    )
}

val LocalYorhalExtraColors = staticCompositionLocalOf {
    YorhalExtraColors(
        cardSurface = Color(0xFF0A0A0A),
        cardSurfaceAlt = Color(0xFF141414),
        success = Color(0xFF4ADE80),
        successContainer = Color(0x1F4ADE80),
        onSuccessContainer = Color(0xFF4ADE80),
        warning = Color(0xFFFBBF24),
        danger = Color(0xFFF87171),
        isDark = true,
    )
}

val LocalYorhalTactical = staticCompositionLocalOf {
    rawTokensFor(TacticalTheme.MONO, CornerStyle.CHAMFER, semanticSignals = true, scanlines = false)
}

val YorhalShapes = Shapes(
    extraSmall = RoundedCornerShape(0.dp),
    small = RoundedCornerShape(4.dp),
    medium = RoundedCornerShape(6.dp),
    large = RoundedCornerShape(10.dp),
    extraLarge = RoundedCornerShape(14.dp),
)

val YorhalTypography = Typography(
    displaySmall = TextStyle(fontSize = 30.sp, lineHeight = 36.sp, fontWeight = FontWeight.Bold),
    headlineMedium = TextStyle(fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold),
    headlineSmall = TextStyle(fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold),
    titleLarge = TextStyle(fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold),
    titleMedium = TextStyle(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold),
    bodyLarge = TextStyle(fontSize = 15.sp, lineHeight = 22.sp, fontWeight = FontWeight.Normal),
    bodyMedium = TextStyle(fontSize = 13.sp, lineHeight = 19.sp, fontWeight = FontWeight.Normal),
    labelLarge = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Bold),
    labelMedium = TextStyle(fontSize = 11.sp, lineHeight = 15.sp, fontWeight = FontWeight.SemiBold),
    labelSmall = TextStyle(fontSize = 10.sp, lineHeight = 13.sp, fontWeight = FontWeight.Bold),
)

fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = "tnum")
fun TextStyle.tabularMono(): TextStyle = copy(fontFamily = FontFamily.Monospace, fontFeatureSettings = "tnum")

@Composable
fun YorhalTheme(
    tacticalTheme: TacticalTheme = TacticalTheme.MONO,
    cornerStyle: CornerStyle = CornerStyle.CHAMFER,
    semanticSignals: Boolean = true,
    scanlines: Boolean = false,
    content: @Composable () -> Unit,
) {
    val t = rawTokensFor(tacticalTheme, cornerStyle, semanticSignals, scanlines)
    val colorScheme = if (t.isDark) {
        darkColorScheme(
            primary = t.accent,
            onPrimary = t.accentInk,
            primaryContainer = t.accentSoft,
            onPrimaryContainer = t.accent,
            secondary = t.textMuted,
            onSecondary = t.bgCanvas,
            secondaryContainer = t.bgSurface2,
            onSecondaryContainer = t.text,
            tertiary = t.warn,
            onTertiary = t.bgCanvas,
            background = t.bgCanvas,
            onBackground = t.text,
            surface = t.bgSurface,
            onSurface = t.text,
            surfaceVariant = t.bgSurface2,
            onSurfaceVariant = t.textMuted,
            surfaceContainerLowest = t.bgInset,
            surfaceContainerLow = t.bgSurface,
            surfaceContainer = t.bgSurface,
            surfaceContainerHigh = t.bgSurface2,
            surfaceContainerHighest = t.bgSurface2,
            outline = t.borderStrong,
            outlineVariant = t.border,
            error = t.err,
            onError = if (t.isDark) Color(0xFF1A0707) else Color.White,
            errorContainer = t.errSoft,
            onErrorContainer = t.err,
        )
    } else {
        lightColorScheme(
            primary = t.accent,
            onPrimary = t.accentInk,
            primaryContainer = t.accentSoft,
            onPrimaryContainer = t.accent,
            secondary = t.textMuted,
            onSecondary = Color.White,
            secondaryContainer = t.bgSurface2,
            onSecondaryContainer = t.text,
            tertiary = t.warn,
            onTertiary = Color.White,
            background = t.bgCanvas,
            onBackground = t.text,
            surface = t.bgSurface,
            onSurface = t.text,
            surfaceVariant = t.bgSurface2,
            onSurfaceVariant = t.textMuted,
            surfaceContainerLowest = t.bgSurface,
            surfaceContainerLow = t.bgInset,
            surfaceContainer = t.bgSurface2,
            surfaceContainerHigh = t.bgSurface2,
            surfaceContainerHighest = t.bgSurface2,
            outline = t.borderStrong,
            outlineVariant = t.border,
            error = t.err,
            onError = Color.White,
            errorContainer = t.errSoft,
            onErrorContainer = t.err,
        )
    }

    val extraColors = YorhalExtraColors(
        cardSurface = t.bgSurface,
        cardSurfaceAlt = t.bgSurface2,
        success = t.ok,
        successContainer = t.okSoft,
        onSuccessContainer = t.ok,
        warning = t.warn,
        danger = t.err,
        isDark = t.isDark,
    )

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !t.isDark
            controller.isAppearanceLightNavigationBars = !t.isDark
        }
    }

    CompositionLocalProvider(
        LocalYorhalTactical provides t,
        LocalYorhalExtraColors provides extraColors,
        LocalContentColor provides t.text,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            shapes = YorhalShapes,
            typography = YorhalTypography,
            content = content,
        )
    }
}
