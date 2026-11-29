package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColors = lightColorScheme(
    primary = ClaudeTerracottaDeep,          // #C15F3C high-contrast terracotta on parchment
    onPrimary = Color(0xFFFFFBF8),
    primaryContainer = ClaudeTerracottaSoftLight,
    onPrimaryContainer = Color(0xFF5D2612),
    secondary = Color(0xFF6E6A61),
    onSecondary = Color.White,
    secondaryContainer = LightSurfaceVariant,
    onSecondaryContainer = LightTextPrimary,
    tertiary = AccentTeal,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFE5F0EE),
    onTertiaryContainer = Color(0xFF1F4B45),
    background = LightBackground,            // #FAF9F5 warm parchment
    onBackground = LightTextPrimary,
    surface = LightSurface,                  // #FFFFFF
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceVariant,    // #F2F0E8
    onSurfaceVariant = LightTextSecondary,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF6F5EF),   // Warm parchment rail distinct from #FAF9F5 canvas
    surfaceContainer = LightSurfaceContainer,
    surfaceContainerHigh = LightSurfaceVariant,
    surfaceContainerHighest = Color(0xFFEAE7DC),
    outline = LightBorder,
    outlineVariant = LightBorderStrong,
    scrim = Color(0xFF191817),               // Warm charcoal scrim for airy light-mode overlays
    error = Color(0xFFC24136),
    onError = Color.White,
    errorContainer = Color(0xFFFDECEB),
    onErrorContainer = Color(0xFF6B1D17)
)

private val DarkColors = darkColorScheme(
    primary = DarkPrimary,                   // #D97757 signature Claude terracotta
    onPrimary = Color(0xFF1A120E),
    primaryContainer = DarkPrimaryContainer, // #332119 warm tinted pill
    onPrimaryContainer = Color(0xFFF6CBB9),
    secondary = DarkSecondary,
    onSecondary = Color(0xFF1E1711),
    secondaryContainer = DarkSecondaryContainer,
    onSecondaryContainer = Color(0xFFEAD7C0),
    tertiary = AccentTeal,
    onTertiary = Color(0xFF10211E),
    tertiaryContainer = Color(0xFF1D2F2C),
    onTertiaryContainer = Color(0xFFBFE3DC),
    background = DarkBackground,             // #141413 warm charcoal
    onBackground = DarkTextPrimary,          // #ECEAE4
    surface = DarkSurface,                   // #1D1C1A
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceVariant,     // #262522
    onSurfaceVariant = DarkTextSecondary,    // #A6A197
    surfaceContainerLowest = Color(0xFF0F0F0E),
    surfaceContainerLow = Color(0xFF191816), // Subtle warm charcoal rail distinct from #141413 canvas
    surfaceContainer = DarkSurface,
    surfaceContainerHigh = DarkSurfaceVariant,
    surfaceContainerHighest = Color(0xFF2E2D29),
    outline = DarkBorder,                    // #33312E crisp hairline
    outlineVariant = DarkBorderStrong,
    scrim = Color(0xFF0A0A09),
    error = ErrorRed,
    onError = Color(0xFF240C09),
    errorContainer = Color(0xFF3A1D1A),
    onErrorContainer = Color(0xFFF9C8C2)
)

// Refined crisp technical corner radii matching Claude Code desktop/terminal aesthetic
val AppShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(14.dp),
    extraLarge = RoundedCornerShape(16.dp)
)

@Composable
fun BaluAiToolsTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColors else LightColors
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = AppShapes,
        content = content
    )
}
