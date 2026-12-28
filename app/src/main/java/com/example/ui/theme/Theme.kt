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
import com.example.model.ThemeMode

private val DarkColorScheme = darkColorScheme(
    primary = CobaltPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF1F2D63),
    onPrimaryContainer = Color(0xFFDDE3FF),
    secondary = CyanMintSecondary,
    onSecondary = Color(0xFF00211B),
    secondaryContainer = Color(0xFF0B3831),
    onSecondaryContainer = Color(0xFF8FFFE8),
    tertiary = CoralTrending,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFF4A1B22),
    onTertiaryContainer = Color(0xFFFFD9DC),
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLowest = Color(0xFF060A14),
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkSurfaceVariant,
    surfaceContainerHigh = DarkSurfaceElevated,
    surfaceContainerHighest = Color(0xFF243358),
    outline = DarkOutline,
    outlineVariant = Color(0xFF1F2C4C)
)

private val LightColorScheme = lightColorScheme(
    primary = CobaltPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE1E6FF),
    onPrimaryContainer = Color(0xFF10205E),
    secondary = Color(0xFF009B82),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCFF7EE),
    onSecondaryContainer = Color(0xFF003B30),
    tertiary = Color(0xFFE14B59),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFE2E5),
    onTertiaryContainer = Color(0xFF560A17),
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF9FBFF),
    surfaceContainer = LightSurfaceElevated,
    surfaceContainerHigh = LightSurfaceVariant,
    surfaceContainerHighest = Color(0xFFDFE7F7),
    outline = Color(0xFFC2D0E8),
    outlineVariant = LightOutline
)

private val FreeAiHubShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun FreeAiHubTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    MaterialTheme(
        colorScheme = if (useDark) DarkColorScheme else LightColorScheme,
        typography = FreeAiHubTypography,
        shapes = FreeAiHubShapes,
        content = content
    )
}
