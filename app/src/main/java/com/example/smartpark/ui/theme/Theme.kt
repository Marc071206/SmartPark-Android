package com.example.smartpark.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = BrandPrimary,
    onPrimary = Color.White,
    primaryContainer = BrandPrimaryContainer,
    onPrimaryContainer = BrandPrimaryDark,
    secondary = BrandAccent,
    onSecondary = Color.White,
    secondaryContainer = BrandAccentContainer,
    onSecondaryContainer = Color(0xFF064E47),
    tertiary = AiAccent,
    onTertiary = Color.White,
    tertiaryContainer = AiAccentContainer,
    onTertiaryContainer = Color(0xFF4C1D95),
    background = AppBackground,
    onBackground = TextPrimary,
    surface = CardSurface,
    onSurface = TextPrimary,
    surfaceVariant = Color(0xFFEEF2F7),
    onSurfaceVariant = TextMuted,
    surfaceContainer = Color(0xFFF1F4F9),
    surfaceContainerLow = Color(0xFFF6F8FB),
    surfaceContainerHigh = Color(0xFFEDF1F7),
    outline = Color(0xFFCBD5E1),
    outlineVariant = DividerColor,
    error = StatusFull,
    errorContainer = StatusFullBg
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

/**
 * The app always uses its own blue palette. Dynamic (wallpaper-based) color
 * and dark mode are intentionally off: many screens draw white cards, and
 * wallpaper colors made every phone look different.
 */
@Composable
fun SmartParkTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LightColorScheme,
        typography = Typography,
        shapes = AppShapes,
        content = content
    )
}
