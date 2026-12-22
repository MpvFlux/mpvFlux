package app.marlboroadvance.mpvex.ui.browser.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import app.marlboroadvance.mpvex.ui.theme.Alpha
import my.nanihadesuka.compose.LazyColumnScrollbar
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

/** Scrollbar around a list whose thumb fades with [visible]. Only this recomposes during the fade. */
@Composable
fun FadingLazyColumnScrollbar(
  state: LazyListState,
  visible: Boolean,
  content: @Composable () -> Unit,
) {
  val alpha by animateFloatAsState(
    targetValue = if (visible) 1f else 0f,
    animationSpec = tween(durationMillis = 200),
    label = "scrollbarAlpha",
  )
  LazyColumnScrollbar(state = state, settings = browserScrollbarSettings(alpha), content = content)
}
