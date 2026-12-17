package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape

private val BassForgeColorScheme =
  darkColorScheme(
    primary = CadCyan,
    onPrimary = CadObsidian,
    primaryContainer = CadCyanContainer,
    onPrimaryContainer = CadCyan,
    secondary = CadAmber,
    onSecondary = CadObsidian,
    secondaryContainer = CadAmberContainer,
    onSecondaryContainer = CadAmber,
    tertiary = CadEmerald,
    onTertiary = CadObsidian,
    tertiaryContainer = CadEmeraldContainer,
    onTertiaryContainer = CadEmerald,
    error = CadRose,
    onError = CadTextPrimary,
    errorContainer = CadRoseContainer,
    onErrorContainer = CadRose,
    background = CadObsidian,
    onBackground = CadTextPrimary,
    surface = CadSlate,
    onSurface = CadTextPrimary,
    surfaceVariant = CadPanel,
    onSurfaceVariant = CadTextSecondary,
    surfaceContainerLow = CadSlate,
    surfaceContainer = CadPanel,
    surfaceContainerHigh = CadPanelElevated,
    outline = CadOutline,
    outlineVariant = CadOutlineSubtle,
  )

private val BassForgeShapes =
  Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp),
  )

@Composable
fun BassForgeTheme(content: @Composable () -> Unit) {
  MaterialTheme(
    colorScheme = BassForgeColorScheme,
    typography = Typography,
    shapes = BassForgeShapes,
    content = content,
  )
}
