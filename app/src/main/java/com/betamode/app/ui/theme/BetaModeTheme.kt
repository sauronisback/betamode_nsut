package com.betamode.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object BetaColors {
    val Background = Color(0xFFF7F3E7)
    val Surface = Color(0xFFFFFDF6)
    val Ink = Color(0xFF1F2A30)
    val InkMuted = Color(0xFF55615F)
    val TitleNavy = Color(0xFF183E5C)
    val Primary = Color(0xFF24557A)
    val Banner = Color(0xFF1B3B55)
    val BannerSub = Color(0xFFD5DFE6)
    val Ring = Color(0xFF1A84F0)
    val Success = Color(0xFF35694F)
    val SuccessMist = Color(0xFFDDEFE2)
    val SuccessTint = Color(0xFFCDE7D5)
    val BlueMist = Color(0xFFDCEAF6)
    val Peach = Color(0xFFF6D5C3)
    val AmberMist = Color(0xFFFBEBBC)
    val Amber = Color(0xFFEFC15A)
    val AmberInk = Color(0xFF453311)
    val Danger = Color(0xFF86333F)
    val DangerMist = Color(0xFFF8DEDA)
    val Outline = Color(0xFF8A979E)
    val Disabled = Color(0xFFE9E3D2)
}

private val BetaLightScheme = lightColorScheme(
    primary = BetaColors.Primary,
    onPrimary = Color.White,
    secondary = BetaColors.Success,
    onSecondary = Color.White,
    background = BetaColors.Background,
    onBackground = BetaColors.Ink,
    surface = BetaColors.Surface,
    onSurface = BetaColors.Ink,
    surfaceVariant = BetaColors.BlueMist,
    onSurfaceVariant = BetaColors.InkMuted,
    error = BetaColors.Danger,
    onError = Color.White,
    outline = BetaColors.Outline,
)

private val BetaTypography = Typography(
    displaySmall = TextStyle(
        fontSize = 32.sp,
        lineHeight = 38.sp,
        fontWeight = FontWeight.Bold,
    ),
    headlineMedium = TextStyle(
        fontSize = 28.sp,
        lineHeight = 34.sp,
        fontWeight = FontWeight.Bold,
    ),
    headlineSmall = TextStyle(
        fontSize = 22.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.Bold,
    ),
    titleLarge = TextStyle(
        fontSize = 20.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    bodyLarge = TextStyle(
        fontSize = 18.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.Normal,
    ),
    bodyMedium = TextStyle(
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Normal,
    ),
    labelMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Medium,
    ),
)

@Composable
fun BetaModeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = BetaLightScheme,
        typography = BetaTypography,
        content = content,
    )
}

