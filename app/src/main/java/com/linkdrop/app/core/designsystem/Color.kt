package com.linkdrop.app.core.designsystem

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import com.linkdrop.app.domain.model.AppColorPalette

val XPlatformColor = Color(0xFF1D9BF0)
val InstagramPlatformColor = Color(0xFFE1306C)
val OtherPlatformColor = Color(0xFF6366F1)

data class PalettePreviewColors(
    val primary: Color,
    val secondary: Color,
    val tertiary: Color,
    val surface: Color
)

// 1. Índigo Expressive (assinatura LinkDrop)
val IndigoLightColorScheme = lightColorScheme(
    primary = Color(0xFF4F46E5),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE1E0FF),
    onPrimaryContainer = Color(0xFF0C006A),
    secondary = Color(0xFF7C3AED),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEDE2FF),
    onSecondaryContainer = Color(0xFF26005E),
    tertiary = Color(0xFFE11D48),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFD9E1),
    onTertiaryContainer = Color(0xFF3F0018),
    background = Color(0xFFFBF8FF),
    onBackground = Color(0xFF1A1A24),
    surface = Color(0xFFFBF8FF),
    onSurface = Color(0xFF1A1A24),
    surfaceVariant = Color(0xFFE6E1F2),
    onSurfaceVariant = Color(0xFF464559),
    outline = Color(0xFF77758A),
    outlineVariant = Color(0xFFC8C4D8),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF5F1FC),
    surfaceContainer = Color(0xFFEFEAF8),
    surfaceContainerHigh = Color(0xFFE9E2F4),
    surfaceContainerHighest = Color(0xFFE2DBEF)
)

val IndigoDarkColorScheme = darkColorScheme(
    primary = Color(0xFFC0C1FF),
    onPrimary = Color(0xFF1E11A8),
    primaryContainer = Color(0xFF372DC9),
    onPrimaryContainer = Color(0xFFE1E0FF),
    secondary = Color(0xFFD4BBFF),
    onSecondary = Color(0xFF3E0091),
    secondaryContainer = Color(0xFF5A1FC4),
    onSecondaryContainer = Color(0xFFEDE2FF),
    tertiary = Color(0xFFFFB2C2),
    onTertiary = Color(0xFF660029),
    tertiaryContainer = Color(0xFF91003B),
    onTertiaryContainer = Color(0xFFFFD9E1),
    background = Color(0xFF10101A),
    onBackground = Color(0xFFE7E4F3),
    surface = Color(0xFF10101A),
    onSurface = Color(0xFFE7E4F3),
    surfaceVariant = Color(0xFF2B2A3D),
    onSurfaceVariant = Color(0xFFC7C4D8),
    outline = Color(0xFF918EA3),
    outlineVariant = Color(0xFF444257),
    surfaceContainerLowest = Color(0xFF0A0A12),
    surfaceContainerLow = Color(0xFF171724),
    surfaceContainer = Color(0xFF1D1D2C),
    surfaceContainerHigh = Color(0xFF262638),
    surfaceContainerHighest = Color(0xFF313146)
)

// 2. Oceano (Safira & Ciano)
val OceanLightColorScheme = lightColorScheme(
    primary = Color(0xFF00639B),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCFE5FF),
    onPrimaryContainer = Color(0xFF001D33),
    secondary = Color(0xFF006A72),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFC2F0F5),
    onSecondaryContainer = Color(0xFF002023),
    tertiary = Color(0xFF53599A),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFE0E0FF),
    onTertiaryContainer = Color(0xFF0E1352),
    background = Color(0xFFF6FAFE),
    onBackground = Color(0xFF171C22),
    surface = Color(0xFFF6FAFE),
    onSurface = Color(0xFF171C22),
    surfaceVariant = Color(0xFFDEE3EC),
    onSurfaceVariant = Color(0xFF424750),
    outline = Color(0xFF727882),
    outlineVariant = Color(0xFFC1C7D2),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF0F4FA),
    surfaceContainer = Color(0xFFEAEFF5),
    surfaceContainerHigh = Color(0xFFE4E9F0),
    surfaceContainerHighest = Color(0xFFDDE3EB)
)

