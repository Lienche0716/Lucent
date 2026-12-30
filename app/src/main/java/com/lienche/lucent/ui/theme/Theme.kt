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

enum class WallpaperStyle(
    val label: String,
    val subtitle: String,
    val isLightPalette: Boolean,
) {
    ABYSSAL_SILK("深海丝绸", "钛蓝墨韵 · 液态暗调", false),
    PORCELAIN_MIST("晨雾梨白", "通透冰川 · 极简亮色", true),
    MOLTEN_AMBER("暮光琥珀", "暗金玄石 · 温暖氛围", false),
    ALPINE_GLASS("苍穹翡翠", "冰川碧影 · 清冽质感", false),
}

enum class ThemeMode(val label: String) {
    SYSTEM("跟随系统"),
    DARK("深色"),
    LIGHT("浅色"),
}

@Immutable
data class LucentColors(
    val isDark: Boolean,
    val backgroundBase: Color,
    val silkBase: Color,
    val silkMid: Color,
    val silkRibbon: Color,
    val silkHighlight: Color,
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
    val shadowColor: Color,
)

private val AbyssalSilkColors = LucentColors(
    isDark = true,
    backgroundBase = Color(0xFF050811),
    silkBase = Color(0xFF060B16),
    silkMid = Color(0xFF142748),
    silkRibbon = Color(0xFF2F5E94),
    silkHighlight = Color(0xFFD6E9FF),
    glassSurface = Color(0x400A0F1C),
    glassSurfaceElevated = Color(0x52101726),
    glassInputFill = Color(0x40060A14),
    glassRimTop = Color(0xD8FFFFFF),
    glassRimBottom = Color(0x30FFFFFF),
    textPrimary = Color(0xFFF6F9FF),
    textSecondary = Color(0xCCD4DFEE),
    textMuted = Color(0x889AA9C2),
    accentCyan = Color(0xFF64D2FF),
    accentViolet = Color(0xFF9F9BFF),
    accentRose = Color(0xFFFF5E84),
    accentEmerald = Color(0xFF34D399),
    dangerRed = Color(0xFFFF6B7A),
    shadowColor = Color(0x78000000),
)

private val PorcelainMistColors = LucentColors(
    isDark = false,
    backgroundBase = Color(0xFFF2F5FA),
    silkBase = Color(0xFFE7EEF7),
    silkMid = Color(0xFFC3D7F2),
    silkRibbon = Color(0xFF8CB4EA),
    silkHighlight = Color(0xFFFFFFFF),
    glassSurface = Color(0x52FFFFFF),
    glassSurfaceElevated = Color(0x6EFFFFFF),
    glassInputFill = Color(0x5CFFFFFF),
    glassRimTop = Color(0xF5FFFFFF),
    glassRimBottom = Color(0x78FFFFFF),
    textPrimary = Color(0xFF0C1524),
    textSecondary = Color(0xCC30425E),
    textMuted = Color(0x99627491),
    accentCyan = Color(0xFF007AFF),
    accentViolet = Color(0xFF5E5CE6),
    accentRose = Color(0xFFE63963),
    accentEmerald = Color(0xFF0A9D6B),
    dangerRed = Color(0xFFD93848),
    shadowColor = Color(0x220D1B2A),
)

private val MoltenAmberColors = LucentColors(
    isDark = true,
    backgroundBase = Color(0xFF0C0907),
    silkBase = Color(0xFF100B08),
    silkMid = Color(0xFF3B2416),
    silkRibbon = Color(0xFF8A5229),
    silkHighlight = Color(0xFFFFDFB8),
    glassSurface = Color(0x42140E0A),
    glassSurfaceElevated = Color(0x541C140F),
    glassInputFill = Color(0x420B0806),
    glassRimTop = Color(0xD8FFF3E2),
    glassRimBottom = Color(0x30FFE2C2),
    textPrimary = Color(0xFFFCF7F0),
    textSecondary = Color(0xCCE3D3C0),
    textMuted = Color(0x88AD9982),
    accentCyan = Color(0xFFFFB454),
    accentViolet = Color(0xFFE88D67),
    accentRose = Color(0xFFFF6B7A),
    accentEmerald = Color(0xFF4ADE99),
    dangerRed = Color(0xFFFF6B7A),
    shadowColor = Color(0x78000000),
)

private val AlpineGlassColors = LucentColors(
    isDark = true,
    backgroundBase = Color(0xFF050F12),
    silkBase = Color(0xFF061317),
    silkMid = Color(0xFF0E3840),
    silkRibbon = Color(0xFF24757B),
    silkHighlight = Color(0xFFC9FAF3),
    glassSurface = Color(0x4007151A),
    glassSurfaceElevated = Color(0x520C1F26),
    glassInputFill = Color(0x40040E12),
    glassRimTop = Color(0xD8E8FFFC),
    glassRimBottom = Color(0x30A6F5EA),
    textPrimary = Color(0xFFF3FDFC),
    textSecondary = Color(0xCCC4E3E0),
    textMuted = Color(0x8884ACA8),
    accentCyan = Color(0xFF4AE8D2),
    accentViolet = Color(0xFF7BC8FF),
    accentRose = Color(0xFFFF6E92),
    accentEmerald = Color(0xFF4ADE80),
    dangerRed = Color(0xFFFF6B7A),
    shadowColor = Color(0x78000000),
)

val LocalLucentColors = staticCompositionLocalOf { AbyssalSilkColors }

private val LucentTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.7).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 23.sp,
        lineHeight = 29.sp,
        letterSpacing = (-0.4).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.25).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 21.sp,
        letterSpacing = (-0.1).sp,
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

@Composable
fun LucentTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    wallpaperStyle: WallpaperStyle = WallpaperStyle.ABYSSAL_SILK,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val effectiveStyle = when (themeMode) {
        ThemeMode.LIGHT -> WallpaperStyle.PORCELAIN_MIST
        ThemeMode.DARK -> if (wallpaperStyle.isLightPalette) WallpaperStyle.ABYSSAL_SILK else wallpaperStyle
        ThemeMode.SYSTEM -> if (!systemDark) WallpaperStyle.PORCELAIN_MIST else {
            if (wallpaperStyle.isLightPalette) WallpaperStyle.ABYSSAL_SILK else wallpaperStyle
        }
    }

    val lucentColors = when (effectiveStyle) {
        WallpaperStyle.ABYSSAL_SILK -> AbyssalSilkColors
        WallpaperStyle.PORCELAIN_MIST -> PorcelainMistColors
        WallpaperStyle.MOLTEN_AMBER -> MoltenAmberColors
        WallpaperStyle.ALPINE_GLASS -> AlpineGlassColors
    }

    val m3Scheme = if (lucentColors.isDark) {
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
