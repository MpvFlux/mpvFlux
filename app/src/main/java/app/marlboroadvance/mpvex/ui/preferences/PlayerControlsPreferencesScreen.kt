package app.marlboroadvance.mpvex.ui.preferences

import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import app.marlboroadvance.mpvex.ui.theme.Stroke
import app.marlboroadvance.mpvex.ui.theme.spacing
import app.marlboroadvance.mpvex.ui.theme.IconSize
import app.marlboroadvance.mpvex.ui.theme.PlayerControlShape
import app.marlboroadvance.mpvex.ui.theme.LocalAmoledMode
import app.marlboroadvance.mpvex.ui.theme.LocalPlayerControlShape
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.Shape
import app.marlboroadvance.mpvex.ui.player.controls.rememberPlayerPlayShape
import app.marlboroadvance.mpvex.ui.player.controls.playerTransportShape
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.preferences.AppearancePreferences
import app.marlboroadvance.mpvex.preferences.ControlsPosition
import app.marlboroadvance.mpvex.preferences.PlayerButton
import app.marlboroadvance.mpvex.preferences.PlayerPreferences
import app.marlboroadvance.mpvex.preferences.SeekbarStyle
import app.marlboroadvance.mpvex.preferences.TimerColor
import app.marlboroadvance.mpvex.preferences.preference.collectAsState
import app.marlboroadvance.mpvex.presentation.Screen
import app.marlboroadvance.mpvex.ui.utils.rememberNavigator
import app.marlboroadvance.mpvex.ui.utils.readableContentWidth
import kotlinx.serialization.Serializable
import me.zhanghai.compose.preference.ProvidePreferenceLocals
import app.marlboroadvance.mpvex.ui.preferences.components.SwitchPreference
import app.marlboroadvance.mpvex.ui.preferences.components.PlayerButtonChip
import app.marlboroadvance.mpvex.ui.preferences.components.PreferenceChoice
import app.marlboroadvance.mpvex.ui.preferences.components.PreferenceSlider
import app.marlboroadvance.mpvex.ui.player.controls.components.SeekbarStylePreview
import org.koin.compose.koinInject

