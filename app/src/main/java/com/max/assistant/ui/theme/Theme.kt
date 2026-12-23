package com.max.assistant.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object MaxColors {
    val DeepSpace = Color(0xFF070812)
    val SurfaceDark = Color(0xFF101326)
    val SurfaceCard = Color(0xFF171B34)
    val SurfaceElevated = Color(0xFF1F2444)
    val BorderGlow = Color(0xFF2F3664)
    val PurplePrimary = Color(0xFF9B5CFF)
    val PurpleSoft = Color(0xFFC4A1FF)
    val BlueAccent = Color(0xFF38BDF8)
    val CyanGlow = Color(0xFF22D3EE)
    val EmeraldOk = Color(0xFF34D399)
    val AmberWarn = Color(0xFFFBBF24)
    val RoseAlert = Color(0xFFFB7185)
    val TextPrimary = Color(0xFFF4F6FF)
    val TextSecondary = Color(0xFFA0A8CC)
}

private val MaxDarkColorScheme = darkColorScheme(
    primary = MaxColors.PurplePrimary,
    onPrimary = Color.White,
    secondary = MaxColors.BlueAccent,
    onSecondary = MaxColors.DeepSpace,
    tertiary = MaxColors.CyanGlow,
    background = MaxColors.DeepSpace,
    onBackground = MaxColors.TextPrimary,
    surface = MaxColors.SurfaceDark,
    onSurface = MaxColors.TextPrimary,
    surfaceVariant = MaxColors.SurfaceCard,
    onSurfaceVariant = MaxColors.TextSecondary,
    error = MaxColors.RoseAlert
)

private val MaxTypography = Typography(
    headlineLarge = TextStyle(
        fontSize = 28.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.5).sp,
        color = MaxColors.TextPrimary
    ),
    headlineMedium = TextStyle(
        fontSize = 22.sp,
        fontWeight = FontWeight.SemiBold,
        color = MaxColors.TextPrimary
    ),
    titleLarge = TextStyle(
        fontSize = 18.sp,
        fontWeight = FontWeight.SemiBold,
        color = MaxColors.TextPrimary
    ),
    titleMedium = TextStyle(
        fontSize = 15.sp,
        fontWeight = FontWeight.Medium,
        color = MaxColors.TextPrimary
    ),
    bodyLarge = TextStyle(
        fontSize = 15.sp,
        lineHeight = 22.sp,
        color = MaxColors.TextPrimary
    ),
    bodyMedium = TextStyle(
        fontSize = 13.sp,
        lineHeight = 19.sp,
        color = MaxColors.TextSecondary
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.3.sp,
        color = MaxColors.TextSecondary
    )
)

@Composable
fun MaxTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MaxDarkColorScheme,
        typography = MaxTypography,
        content = content
    )
}
