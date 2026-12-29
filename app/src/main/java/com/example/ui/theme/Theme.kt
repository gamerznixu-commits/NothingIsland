package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val NothingDarkColorScheme = darkColorScheme(
    primary = NothingRed,
    onPrimary = SignalWhite,
    primaryContainer = NothingRedDim,
    onPrimaryContainer = SignalWhite,
    secondary = SignalWhite,
    onSecondary = ObsidianBlack,
    secondaryContainer = SurfaceHigh,
    onSecondaryContainer = SignalWhite,
    tertiary = StatusGreen,
    onTertiary = ObsidianBlack,
    tertiaryContainer = StatusGreenDim,
    onTertiaryContainer = StatusGreen,
    background = ObsidianBlack,
    onBackground = SignalWhite,
    surface = SurfaceMatte,
    onSurface = SignalWhite,
    surfaceVariant = SurfaceElevated,
    onSurfaceVariant = SecondaryInk,
    surfaceContainerLowest = ObsidianBlack,
    surfaceContainerLow = SurfaceMatte,
    surfaceContainer = SurfaceElevated,
    surfaceContainerHigh = SurfaceHigh,
    surfaceContainerHighest = HairlineBorder,
    outline = HairlineBorder,
    outlineVariant = SubtleDivider,
    error = NothingRed,
    onError = SignalWhite
)

val NothingShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun NothingIslandTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = NothingDarkColorScheme,
        typography = NothingTypography,
        shapes = NothingShapes,
        content = content
    )
}
