package com.lifeos.hub.core.design

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lifeos.hub.data.model.AppearanceMode
import com.lifeos.hub.data.model.AccentPalette

/**
 * LifeOS colour tokens.
 *
 * Every surface in the app is drawn from this single token set so the glass
 * treatment stays consistent across screens and both themes.
 */
@Immutable
data class LifeOsColors(
    val isDark: Boolean,
    val backdrop: List<Color>,
    val auroraA: Color,
    val auroraB: Color,
    val auroraC: Color,
    val glassTint: Color,
    val glassTintStrong: Color,
    val glassHighlight: Color,
    val strokeTop: Color,
    val strokeBottom: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val success: Color,
    val danger: Color,
    val warning: Color,
    val task: Color,
    val fitness: Color,
    val expenses: Color,
    val shopping: Color,
    val portfolio: Color,
    val services: Color,
    val navTint: Color,
    val scrim: Color,
    val ripple: Color,
)

internal val DarkLifeOsColors = LifeOsColors(
    isDark = true,
    backdrop = listOf(Color(0xFF05060F), Color(0xFF0A0A1C), Color(0xFF120B2A)),
    auroraA = Color(0xFF7C3AED),
    auroraB = Color(0xFF4F46E5),
    auroraC = Color(0xFF22D3EE),
    glassTint = Color(0x14FFFFFF),
    glassTintStrong = Color(0x1FFFFFFF),
    glassHighlight = Color(0x0DFFFFFF),
    strokeTop = Color(0x33FFFFFF),
    strokeBottom = Color(0x08FFFFFF),
    textPrimary = Color(0xFFF5F3FF),
    textSecondary = Color(0xFFA9B0CE),
    textTertiary = Color(0xFF6F7796),
    success = Color(0xFF34D399),
    danger = Color(0xFFFB7185),
    warning = Color(0xFFFBBF24),
    task = Color(0xFF60A5FA),
    fitness = Color(0xFF22D3EE),
    expenses = Color(0xFFF472B6),
    shopping = Color(0xFFA78BFA),
    portfolio = Color(0xFF34D399),
    services = Color(0xFFC084FC),
    navTint = Color(0xFF0B0A1C),
    scrim = Color(0xB3050610),
    ripple = Color(0x33FFFFFF),
)

internal val LightLifeOsColors = LifeOsColors(
    isDark = false,
    backdrop = listOf(Color(0xFFF6F3FF), Color(0xFFEEF1FF), Color(0xFFF7FAFF)),
    auroraA = Color(0x66C4B5FD),
    auroraB = Color(0x55618BFF),
    auroraC = Color(0x5567E8F9),
    glassTint = Color(0xB3FFFFFF),
    glassTintStrong = Color(0xE6FFFFFF),
    glassHighlight = Color(0xFFFFFFFF),
    strokeTop = Color(0xFFFFFFFF),
    strokeBottom = Color(0x2EFFFFFF),
    textPrimary = Color(0xFF171235),
    textSecondary = Color(0xFF4D4A6B),
    textTertiary = Color(0xFF7A7797),
    success = Color(0xFF059669),
    danger = Color(0xFFE11D48),
    warning = Color(0xFFB45309),
    task = Color(0xFF2563EB),
    fitness = Color(0xFF0891B2),
    expenses = Color(0xFFDB2777),
    shopping = Color(0xFF7C3AED),
    portfolio = Color(0xFF059669),
    services = Color(0xFF9333EA),
    navTint = Color(0xFFFBFAFF),
    scrim = Color(0x66808099),
    ripple = Color(0x22000000),
)

/**
 * Accent palettes let the dashboard keep the same glass structure while the
 * primary hue changes — the "custom colour" part of the personalisation promise.
 */
@Immutable
data class AccentColors(
    val key: AccentPalette,
    val label: String,
    val primary: Color,
    val primaryBright: Color,
    val primaryDeep: Color,
    val secondary: Color,
    val gradient: List<Color>,
)

