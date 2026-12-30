package app.marlboroadvance.mpvex.presentation.components

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.IconButtonColors
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

/**
 * Tonal icon button that repeats [onClick] while held, getting faster. A plain tap, a
 * keyboard press or an accessibility click calls [onClick] once.
 */
@Composable
fun RepeatingIconButton(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
  maxDelayMillis: Long = 300,
  minDelayMillis: Long = 20,
  delayDecayFactor: Float = .25f,
  colors: IconButtonColors = IconButtonDefaults.filledTonalIconButtonColors(),
  content: @Composable () -> Unit,
) {
  val currentClickListener by rememberUpdatedState(onClick)
  // True once a held press has started repeating, so its release doesn't add one more click.
  var repeated by remember { mutableStateOf(false) }

  FilledTonalIconButton(
    onClick = {
      if (!repeated) currentClickListener()
      repeated = false
    },
    shapes = IconButtonDefaults.shapes(),
    modifier = modifier,
    enabled = enabled,
    colors = colors,
    interactionSource = interactionSource,
    content = content,
  )

  LaunchedEffect(interactionSource, enabled) {
    interactionSource.interactions.collectLatest { interaction ->
      when (interaction) {
        is PressInteraction.Press -> {
          repeated = false
          var currentDelayMillis = maxDelayMillis
          delay(currentDelayMillis)
          while (enabled) {
            repeated = true
            currentClickListener()
            currentDelayMillis =
              (currentDelayMillis - (currentDelayMillis * delayDecayFactor))
                .toLong()
                .coerceAtLeast(minDelayMillis)
            delay(currentDelayMillis)
          }
        }

        is PressInteraction.Cancel -> repeated = false
      }
    }
  }
}
