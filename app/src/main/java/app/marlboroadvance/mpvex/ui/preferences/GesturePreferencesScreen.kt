package app.marlboroadvance.mpvex.ui.preferences

import kotlin.math.roundToInt
import app.marlboroadvance.mpvex.ui.preferences.components.PreferenceSlider
import androidx.compose.animation.AnimatedVisibility
import app.marlboroadvance.mpvex.preferences.PlayerPreferences
import app.marlboroadvance.mpvex.ui.theme.spacing
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.ui.preferences.components.SwitchPreference
import app.marlboroadvance.mpvex.preferences.GesturePreferences
import app.marlboroadvance.mpvex.preferences.preference.collectAsState
import app.marlboroadvance.mpvex.presentation.Screen
import app.marlboroadvance.mpvex.ui.player.CustomKeyCodes
import app.marlboroadvance.mpvex.ui.player.SingleActionGesture
import app.marlboroadvance.mpvex.ui.utils.rememberNavigator
import app.marlboroadvance.mpvex.ui.utils.readableContentWidth
import kotlinx.collections.immutable.toImmutableList
import kotlinx.serialization.Serializable
import app.marlboroadvance.mpvex.ui.preferences.components.PreferenceChoice
import app.marlboroadvance.mpvex.ui.preferences.components.FooterPreference
import app.marlboroadvance.mpvex.ui.preferences.components.ListPreference
import me.zhanghai.compose.preference.ProvidePreferenceLocals
import org.koin.compose.koinInject

