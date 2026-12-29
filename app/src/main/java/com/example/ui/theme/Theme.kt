package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val LightWarDarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = VoidNavy,
    primaryContainer = SurfaceElevated,
    onPrimaryContainer = CyanGlow,
    secondary = CoralPulse,
    onSecondary = TextPrimary,
    secondaryContainer = ColorTokens.CoralContainer,
    onSecondaryContainer = CoralGlow,
    tertiary = SolarAmber,
    onTertiary = VoidNavy,
    background = VoidNavy,
    onBackground = TextPrimary,
    surface = DeepSlate,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceElevated,
    onSurfaceVariant = TextSecondary,
    outline = GlassBorder,
    error = DangerRed,
    onError = TextPrimary,
)

private object ColorTokens {
    val CoralContainer = androidx.compose.ui.graphics.Color(0xFF3A1221)
}

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun LightWarTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = LightWarDarkColorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content,
    )
}