val OceanDarkColorScheme = darkColorScheme(
    primary = Color(0xFF98CBFF),
    onPrimary = Color(0xFF003354),
    primaryContainer = Color(0xFF004A76),
    onPrimaryContainer = Color(0xFFCFE5FF),
    secondary = Color(0xFF81D4DC),
    onSecondary = Color(0xFF00373C),
    secondaryContainer = Color(0xFF004F56),
    onSecondaryContainer = Color(0xFFC2F0F5),
    tertiary = Color(0xFFBFC2FF),
    onTertiary = Color(0xFF242A68),
    tertiaryContainer = Color(0xFF3B4180),
    onTertiaryContainer = Color(0xFFE0E0FF),
    background = Color(0xFF0E141A),
    onBackground = Color(0xFFE0E6EE),
    surface = Color(0xFF0E141A),
    onSurface = Color(0xFFE0E6EE),
    surfaceVariant = Color(0xFF26303B),
    onSurfaceVariant = Color(0xFFC1C7D2),
    outline = Color(0xFF8B919C),
    outlineVariant = Color(0xFF3F4853),
    surfaceContainerLowest = Color(0xFF090E13),
    surfaceContainerLow = Color(0xFF151C23),
    surfaceContainer = Color(0xFF1A222B),
    surfaceContainerHigh = Color(0xFF232C36),
    surfaceContainerHighest = Color(0xFF2D3743)
)

// 3. Esmeralda (Verde & Menta)
val EmeraldLightColorScheme = lightColorScheme(
    primary = Color(0xFF0F766E),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFC3F4EE),
    onPrimaryContainer = Color(0xFF00201E),
    secondary = Color(0xFF2B6A4A),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFBDF2D0),
    onSecondaryContainer = Color(0xFF002111),
    tertiary = Color(0xFF9C5B00),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFDDBA),
    onTertiaryContainer = Color(0xFF331A00),
    background = Color(0xFFF4FBF9),
    onBackground = Color(0xFF161D1C),
    surface = Color(0xFFF4FBF9),
    onSurface = Color(0xFF161D1C),
    surfaceVariant = Color(0xFFDAE5E2),
    onSurfaceVariant = Color(0xFF3F4947),
    outline = Color(0xFF6F7977),
    outlineVariant = Color(0xFFBEC9C6),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFEEF6F4),
    surfaceContainer = Color(0xFFE8F0EE),
    surfaceContainerHigh = Color(0xFFE1EAE8),
    surfaceContainerHighest = Color(0xFFDAE4E2)
)

val EmeraldDarkColorScheme = darkColorScheme(
    primary = Color(0xFF7BD8CF),
    onPrimary = Color(0xFF003733),
    primaryContainer = Color(0xFF00504B),
    onPrimaryContainer = Color(0xFFC3F4EE),
    secondary = Color(0xFF96D6B2),
    onSecondary = Color(0xFF003920),
    secondaryContainer = Color(0xFF0D5234),
    onSecondaryContainer = Color(0xFFBDF2D0),
    tertiary = Color(0xFFFFBA6E),
    onTertiary = Color(0xFF532E00),
    tertiaryContainer = Color(0xFF764300),
    onTertiaryContainer = Color(0xFFFFDDBA),
    background = Color(0xFF0D1514),
    onBackground = Color(0xFFDDE5E3),
    surface = Color(0xFF0D1514),
    onSurface = Color(0xFFDDE5E3),
    surfaceVariant = Color(0xFF253230),
    onSurfaceVariant = Color(0xFFBEC9C6),
    outline = Color(0xFF899390),
    outlineVariant = Color(0xFF3D4947),
    surfaceContainerLowest = Color(0xFF080F0E),
    surfaceContainerLow = Color(0xFF141D1C),
    surfaceContainer = Color(0xFF192322),
    surfaceContainerHigh = Color(0xFF222D2C),
    surfaceContainerHighest = Color(0xFF2B3836)
)

// 4. Pôr do Sol (Terracota & Âmbar)
val SunsetLightColorScheme = lightColorScheme(
    primary = Color(0xFFC2410C),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDBC9),
    onPrimaryContainer = Color(0xFF3A0E00),
    secondary = Color(0xFF945D00),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFDEA8),
    onSecondaryContainer = Color(0xFF301B00),
    tertiary = Color(0xFFB81E5E),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFD9E3),
    onTertiaryContainer = Color(0xFF3E001B),
    background = Color(0xFFFFF8F5),
    onBackground = Color(0xFF221A16),
    surface = Color(0xFFFFF8F5),
    onSurface = Color(0xFF221A16),
    surfaceVariant = Color(0xFFF3DFD6),
    onSurfaceVariant = Color(0xFF52433D),
    outline = Color(0xFF85736C),
    outlineVariant = Color(0xFFD7C2B9),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFF1EB),
    surfaceContainer = Color(0xFFFAEBE4),
    surfaceContainerHigh = Color(0xFFF4E4DC),
    surfaceContainerHighest = Color(0xFFEDDDD5)
)