@Serializable
data object GesturePreferencesScreen : Screen {
  @OptIn(ExperimentalMaterial3Api::class)
  @Composable
  override fun Content() {
    val preferences = koinInject<GesturePreferences>()
    val playerPreferences = koinInject<PlayerPreferences>()
    val navigator = rememberNavigator()
    val useSingleTapForCenter by preferences.useSingleTapForCenter.collectAsState()

    var showCustomSeekDialog by rememberSaveable { mutableStateOf(false) }
    var customSeekValue by rememberSaveable { mutableStateOf("") }
    
    val gestureNames = SingleActionGesture.entries.associateWith { stringResource(it.titleRes) }

    PreferenceScreenScaffold(
      title = { Text(text = stringResource(R.string.pref_gesture)) },
      onBack = navigator::goBack,
    ) { padding ->
      ProvidePreferenceLocals {
        LazyColumn(
          modifier = Modifier.fillMaxSize().readableContentWidth(),
          contentPadding = preferenceListContentPadding(padding)
        ) {
          item(contentType = "section") {
            PreferenceSection(title = stringResource(R.string.pref_player_gestures)) {

              PreferenceCard {
                val brightnessGesture by playerPreferences.brightnessGesture.collectAsState()
                SwitchPreference(
                  value = brightnessGesture,
                  onValueChange = playerPreferences.brightnessGesture::set,
                  title = {
                    Text(
                      text = stringResource(R.string.pref_player_gestures_brightness),
                    )
                  },
                )

                val volumeGesture by playerPreferences.volumeGesture.collectAsState()
                SwitchPreference(
                  value = volumeGesture,
                  onValueChange = playerPreferences.volumeGesture::set,
                  title = {
                    Text(
                      text = stringResource(R.string.pref_player_gestures_volume),
                    )
                  },
                )

                // Sensitivity only matters while the volume gesture is on.
                val volumeSwipeSensitivity by playerPreferences.volumeSwipeSensitivity.collectAsState()
                AnimatedVisibility(visible = volumeGesture) {
                  PreferenceSlider(
                    // Stored as a 0.5 to 3.0 multiplier; the slider works in percent.
                    value = (volumeSwipeSensitivity * 100).roundToInt(),
                    onValueChangeFinished = { playerPreferences.volumeSwipeSensitivity.set(it / 100f) },
                    min = 50,
                    max = 300,
                    step = 10,
                    title = { Text(text = stringResource(R.string.pref_player_gestures_volume_swipe_sensitivity)) },
                    valueLabel = { value ->
                      stringResource(R.string.pref_player_gestures_volume_swipe_sensitivity_current_summary, value)
                    },
                  )
                }

                // Only relevant while at least one of the two slider gestures is on.
                val swapVolumeAndBrightness by playerPreferences.swapVolumeAndBrightness.collectAsState()
                AnimatedVisibility(visible = brightnessGesture || volumeGesture) {
                  SwitchPreference(
                    value = swapVolumeAndBrightness,
                    onValueChange = playerPreferences.swapVolumeAndBrightness::set,
                    title = {
                      Text(
                        text = stringResource(R.string.swap_the_volume_and_brightness_slider),
                      )
                    },
                    summary = {
                      Text(
                        text = stringResource(if (swapVolumeAndBrightness) R.string.pref_player_swap_sliders_summary_on else R.string.pref_player_swap_sliders_summary_off),
                      )
                    },
                  )
                }

                val pinchToZoomGesture by playerPreferences.pinchToZoomGesture.collectAsState()
                SwitchPreference(
                  value = pinchToZoomGesture,
                  onValueChange = playerPreferences.pinchToZoomGesture::set,
                  title = {
                    Text(
                      text = stringResource(R.string.pref_player_gestures_pinch_to_zoom),
                    )
                  },
                )

                val horizontalSwipeToSeek by playerPreferences.horizontalSwipeToSeek.collectAsState()
                SwitchPreference(
                  value = horizontalSwipeToSeek,
                  onValueChange = playerPreferences.horizontalSwipeToSeek::set,
                  title = {
                    Text(
                      text = stringResource(R.string.pref_player_gestures_horizontal_swipe_to_seek),
                    )
                  },
                  summary = {
                    Text(
                      text = stringResource(R.string.pref_player_gestures_horizontal_swipe_to_seek_summary),
                    )
                  },
                )

                // Sensitivity only matters while swipe-to-seek is on.
                val horizontalSwipeSensitivity by playerPreferences.horizontalSwipeSensitivity.collectAsState()
                AnimatedVisibility(visible = horizontalSwipeToSeek) {
                  PreferenceSlider(
                    // Stored as 0.020 to 0.100; the slider works in thousandths.
                    value = (horizontalSwipeSensitivity * 1000).roundToInt(),
                    onValueChangeFinished = { playerPreferences.horizontalSwipeSensitivity.set(it / 1000f) },
                    min = 20,
                    max = 100,
                    step = 1,
                    title = { Text(text = stringResource(R.string.pref_player_gestures_horizontal_swipe_sensitivity)) },
                    valueLabel = { value ->
                      stringResource(
                        R.string.pref_player_gestures_horizontal_swipe_sensitivity_current_summary,
                        value,
                        stringResource(
                          when {
                            value < 30 -> R.string.pref_player_gestures_horizontal_swipe_sensitivity_low
                            value < 55 -> R.string.pref_player_gestures_horizontal_swipe_sensitivity_medium
                            else -> R.string.pref_player_gestures_horizontal_swipe_sensitivity_high
                          },
                        ),
                      )
                    },
                  )
                }

                val holdForMultipleSpeed by playerPreferences.holdForMultipleSpeed.collectAsState()
                PreferenceSlider(
                  // Stored as 0.00 to 6.00; the slider works in hundredths.
                  value = (holdForMultipleSpeed * 100).roundToInt(),
                  onValueChangeFinished = { playerPreferences.holdForMultipleSpeed.set(it / 100f) },
                  min = 0,
                  max = 600,
                  step = 1,
                  title = { Text(text = stringResource(R.string.pref_player_gestures_hold_for_multiple_speed)) },
                  valueLabel = { value ->
                    if (value == 0) {
                      stringResource(R.string.pref_player_hold_speed_off)
                    } else {
                      stringResource(R.string.pref_player_hold_speed_summary, value / 100f)
                    }
                  },
                )

                val showDynamicSpeedOverlay by playerPreferences.showDynamicSpeedOverlay.collectAsState()
                SwitchPreference(
                  value = showDynamicSpeedOverlay,
                  onValueChange = playerPreferences.showDynamicSpeedOverlay::set,
                  title = {
                    Text(
                      text = stringResource(R.string.pref_dynamic_speed_overlay_title),
                    )
                  },
                  summary = {
                    Text(
                      text = stringResource(R.string.pref_dynamic_speed_overlay_summary),
                    )
                  },
                )
              }
            }
          }

          item(contentType = "section") {
            PreferenceSection(title = stringResource(R.string.pref_gesture_double_tap_title)) {

              PreferenceCard {
                val customLabel = stringResource(R.string.pref_gesture_double_tap_custom)
                val doubleTapSeekDuration by preferences.doubleTapToSeekDuration.collectAsState()
                val predefinedValues = listOf(3, 5, 10, 15, 20, 25, 30)
                val isCustomValue = !predefinedValues.contains(doubleTapSeekDuration)

                ListPreference(
                  value = if (isCustomValue) -1 else doubleTapSeekDuration,
                  onValueChange = { newValue ->
                    if (newValue == -1) {
                      customSeekValue = doubleTapSeekDuration.toString()
                      showCustomSeekDialog = true
                    } else {
                      preferences.doubleTapToSeekDuration.set(newValue)
                    }
                  },
                  values = predefinedValues + listOf(-1),
                  valueToText = { value ->
                    if (value == -1) {
                      AnnotatedString(customLabel)
                    } else {
                      AnnotatedString("${value}s")
                    }
                  },
                  title = { 
                    Text(
                      text = stringResource(id = R.string.pref_player_double_tap_seek_duration),
                    ) 
                  },
                  summary = {
                    val jumps = pluralStringResource(
                      R.plurals.pref_gesture_seek_duration_summary,
                      doubleTapSeekDuration,
                      doubleTapSeekDuration,
                    )
                    Text(
                      text = if (isCustomValue) stringResource(R.string.pref_summary_custom_value, jumps) else jumps,
                    )
                  },
                )


                val doubleTapSeekAreaWidth by preferences.doubleTapSeekAreaWidth.collectAsState()
                val seekAreaValues = listOf(20, 25, 30, 35, 40, 45)

                ListPreference(
                  value = doubleTapSeekAreaWidth,
                  onValueChange = { preferences.doubleTapSeekAreaWidth.set(it) },
                  values = seekAreaValues,
                  valueToText = { AnnotatedString("${it}%") },
                  title = { 
                    Text(
                      text = stringResource(R.string.pref_double_tap_seek_area_width_title),
                    ) 
                  },
                  summary = {
                    Text(
                      text = stringResource(R.string.pref_double_tap_seek_area_width_summary, doubleTapSeekAreaWidth),
                    )
                  },
                )


                val leftDoubleTap by preferences.leftSingleActionGesture.collectAsState()
                ListPreference(
                  value = leftDoubleTap,
                  onValueChange = { preferences.leftSingleActionGesture.set(it) },
                  values = SingleActionGesture.entries,
                  valueToText = { AnnotatedString(gestureNames[it] ?: "") },
                  title = { 
                    Text(
                      text = stringResource(R.string.pref_gesture_double_tap_left_title),
                    ) 
                  },
                  summary = { 
                    Text(
                      text = gestureNames[leftDoubleTap] ?: "",
                    ) 
                  },
                )


                val centerDoubleTap by preferences.centerSingleActionGesture.collectAsState()
                val centerValues = listOf(
                      SingleActionGesture.None,
                      SingleActionGesture.PlayPause,
                      SingleActionGesture.Custom,
                    )
                PreferenceChoice(
                  options = centerValues,
                  selected = centerDoubleTap,
                  onSelect = { preferences.centerSingleActionGesture.set(it) },
                  label = { gestureNames[it] ?: "" },
                  title = {
                    Text(
                      text = stringResource(
                        if (useSingleTapForCenter) R.string.pref_gesture_single_tap_center_title else R.string.pref_gesture_double_tap_center_title,
                      ),
                    )
                  },
                )


                val rightDoubleTap by preferences.rightSingleActionGesture.collectAsState()
                ListPreference(
                  value = rightDoubleTap,
                  onValueChange = { preferences.rightSingleActionGesture.set(it) },
                  values = SingleActionGesture.entries,
                  valueToText = { AnnotatedString(gestureNames[it] ?: "") },
                  title = { 
                    Text(
                      text = stringResource(R.string.pref_gesture_double_tap_right_title),
                    ) 
                  },
                  summary = { 
                    Text(
                      text = gestureNames[rightDoubleTap] ?: "",
                    ) 
                  },
                )


                val useSingleTapForCenterVal by preferences.useSingleTapForCenter.collectAsState()
                SwitchPreference(
                  value = useSingleTapForCenterVal,
                  onValueChange = { preferences.useSingleTapForCenter.set(it) },
                  title = {
                    Text(
                      text = stringResource(id = R.string.pref_gesture_use_single_tap_for_center_title),
                    )
                  },
                  summary = {
                    Text(
                      text = stringResource(id = R.string.pref_gesture_use_single_tap_for_center_summary),
                    )
                  },
                )

                val doubleTapKeyCodes = listOf(
                    CustomKeyCodes.DoubleTapLeft,
                    CustomKeyCodes.DoubleTapCenter,
                    CustomKeyCodes.DoubleTapRight,
                  ).map { it.keyCode }.toImmutableList()

                FooterPreference(
                  summary = {
                    var annotatedString = buildAnnotatedString {
                        append(stringResource(R.string.pref_gesture_double_tap_custom_info))
                    }

                    doubleTapKeyCodes.forEach { keyCode ->
                      val startIndex = annotatedString.indexOf(keyCode)
                      if (startIndex != -1) {
                          val endIndex = startIndex + keyCode.length
                          val currentString = annotatedString
                          annotatedString = buildAnnotatedString {
                              append(currentString)
                              addStyle(
                                style = SpanStyle(color = MaterialTheme.colorScheme.primary),
                                start = startIndex,
                                end = endIndex,
                              )
                          }
                      }
                    }

                    Text(
                      text = annotatedString,
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                  },
                )
              }
            }
          }
          
          item(contentType = "section") {
            PreferenceSection(title = stringResource(R.string.pref_gesture_media_title)) {

              PreferenceCard {
                val mediaButtonsEnabled by preferences.mediaButtonsEnabled.collectAsState()
                SwitchPreference(
                  value = mediaButtonsEnabled,
                  onValueChange = { preferences.mediaButtonsEnabled.set(it) },
                  title = {
                    Text(
                      text = stringResource(R.string.pref_gesture_media_buttons_enabled_title),
                    )
                  },
                  summary = {
                    Text(
                      text = stringResource(
                        if (mediaButtonsEnabled) {
                          R.string.pref_gesture_media_buttons_enabled_summary_on
                        } else {
                          R.string.pref_gesture_media_buttons_enabled_summary_off
                        },
                      ),
                    )
                  },
                )


                val mediaPrevious by preferences.mediaPreviousGesture.collectAsState()
                ListPreference(
                  value = mediaPrevious,
                  onValueChange = { preferences.mediaPreviousGesture.set(it) },
                  enabled = mediaButtonsEnabled,
                  values = SingleActionGesture.entries,
                  valueToText = { AnnotatedString(gestureNames[it] ?: "") },
                  title = { 
                    Text(
                      text = stringResource(R.string.pref_gesture_media_previous),
                    ) 
                  },
                  summary = { 
                    Text(
                      text = gestureNames[mediaPrevious] ?: "",
                    ) 
                  },
                )


                val mediaPlay by preferences.mediaPlayGesture.collectAsState()
                ListPreference(
                  value = mediaPlay,
                  onValueChange = { preferences.mediaPlayGesture.set(it) },
                  enabled = mediaButtonsEnabled,
                  values = SingleActionGesture.entries,
                  valueToText = { AnnotatedString(gestureNames[it] ?: "") },
                  title = { 
                    Text(
                      text = stringResource(R.string.pref_gesture_media_play),
                    ) 
                  },
                  summary = { 
                    Text(
                      text = gestureNames[mediaPlay] ?: "",
                    ) 
                  },
                )


                val mediaNext by preferences.mediaNextGesture.collectAsState()
                ListPreference(
                  value = mediaNext,
                  onValueChange = { preferences.mediaNextGesture.set(it) },
                  enabled = mediaButtonsEnabled,
                  values = SingleActionGesture.entries,
                  valueToText = { AnnotatedString(gestureNames[it] ?: "") },
                  title = { 
                    Text(
                      text = stringResource(R.string.pref_gesture_media_next),
                    ) 
                  },
                  summary = { 
                    Text(
                      text = gestureNames[mediaNext] ?: "",
                    )
                  },
                )

                val mediaKeyCodes = listOf(
                    CustomKeyCodes.MediaPrevious,
                    CustomKeyCodes.MediaPlay,
                    CustomKeyCodes.MediaNext,
                  ).map { it.keyCode }
                val mediaInfoText = stringResource(R.string.pref_gesture_media_custom_info)
                val keyCodeStyle = SpanStyle(color = MaterialTheme.colorScheme.primary)

                FooterPreference(
                  summary = {
                    val annotated = buildAnnotatedString {
                      append(mediaInfoText)
                      // Highlight each key code where it appears after its "Label: " prefix.
                      mediaKeyCodes.forEach { keyCode ->
                        val start = mediaInfoText.indexOf(": $keyCode")
                        if (start != -1) {
                          addStyle(keyCodeStyle, start + 2, start + 2 + keyCode.length)
                        }
                      }
                    }
                    Text(
                      text = annotated,
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                  },
                )
              }
            }
          }
        }
      }
    }

    if (showCustomSeekDialog) {
      AlertDialog(
        onDismissRequest = { showCustomSeekDialog = false },
        title = { Text(text = stringResource(id = R.string.pref_player_double_tap_seek_duration)) },
        text = {
          Column {
            Text(text = stringResource(R.string.dialog_custom_seek_duration),
              style = MaterialTheme.typography.bodyMedium,
              modifier = Modifier.padding(bottom = MaterialTheme.spacing.medium),
            )
            OutlinedTextField(
              value = customSeekValue,
              onValueChange = { customSeekValue = it },
              label = { Text(stringResource(R.string.seconds)) },
              isError = customSeekValue.toIntOrNull() !in 1..120,
              supportingText = { Text(stringResource(R.string.pref_gesture_seek_range)) },
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
              modifier = Modifier.fillMaxWidth(),
              singleLine = true,
              shape = MaterialTheme.shapes.medium
            )
          }
        },
        confirmButton = {
          TextButton(
            enabled = customSeekValue.toIntOrNull() in 1..120,
            onClick = {
              val value = customSeekValue.toIntOrNull()
              if (value != null && value in 1..120) {
                preferences.doubleTapToSeekDuration.set(value)
                showCustomSeekDialog = false
              }
            },
            shapes = ButtonDefaults.shapes(),
          ) {
            Text(stringResource(R.string.generic_ok))
          }
        },
        dismissButton = {
          TextButton(onClick = { showCustomSeekDialog = false }, shapes = ButtonDefaults.shapes()) {
            Text(stringResource(R.string.generic_cancel))
          }
        },
        shape = MaterialTheme.shapes.extraLarge
      )
    }
  }
}
