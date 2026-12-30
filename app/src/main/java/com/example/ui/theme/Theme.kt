package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val RadarDarkColorScheme = darkColorScheme(
    primary = RadarCyan,
    onPrimary = VoidMidnight,
    primaryContainer = RadarCyanDim,
    onPrimaryContainer = RadarCyanSoft,
    secondary = AmberAlert,
    onSecondary = VoidMidnight,
    secondaryContainer = AmberContainer,
    onSecondaryContainer = AmberAlert,
    tertiary = ClearEmerald,
    onTertiary = VoidMidnight,
    tertiaryContainer = ClearEmeraldContainer,
    onTertiaryContainer = ClearEmerald,
    error = SignalRed,
    onError = TextPrimary,
    errorContainer = SignalRedContainer,
    onErrorContainer = SignalRed,
    background = VoidMidnight,
    onBackground = TextPrimary,
    surface = SlateSurface,
    onSurface = TextPrimary,
    surfaceVariant = SlateElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = VoidMidnight,
    surfaceContainerLow = SlateSurface,
    surfaceContainer = SlateElevated,
    surfaceContainerHigh = SlateInset,
    surfaceContainerHighest = Color(0xFF28374F),
    outline = BorderSubtle,
    outlineVariant = SlateInset,
    inverseSurface = SlateElevated,
    inverseOnSurface = TextPrimary,
    inversePrimary = RadarCyan,
)

private fun Color(value: Long) = androidx.compose.ui.graphics.Color(value)

val RadarShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun RadarObrenovacTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = RadarDarkColorScheme,
        typography = Typography,
        shapes = RadarShapes,
        content = content
    )
}
