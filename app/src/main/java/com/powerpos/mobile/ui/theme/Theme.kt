package com.powerpos.mobile.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.powerpos.mobile.R

// PowerPOS palette, carried over from the Java app and tuned for Compose.
val Brand = Color(0xFFFF5A2A)
val BrandDark = Color(0xFFF14A18)
val BrandSoft = Color(0xFFFFE3DA)
val Navy = Color(0xFF101A25)
val NavySoft = Color(0xFF192735)
val Cream = Color(0xFFF5F3EE)
val Paper = Color(0xFFFFFCF8)
val SoftSurface = Color(0xFFF8F5EF)
val Ink = Color(0xFF141C26)
val InkSoft = Color(0xFF364352)
val Muted = Color(0xFF717E8C)
val Line = Color(0xFFE6E1D8)
val Green = Color(0xFF12856F)
val GreenSoft = Color(0xFFDFF3EE)
val Amber = Color(0xFFB97808)
val AmberSoft = Color(0xFFFAEFDB)
val Blue = Color(0xFF2D62B7)
val BlueSoft = Color(0xFFEDF3FD)
val Purple = Color(0xFF7C5CD6)
val PurpleSoft = Color(0xFFF1EDFF)
val Red = Color(0xFFC73F44)
val RedSoft = Color(0xFFFDEEEB)

private val LightColors = lightColorScheme(
    primary = BrandDark,
    onPrimary = Color.White,
    primaryContainer = BrandSoft,
    onPrimaryContainer = Color(0xFF4A1808),
    secondary = Navy,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDCE7F2),
    onSecondaryContainer = Navy,
    tertiary = Green,
    onTertiary = Color.White,
    tertiaryContainer = GreenSoft,
    onTertiaryContainer = Color(0xFF063D32),
    background = Cream,
    onBackground = Ink,
    surface = Color.White,
    onSurface = Ink,
    surfaceVariant = SoftSurface,
    onSurfaceVariant = Muted,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFBFAF6),
    surfaceContainer = SoftSurface,
    surfaceContainerHigh = Color(0xFFF1EDE4),
    surfaceContainerHighest = Color(0xFFEAE4D9),
    outline = Line,
    outlineVariant = Color(0xFFECE7DD),
    error = Red,
    onError = Color.White,
    errorContainer = RedSoft,
    onErrorContainer = Color(0xFF5A1115),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFFF7A52),
    onPrimary = Color(0xFF2B0C03),
    primaryContainer = Color(0xFF552414),
    onPrimaryContainer = Color(0xFFFFDACC),
    secondary = Color(0xFFB7C9DB),
    onSecondary = Color(0xFF17222D),
    secondaryContainer = Color(0xFF283746),
    onSecondaryContainer = Color(0xFFDCE7F2),
    tertiary = Color(0xFF58CBB2),
    onTertiary = Color(0xFF052B23),
    tertiaryContainer = Color(0xFF123F37),
    onTertiaryContainer = Color(0xFFB8F3E2),
    background = Color(0xFF0D131B),
    onBackground = Color(0xFFF2F6FA),
    surface = Color(0xFF18212C),
    onSurface = Color(0xFFF2F6FA),
    surfaceVariant = Color(0xFF1F2B38),
    onSurfaceVariant = Color(0xFFB2BFCC),
    surfaceContainerLowest = Color(0xFF0F1720),
    surfaceContainerLow = Color(0xFF151E28),
    surfaceContainer = Color(0xFF1B2632),
    surfaceContainerHigh = Color(0xFF22303E),
    surfaceContainerHighest = Color(0xFF2A3A4B),
    outline = Color(0xFF3A4A5E),
    outlineVariant = Color(0xFF2A3A4B),
    error = Color(0xFFFF8C8C),
    onError = Color(0xFF3A0808),
    errorContainer = Color(0xFF5B1A1D),
    onErrorContainer = Color(0xFFFFDAD6),
)

val Sarabun = FontFamily(
    Font(R.font.sarabun_regular, FontWeight.Normal),
    Font(R.font.sarabun_bold, FontWeight.Bold),
    Font(R.font.sarabun_bold, FontWeight.SemiBold),
    Font(R.font.sarabun_bold, FontWeight.Medium),
)

private val DefaultTypography = Typography()

private val AppTypography = Typography(
    displayLarge = DefaultTypography.displayLarge.copy(fontFamily = Sarabun, fontWeight = FontWeight.Bold),
    displayMedium = DefaultTypography.displayMedium.copy(fontFamily = Sarabun, fontWeight = FontWeight.Bold),
    displaySmall = DefaultTypography.displaySmall.copy(fontFamily = Sarabun, fontWeight = FontWeight.Bold),
    headlineLarge = DefaultTypography.headlineLarge.copy(fontFamily = Sarabun, fontWeight = FontWeight.Bold),
    headlineMedium = DefaultTypography.headlineMedium.copy(fontFamily = Sarabun, fontWeight = FontWeight.Bold),
    headlineSmall = DefaultTypography.headlineSmall.copy(fontFamily = Sarabun, fontWeight = FontWeight.Bold),
    titleLarge = DefaultTypography.titleLarge.copy(fontFamily = Sarabun, fontWeight = FontWeight.Bold),
    titleMedium = DefaultTypography.titleMedium.copy(fontFamily = Sarabun, fontWeight = FontWeight.Bold),
    titleSmall = DefaultTypography.titleSmall.copy(fontFamily = Sarabun, fontWeight = FontWeight.Bold),
    bodyLarge = DefaultTypography.bodyLarge.copy(fontFamily = Sarabun),
    bodyMedium = DefaultTypography.bodyMedium.copy(fontFamily = Sarabun),
    bodySmall = DefaultTypography.bodySmall.copy(fontFamily = Sarabun),
    labelLarge = DefaultTypography.labelLarge.copy(fontFamily = Sarabun, fontWeight = FontWeight.Bold),
    labelMedium = DefaultTypography.labelMedium.copy(fontFamily = Sarabun, fontWeight = FontWeight.SemiBold),
    labelSmall = DefaultTypography.labelSmall.copy(fontFamily = Sarabun, fontWeight = FontWeight.SemiBold),
)

/** Small uppercase eyebrow style used above page titles and section headers. */
val EyebrowStyle = TextStyle(
    fontFamily = Sarabun,
    fontWeight = FontWeight.Bold,
    fontSize = 11.sp,
    letterSpacing = 1.2.sp,
)

@Composable
fun PowerPosTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = AppTypography,
        content = content,
    )
}
