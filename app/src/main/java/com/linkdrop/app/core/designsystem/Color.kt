package com.linkdrop.app.core.designsystem

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

// Expressive vibrant palette (fallback when Dynamic Color is off or unavailable)
val IndigoElectric = Color(0xFF4F46E5)
val IndigoContainer = Color(0xFFE0E0FF)
val OnIndigoContainer = Color(0xFF0A006B)

val VioletVibrant = Color(0xFF7C3AED)
val VioletContainer = Color(0xFFEDE4FF)
val OnVioletContainer = Color(0xFF23005C)

val CoralAccent = Color(0xFFE11D48)
val CoralContainer = Color(0xFFFFD9E2)
val OnCoralContainer = Color(0xFF3E001D)

val SurfaceLight = Color(0xFFFBF8FF)
val SurfaceContainerLight = Color(0xFFF1ECF9)
val SurfaceContainerHighLight = Color(0xFFEAE3F5)

val SurfaceDark = Color(0xFF11111B)
val SurfaceContainerDark = Color(0xFF1C1C2B)
val SurfaceContainerHighDark = Color(0xFF26263A)

val XPlatformColor = Color(0xFF1D9BF0)
val InstagramPlatformColor = Color(0xFFE1306C)
val OtherPlatformColor = Color(0xFF6366F1)

val ExpressiveLightColorScheme = lightColorScheme(
    primary = IndigoElectric,
    onPrimary = Color.White,
    primaryContainer = IndigoContainer,
    onPrimaryContainer = OnIndigoContainer,
    secondary = VioletVibrant,
    onSecondary = Color.White,
    secondaryContainer = VioletContainer,
    onSecondaryContainer = OnVioletContainer,
    tertiary = CoralAccent,
    onTertiary = Color.White,
    tertiaryContainer = CoralContainer,
    onTertiaryContainer = OnCoralContainer,
    background = SurfaceLight,
    onBackground = Color(0xFF1A1A24),
    surface = SurfaceLight,
    onSurface = Color(0xFF1A1A24),
    surfaceVariant = SurfaceContainerLight,
    onSurfaceVariant = Color(0xFF474659),
    surfaceContainer = SurfaceContainerLight,
    surfaceContainerHigh = SurfaceContainerHighLight
)

val ExpressiveDarkColorScheme = darkColorScheme(
    primary = Color(0xFFBEC2FF),
    onPrimary = Color(0xFF1A0EA8),
    primaryContainer = Color(0xFF352AC9),
    onPrimaryContainer = Color(0xFFE0E0FF),
    secondary = Color(0xFFD2BCFF),
    onSecondary = Color(0xFF3C0091),
    secondaryContainer = Color(0xFF561CC2),
    onSecondaryContainer = Color(0xFFEDE4FF),
    tertiary = Color(0xFFFFB1C8),
    onTertiary = Color(0xFF650033),
    tertiaryContainer = Color(0xFF8E0049),
    onTertiaryContainer = Color(0xFFFFD9E2),
    background = SurfaceDark,
    onBackground = Color(0xFFE7E4F3),
    surface = SurfaceDark,
    onSurface = Color(0xFFE7E4F3),
    surfaceVariant = SurfaceContainerDark,
    onSurfaceVariant = Color(0xFFC7C4D8),
    surfaceContainer = SurfaceContainerDark,
    surfaceContainerHigh = SurfaceContainerHighDark
)
