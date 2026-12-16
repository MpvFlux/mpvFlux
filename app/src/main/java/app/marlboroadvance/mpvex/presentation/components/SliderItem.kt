package app.marlboroadvance.mpvex.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import app.marlboroadvance.mpvex.ui.theme.spacing
import kotlin.math.abs
import kotlin.math.roundToInt

/** Above this many steps the tick marks blur into a line, so they are not drawn. */
private const val MaxVisibleTicks = 30

@Composable
fun SliderItem(
  label: String,
  value: Int,
  valueText: String,
  onChange: (Int) -> Unit,
  max: Int,
  modifier: Modifier = Modifier,
  min: Int = 0,
  centered: Boolean = false,
  icon: @Composable () -> Unit = {},
) {
  val haptic = LocalHapticFeedback.current

  SliderItemLayout(
    label = label,
    value = value.toFloat(),
    valueText = valueText,
    valueRange = min.toFloat()..max.toFloat(),
    // One stop per whole number between the two ends.
    steps = (max - min - 1).coerceAtLeast(0),
    onValueChange = {
      val newValue = it.roundToInt()
      if (newValue != value) {
        onChange(newValue)
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
      }
    },
    modifier = modifier,
    centered = centered,
    icon = icon,
  )
}

@Composable
fun SliderItem(
  label: String,
  value: Float,
  valueText: String,
  onChange: (Float) -> Unit,
  max: Float,
  modifier: Modifier = Modifier,
  steps: Int = 0,
  min: Float = 0f,
  icon: @Composable () -> Unit = {},
) {
  val haptic = LocalHapticFeedback.current
  // Non-state mutable holder: writes don't trigger recomposition.
  // Tracks the last value at which haptic fired so we can throttle to one pulse per tick.
  val lastHapticValue = remember { floatArrayOf(value) }

  SliderItemLayout(
    label = label,
    value = value,
    valueText = valueText,
    valueRange = min..max,
    steps = steps,
    onValueChange = {
      if (it != value) {
        onChange(it)
        // For stepped sliders fire at each step crossing; for continuous sliders
        // fire at most once per 1% of range to avoid ~60 Hz haptic pulses.
        val range = max - min
        val threshold = if (steps > 0) range / (steps + 1) else range * 0.01f
        if (abs(it - lastHapticValue[0]) >= threshold) {
          haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          lastHapticValue[0] = it
        }
      }
    },
    modifier = modifier,
    centered = false,
    icon = icon,
  )
}

@Composable
private fun SliderItemLayout(
  label: String,
  value: Float,
  valueText: String,
  valueRange: ClosedFloatingPointRange<Float>,
  steps: Int,
  onValueChange: (Float) -> Unit,
  modifier: Modifier,
  centered: Boolean,
  icon: @Composable () -> Unit,
) {
  val state = remember(steps, valueRange) { SliderState(value, steps, valueRange) }
  state.value = value

  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .padding(
          horizontal = MaterialTheme.spacing.medium,
          vertical = MaterialTheme.spacing.smaller,
        ),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.large),
  ) {
    icon()
    Column(modifier = Modifier.weight(0.5f)) {
      Text(
        text = label,
        style = MaterialTheme.typography.bodyMedium,
      )
      Text(valueText)
    }

    Slider(
      state = state,
      onValueChange = onValueChange,
      modifier =
        Modifier
          .weight(1.5f)
          .semantics { contentDescription = label },
      track = {
        val showTicks = steps <= MaxVisibleTicks
        // Centered: for ranges with zero in the middle, the track fills out from zero.
        if (centered) {
          if (showTicks) {
            SliderDefaults.CenteredTrack(sliderState = it)
          } else {
            SliderDefaults.CenteredTrack(sliderState = it, drawTick = { _, _ -> })
          }
        } else {
          if (showTicks) {
            SliderDefaults.Track(sliderState = it)
          } else {
            SliderDefaults.Track(sliderState = it, drawTick = { _, _ -> })
          }
        }
      },
    )
  }
}
