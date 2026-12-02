package com.xgames.core.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object XColors {
    // Obsidian Dark + Warm Orange Design System
    val Background = Color(0xFF121214)
    val BackgroundDeep = Color(0xFF0A0A0D)
    val DrawerSurface = Color(0xFF151518)
    val Surface = Color(0xFF1A1A1E)
    val SurfaceRaised = Color(0xFF222227)
    val Border = Color(0xFF2C2C33)
    val BorderHover = Color(0xFF52525B)

    val Accent = Color(0xFFF38020)
    val AccentBright = Color(0xFFFAAD3F)
    val AccentContainer = Color(0xFF2B1B0E)

    val Success = Color(0xFF22C55E)
    val SuccessContainer = Color(0xFF0E2918)
    val Warning = Color(0xFFFAAD3F)
    val WarningContainer = Color(0xFF2B1B0E)
    val Danger = Color(0xFFEF4444)
    val DangerContainer = Color(0xFF331417)

    val TextPrimary = Color(0xFFF4F4F5)
    val TextMuted = Color(0xFFA1A1AA)
    val TextSubtle = Color(0xFF71717A)

    // Luminous Prism Accent Palette for games
    val NeonCyan = Color(0xFF22D3EE)
    val NeonGold = Color(0xFFFBBF24)
    val NeonViolet = Color(0xFFA855F7)
    val NeonEmerald = Color(0xFF34D399)
    val NeonRose = Color(0xFFFB7185)
    val NeonCobalt = Color(0xFF60A5FA)
    val NeonAmber = Color(0xFFF97316)
}

private val XDarkColorScheme = darkColorScheme(
    primary = XColors.Accent,
    onPrimary = XColors.Background,
    primaryContainer = XColors.AccentContainer,
    onPrimaryContainer = XColors.AccentBright,
    secondary = XColors.NeonCyan,
    onSecondary = XColors.Background,
    background = XColors.Background,
    onBackground = XColors.TextPrimary,
    surface = XColors.Surface,
    onSurface = XColors.TextPrimary,
    surfaceVariant = XColors.SurfaceRaised,
    onSurfaceVariant = XColors.TextMuted,
    outline = XColors.Border,
    error = XColors.Danger,
    onError = XColors.TextPrimary
)

private val XTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Black,
        fontSize = 30.sp,
        letterSpacing = (-0.5).sp,
        color = XColors.TextPrimary
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 22.sp,
        letterSpacing = 0.sp,
        color = XColors.TextPrimary
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 16.sp,
        color = XColors.TextPrimary
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 13.sp,
        letterSpacing = 0.8.sp,
        color = XColors.TextPrimary
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 10.sp,
        letterSpacing = 1.4.sp,
        color = XColors.Accent
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        color = XColors.TextMuted
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        color = XColors.TextMuted
    )
)

@Composable
fun XGamesTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = XDarkColorScheme,
        typography = XTypography,
        content = content
    )
}
