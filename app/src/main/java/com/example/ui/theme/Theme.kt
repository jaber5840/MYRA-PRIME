package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val ZoyaDarkColorScheme = darkColorScheme(
    primary = NeonBlue,
    onPrimary = Color(0xFF061124),
    primaryContainer = Color(0xFF1A2D4F),
    onPrimaryContainer = NeonBlueBright,
    secondary = NeonPurple,
    onSecondary = Color.White,
    secondaryContainer = GlassCardElevated,
    onSecondaryContainer = TextPrimary,
    tertiary = NeonMagenta,
    onTertiary = Color.White,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = DeepNavySurface,
    onSurface = TextPrimary,
    surfaceVariant = GlassCardBg,
    onSurfaceVariant = TextSecondary,
    outline = GlassBorder,
    error = NeonCrimson,
    onError = Color.White
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = true,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = ZoyaDarkColorScheme,
        typography = Typography,
        content = content
    )
}
