package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val HorrorDarkColorScheme = darkColorScheme(
  primary = SignalCyan,
  onPrimary = AbyssalBlack,
  primaryContainer = SignalCyanDim,
  onPrimaryContainer = MistText,
  secondary = PhosphorAmber,
  onSecondary = AbyssalBlack,
  secondaryContainer = PhosphorAmberDim,
  onSecondaryContainer = MistText,
  tertiary = EmergencyCrimson,
  onTertiary = MistText,
  tertiaryContainer = EmergencyCrimsonDark,
  onTertiaryContainer = MistText,
  background = AbyssalBlack,
  onBackground = MistText,
  surface = BunkerSlate,
  onSurface = MistText,
  surfaceVariant = BunkerSurfaceVariant,
  onSurfaceVariant = MutedSteel,
  surfaceContainer = BunkerSurfaceHigh,
  outline = BorderSteel,
  error = EmergencyCrimson,
  onError = MistText,
)

@Composable
fun MyApplicationTheme(
  content: @Composable () -> Unit,
) {
  MaterialTheme(
    colorScheme = HorrorDarkColorScheme,
    typography = Typography,
    content = content,
  )
}
