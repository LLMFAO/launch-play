package lol.llmfao.launchplay.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

@Composable
fun LaunchPlayTheme(content: @Composable () -> Unit) {
  val skin = PaletteState.active
  val colors = lightColorScheme(
    primary = skin.ink,
    onPrimary = skin.paper,
    primaryContainer = skin.accent,
    onPrimaryContainer = skin.ink,
    secondary = skin.ink,
    onSecondary = skin.paper,
    background = skin.paper,
    onBackground = skin.ink,
    surface = skin.paper,
    onSurface = skin.ink,
    surfaceVariant = skin.mist,
    onSurfaceVariant = skin.muted,
    outline = skin.ink,
  )
  MaterialTheme(colorScheme = colors, typography = Typography, content = content)
}
