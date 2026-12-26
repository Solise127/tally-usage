package dev.solise.tally.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import dev.solise.tally.data.ThemeMode

/** Exact Windows HeroUI + Geist palette tokens. */
@Immutable
data class TallyPalette(
    val isDark: Boolean,
    val canvas: Color,
    val surface: Color,
    val surfaceSecondary: Color,
    val border: Color,
    val borderSubtle: Color,
    val accent: Color,
    val accentSoft: Color,
    val accentContainer: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val positive: Color,
    val positiveBg: Color,
    val negative: Color,
    val negativeBg: Color,
    val heatmap: List<Color>,
    val glassTint: Color,
    val glassRimTop: Color,
    val glassRimBottom: Color,
    val glassPillActive: Color,
    val glassPillBorder: Color,
)

val TallyBlue = Color(0xFF007FFF)
val TallyBlueSoft = Color(0xFF48A7FF)
val TallyEmerald = Color(0xFF34D399)
val TallyCyan = Color(0xFF38BDF8)
val TallyIndigo = Color(0xFF818CF8)

private val DarkPalette = TallyPalette(
    isDark = true,
    canvas = Color(0xFF0D1016),
    surface = Color(0xFF151922),
    surfaceSecondary = Color(0xFF1D2230),
    border = Color(0xFF262C3A),
    borderSubtle = Color(0xFF1E2330),
    accent = Color(0xFF007FFF),
    accentSoft = Color(0xFF48A7FF),
    accentContainer = Color(0xFF10243E),
    textPrimary = Color(0xFFF2F4F7),
    textSecondary = Color(0xFFA0A8B6),
    textMuted = Color(0xFF6B7280),
    positive = Color(0xFF34D399),
    positiveBg = Color(0xFF0F2922),
    negative = Color(0xFFFB7185),
    negativeBg = Color(0xFF2D141B),
    heatmap = listOf(
        Color(0xFF232834),
        Color(0xFF0C2D4D),
        Color(0xFF0F4D82),
        Color(0xFF1565B8),
        Color(0xFF007FFF),
    ),
    glassTint = Color(0xCC161B26),
    glassRimTop = Color(0x3DFFFFFF),
    glassRimBottom = Color(0x12FFFFFF),
    glassPillActive = Color(0x2EFFFFFF),
    glassPillBorder = Color(0x30FFFFFF),
)

private val LightPalette = TallyPalette(
    isDark = false,
    canvas = Color(0xFFF6F8FB),
    surface = Color(0xFFFFFFFF),
    surfaceSecondary = Color(0xFFEDF1F7),
    border = Color(0xFFE5EAF2),
    borderSubtle = Color(0xFFEEF2F7),
    accent = Color(0xFF007FFF),
    accentSoft = Color(0xFF2563EB),
    accentContainer = Color(0xFFE6F2FF),
    textPrimary = Color(0xFF0F172A),
    textSecondary = Color(0xFF475569),
    textMuted = Color(0xFF8390A3),
    positive = Color(0xFF059669),
    positiveBg = Color(0xFFECFDF5),
    negative = Color(0xFFE11D48),
    negativeBg = Color(0xFFFFF1F2),
    heatmap = listOf(
        Color(0xFFEBEFF5),
        Color(0xFFBFDBFE),
        Color(0xFF93C5FD),
        Color(0xFF3B82F6),
        Color(0xFF007FFF),
    ),
    glassTint = Color(0xD6FFFFFF),
    glassRimTop = Color(0xF5FFFFFF),
    glassRimBottom = Color(0x140F172A),
    glassPillActive = Color(0xFFFFFFFF),
    glassPillBorder = Color(0x140F172A),
)

val LocalTallyPalette = staticCompositionLocalOf { DarkPalette }

private val DarkColors = darkColorScheme(
    primary = DarkPalette.accent,
    onPrimary = Color.White,
    primaryContainer = DarkPalette.accentContainer,
    onPrimaryContainer = Color(0xFFBAE6FD),
    secondary = DarkPalette.accentSoft,
    onSecondary = Color(0xFF06131F),
    background = DarkPalette.canvas,
    onBackground = DarkPalette.textPrimary,
    surface = DarkPalette.surface,
    onSurface = DarkPalette.textPrimary,
    surfaceVariant = DarkPalette.surfaceSecondary,
    onSurfaceVariant = DarkPalette.textSecondary,
    outline = DarkPalette.border,
    outlineVariant = DarkPalette.borderSubtle,
    error = DarkPalette.negative,
    onError = Color.White,
)

private val LightColors = lightColorScheme(
    primary = LightPalette.accent,
    onPrimary = Color.White,
    primaryContainer = LightPalette.accentContainer,
    onPrimaryContainer = Color(0xFF0055B3),
    secondary = LightPalette.accentSoft,
    onSecondary = Color.White,
    background = LightPalette.canvas,
    onBackground = LightPalette.textPrimary,
    surface = LightPalette.surface,
    onSurface = LightPalette.textPrimary,
    surfaceVariant = LightPalette.surfaceSecondary,
    onSurfaceVariant = LightPalette.textSecondary,
    outline = LightPalette.border,
    outlineVariant = LightPalette.borderSubtle,
    error = LightPalette.negative,
    onError = Color.White,
)

private val TallyTypography = Typography(
    headlineMedium = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.5).sp,
        fontFeatureSettings = "tnum",
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.2).sp,
    ),
    titleSmall = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    labelSmall = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
    ),
)

@Composable
fun TallyTheme(
    themeMode: ThemeMode,
    content: @Composable () -> Unit,
) {
    val dark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }
    val palette = if (dark) DarkPalette else LightPalette
    CompositionLocalProvider(LocalTallyPalette provides palette) {
        MaterialTheme(
            colorScheme = if (dark) DarkColors else LightColors,
            typography = TallyTypography,
            content = content,
        )
    }
}