@Serializable
data object PlayerControlsPreferencesScreen : Screen {
  @OptIn(ExperimentalMaterial3Api::class)
  @Composable
  override fun Content() {
    val navigator = rememberNavigator()
    val appearancePrefs = koinInject<AppearancePreferences>()
    val playerPrefs = koinInject<PlayerPreferences>()

    val topRState by appearancePrefs.topRightControls.collectAsState()
    val bottomRState by appearancePrefs.bottomRightControls.collectAsState()
    val bottomLState by appearancePrefs.bottomLeftControls.collectAsState()
    val portraitBottomState by appearancePrefs.portraitBottomControls.collectAsState()

    val topRightButtons = remember(topRState) { appearancePrefs.parseButtons(topRState, mutableSetOf()) }
    val bottomRightButtons = remember(bottomRState) { appearancePrefs.parseButtons(bottomRState, mutableSetOf()) }
    val bottomLeftButtons = remember(bottomLState) { appearancePrefs.parseButtons(bottomLState, mutableSetOf()) }
    val portraitBottomButtons = remember(portraitBottomState) { appearancePrefs.parseButtons(portraitBottomState, mutableSetOf()) }

    var showResetDialog by rememberSaveable { mutableStateOf(false) }
    if (showResetDialog) {
      AlertDialog(
        onDismissRequest = { showResetDialog = false },
        title = { Text(text = stringResource(R.string.pref_layout_reset_title)) },
        text = { Text(text = stringResource(R.string.pref_layout_reset_summary)) },
        confirmButton = {
          TextButton(
            onClick = {
              appearancePrefs.topRightControls.delete()
              appearancePrefs.bottomRightControls.delete()
              appearancePrefs.bottomLeftControls.delete()
              appearancePrefs.portraitBottomControls.delete()
              showResetDialog = false
            },
            shapes = ButtonDefaults.shapes(),
          ) {
            Text(stringResource(R.string.generic_reset))
          }
        },
        dismissButton = {
          TextButton(onClick = { showResetDialog = false }, shapes = ButtonDefaults.shapes()) {
            Text(stringResource(R.string.generic_cancel))
          }
        },
        shape = MaterialTheme.shapes.extraLarge,
      )
    }

    PreferenceScreenScaffold(
      title = { Text(text = stringResource(R.string.pref_layout_title)) },
      onBack = navigator::goBack,
      actions = {
        IconButton(onClick = { showResetDialog = true }, shapes = IconButtonDefaults.shapes()) {
          Icon(
            ImageVector.vectorResource(R.drawable.ic_sym_history),
            contentDescription = stringResource(R.string.pref_layout_reset_default),
          )
        }
      },
    ) { padding ->
      ProvidePreferenceLocals {
        LazyColumn(
          modifier = Modifier.fillMaxSize().readableContentWidth(),
          contentPadding = preferenceListContentPadding(padding)
        ) {
          item(contentType = "section") {
            var showPortrait by rememberSaveable { mutableStateOf(false) }
            val landscapeText = stringResource(R.string.pref_player_orientation_landscape)
            val portraitText = stringResource(R.string.pref_player_orientation_portrait)

            PreferenceSection(
              title = stringResource(
                if (showPortrait) R.string.pref_section_portrait_controls else R.string.pref_section_landscape_controls,
              ),
              startInset = PreferenceHeaderStartInsetNoIcon,
            ) {
              PreferenceCard {
                PreferenceChoice(
                  options = listOf(false, true),
                  selected = showPortrait,
                  onSelect = { showPortrait = it },
                  label = { if (it) portraitText else landscapeText },
                )
                if (showPortrait) {
                  RegionPreference(R.string.pref_layout_portrait_bottom_controls, portraitBottomButtons) {
                    navigator.navigate(ControlLayoutEditorScreen(ControlRegion.PORTRAIT_BOTTOM))
                  }
                } else {
                  RegionPreference(R.string.pref_layout_top_right_controls, topRightButtons) {
                    navigator.navigate(ControlLayoutEditorScreen(ControlRegion.TOP_RIGHT))
                  }
                  RegionPreference(R.string.pref_layout_bottom_right_controls, bottomRightButtons) {
                    navigator.navigate(ControlLayoutEditorScreen(ControlRegion.BOTTOM_RIGHT))
                  }
                  RegionPreference(R.string.pref_layout_bottom_left_controls, bottomLeftButtons) {
                    navigator.navigate(ControlLayoutEditorScreen(ControlRegion.BOTTOM_LEFT))
                  }
                }
              }
            }
          }

          item(contentType = "section") {
            PreferenceSection(
              title = stringResource(R.string.pref_section_seekbar_style),
              startInset = PreferenceHeaderStartInsetNoIcon,
            ) {

              val seekbarStyle by appearancePrefs.seekbarStyle.collectAsState()
              val showSeekbarChapters by appearancePrefs.showSeekbarChapters.collectAsState()

              // The three styles side by side, then the remaining seekbar options in a card.
              Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller)) {
              SeekbarStyleCards(
                selected = seekbarStyle,
                showChapters = showSeekbarChapters,
                onSelect = { appearancePrefs.seekbarStyle.set(it) },
              )

              PreferenceCard {
                SwitchPreference(
                  value = showSeekbarChapters,
                  onValueChange = { appearancePrefs.showSeekbarChapters.set(it) },
                  title = {
                    Text(
                      text = stringResource(R.string.pref_seekbar_show_chapters_title),
                    )
                  },
                  summary = {
                    Text(
                      text = stringResource(R.string.pref_seekbar_show_chapters_summary),
                    )
                  },
                )
              }
              }
            }
          }

          item(contentType = "section") {
            PreferenceSection(
              title = stringResource(R.string.pref_section_timer_and_controls),
              startInset = PreferenceHeaderStartInsetNoIcon,
            ) {
              val controlsPosition by appearancePrefs.controlsPosition.collectAsState()
              val timerColor by appearancePrefs.seekbarTimerColor.collectAsState()
              val primaryText = stringResource(R.string.pref_seekbar_timer_color_primary)
              val whiteText = stringResource(R.string.pref_seekbar_timer_color_white)
              val aboveText = stringResource(R.string.pref_controls_position_above)
              val belowText = stringResource(R.string.pref_controls_position_below)

              PreferenceCard {
                PreferenceChoice(
                  options = TimerColor.entries.toList(),
                  selected = timerColor,
                  onSelect = { appearancePrefs.seekbarTimerColor.set(it) },
                  label = { if (it == TimerColor.Primary) primaryText else whiteText },
                  title = { PreferenceGroupTitle(stringResource(R.string.pref_seekbar_timer_color_title)) },
                )
                val belowIcon = ImageVector.vectorResource(R.drawable.ic_sym_vertical_align_bottom_fill)
                val aboveIcon = ImageVector.vectorResource(R.drawable.ic_sym_vertical_align_top_fill)
                PreferenceChoice(
                  options = ControlsPosition.entries.toList(),
                  selected = controlsPosition,
                  onSelect = { appearancePrefs.controlsPosition.set(it) },
                  label = { if (it == ControlsPosition.Below) belowText else aboveText },
                  icon = {
                    if (it == ControlsPosition.Below) belowIcon else aboveIcon
                  },
                  title = { PreferenceGroupTitle(stringResource(R.string.pref_controls_position_title)) },
                )
              }
            }
          }

          item(contentType = "section") {
            PreferenceSection(
              title = stringResource(R.string.pref_section_button_shape),
              startInset = PreferenceHeaderStartInsetNoIcon,
            ) {
              val controlShape by appearancePrefs.playerControlShape.collectAsState()
              val hideButtonBackground by appearancePrefs.hidePlayerButtonsBackground.collectAsState()
              val shapeLabels = PlayerControlShape.entries.associateWith { stringResource(it.titleRes) }

              Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller)) {
                ControlShapeCards(
                  selected = controlShape,
                  label = { shapeLabels.getValue(it) },
                  onSelect = { appearancePrefs.playerControlShape.set(it) },
                )
                if (hideButtonBackground) {
                  Text(
                    text = stringResource(R.string.pref_button_shape_hidden_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = MaterialTheme.spacing.medium),
                  )
                }
              }
            }
          }

