package dev.mlauncher.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object MLauncherPalette {
    val AmoledBlack = Color(0xFF000000)
    val DeepNight = Color(0xFF040407)
    val SurfaceCard = Color(0xFF14131E)
    val SurfaceElevated = Color(0xFF1C1B2A)
    val SubtleStroke = Color(0x1EFFFFFF)

    val ClockDigits = Color(0xFFC7CEDF)
    val PastelBlue = Color(0xFF6B8FD4)
    val PastelCoral = Color(0xFFE06B7D)
    val PastelLavender = Color(0xFFA486DB)
    val PastelSage = Color(0xFF8AC48F)
    val PastelOchre = Color(0xFFC7AD6E)

    val BatteryLowTrack = Color(0xFF33151D)
    val BatteryHealthyTrack = Color(0xFF152924)
    val BatteryHealthyFill = Color(0xFF6BC4A6)

    val TextPrimary = Color(0xFFECECF4)
    val TextSecondary = Color(0xFF9898AA)
    val InkDark = Color(0xFF14131E)

    val TextSlotAccents = listOf(
        PastelSage,
        PastelLavender,
        PastelBlue,
        PastelCoral,
        PastelOchre,
    )

    val PetalSlotAccents = listOf(
        PastelBlue,
        PastelCoral,
        PastelOchre,
        PastelSage,
    )
}

private val DarkColorScheme = darkColorScheme(
    primary = MLauncherPalette.PastelLavender,
    onPrimary = MLauncherPalette.InkDark,
    secondary = MLauncherPalette.PastelSage,
    onSecondary = MLauncherPalette.InkDark,
    tertiary = MLauncherPalette.PastelCoral,
    background = MLauncherPalette.DeepNight,
    onBackground = MLauncherPalette.TextPrimary,
    surface = MLauncherPalette.SurfaceCard,
    onSurface = MLauncherPalette.TextPrimary,
    surfaceVariant = MLauncherPalette.SurfaceElevated,
    onSurfaceVariant = MLauncherPalette.TextSecondary,
    outline = MLauncherPalette.SubtleStroke,
)

private val MLauncherTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 64.sp,
        lineHeight = 68.sp,
        letterSpacing = (-1.5).sp,
        fontFeatureSettings = "tnum",
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 32.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.5).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.3.sp,
    ),
)

@Composable
fun MLauncherTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColorScheme,
        typography = MLauncherTypography,
        content = content,
    )
}
