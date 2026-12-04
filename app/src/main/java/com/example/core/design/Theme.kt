package com.example.core.design

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ZaraCutDarkColorScheme = darkColorScheme(
    primary = StudioPurple,
    onPrimary = StudioInkPrimary,
    primaryContainer = StudioSurfaceHigh,
    onPrimaryContainer = StudioLavender,
    secondary = StudioLavender,
    onSecondary = ObsidianBackground,
    secondaryContainer = StudioSurface,
    onSecondaryContainer = StudioInkPrimary,
    tertiary = StudioCyan,
    onTertiary = ObsidianBackground,
    tertiaryContainer = StudioSurfaceLow,
    onTertiaryContainer = StudioCyan,
    background = ObsidianBackground,
    onBackground = StudioInkPrimary,
    surface = StudioSurface,
    onSurface = StudioInkPrimary,
    surfaceVariant = StudioSurfaceHigh,
    onSurfaceVariant = StudioInkSecondary,
    surfaceContainerLowest = ObsidianBackground,
    surfaceContainerLow = StudioSurfaceLow,
    surfaceContainer = StudioSurface,
    surfaceContainerHigh = StudioSurfaceHigh,
    surfaceContainerHighest = StudioSurfaceHighest,
    outline = StudioBorder,
    outlineVariant = StudioBorder.copy(alpha = 0.5f),
    error = StudioError,
    onError = ObsidianBackground
)

val ZaraCutShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ZaraCutTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = ZaraCutDarkColorScheme,
        typography = ZaraCutTypography,
        shapes = ZaraCutShapes,
        content = content
    )
}
