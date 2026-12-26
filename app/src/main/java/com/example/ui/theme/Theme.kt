package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val HapticDarkColorScheme = darkColorScheme(
    primary = SignalOrange,
    onPrimary = ObsidianBg,
    primaryContainer = SignalOrangeDim,
    onPrimaryContainer = SignalOrangeGlow,
    secondary = ScopeCyan,
    onSecondary = ObsidianBg,
    secondaryContainer = ScopeCyanDim,
    onSecondaryContainer = ScopeCyanGlow,
    tertiary = PulseGold,
    onTertiary = ObsidianBg,
    tertiaryContainer = PulseGoldDim,
    onTertiaryContainer = PulseGold,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = InstrumentSurface,
    onSurface = TextPrimary,
    surfaceVariant = PanelElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = InstrumentSurface,
    surfaceContainer = PanelElevated,
    surfaceContainerHigh = PanelHigh,
    surfaceContainerHighest = GridLine,
    outline = BorderHairline,
    outlineVariant = GridLineSubtle,
    error = ErrorCoral,
    onError = ObsidianBg,
    errorContainer = ErrorCoralDim,
    onErrorContainer = ErrorCoral,
)

private val HapticShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun MyApplicationTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = HapticDarkColorScheme,
        typography = Typography,
        shapes = HapticShapes,
        content = content,
    )
}
