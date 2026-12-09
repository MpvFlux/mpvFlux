package app.marlboroadvance.mpvex.ui.browser.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import app.marlboroadvance.mpvex.ui.theme.Alpha
import my.nanihadesuka.compose.ScrollbarSettings

/** Scrollbar thumb colors shared by the browser lists; [alpha] fades the whole thumb in and out. */
@Composable
fun browserScrollbarSettings(alpha: Float = 1f): ScrollbarSettings {
  val primary = MaterialTheme.colorScheme.primary
  return ScrollbarSettings(
    thumbUnselectedColor = primary.copy(alpha = Alpha.scrollbarThumb * alpha),
    thumbSelectedColor = primary.copy(alpha = alpha),
  )
}
