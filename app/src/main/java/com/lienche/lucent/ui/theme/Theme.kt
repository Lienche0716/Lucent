package com.lienche.lucent.ui.theme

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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

@Immutable
data class LucentColors(
    val isDark: Boolean,
    val backgroundBase: Color,
    val auroraOrb1: Color,
    val auroraOrb2: Color,
    val auroraOrb3: Color,
    val auroraOrb4: Color,
    val glassSurface: Color,
    val glassSurfaceElevated: Color,
    val glassInputFill: Color,
    val glassRimTop: Color,
    val glassRimBottom: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val accentCyan: Color,
    val accentViolet: Color,
    val accentRose: Color,
    val accentEmerald: Color,
    val dangerRed: Color,
    val pillActiveFill: Color,
    val shadowColor: Color,
)

val DarkLucentColors = LucentColors(
    isDark = true,
    backgroundBase = Color(0xFF060913),
    auroraOrb1 = Color(0xFF22A7F0),   // Luminous Glacier Cyan
    auroraOrb2 = Color(0xFF7B4DFF),   // Deep Opal Violet
    auroraOrb3 = Color(0xFFFF4D8D),   // Douyin Rose Prism
    auroraOrb4 = Color(0xFF00E5B8),   // Aurora Mint
    glassSurface = Color(0x22FFFFFF),
    glassSurfaceElevated = Color(0x30FFFFFF),
    glassInputFill = Color(0x1C091022),
    glassRimTop = Color(0x99FFFFFF),
    glassRimBottom = Color(0x28FFFFFF),
    textPrimary = Color(0xFFF7FAFF),
    textSecondary = Color(0xCCDCE6F8),
    textMuted = Color(0x88A8B8D8),
    accentCyan = Color(0xFF56E1FF),
    accentViolet = Color(0xFFA48BFF),
    accentRose = Color(0xFFFF6BA3),
    accentEmerald = Color(0xFF47F0B2),
    dangerRed = Color(0xFFFF6B7A),
    pillActiveFill = Color(0x36FFFFFF),
    shadowColor = Color(0x66000000),
)

val LightLucentColors = LucentColors(
    isDark = false,
    backgroundBase = Color(0xFFEAF2FA),
    auroraOrb1 = Color(0xFF6DD5FA),   // Morning Sky Blue
    auroraOrb2 = Color(0xFFB39DFF),   // Soft Lavender Glass
    auroraOrb3 = Color(0xFFFF9EC4),   // Rose Silk
    auroraOrb4 = Color(0xFF7CF2D4),   // Mint Glacier
    glassSurface = Color(0x66FFFFFF),
    glassSurfaceElevated = Color(0x85FFFFFF),
    glassInputFill = Color(0x55FFFFFF),
    glassRimTop = Color(0xE6FFFFFF),
    glassRimBottom = Color(0x66FFFFFF),
    textPrimary = Color(0xFF0D172A),
    textSecondary = Color(0xCC283A5A),
    textMuted = Color(0x99576B8F),
    accentCyan = Color(0xFF0088CC),
    accentViolet = Color(0xFF6344E5),
    accentRose = Color(0xFFE03477),
    accentEmerald = Color(0xFF00A676),
    dangerRed = Color(0xFFD93848),
    pillActiveFill = Color(0x99FFFFFF),
    shadowColor = Color(0x220D1A33),
)

val LocalLucentColors = staticCompositionLocalOf { DarkLucentColors }

private val LucentTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.6).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.3).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.2).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 21.sp,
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
        lineHeight = 20.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.1.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
    ),
)

enum class ThemeMode(val label: String) {
    SYSTEM("跟随系统"),
    DARK("暗夜极光"),
    LIGHT("冰川晨光"),
}

@Composable
fun LucentTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit,
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }
    val lucentColors = if (isDark) DarkLucentColors else LightLucentColors
    val m3Scheme = if (isDark) {
        darkColorScheme(
            primary = lucentColors.accentCyan,
            secondary = lucentColors.accentViolet,
            tertiary = lucentColors.accentRose,
            background = lucentColors.backgroundBase,
            surface = lucentColors.backgroundBase,
            onPrimary = Color(0xFF04131E),
            onBackground = lucentColors.textPrimary,
            onSurface = lucentColors.textPrimary,
            error = lucentColors.dangerRed,
        )
    } else {
        lightColorScheme(
            primary = lucentColors.accentCyan,
            secondary = lucentColors.accentViolet,
            tertiary = lucentColors.accentRose,
            background = lucentColors.backgroundBase,
            surface = lucentColors.backgroundBase,
            onPrimary = Color.White,
            onBackground = lucentColors.textPrimary,
            onSurface = lucentColors.textPrimary,
            error = lucentColors.dangerRed,
        )
    }

    CompositionLocalProvider(LocalLucentColors provides lucentColors) {
        MaterialTheme(
            colorScheme = m3Scheme,
            typography = LucentTypography,
            content = content,
        )
    }
}