val SunsetDarkColorScheme = darkColorScheme(
    primary = Color(0xFFFFB591),
    onPrimary = Color(0xFF5E1B00),
    primaryContainer = Color(0xFF872A00),
    onPrimaryContainer = Color(0xFFFFDBC9),
    secondary = Color(0xFFF8BE5E),
    onSecondary = Color(0xFF4F2F00),
    secondaryContainer = Color(0xFF704500),
    onSecondaryContainer = Color(0xFFFFDEA8),
    tertiary = Color(0xFFFFB0C9),
    onTertiary = Color(0xFF650030),
    tertiaryContainer = Color(0xFF8F0947),
    onTertiaryContainer = Color(0xFFFFD9E3),
    background = Color(0xFF19120F),
    onBackground = Color(0xFFF0DFD8),
    surface = Color(0xFF19120F),
    onSurface = Color(0xFFF0DFD8),
    surfaceVariant = Color(0xFF372923),
    onSurfaceVariant = Color(0xFFD7C2B9),
    outline = Color(0xFFA08D85),
    outlineVariant = Color(0xFF51413B),
    surfaceContainerLowest = Color(0xFF120C0A),
    surfaceContainerLow = Color(0xFF211915),
    surfaceContainer = Color(0xFF271E1A),
    surfaceContainerHigh = Color(0xFF312722),
    surfaceContainerHighest = Color(0xFF3C312C)
)

// 5. Framboesa (Magenta & Ameixa)
val BerryLightColorScheme = lightColorScheme(
    primary = Color(0xFFB81D5F),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFD9E3),
    onPrimaryContainer = Color(0xFF3F001C),
    secondary = Color(0xFF7C3A7A),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFCD7F8),
    onSecondaryContainer = Color(0xFF310033),
    tertiary = Color(0xFFBC4B26),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFDBD0),
    onTertiaryContainer = Color(0xFF3A0B00),
    background = Color(0xFFFFF8F9),
    onBackground = Color(0xFF22191C),
    surface = Color(0xFFFFF8F9),
    onSurface = Color(0xFF22191C),
    surfaceVariant = Color(0xFFF2DDE3),
    onSurfaceVariant = Color(0xFF514348),
    outline = Color(0xFF847378),
    outlineVariant = Color(0xFFD5C1C7),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFEF0F3),
    surfaceContainer = Color(0xFFF8EAEE),
    surfaceContainerHigh = Color(0xFFF2E3E8),
    surfaceContainerHighest = Color(0xFFECDDE2)
)

val BerryDarkColorScheme = darkColorScheme(
    primary = Color(0xFFFFB0C9),
    onPrimary = Color(0xFF660031),
    primaryContainer = Color(0xFF910948),
    onPrimaryContainer = Color(0xFFFFD9E3),
    secondary = Color(0xFFE7B6E3),
    onSecondary = Color(0xFF491249),
    secondaryContainer = Color(0xFF622461),
    onSecondaryContainer = Color(0xFFFCD7F8),
    tertiary = Color(0xFFFFB59E),
    onTertiary = Color(0xFF5D1900),
    tertiaryContainer = Color(0xFF8A3011),
    onTertiaryContainer = Color(0xFFFFDBD0),
    background = Color(0xFF191114),
    onBackground = Color(0xFFF0DFE4),
    surface = Color(0xFF191114),
    onSurface = Color(0xFFF0DFE4),
    surfaceVariant = Color(0xFF37282D),
    onSurfaceVariant = Color(0xFFD5C1C7),
    outline = Color(0xFF9E8C92),
    outlineVariant = Color(0xFF504146),
    surfaceContainerLowest = Color(0xFF120B0E),
    surfaceContainerLow = Color(0xFF21181B),
    surfaceContainer = Color(0xFF271D21),
    surfaceContainerHigh = Color(0xFF31262A),
    surfaceContainerHighest = Color(0xFF3C3035)
)

