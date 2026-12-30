package app.marlboroadvance.mpvex.ui.player.controls.components.sheets

import `is`.xyz.mpv.MPVLib
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.preferences.AudioPreferences
import app.marlboroadvance.mpvex.preferences.preference.collectAsState
import app.marlboroadvance.mpvex.presentation.components.SheetButtonPair
import app.marlboroadvance.mpvex.presentation.components.SheetChip
import app.marlboroadvance.mpvex.presentation.components.SheetPrimaryButton
import app.marlboroadvance.mpvex.presentation.components.SheetRow
import app.marlboroadvance.mpvex.presentation.components.SheetRowAction
import app.marlboroadvance.mpvex.presentation.components.SheetSecondaryButton
import app.marlboroadvance.mpvex.presentation.components.SheetStepperCard
import app.marlboroadvance.mpvex.ui.theme.spacing
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt
import org.koin.compose.koinInject

private val defaultPresets = listOf(0.25f, 0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f, 2.5f, 3.0f, 3.5f, 4.0f)

private const val MIN_SPEED = 0.05f
private const val MAX_SPEED = 4f
private const val SPEED_STEP = 0.05f

@Composable
fun PlaybackSpeedSheet(
  speed: Float,
  speedPresets: List<Float>,
  onSpeedChange: (Float) -> Unit,
  onAddSpeedPreset: (Float) -> Unit,
  onRemoveSpeedPreset: (Float) -> Unit,
  onResetPresets: () -> Unit,
  onMakeDefault: (Float) -> Unit,
  onResetDefault: () -> Unit,
  onDismissRequest: () -> Unit,
  modifier: Modifier = Modifier,
) {
  PlayerOptionsSheet(
    title = stringResource(R.string.player_sheets_speed_slider_label),
    onDismissRequest = onDismissRequest,
    modifier = modifier,
  ) {
    // Stateful slider: created once, kept in sync when speed changes from the +/- buttons or presets
    val sliderState = remember { SliderState(value = speed, trackRange = MIN_SPEED..MAX_SPEED) }
    SideEffect(speed) {
      if (sliderState.value != speed) sliderState.value = speed
    }
    val sliderLabel = stringResource(R.string.player_sheets_speed_slider_label)

    SheetStepperCard(
      value = "${speed.toFixed(2)}x",
      decreaseLabel = stringResource(R.string.cd_decrease_speed),
      increaseLabel = stringResource(R.string.cd_increase_speed),
      onDecrease = { onSpeedChange((speed - SPEED_STEP).coerceAtLeast(MIN_SPEED)) },
      onIncrease = { onSpeedChange((speed + SPEED_STEP).coerceAtMost(MAX_SPEED)) },
    ) {
      Slider(
        state = sliderState,
        onValueChange = {
          // Snap to nearest 0.05
          val snapped = (it * 20).roundToInt() / 20f
          sliderState.value = snapped
          onSpeedChange(snapped)
        },
        modifier = Modifier.semantics { contentDescription = sliderLabel },
      )
    }

    val sortedPresets = remember(speedPresets) { speedPresets.sorted() }
    FlowRow(
      modifier = Modifier.fillMaxWidth().padding(vertical = MaterialTheme.spacing.smaller),
      horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
    ) {
      sortedPresets.forEach { preset ->
        SheetChip(
          label = preset.toFixed(2).toString(),
          selected = abs(preset - speed) < 0.01f,
          onClick = { onSpeedChange(preset) },
        )
      }
      // A speed that isn't a preset can be saved; one the user saved can be removed again.
      val isSaved = speedPresets.any { abs(it - speed) < 0.001f }
      val isBuiltIn = defaultPresets.any { abs(it - speed) < 0.001f }
      if (!isSaved) {
        PresetActionChip(R.string.add, R.drawable.ic_sym_add_fill) { onAddSpeedPreset(speed) }
      } else if (!isBuiltIn) {
        PresetActionChip(R.string.remove, R.drawable.ic_sym_remove_fill) { onRemoveSpeedPreset(speed) }
      }
    }

    val audioPreferences = koinInject<AudioPreferences>()
    val pitchCorrection by audioPreferences.audioPitchCorrection.collectAsState()
    SheetRow(
      title = stringResource(R.string.pref_audio_pitch_correction_title),
      titleStyle = MaterialTheme.typography.bodyLarge,
      supporting = stringResource(R.string.pref_audio_pitch_correction_summary),
      action = SheetRowAction.Toggle(pitchCorrection) {
        audioPreferences.audioPitchCorrection.set(it)
        MPVLib.setPropertyBoolean("audio-pitch-correction", it)
      },
    )

    SheetButtonPair(
      modifier = Modifier.padding(top = MaterialTheme.spacing.medium),
      start = {
        SheetSecondaryButton(
          text = stringResource(R.string.generic_reset),
          icon = R.drawable.ic_sym_restart_alt_fill,
          onClick = {
            onResetDefault()
            onResetPresets()
            onSpeedChange(1.0f)
          },
          modifier = it,
        )
      },
      end = {
        SheetPrimaryButton(
          text = stringResource(R.string.player_sheets_speed_make_default),
          onClick = { onMakeDefault(speed) },
          modifier = it,
        )
      },
    )
  }
}

/** Adds the current speed to the presets, or removes it. */
@Composable
private fun PresetActionChip(@StringRes label: Int, @DrawableRes icon: Int, onClick: () -> Unit) {
  AssistChip(
    onClick = onClick,
    label = { Text(stringResource(label)) },
    leadingIcon = {
      Icon(ImageVector.vectorResource(icon), contentDescription = null, modifier = Modifier.size(AssistChipDefaults.IconSize))
    },
  )
}

fun Float.toFixed(precision: Int = 1): Float {
  val factor = 10.0f.pow(precision)
  return (this * factor).roundToInt() / factor
}
