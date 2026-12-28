package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val AtmosferDarkColorScheme = darkColorScheme(
  primary = AtmosphericBlue,
  onPrimary = DeepSpaceNavy,
  primaryContainer = Color(0xFF0C3A5E),
  onPrimaryContainer = CrispFrostWhite,
  secondary = WarmSolarAmber,
  onSecondary = DeepSpaceNavy,
  tertiary = EmeraldFresh,
  background = DeepSpaceNavy,
  onBackground = CrispFrostWhite,
  surface = MidnightSlate,
  onSurface = CrispFrostWhite,
  surfaceVariant = Color(0xFF1A2942),
  onSurfaceVariant = MutedCloudGray,
  outline = GlassBorderLight,
  error = CoralAlert,
)

@Composable
fun AtmosferTheme(content: @Composable () -> Unit) {
  MaterialTheme(
    colorScheme = AtmosferDarkColorScheme,
    typography = AppTypography,
    content = content,
  )
}
