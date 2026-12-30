package app.marlboroadvance.mpvex.ui.preferences

import androidx.compose.ui.semantics.role
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.preferences.GesturePreferences
import app.marlboroadvance.mpvex.preferences.PlayerPreferences
import app.marlboroadvance.mpvex.preferences.preference.collectAsState
import app.marlboroadvance.mpvex.presentation.Screen
import app.marlboroadvance.mpvex.ui.player.CustomKeyCodes
import app.marlboroadvance.mpvex.ui.player.SingleActionGesture
import app.marlboroadvance.mpvex.ui.preferences.components.KeyCodesPreference
import app.marlboroadvance.mpvex.ui.preferences.components.ListPreference
import app.marlboroadvance.mpvex.ui.preferences.components.PreferenceMenu
import app.marlboroadvance.mpvex.ui.preferences.components.PreferenceSlider
import app.marlboroadvance.mpvex.ui.preferences.components.SwitchPreference
import app.marlboroadvance.mpvex.ui.theme.IconSize
import app.marlboroadvance.mpvex.ui.theme.spacing
import app.marlboroadvance.mpvex.ui.utils.readableContentWidth
import app.marlboroadvance.mpvex.ui.utils.rememberNavigator
import kotlin.math.roundToInt
import kotlinx.serialization.Serializable
import org.koin.compose.koinInject