// 6. Lavanda (Roxo Suave & Pervinca)
val LavenderLightColorScheme = lightColorScheme(
    primary = Color(0xFF6B4CE6),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE9DDFF),
    onPrimaryContainer = Color(0xFF21005E),
    secondary = Color(0xFF525CA8),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0E1FF),
    onSecondaryContainer = Color(0xFF0B145C),
    tertiary = Color(0xFFAD3B74),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFD8E8),
    onTertiaryContainer = Color(0xFF3D0024),
    background = Color(0xFFFCF8FF),
    onBackground = Color(0xFF1C1B22),
    surface = Color(0xFFFCF8FF),
    onSurface = Color(0xFF1C1B22),
    surfaceVariant = Color(0xFFE8E0F1),
    onSurfaceVariant = Color(0xFF494554),
    outline = Color(0xFF7A7586),
    outlineVariant = Color(0xFFCBC4D6),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF6F1FD),
    surfaceContainer = Color(0xFFF0EBF8),
    surfaceContainerHigh = Color(0xFFEAE4F3),
    surfaceContainerHighest = Color(0xFFE4DDED)
)

val LavenderDarkColorScheme = darkColorScheme(
    primary = Color(0xFFD0BCFF),
    onPrimary = Color(0xFF381094),
    primaryContainer = Color(0xFF512EC2),
    onPrimaryContainer = Color(0xFFE9DDFF),
    secondary = Color(0xFFBEC3FF),
    onSecondary = Color(0xFF222C75),
    secondaryContainer = Color(0xFF3A448E),
    onSecondaryContainer = Color(0xFFE0E1FF),
    tertiary = Color(0xFFFFAFD3),
    onTertiary = Color(0xFF630A3C),
    tertiaryContainer = Color(0xFF8B2259),
    onTertiaryContainer = Color(0xFFFFD8E8),
    background = Color(0xFF13111A),
    onBackground = Color(0xFFE7E1EF),
    surface = Color(0xFF13111A),
    onSurface = Color(0xFFE7E1EF),
    surfaceVariant = Color(0xFF2E2A3A),
    onSurfaceVariant = Color(0xFFCBC4D6),
    outline = Color(0xFF948E9F),
    outlineVariant = Color(0xFF474254),
    surfaceContainerLowest = Color(0xFF0D0B13),
    surfaceContainerLow = Color(0xFF1B1823),
    surfaceContainer = Color(0xFF211E2A),
    surfaceContainerHigh = Color(0xFF2A2735),
    surfaceContainerHighest = Color(0xFF353141)
)

// 7. Carmesim (Rubi & Bronze)
val CrimsonLightColorScheme = lightColorScheme(
    primary = Color(0xFFB91C1C),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDAD6),
    onPrimaryContainer = Color(0xFF410002),
    secondary = Color(0xFF92442D),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFDBD0),
    onSecondaryContainer = Color(0xFF380D02),
    tertiary = Color(0xFF855D00),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFDF9E),
    onTertiaryContainer = Color(0xFF2A1B00),
    background = Color(0xFFFFF8F7),
    onBackground = Color(0xFF231919),
    surface = Color(0xFFFFF8F7),
    onSurface = Color(0xFF231919),
    surfaceVariant = Color(0xFFF5DDDA),
    onSurfaceVariant = Color(0xFF534341),
    outline = Color(0xFF867370),
    outlineVariant = Color(0xFFD8C2BF),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFF0EE),
    surfaceContainer = Color(0xFFFCEAE8),
    surfaceContainerHigh = Color(0xFFF6E3E1),
    surfaceContainerHighest = Color(0xFFF0DDDA)
)

val CrimsonDarkColorScheme = darkColorScheme(
    primary = Color(0xFFFFB4AB),
    onPrimary = Color(0xFF690005),
    primaryContainer = Color(0xFF93000A),
    onPrimaryContainer = Color(0xFFFFDAD6),
    secondary = Color(0xFFFFB59F),
    onSecondary = Color(0xFF571C0B),
    secondaryContainer = Color(0xFF76301B),
    onSecondaryContainer = Color(0xFFFFDBD0),
    tertiary = Color(0xFFF8BF4B),
    onTertiary = Color(0xFF473000),
    tertiaryContainer = Color(0xFF654500),
    onTertiaryContainer = Color(0xFFFFDF9E),
    background = Color(0xFF1A1111),
    onBackground = Color(0xFFF1DEDC),
    surface = Color(0xFF1A1111),
    onSurface = Color(0xFFF1DEDC),
    surfaceVariant = Color(0xFF392827),
    onSurfaceVariant = Color(0xFFD8C2BF),
    outline = Color(0xFFA08C8A),
    outlineVariant = Color(0xFF524240),
    surfaceContainerLowest = Color(0xFF130B0B),
    surfaceContainerLow = Color(0xFF221818),
    surfaceContainer = Color(0xFF281E1D),
    surfaceContainerHigh = Color(0xFF332727),
    surfaceContainerHighest = Color(0xFF3E3130)
)

