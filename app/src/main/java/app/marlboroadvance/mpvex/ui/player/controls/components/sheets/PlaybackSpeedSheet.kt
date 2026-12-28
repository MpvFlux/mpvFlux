package app.marlboroadvance.mpvex.ui.player.controls.components.sheets

import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.preferences.AudioPreferences
import app.marlboroadvance.mpvex.preferences.preference.collectAsState
import app.marlboroadvance.mpvex.ui.theme.spacing
import `is`.xyz.mpv.MPVLib
import me.zhanghai.compose.preference.ProvidePreferenceLocals
import app.marlboroadvance.mpvex.ui.preferences.components.SwitchPreference
import org.koin.compose.koinInject
import app.marlboroadvance.mpvex.presentation.components.RepeatingIconButton
import kotlin.math.pow
import kotlin.math.roundToInt

private val defaultPresets = listOf(0.25f, 0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f, 2.5f, 3.0f, 3.5f, 4.0f)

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
  ) {
    Column(
      modifier
        .verticalScroll(rememberScrollState())
        .padding(vertical = MaterialTheme.spacing.smaller),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller)
    ) {
      
      // Slider and +/- Buttons

        
      // Stateful slider: created once, kept in sync when speed changes from the +/- buttons or presets
      val sliderState = remember { SliderState(value = speed, trackRange = 0.05f..4.0f) }
      SideEffect(speed) {
        if (sliderState.value != speed) sliderState.value = speed
      }

      // Speed Label and Value
      Column(
          modifier = Modifier.fillMaxWidth().padding(horizontal = MaterialTheme.spacing.medium),
          horizontalAlignment = Alignment.CenterHorizontally
      ) {
          // The side sheet's header already says it.
          if (!LocalSheetShowsClose.current) {
            Text(text = stringResource(R.string.player_sheets_speed_slider_label), style = MaterialTheme.typography.bodyMedium)
          }
          Text(
              text = "${speed.toFixed(2)}x", 
              style = MaterialTheme.typography.headlineMediumEmphasized
          )
      }

      val sliderLabel = stringResource(R.string.player_sheets_speed_slider_label)

      // Slider and +/- Buttons
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .padding(horizontal = MaterialTheme.spacing.medium),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
      ) {
         RepeatingIconButton(
           onClick = { onSpeedChange((speed - 0.05f).coerceAtLeast(0.05f)) },
           modifier = Modifier.size(SheetDimens.MinTouchTarget)
        ) {
           Icon(ImageVector.vectorResource(R.drawable.ic_sym_remove_fill), stringResource(R.string.cd_decrease_speed), modifier = Modifier.size(MaterialTheme.spacing.large))
        }

          Slider(
            state = sliderState,
            onValueChange = {
              // Snap to nearest 0.05
              val snapped = (it * 20).roundToInt() / 20f
              sliderState.value = snapped
              onSpeedChange(snapped)
            },
            modifier = Modifier.weight(1f).semantics { contentDescription = sliderLabel },
          )
          
        RepeatingIconButton(
           onClick = { onSpeedChange((speed + 0.05f).coerceAtMost(4.0f)) },
           modifier = Modifier.size(SheetDimens.MinTouchTarget)
        ) {
           Icon(ImageVector.vectorResource(R.drawable.ic_sym_add_fill), stringResource(R.string.cd_increase_speed), modifier = Modifier.size(MaterialTheme.spacing.large))
        }
      }

      val sortedPresets = remember(speedPresets) { speedPresets.sorted() }

      // Chips and Add/Remove Button
      Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = MaterialTheme.spacing.medium),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)
      ) {
          LazyRow(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(end = MaterialTheme.spacing.small),
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
          ) {
            items(sortedPresets, key = { it }, contentType = { "preset" }) { presetSpeed ->
              val isDefault = defaultPresets.any { kotlin.math.abs(it - presetSpeed) < 0.001f }
              
              FilterChip(
                selected = kotlin.math.abs(presetSpeed - speed) < 0.01f,
                onClick = { onSpeedChange(presetSpeed) },
                label = { Text("${presetSpeed.toFixed(2)}") },
                leadingIcon = null,
                colors = if (!isDefault) {
                    androidx.compose.material3.FilterChipDefaults.filterChipColors(
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        labelColor = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                } else {
                    androidx.compose.material3.FilterChipDefaults.filterChipColors()
                }
              )
            }
          }

            // Add / Remove Preset Buttons
            val buttonModifier = Modifier
                .heightIn(min = SpeedSheetDimens.ActionButtonHeight)
                .widthIn(min = SpeedSheetDimens.ActionButtonWidth)
            
            val isCurrentSpeedSaved = remember(speed, speedPresets) { speedPresets.any { kotlin.math.abs(it - speed) < 0.001f } }
            val isDefaultPreset = remember(speed) { defaultPresets.any { kotlin.math.abs(it - speed) < 0.001f } }

            if (isCurrentSpeedSaved) {
                if (!isDefaultPreset) {
                     Button(
                        onClick = { onRemoveSpeedPreset(speed) },
                        colors = ButtonDefaults.buttonColors(
                          containerColor = MaterialTheme.colorScheme.errorContainer,
                          contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        ),
                        modifier = buttonModifier,
                        shapes = ButtonDefaults.shapes(),
                    ) {
                       Icon(ImageVector.vectorResource(R.drawable.ic_sym_remove_fill), null, modifier = Modifier.size(ButtonDefaults.IconSize))
                       Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                       Text(stringResource(R.string.remove))
                    }
                }
            } else {
                 Button(
                    onClick = { onAddSpeedPreset(speed) },
                    modifier = buttonModifier,
                    shapes = ButtonDefaults.shapes(),
                ) {
                  Icon(ImageVector.vectorResource(R.drawable.ic_sym_add_fill), null, modifier = Modifier.size(ButtonDefaults.IconSize))
                  Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                  Text(stringResource(R.string.add))
                }
            }
      }

      ProvidePreferenceLocals {
        val audioPreferences = koinInject<AudioPreferences>()
        
        // Audio Pitch Correction
        val pitchCorrection by audioPreferences.audioPitchCorrection.collectAsState()
        
        SwitchPreference(
            value = pitchCorrection,
            onValueChange = {
                audioPreferences.audioPitchCorrection.set(it)
                MPVLib.setPropertyBoolean("audio-pitch-correction", it)
            },
            title = { Text(stringResource(id = R.string.pref_audio_pitch_correction_title)) },
            summary = { Text(stringResource(id = R.string.pref_audio_pitch_correction_summary)) },
        )


      }

      Row(
        modifier =
          Modifier
            .padding(horizontal = MaterialTheme.spacing.medium),
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
      ) {
        Button(
          modifier = Modifier.weight(1f),
          onClick = { onMakeDefault(speed) },
          shapes = ButtonDefaults.shapes(),
        ) {
          Text(text = stringResource(id = R.string.player_sheets_speed_make_default))
        }
        OutlinedButton(onClick = {
            onResetDefault()
            onResetPresets()
            onSpeedChange(1.0f)
        }, shapes = ButtonDefaults.shapes()) {
          Text(text = stringResource(id = R.string.generic_reset))
        }
      }
    }
  }
}

fun Float.toFixed(precision: Int = 1): Float {
  val factor = 10.0f.pow(precision)
  return (this * factor).roundToInt() / factor
}


private object SpeedSheetDimens {
  val ActionButtonHeight = 32.dp
  val ActionButtonWidth = 110.dp
}
