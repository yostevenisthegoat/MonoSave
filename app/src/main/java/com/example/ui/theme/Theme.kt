package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val MonoColorScheme =
  darkColorScheme(
    primary = MonoWhite,
    onPrimary = MonoBlack,
    primaryContainer = MonoActionButton,
    onPrimaryContainer = MonoWhite,
    secondary = MonoOffWhite,
    onSecondary = MonoBlack,
    secondaryContainer = MonoCardElevated,
    onSecondaryContainer = MonoWhite,
    tertiary = MonoMuted,
    onTertiary = MonoBlack,
    background = MonoBlack,
    onBackground = MonoWhite,
    surface = MonoSurface,
    onSurface = MonoWhite,
    surfaceVariant = MonoCard,
    onSurfaceVariant = MonoMuted,
    surfaceContainer = MonoCard,
    surfaceContainerHigh = MonoCardElevated,
    outline = MonoBorder,
    outlineVariant = MonoSubtle,
    error = MonoError,
    onError = MonoBlack,
  )

private val MonoShapes =
  Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
  )

@Composable
fun MonoSaveTheme(content: @Composable () -> Unit) {
  MaterialTheme(
    colorScheme = MonoColorScheme,
    typography = MonoTypography,
    shapes = MonoShapes,
    content = content,
  )
}
