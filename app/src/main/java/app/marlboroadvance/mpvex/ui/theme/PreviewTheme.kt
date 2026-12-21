package app.marlboroadvance.mpvex.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

/**
 * Theme for `@Preview`s. [MpvexTheme] reads preferences through Koin, which the preview renderer
 * doesn't have, so this uses the stock color scheme (following the preview's `uiMode`) with the
 * app's own shapes and typography.
 */
@Composable
fun PreviewTheme(content: @Composable () -> Unit) {
  MaterialTheme(
    colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme(),
    shapes = AppShapes,
    typography = appTypography(useSystemFont = false),
  ) {
    Surface(content = content)
  }
}