// 8. Grafite AMOLED (Monocromático de alto contraste)
val MonochromeLightColorScheme = lightColorScheme(
    primary = Color(0xFF1F2024),
    onPrimary = Color(0xFFFAFAFC),
    primaryContainer = Color(0xFFE3E4EA),
    onPrimaryContainer = Color(0xFF141518),
    secondary = Color(0xFF4A4D57),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEAEBF0),
    onSecondaryContainer = Color(0xFF1B1C20),
    tertiary = Color(0xFF375A7F),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD4E4F7),
    onTertiaryContainer = Color(0xFF0E2338),
    background = Color(0xFFF8F9FA),
    onBackground = Color(0xFF16171A),
    surface = Color(0xFFF8F9FA),
    onSurface = Color(0xFF16171A),
    surfaceVariant = Color(0xFFE4E6EB),
    onSurfaceVariant = Color(0xFF484B52),
    outline = Color(0xFF797D86),
    outlineVariant = Color(0xFFCACDD5),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF2F3F6),
    surfaceContainer = Color(0xFFECEEF2),
    surfaceContainerHigh = Color(0xFFE5E7EC),
    surfaceContainerHighest = Color(0xFFDFE1E7)
)

val MonochromeDarkColorScheme = darkColorScheme(
    primary = Color(0xFFF0F1F5),
    onPrimary = Color(0xFF141518),
    primaryContainer = Color(0xFF2C2E35),
    onPrimaryContainer = Color(0xFFF2F3F7),
    secondary = Color(0xFFC4C7D0),
    onSecondary = Color(0xFF202228),
    secondaryContainer = Color(0xFF343740),
    onSecondaryContainer = Color(0xFFE7E9EF),
    tertiary = Color(0xFF9AC5F4),
    onTertiary = Color(0xFF0D2E4D),
    tertiaryContainer = Color(0xFF224466),
    onTertiaryContainer = Color(0xFFD4E4F7),
    background = Color(0xFF09090B),
    onBackground = Color(0xFFECEDF1),
    surface = Color(0xFF09090B),
    onSurface = Color(0xFFECEDF1),
    surfaceVariant = Color(0xFF1F2026),
    onSurfaceVariant = Color(0xFFC1C4CC),
    outline = Color(0xFF8C8F99),
    outlineVariant = Color(0xFF33353E),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF111216),
    surfaceContainer = Color(0xFF16171C),
    surfaceContainerHigh = Color(0xFF1F2128),
    surfaceContainerHighest = Color(0xFF292B34)
)

// Backwards-compatible aliases
val ExpressiveLightColorScheme = IndigoLightColorScheme
val ExpressiveDarkColorScheme = IndigoDarkColorScheme

fun AppColorPalette.staticColorScheme(darkTheme: Boolean): ColorScheme = when (this) {
    AppColorPalette.SYSTEM, AppColorPalette.INDIGO ->
        if (darkTheme) IndigoDarkColorScheme else IndigoLightColorScheme
    AppColorPalette.OCEAN ->
        if (darkTheme) OceanDarkColorScheme else OceanLightColorScheme
    AppColorPalette.EMERALD ->
        if (darkTheme) EmeraldDarkColorScheme else EmeraldLightColorScheme
    AppColorPalette.SUNSET ->
        if (darkTheme) SunsetDarkColorScheme else SunsetLightColorScheme
    AppColorPalette.BERRY ->
        if (darkTheme) BerryDarkColorScheme else BerryLightColorScheme
    AppColorPalette.LAVENDER ->
        if (darkTheme) LavenderDarkColorScheme else LavenderLightColorScheme
    AppColorPalette.CRIMSON ->
        if (darkTheme) CrimsonDarkColorScheme else CrimsonLightColorScheme
    AppColorPalette.MONOCHROME ->
        if (darkTheme) MonochromeDarkColorScheme else MonochromeLightColorScheme
}

fun AppColorPalette.previewColors(darkTheme: Boolean): PalettePreviewColors {
    val scheme = staticColorScheme(darkTheme)
    return PalettePreviewColors(
        primary = scheme.primary,
        secondary = scheme.secondary,
        tertiary = scheme.tertiary,
        surface = scheme.surfaceContainerHigh
    )
}
