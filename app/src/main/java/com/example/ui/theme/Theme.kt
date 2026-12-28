package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = IvoryInk,
    onPrimary = ObsidianInk,
    primaryContainer = NightSurfaceHigh,
    onPrimaryContainer = IvoryInk,
    secondary = TerracottaDark,
    onSecondary = ObsidianInk,
    secondaryContainer = TerracottaDarkContainer,
    onSecondaryContainer = TerracottaSoft,
    tertiary = EmeraldDark,
    onTertiary = ObsidianInk,
    tertiaryContainer = EmeraldDarkContainer,
    onTertiaryContainer = EmeraldFitContainer,
    background = NightCanvas,
    onBackground = IvoryInk,
    surface = NightCanvas,
    onSurface = IvoryInk,
    surfaceVariant = NightSurface,
    onSurfaceVariant = WarmGreyMuted,
    surfaceContainerLowest = NightCanvas,
    surfaceContainerLow = NightSurface,
    surfaceContainer = NightSurface,
    surfaceContainerHigh = NightSurfaceHigh,
    surfaceContainerHighest = Color(0xFF2D2A26),
    outline = NightOutline,
    outlineVariant = Color(0xFF26231F),
    error = RoseDark,
    onError = ObsidianInk,
    errorContainer = RoseDarkContainer,
    onErrorContainer = RoseErrorContainer
)

private val LightColorScheme = lightColorScheme(
    primary = ObsidianInk,
    onPrimary = AlabasterCanvas,
    primaryContainer = StoneSurfaceHigh,
    onPrimaryContainer = ObsidianInk,
    secondary = TerracottaAccent,
    onSecondary = Color.White,
    secondaryContainer = TerracottaSoft,
    onSecondaryContainer = BronzeDeep,
    tertiary = EmeraldFit,
    onTertiary = Color.White,
    tertiaryContainer = EmeraldFitContainer,
    onTertiaryContainer = EmeraldFit,
    background = AlabasterCanvas,
    onBackground = ObsidianInk,
    surface = AlabasterCanvas,
    onSurface = ObsidianInk,
    surfaceVariant = StoneSurface,
    onSurfaceVariant = CharcoalMuted,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = AlabasterCanvas,
    surfaceContainer = StoneSurface,
    surfaceContainerHigh = StoneSurfaceHigh,
    surfaceContainerHighest = Color(0xFFE0D8CC),
    outline = SandOutline,
    outlineVariant = HairlineSubtle,
    error = RoseError,
    onError = Color.White,
    errorContainer = RoseErrorContainer,
    onErrorContainer = RoseError
)

val AtelierShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun DrapeArTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = AtelierShapes,
        content = content
    )
}