@Serializable
data object GesturePreferencesScreen : Screen {
  @Composable
  override fun Content() {
    val navigator = rememberNavigator()
    val preferences = koinInject<GesturePreferences>()
    val playerPreferences = koinInject<PlayerPreferences>()
    val seekDuration by preferences.doubleTapToSeekDuration.collectAsState()
    val seekAreaWidth by preferences.doubleTapSeekAreaWidth.collectAsState()
    val singleTapCenter by preferences.useSingleTapForCenter.collectAsState()
    var showCustomSeekDialog by rememberSaveable { mutableStateOf(false) }
    var customSeekValue by rememberSaveable { mutableStateOf("") }

    PreferenceScreenScaffold(
      title = { Text(text = stringResource(R.string.pref_gesture)) },
      onBack = navigator::goBack,
    ) { padding ->
      LazyColumn(
        modifier = Modifier.fillMaxSize().readableContentWidth(),
        contentPadding = preferenceListContentPadding(padding),
      ) {
        item(contentType = "section") {
          PreferenceSection(title = stringResource(R.string.pref_gesture_double_tap_title)) {
            PreferenceCard {
              val leftGesture by preferences.leftSingleActionGesture.collectAsState()
              val centerGesture by preferences.centerSingleActionGesture.collectAsState()
              val rightGesture by preferences.rightSingleActionGesture.collectAsState()
              TapZones(
                seekAreaWidth = seekAreaWidth,
                seekDuration = seekDuration,
                left = leftGesture,
                center = centerGesture,
                right = rightGesture,
                singleTapCenter = singleTapCenter,
                onLeftChange = { preferences.leftSingleActionGesture.set(it) },
                onCenterChange = { preferences.centerSingleActionGesture.set(it) },
                onRightChange = { preferences.rightSingleActionGesture.set(it) },
              )

              ListPreference(
                title = stringResource(R.string.pref_gesture_seek_by_title),
                value = if (seekDuration in SeekDurations) seekDuration else CustomSeekDuration,
                onValueChange = {
                  if (it == CustomSeekDuration) {
                    customSeekValue = seekDuration.toString()
                    showCustomSeekDialog = true
                  } else {
                    preferences.doubleTapToSeekDuration.set(it)
                  }
                },
                values = SeekDurations + CustomSeekDuration,
                label = {
                  if (it == CustomSeekDuration) {
                    stringResource(R.string.pref_gesture_double_tap_custom)
                  } else {
                    stringResource(R.string.value_seconds, it)
                  }
                },
                icon = R.drawable.ic_sym_timer_fill,
                valueLabel = stringResource(R.string.value_seconds, seekDuration),
              )

              ListPreference(
                title = stringResource(R.string.pref_gesture_side_width_title),
                value = seekAreaWidth,
                onValueChange = { preferences.doubleTapSeekAreaWidth.set(it) },
                values = SeekAreaWidths,
                label = { stringResource(R.string.value_percent, it) },
                icon = R.drawable.ic_sym_aspect_ratio,
                summary = stringResource(R.string.pref_double_tap_seek_area_width_summary, seekAreaWidth),
              )

              SwitchPreference(
                title = stringResource(R.string.pref_gesture_use_single_tap_for_center_title),
                value = singleTapCenter,
                onValueChange = { preferences.useSingleTapForCenter.set(it) },
                icon = R.drawable.ic_sym_play_arrow_fill,
                summary = stringResource(R.string.pref_gesture_use_single_tap_for_center_summary),
              )

              KeyCodesPreference(
                codes = listOf(
                  stringResource(R.string.pref_gesture_side_left) to CustomKeyCodes.DoubleTapLeft.keyCode,
                  stringResource(R.string.pref_gesture_side_center) to CustomKeyCodes.DoubleTapCenter.keyCode,
                  stringResource(R.string.pref_gesture_side_right) to CustomKeyCodes.DoubleTapRight.keyCode,
                ),
              )
            }
          }
        }

        item(contentType = "section") {
          PreferenceSection(title = stringResource(R.string.pref_gesture_section_brightness_volume)) {
            PreferenceCard {
              val brightnessGesture by playerPreferences.brightnessGesture.collectAsState()
              val volumeGesture by playerPreferences.volumeGesture.collectAsState()
              val swapSides by playerPreferences.swapVolumeAndBrightness.collectAsState()
              val bothOn = brightnessGesture && volumeGesture
              SwitchPreference(
                title = stringResource(R.string.pref_player_gestures_brightness),
                value = brightnessGesture,
                onValueChange = { playerPreferences.brightnessGesture.set(it) },
                icon = R.drawable.ic_sym_brightness_medium_fill,
                summary = stringResource(swipeAreaSummary(bothOn, onLeft = !swapSides)),
              )

              SwitchPreference(
                title = stringResource(R.string.pref_player_gestures_volume),
                value = volumeGesture,
                onValueChange = { playerPreferences.volumeGesture.set(it) },
                icon = R.drawable.ic_sym_volume_up_fill,
                summary = stringResource(swipeAreaSummary(bothOn, onLeft = swapSides)),
              )

              // Only matters while at least one of the two gestures is on.
              AnimatedVisibility(visible = brightnessGesture || volumeGesture) {
                SwitchPreference(
                  title = stringResource(R.string.swap_the_volume_and_brightness_slider),
                  value = swapSides,
                  onValueChange = { playerPreferences.swapVolumeAndBrightness.set(it) },
                  icon = R.drawable.ic_sym_swap_horiz_fill,
                  summary = stringResource(
                    if (swapSides) R.string.pref_player_swap_sliders_summary_on else R.string.pref_player_swap_sliders_summary_off,
                  ),
                )
              }

              // Sensitivity only matters while the volume gesture is on.
              val volumeSwipeSensitivity by playerPreferences.volumeSwipeSensitivity.collectAsState()
              AnimatedVisibility(visible = volumeGesture) {
                PreferenceSlider(
                  title = stringResource(R.string.pref_player_gestures_volume_swipe_sensitivity),
                  // Stored as a 0.5 to 3.0 multiplier; the slider works in percent.
                  value = (volumeSwipeSensitivity * 100).roundToInt(),
                  onValueChangeFinished = { playerPreferences.volumeSwipeSensitivity.set(it / 100f) },
                  min = 50,
                  max = 300,
                  step = 10,
                  valueLabel = { stringResource(R.string.value_percent, it) },
                  icon = R.drawable.ic_sym_tune_fill,
                )
              }
            }
          }
        }

        item(contentType = "section") {
          PreferenceSection(title = stringResource(R.string.pref_gesture_section_seek_zoom_speed)) {
            PreferenceCard {
              val horizontalSwipeToSeek by playerPreferences.horizontalSwipeToSeek.collectAsState()
              SwitchPreference(
                title = stringResource(R.string.pref_player_gestures_horizontal_swipe_to_seek),
                value = horizontalSwipeToSeek,
                onValueChange = { playerPreferences.horizontalSwipeToSeek.set(it) },
                icon = R.drawable.ic_sym_fast_forward,
              )

              // Sensitivity only matters while swipe-to-seek is on.
              val horizontalSwipeSensitivity by playerPreferences.horizontalSwipeSensitivity.collectAsState()
              AnimatedVisibility(visible = horizontalSwipeToSeek) {
                PreferenceSlider(
                  title = stringResource(R.string.pref_player_gestures_horizontal_swipe_sensitivity),
                  // Stored as 0.020 to 0.100; the slider works in thousandths.
                  value = (horizontalSwipeSensitivity * 1000).roundToInt(),
                  onValueChangeFinished = { playerPreferences.horizontalSwipeSensitivity.set(it / 1000f) },
                  min = 20,
                  max = 100,
                  step = 1,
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
                  icon = R.drawable.ic_sym_tune_fill,
                )
              }

              val pinchToZoomGesture by playerPreferences.pinchToZoomGesture.collectAsState()
              SwitchPreference(
                title = stringResource(R.string.pref_player_gestures_pinch_to_zoom),
                value = pinchToZoomGesture,
                onValueChange = { playerPreferences.pinchToZoomGesture.set(it) },
                icon = R.drawable.ic_sym_zoom_in,
              )

              val holdForMultipleSpeed by playerPreferences.holdForMultipleSpeed.collectAsState()
              PreferenceSlider(
                title = stringResource(R.string.pref_player_gestures_hold_for_multiple_speed),
                // Stored as 0.00 to 6.00; the slider works in hundredths.
                value = (holdForMultipleSpeed * 100).roundToInt(),
                onValueChangeFinished = { playerPreferences.holdForMultipleSpeed.set(it / 100f) },
                min = 0,
                max = 600,
                step = 1,
                valueLabel = { value ->
                  if (value == 0) {
                    stringResource(R.string.lang_off)
                  } else {
                    stringResource(R.string.value_speed, value / 100f)
                  }
                },
                icon = R.drawable.ic_sym_speed,
              )

              val showDynamicSpeedOverlay by playerPreferences.showDynamicSpeedOverlay.collectAsState()
              SwitchPreference(
                title = stringResource(R.string.pref_dynamic_speed_overlay_title),
                value = showDynamicSpeedOverlay,
                onValueChange = { playerPreferences.showDynamicSpeedOverlay.set(it) },
                icon = R.drawable.ic_sym_gesture_fill,
                summary = stringResource(R.string.pref_dynamic_speed_overlay_summary),
              )
            }
          }
        }

        item(contentType = "section") {
          PreferenceSection(title = stringResource(R.string.pref_gesture_media_title)) {
            PreferenceCard {
              val mediaButtonsEnabled by preferences.mediaButtonsEnabled.collectAsState()
              SwitchPreference(
                title = stringResource(R.string.pref_gesture_media_buttons_enabled_title),
                value = mediaButtonsEnabled,
                onValueChange = { preferences.mediaButtonsEnabled.set(it) },
                icon = R.drawable.ic_sym_headphones,
                summary = stringResource(
                  if (mediaButtonsEnabled) R.string.pref_gesture_media_buttons_enabled_summary_on else R.string.pref_gesture_media_buttons_enabled_summary_off,
                ),
              )

              val mediaPrevious by preferences.mediaPreviousGesture.collectAsState()
              ListPreference(
                title = stringResource(R.string.pref_gesture_media_previous),
                value = mediaPrevious,
                onValueChange = { preferences.mediaPreviousGesture.set(it) },
                values = SingleActionGesture.entries,
                label = { stringResource(it.titleRes) },
                icon = R.drawable.ic_sym_skip_previous_fill,
                enabled = mediaButtonsEnabled,
              )

              val mediaPlay by preferences.mediaPlayGesture.collectAsState()
              ListPreference(
                title = stringResource(R.string.pref_gesture_media_play),
                value = mediaPlay,
                onValueChange = { preferences.mediaPlayGesture.set(it) },
                values = SingleActionGesture.entries,
                label = { stringResource(it.titleRes) },
                icon = R.drawable.ic_sym_play_circle_fill,
                enabled = mediaButtonsEnabled,
              )

              val mediaNext by preferences.mediaNextGesture.collectAsState()
              ListPreference(
                title = stringResource(R.string.pref_gesture_media_next),
                value = mediaNext,
                onValueChange = { preferences.mediaNextGesture.set(it) },
                values = SingleActionGesture.entries,
                label = { stringResource(it.titleRes) },
                icon = R.drawable.ic_sym_skip_next_fill,
                enabled = mediaButtonsEnabled,
              )

              KeyCodesPreference(
                codes = listOf(
                  stringResource(R.string.pref_gesture_media_previous) to CustomKeyCodes.MediaPrevious.keyCode,
                  stringResource(R.string.pref_gesture_media_play) to CustomKeyCodes.MediaPlay.keyCode,
                  stringResource(R.string.pref_gesture_media_next) to CustomKeyCodes.MediaNext.keyCode,
                ),
              )
            }
          }
        }
      }
    }

    if (showCustomSeekDialog) {
      AlertDialog(
        onDismissRequest = { showCustomSeekDialog = false },
        title = { Text(text = stringResource(id = R.string.pref_gesture_seek_by_title)) },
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

private val SeekDurations = listOf(3, 5, 10, 15, 20, 25, 30)

/** Stands for "Custom" in the seek menu. */
private const val CustomSeekDuration = -1

private val SeekAreaWidths = listOf(20, 25, 30, 35, 40, 45)

/** Where a brightness or volume swipe works: its half of the screen, or anywhere if the other is off. */
private fun swipeAreaSummary(bothOn: Boolean, onLeft: Boolean): Int = when {
  !bothOn -> R.string.pref_player_gestures_swipe_anywhere
  onLeft -> R.string.pref_player_gestures_swipe_left_half
  else -> R.string.pref_player_gestures_swipe_right_half
}

/** Seek skips a fixed time to one side, which has no meaning in the center. */
private val CenterGestures =
  listOf(SingleActionGesture.None, SingleActionGesture.PlayPause, SingleActionGesture.Custom)

/** Narrowest the center zone is drawn, in percent, so its text stays readable. */
private const val MinCenterZone = 26

private val TapZoneHeight = 132.dp

/** The screen split into its three double-tap areas, each a menu for what it does. */
@Composable
private fun TapZones(
  seekAreaWidth: Int,
  seekDuration: Int,
  left: SingleActionGesture,
  center: SingleActionGesture,
  right: SingleActionGesture,
  singleTapCenter: Boolean,
  onLeftChange: (SingleActionGesture) -> Unit,
  onCenterChange: (SingleActionGesture) -> Unit,
  onRightChange: (SingleActionGesture) -> Unit,
) {
  val centerWeight by animateFloatAsState(
    targetValue = (100 - 2 * seekAreaWidth).coerceAtLeast(MinCenterZone).toFloat(),
    animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
    label = "tap_zone_width",
  )
  val sideWeight = (100f - centerWeight) / 2

  Column(
    modifier = Modifier.padding(MaterialTheme.spacing.small),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
  ) {
    // The zones match the player, where left stays left in right-to-left languages too.
    val layoutDirection = LocalLayoutDirection.current
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
      Row(
        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min).clip(MaterialTheme.shapes.medium),
        horizontalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
      ) {
        CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
          TapZone(
            name = stringResource(R.string.pref_gesture_side_left),
            gesture = left,
            seekDuration = seekDuration,
            seekIcon = R.drawable.ic_sym_fast_rewind_fill,
            options = SingleActionGesture.entries,
            onChange = onLeftChange,
            modifier = Modifier.weight(sideWeight),
          )
          TapZone(
            name = stringResource(
              if (singleTapCenter) R.string.pref_gesture_side_center_single else R.string.pref_gesture_side_center,
            ),
            gesture = center,
            seekDuration = seekDuration,
            seekIcon = R.drawable.ic_sym_fast_forward_fill,
            options = CenterGestures,
            onChange = onCenterChange,
            modifier = Modifier.weight(centerWeight),
          )
          TapZone(
            name = stringResource(R.string.pref_gesture_side_right),
            gesture = right,
            seekDuration = seekDuration,
            seekIcon = R.drawable.ic_sym_fast_forward_fill,
            options = SingleActionGesture.entries,
            onChange = onRightChange,
            modifier = Modifier.weight(sideWeight),
          )
        }
      }
    }
    Text(
      text = stringResource(R.string.pref_gesture_zones_hint),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
    )
  }
}

@Composable
private fun TapZone(
  name: String,
  gesture: SingleActionGesture,
  seekDuration: Int,
  @DrawableRes seekIcon: Int,
  options: List<SingleActionGesture>,
  onChange: (SingleActionGesture) -> Unit,
  modifier: Modifier = Modifier,
) {
  var expanded by remember { mutableStateOf(false) }
  Box(modifier) {
    Surface(
      onClick = { expanded = true },
      color = MaterialTheme.colorScheme.surfaceContainerHighest,
      modifier = Modifier
        .fillMaxWidth()
        .fillMaxHeight()
        .heightIn(min = TapZoneHeight)
        .semantics { role = Role.DropdownList },
    ) {
      Column(
        modifier = Modifier.padding(MaterialTheme.spacing.extraSmall),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall, Alignment.CenterVertically),
      ) {
        Icon(
          imageVector = ImageVector.vectorResource(
            when (gesture) {
              SingleActionGesture.None -> R.drawable.ic_sym_block
              SingleActionGesture.Seek -> seekIcon
              SingleActionGesture.PlayPause -> R.drawable.ic_sym_play_arrow_fill
              SingleActionGesture.Custom -> R.drawable.ic_sym_code_fill
            },
          ),
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(IconSize.large),
        )
        Text(
          text = name,
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
        )
        Text(
          text = if (gesture == SingleActionGesture.Seek) {
            stringResource(R.string.pref_gesture_seek_seconds, seekDuration)
          } else {
            stringResource(gesture.titleRes)
          },
          style = MaterialTheme.typography.titleSmall,
          textAlign = TextAlign.Center,
        )
      }
    }
    PreferenceMenu(
      expanded = expanded,
      onDismiss = { expanded = false },
      values = options,
      selected = gesture,
      onSelect = onChange,
      label = { stringResource(it.titleRes) },
    )
  }
}
