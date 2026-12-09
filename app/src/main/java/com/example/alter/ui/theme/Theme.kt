package com.example.alter.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val AlterDarkColorScheme = darkColorScheme(
    primary = AlterCyan,
    onPrimary = Color(0xFF041218),
    primaryContainer = Color(0xFF0B3646),
    onPrimaryContainer = AlterCyan,
    secondary = AlterViolet,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF311852),
    onSecondaryContainer = Color(0xFFF3E8FF),
    tertiary = AlterAmber,
    onTertiary = Color(0xFF1E1400),
    background = AlterObsidian,
    onBackground = AlterTextPrimary,
    surface = AlterSlateDeep,
    onSurface = AlterTextPrimary,
    surfaceVariant = AlterSlateCard,
    onSurfaceVariant = AlterTextSecondary,
    outline = AlterBorderSubtle,
    error = AlterCrimson,
    onError = Color.White
)

private val AlterShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun AlterTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AlterDarkColorScheme,
        typography = AlterTypography,
        shapes = AlterShapes,
        content = content
    )
}