val AccentPalettes: List<AccentColors> = listOf(
    AccentColors(
        key = AccentPalette.VIOLET,
        label = "Violet",
        primary = Color(0xFF8B5CF6),
        primaryBright = Color(0xFFC4B5FD),
        primaryDeep = Color(0xFF4C1D95),
        secondary = Color(0xFF6366F1),
        gradient = listOf(Color(0xFFA855F7), Color(0xFF6366F1)),
    ),
    AccentColors(
        key = AccentPalette.AURORA,
        label = "Aurora",
        primary = Color(0xFF22D3EE),
        primaryBright = Color(0xFFA5F3FC),
        primaryDeep = Color(0xFF0E7490),
        secondary = Color(0xFF3B82F6),
        gradient = listOf(Color(0xFF2DD4BF), Color(0xFF3B82F6)),
    ),
    AccentColors(
        key = AccentPalette.SUNSET,
        label = "Sunset",
        primary = Color(0xFFFB7185),
        primaryBright = Color(0xFFFDBA74),
        primaryDeep = Color(0xFF9F1239),
        secondary = Color(0xFFF59E0B),
        gradient = listOf(Color(0xFFF472B6), Color(0xFFF59E0B)),
    ),
    AccentColors(
        key = AccentPalette.EMERALD,
        label = "Emerald",
        primary = Color(0xFF34D399),
        primaryBright = Color(0xFFA7F3D0),
        primaryDeep = Color(0xFF065F46),
        secondary = Color(0xFF10B981),
        gradient = listOf(Color(0xFF34D399), Color(0xFF059669)),
    ),
)

fun accentFor(palette: AccentPalette): AccentColors =
    AccentPalettes.firstOrNull { it.key == palette } ?: AccentPalettes.first()

val LocalLifeOsColors = staticCompositionLocalOf { DarkLifeOsColors }
val LocalLifeOsAccent = staticCompositionLocalOf { AccentPalettes.first() }

/** Semantic per-domain accents used by cards, chips and charts. */
val LifeOsColors.reminder: Color get() = task
val LifeOsColors.money: Color get() = expenses

private val LifeOsTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 40.sp,
        lineHeight = 46.sp,
        letterSpacing = (-1).sp,
    ),
    displayMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 32.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.6).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.4).sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 21.sp,
        lineHeight = 27.sp,
        letterSpacing = (-0.2).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.5.sp,
        lineHeight = 19.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 17.sp,
        letterSpacing = 0.1.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.4.sp,
    ),
)

private val LifeOsShapes = Shapes(
    extraSmall = androidx.compose.foundation.shape.RoundedCornerShape(10.dp),
    small = androidx.compose.foundation.shape.RoundedCornerShape(14.dp),
    medium = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
    large = androidx.compose.foundation.shape.RoundedCornerShape(26.dp),
    extraLarge = androidx.compose.foundation.shape.RoundedCornerShape(32.dp),
)

@Composable
fun LifeOsTheme(
    mode: AppearanceMode = AppearanceMode.DARK,
    palette: AccentPalette = AccentPalette.VIOLET,
    content: @Composable () -> Unit,
) {
    val dark = when (mode) {
        AppearanceMode.DARK -> true
        AppearanceMode.LIGHT -> false
        AppearanceMode.SYSTEM -> isSystemInDarkTheme()
    }
    val colors = if (dark) DarkLifeOsColors else LightLifeOsColors
    val accent = accentFor(palette)

    val scheme = if (dark) {
        darkColorScheme(
            primary = accent.primary,
            onPrimary = Color.White,
            primaryContainer = accent.primaryDeep,
            onPrimaryContainer = Color(0xFFEDE9FE),
            secondary = accent.secondary,
            onSecondary = Color.White,
            tertiary = colors.fitness,
            background = colors.backdrop.last(),
            onBackground = colors.textPrimary,
            surface = Color(0xFF121026),
            onSurface = colors.textPrimary,
            surfaceVariant = Color(0xFF1B1836),
            onSurfaceVariant = colors.textSecondary,
            outline = Color(0xFF3C3760),
            outlineVariant = Color(0xFF2A2645),
            error = colors.danger,
            onError = Color(0xFF3B0210),
            scrim = colors.scrim,
        )
    } else {
        lightColorScheme(
            primary = accent.primaryDeep,
            onPrimary = Color.White,
            primaryContainer = Color(0xFFEDE9FE),
            onPrimaryContainer = Color(0xFF2E1065),
            secondary = accent.secondary,
            onSecondary = Color.White,
            tertiary = colors.fitness,
            background = colors.backdrop.first(),
            onBackground = colors.textPrimary,
            surface = Color.White,
            onSurface = colors.textPrimary,
            surfaceVariant = Color(0xFFF0EDFF),
            onSurfaceVariant = colors.textSecondary,
            outline = Color(0xFFB9B4D6),
            outlineVariant = Color(0xFFD8D4EE),
            error = colors.danger,
            onError = Color.White,
            scrim = colors.scrim,
        )
    }

    CompositionLocalProvider(
        LocalLifeOsColors provides colors,
        LocalLifeOsAccent provides accent,
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = LifeOsTypography,
            shapes = LifeOsShapes,
            content = content,
        )
    }
}
