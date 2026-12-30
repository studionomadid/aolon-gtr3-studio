package com.aolon.gtr3studio.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val DarkColorScheme = darkColorScheme(
    primary = WatchOrange,
    onPrimary = OledBlack,
    secondary = WatchBlue,
    onSecondary = TextPrimary,
    tertiary = WatchGreen,
    background = OledBlack,
    onBackground = TextPrimary,
    surface = SurfaceCard,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceElevated,
    onSurfaceVariant = TextSecondary,
    outline = SurfaceStroke,
    error = WatchRed
)

@Composable
fun AolonGTR3StudioTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColorScheme,
        typography = StudioTypography,
        content = content
    )
}