          item(contentType = "section") {
            PreferenceSection(
              title = stringResource(R.string.pref_player_controls),
              startInset = PreferenceHeaderStartInsetNoIcon,
            ) {

              val hidePlayerButtonsBackground by appearancePrefs.hidePlayerButtonsBackground.collectAsState()
              val playerTimeToDisappear by playerPrefs.playerTimeToDisappear.collectAsState()
              val predefinedTimeValues = listOf(500, 1000, 1500, 2000, 2500, 3000, 3500, 4000, 4500, 5000)
              val isCustomTimeValue = !predefinedTimeValues.contains(playerTimeToDisappear)

              var showCustomTimeDialog by rememberSaveable { mutableStateOf(false) }
              var customTimeValue by rememberSaveable { mutableStateOf("") }

              PreferenceCard {
                SwitchPreference(
                  value = hidePlayerButtonsBackground,
                  onValueChange = { appearancePrefs.hidePlayerButtonsBackground.set(it) },
                  title = { Text(text = stringResource(id = R.string.pref_appearance_hide_player_buttons_background_title)) },
                  summary = { Text(text = stringResource(id = R.string.pref_appearance_hide_player_buttons_background_summary)) },
                )

                val scrimStrength by appearancePrefs.playerControlsScrimStrength.collectAsState()
                PreferenceSlider(
                  value = scrimStrength,
                  onValueChangeFinished = { appearancePrefs.playerControlsScrimStrength.set(it) },
                  min = 0,
                  max = 100,
                  step = 10,
                  title = {
                    Column {
                      Text(text = stringResource(R.string.pref_appearance_player_scrim_strength_title))
                      Text(
                        text = stringResource(R.string.pref_appearance_player_scrim_strength_summary),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                  },
                  valueLabel = { stringResource(R.string.value_percent, it) },
                )

                val showFileExtension by playerPrefs.showFileExtension.collectAsState()
                SwitchPreference(
                  value = showFileExtension,
                  onValueChange = playerPrefs.showFileExtension::set,
                  title = { Text(stringResource(R.string.pref_player_show_file_extension_title)) },
                  summary = { Text(stringResource(R.string.pref_player_show_file_extension_summary)) },
                )

                val showClockBattery by playerPrefs.showClockBattery.collectAsState()
                SwitchPreference(
                  value = showClockBattery,
                  onValueChange = playerPrefs.showClockBattery::set,
                  title = { Text(stringResource(R.string.pref_player_show_clock_battery_title)) },
                  summary = { Text(stringResource(R.string.pref_player_show_clock_battery_summary)) },
                )

                val onlineSkipTimes by playerPrefs.onlineSkipTimes.collectAsState()
                SwitchPreference(
                  value = onlineSkipTimes,
                  onValueChange = playerPrefs.onlineSkipTimes::set,
                  title = { Text(stringResource(R.string.pref_player_online_skip_times_title)) },
                  summary = { Text(stringResource(R.string.pref_player_online_skip_times_summary)) },
                )

                PreferenceSlider(
                  value = playerTimeToDisappear,
                  onValueChangeFinished = { playerPrefs.playerTimeToDisappear.set(it) },
                  min = 500,
                  max = 5000,
                  step = 500,
                  title = { Text(text = stringResource(R.string.pref_player_display_hide_player_control_time)) },
                  valueLabel = {
                    if (isCustomTimeValue && it == playerTimeToDisappear) {
                      stringResource(R.string.custom_ms_value, it)
                    } else {
                      stringResource(R.string.value_ms, it)
                    }
                  },
                  trailing = {
                    FilledTonalIconButton(
                      onClick = {
                        customTimeValue = playerTimeToDisappear.toString()
                        showCustomTimeDialog = true
                      },
                      shapes = IconButtonDefaults.shapes(),
                    ) {
                      Icon(
                        imageVector = ImageVector.vectorResource(R.drawable.ic_sym_edit_fill),
                        contentDescription = stringResource(R.string.pref_exact_value),
                      )
                    }
                  },
                )
              }

              if (showCustomTimeDialog) {
                AlertDialog(
                  onDismissRequest = { showCustomTimeDialog = false },
                  title = { Text(text = stringResource(R.string.pref_player_display_hide_player_control_time)) },
                  text = {
                    Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                      Text(text = stringResource(R.string.dialog_custom_hide_time), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(bottom = MaterialTheme.spacing.medium))
                      val customTimeInvalid = (customTimeValue.toIntOrNull() ?: 0) < 100
                      OutlinedTextField(
                        value = customTimeValue,
                        onValueChange = { customTimeValue = it },
                        label = { Text(stringResource(R.string.milliseconds)) },
                        isError = customTimeInvalid,
                        supportingText = if (customTimeInvalid) {
                          { Text(stringResource(R.string.pref_hide_time_error)) }
                        } else {
                          null
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium
                      )
                    }
                  },
                  confirmButton = {
                    TextButton(
                      enabled = (customTimeValue.toIntOrNull() ?: 0) >= 100,
                      onClick = {
                        val value = customTimeValue.toIntOrNull()
                        if (value != null && value >= 100) {
                          playerPrefs.playerTimeToDisappear.set(value)
                          showCustomTimeDialog = false
                        }
                      },
                      shapes = ButtonDefaults.shapes(),
                    ) {
                      Text(stringResource(R.string.generic_ok))
                    }
                  },
                  dismissButton = {
                    TextButton(onClick = { showCustomTimeDialog = false }, shapes = ButtonDefaults.shapes()) {
                      Text(stringResource(R.string.generic_cancel))
                    }
                  },
                  shape = MaterialTheme.shapes.extraLarge
                )
              }
            }
          }
        }
      }
    }
  }

  /** One button region: its name, every button placed in it, and a way into its editor. */
  @OptIn(ExperimentalLayoutApi::class)
  @Composable
  private fun RegionPreference(
    titleRes: Int,
    buttons: List<PlayerButton>,
    onClick: () -> Unit,
  ) {
    Preference(
      title = { Text(text = stringResource(titleRes)) },
      summary = {
        if (buttons.isEmpty()) {
          Text(text = stringResource(R.string.pref_layout_region_empty))
        } else {
          FlowRow(
            modifier = Modifier.fillMaxWidth().padding(top = MaterialTheme.spacing.smaller),
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
          ) {
            buttons.forEach { button ->
              PlayerButtonChip(button = button, enabled = true, compact = true)
            }
          }
        }
      },
      trailingContent = {
        Icon(
          imageVector = ImageVector.vectorResource(R.drawable.ic_sym_keyboard_arrow_right_fill),
          contentDescription = null,
        )
      },
      onClick = onClick,
    )
  }

  /** The seekbar styles as three side-by-side cards, each drawing its own seekbar. */
  @Composable
  private fun SeekbarStyleCards(
    selected: SeekbarStyle,
    showChapters: Boolean,
    onSelect: (SeekbarStyle) -> Unit,
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = MaterialTheme.spacing.medium)
        .selectableGroup(),
      horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
    ) {
      SeekbarStyle.entries.forEach { style ->
        val checked = style == selected
        Surface(
          selected = checked,
          onClick = { onSelect(style) },
          shape = MaterialTheme.shapes.large,
          color = if (checked) MaterialTheme.colorScheme.secondaryContainer else preferenceCardColor(),
          contentColor = if (checked) {
            MaterialTheme.colorScheme.onSecondaryContainer
          } else {
            MaterialTheme.colorScheme.onSurface
          },
          border = if (checked) BorderStroke(Stroke.thick, MaterialTheme.colorScheme.primary) else null,
          modifier = Modifier.weight(1f).semantics { role = Role.RadioButton },
        ) {
          Column(
            modifier = Modifier.padding(MaterialTheme.spacing.small),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
          ) {
            SeekbarStylePreview(style = style, showChapters = showChapters, modifier = Modifier.fillMaxWidth())
            Text(
              text = seekbarStyleLabel(style),
              style = MaterialTheme.typography.labelLarge,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    }
  }

  /**
   * The control shapes as three side-by-side cards, each drawing its own transport buttons.
   * Tapping the selected card again switches its Play button between paused and playing to show
   * how the shape changes.
   */
  @Composable
  private fun ControlShapeCards(
    selected: PlayerControlShape,
    label: (PlayerControlShape) -> String,
    onSelect: (PlayerControlShape) -> Unit,
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = MaterialTheme.spacing.medium)
        .selectableGroup(),
      horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
    ) {
      PlayerControlShape.entries.forEach { shape ->
        val checked = shape == selected
        var isPlaying by remember { mutableStateOf(false) }
        Surface(
          selected = checked,
          onClick = { if (checked) isPlaying = !isPlaying else onSelect(shape) },
          shape = MaterialTheme.shapes.large,
          color = if (checked) MaterialTheme.colorScheme.secondaryContainer else preferenceCardColor(),
          contentColor = if (checked) {
            MaterialTheme.colorScheme.onSecondaryContainer
          } else {
            MaterialTheme.colorScheme.onSurface
          },
          border = if (checked) BorderStroke(Stroke.thick, MaterialTheme.colorScheme.primary) else null,
          modifier = Modifier.weight(1f).semantics { role = Role.RadioButton },
        ) {
          Column(
            modifier = Modifier.padding(
              horizontal = MaterialTheme.spacing.smaller,
              vertical = MaterialTheme.spacing.small,
            ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
          ) {
            CompositionLocalProvider(LocalPlayerControlShape provides shape) {
              ControlShapePreview(isPlaying = isPlaying)
            }
            Text(
              text = label(shape),
              style = MaterialTheme.typography.labelLarge,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    }
  }

  /** A picture of Previous, Play and Next in the current control shape; not controls. */
  @Composable
  private fun ControlShapePreview(isPlaying: Boolean) {
    val transportShape = playerTransportShape()
    val playSize = MaterialTheme.spacing.larger
    val playShape = rememberPlayerPlayShape(isPlaying = isPlaying, size = playSize)

    Row(
      horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      TransportPreviewButton(R.drawable.ic_sym_skip_previous_fill, transportShape)
      Box(
        modifier = Modifier
          .size(playSize)
          .graphicsLayer {
            shape = playShape()
            clip = true
          }
          .background(MaterialTheme.colorScheme.primary),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = ImageVector.vectorResource(
            if (isPlaying) R.drawable.ic_sym_pause_fill else R.drawable.ic_sym_play_arrow_fill,
          ),
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onPrimary,
          modifier = Modifier.size(IconSize.small),
        )
      }
      TransportPreviewButton(R.drawable.ic_sym_skip_next_fill, transportShape)
    }
  }

  /** The Previous or Next button of a shape card. */
  @Composable
  private fun TransportPreviewButton(
    iconRes: Int,
    shape: Shape,
  ) {
    // Solid fill, so the shape stands out on the card; in AMOLED the lowest container is black.
    val fill = if (LocalAmoledMode.current) {
      MaterialTheme.colorScheme.surfaceContainerHighest
    } else {
      MaterialTheme.colorScheme.surfaceContainerLowest
    }
    Box(
      modifier = Modifier
        .size(IconSize.medium)
        .clip(shape)
        .background(fill),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = ImageVector.vectorResource(iconRes),
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.size(MaterialTheme.spacing.medium),
      )
    }
  }

  @Composable
  private fun seekbarStyleLabel(style: SeekbarStyle): String = stringResource(
    when (style) {
      SeekbarStyle.Slim -> R.string.seekbar_style_slim
      SeekbarStyle.Standard -> R.string.seekbar_style_standard
      SeekbarStyle.Thick -> R.string.seekbar_style_thick
    },
  )
}
