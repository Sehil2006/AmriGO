package dev.aums.blink.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color

/*
 * Light: warm paper ground, ink text, vermilion spark.
 * Dark:  near-black ink ground, warm paper text, softened spark.
 *
 * Dynamic color is deliberately off. The app is a fixed, recognisable utility
 * and the palette is part of its identity, so it must not shift to whatever
 * wallpaper the device happens to use.
 */
private val BlinkLightScheme = lightColorScheme(
    primary = Ink800,
    onPrimary = Paper50,
    primaryContainer = InkMist,
    onPrimaryContainer = Ink900,
    inversePrimary = Ink200,
    secondary = Color(0xFF6B5B49),
    onSecondary = Paper50,
    secondaryContainer = Spark150,
    onSecondaryContainer = Spark800,
    tertiary = Spark600,
    onTertiary = Color(0xFFFFF8F4),
    tertiaryContainer = Spark200,
    onTertiaryContainer = Spark900,
    background = Paper50,
    onBackground = Ink900,
    surface = Paper50,
    onSurface = Ink900,
    surfaceVariant = Paper200,
    onSurfaceVariant = Ink600,
    surfaceTint = Ink800,
    surfaceBright = Color(0xFFFFFFFF),
    surfaceDim = Paper400,
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Paper100,
    surfaceContainer = Color(0xFFF4EFE4),
    surfaceContainerHigh = Paper300,
    surfaceContainerHighest = Paper400,
    inverseSurface = PaperInverse,
    inverseOnSurface = Paper100,
    outline = PaperOutline,
    outlineVariant = PaperOutlineVariant,
    error = ErrorLight,
    onError = Color(0xFFFFFFFF),
    errorContainer = ErrorContainerLight,
    onErrorContainer = OnErrorContainerLight,
    scrim = Color(0xFF000000),
)

private val BlinkDarkScheme = darkColorScheme(
    primary = NightPetrol,
    onPrimary = Night900,
    primaryContainer = NightPetrolDeep,
    onPrimaryContainer = NightPetrolMist,
    inversePrimary = Ink800,
    secondary = NightSand,
    onSecondary = Color(0xFF3E2A17),
    secondaryContainer = NightClay,
    onSecondaryContainer = Spark150,
    tertiary = NightSpark,
    onTertiary = Color(0xFF4A1504),
    tertiaryContainer = NightSparkDeep,
    onTertiaryContainer = NightSparkMist,
    background = Night900,
    onBackground = NightInk,
    surface = Night900,
    onSurface = NightInk,
    surfaceVariant = Night500,
    onSurfaceVariant = NightInkVariant,
    surfaceTint = NightPetrol,
    surfaceBright = Night600,
    surfaceDim = Night900,
    surfaceContainerLowest = Night850,
    surfaceContainerLow = Night800,
    surfaceContainer = Night750,
    surfaceContainerHigh = Night700,
    surfaceContainerHighest = Night600,
    inverseSurface = NightInk,
    inverseOnSurface = Color(0xFF1A2226),
    outline = NightOutline,
    outlineVariant = NightOutlineVariant,
    error = ErrorDark,
    onError = OnErrorDark,
    errorContainer = ErrorContainerDark,
    onErrorContainer = NightErrorText,
    scrim = Color(0xFF000000),
)

@Composable
fun BlinkTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val amriGoColors = if (darkTheme) AmriGoDarkColors else AmriGoLightColors
    CompositionLocalProvider(LocalAmriGoColors provides amriGoColors) {
        MaterialTheme(
            colorScheme = if (darkTheme) BlinkDarkScheme else BlinkLightScheme,
            typography = BlinkTypography,
            content = content,
        )
    }
}
