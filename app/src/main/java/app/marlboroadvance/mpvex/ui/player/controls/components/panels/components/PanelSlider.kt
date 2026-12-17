package app.marlboroadvance.mpvex.ui.player.controls.components.panels.components

import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.ui.player.controls.components.sheets.SheetDimens
import app.marlboroadvance.mpvex.ui.theme.spacing
import kotlin.math.abs
import kotlin.math.roundToInt

/** Slider colours for panels: no tick dots, which turn into noise on wide integer ranges. */
@Composable
fun panelSliderColors(): SliderColors =
  SliderDefaults.colors(
    activeTickColor = Color.Transparent,
    inactiveTickColor = Color.Transparent,
  )

/** Whole-number setting: label and value on one line, a full-width slider below. */
@Composable
fun PanelSlider(
  label: String,
  value: Int,
  valueText: String,
  onChange: (Int) -> Unit,
  max: Int,
  modifier: Modifier = Modifier,
  min: Int = 0,
  colors: SliderColors = panelSliderColors(),
  icon: (@Composable () -> Unit)? = null,
) {
  val haptic = LocalHapticFeedback.current
  PanelSliderLayout(
    label = label,
    valueText = valueText,
    value = value.toFloat(),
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
    colors = colors,
    icon = icon,
  )
}

/** Continuous setting, laid out like the whole-number [PanelSlider]. */
@Composable
fun PanelSlider(
  label: String,
  value: Float,
  valueText: String,
  onChange: (Float) -> Unit,
  max: Float,
  modifier: Modifier = Modifier,
  min: Float = 0f,
  colors: SliderColors = panelSliderColors(),
  icon: (@Composable () -> Unit)? = null,
) {
  val haptic = LocalHapticFeedback.current
  // Plain holder: remembers where the last haptic pulse fired without recomposing.
  val lastHapticValue = remember { floatArrayOf(value) }
  PanelSliderLayout(
    label = label,
    valueText = valueText,
    value = value,
    valueRange = min..max,
    steps = 0,
    onValueChange = {
      if (it != value) {
        onChange(it)
        // At most one pulse per 1% of the range, to avoid a pulse on every frame.
        if (abs(it - lastHapticValue[0]) >= (max - min) * 0.01f) {
          haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          lastHapticValue[0] = it
        }
      }
    },
    modifier = modifier,
    colors = colors,
    icon = icon,
  )
}

@Composable
private fun PanelSliderLayout(
  label: String,
  valueText: String,
  value: Float,
  valueRange: ClosedFloatingPointRange<Float>,
  steps: Int,
  onValueChange: (Float) -> Unit,
  modifier: Modifier,
  colors: SliderColors,
  icon: (@Composable () -> Unit)?,
) {
  val state = remember(steps, valueRange) { SliderState(value, steps, valueRange) }
  state.value = value

  Column(
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = MaterialTheme.spacing.medium, vertical = MaterialTheme.spacing.smaller),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
    ) {
      icon?.invoke()
      Text(
        text = label,
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.weight(1f),
      )
      Text(
        text = valueText,
        style = MaterialTheme.typography.labelLargeEmphasized.copy(fontFeatureSettings = "tnum"),
        color = MaterialTheme.colorScheme.primary,
      )
    }
    Slider(
      state = state,
      onValueChange = onValueChange,
      colors = colors,
      modifier = Modifier
        .fillMaxWidth()
        .semantics { contentDescription = label },
    )
  }
}

/** The one reset button used across panel sections. */
@Composable
fun PanelResetButton(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  TextButton(
    onClick = onClick,
    modifier = modifier.heightIn(min = SheetDimens.MinTouchTarget),
    shapes = ButtonDefaults.shapes(),
  ) {
    Icon(
      imageVector = ImageVector.vectorResource(R.drawable.ic_sym_restart_alt_fill),
      contentDescription = null,
      modifier = Modifier.size(SheetDimens.ActionIconSize),
    )
    Spacer(Modifier.width(MaterialTheme.spacing.extraSmall))
    Text(stringResource(R.string.generic_reset), maxLines = 1)
  }
}
