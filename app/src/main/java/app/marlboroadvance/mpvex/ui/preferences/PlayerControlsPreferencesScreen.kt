package app.marlboroadvance.mpvex.ui.preferences

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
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
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.preferences.AppearancePreferences
import app.marlboroadvance.mpvex.preferences.ControlsPosition
import app.marlboroadvance.mpvex.preferences.PlayerButton
import app.marlboroadvance.mpvex.preferences.PlayerPreferences
import app.marlboroadvance.mpvex.preferences.SeekbarStyle
import app.marlboroadvance.mpvex.preferences.TimerColor
import app.marlboroadvance.mpvex.preferences.getPlayerButtonLabel
import app.marlboroadvance.mpvex.preferences.icon
import app.marlboroadvance.mpvex.preferences.preference.collectAsState
import app.marlboroadvance.mpvex.presentation.Screen
import app.marlboroadvance.mpvex.ui.player.controls.components.SeekbarStylePreview
import app.marlboroadvance.mpvex.ui.player.controls.playerTransportShape
import app.marlboroadvance.mpvex.ui.player.controls.rememberPlayerPlayShape
import app.marlboroadvance.mpvex.ui.preferences.components.ChoiceButtons
import app.marlboroadvance.mpvex.ui.preferences.components.PlayerButtonIcon
import app.marlboroadvance.mpvex.ui.preferences.components.PlayerLayoutPreview
import app.marlboroadvance.mpvex.ui.preferences.components.PlayerPreviewStyle
import app.marlboroadvance.mpvex.ui.preferences.components.PreferenceChoice
import app.marlboroadvance.mpvex.ui.preferences.components.PreferenceSlider
import app.marlboroadvance.mpvex.ui.preferences.components.SwitchPreference
import app.marlboroadvance.mpvex.ui.theme.ComponentSize
import app.marlboroadvance.mpvex.ui.theme.IconSize
import app.marlboroadvance.mpvex.ui.theme.LocalAmoledMode
import app.marlboroadvance.mpvex.ui.theme.LocalPlayerControlShape
import app.marlboroadvance.mpvex.ui.theme.PlayerControlShape
import app.marlboroadvance.mpvex.ui.theme.spacing
import app.marlboroadvance.mpvex.ui.utils.readableContentWidth
import app.marlboroadvance.mpvex.ui.utils.rememberNavigator
import kotlinx.serialization.Serializable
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

    val regions = remember(topRState, bottomRState, bottomLState, portraitBottomState) {
      mapOf(
        ControlRegion.TOP_RIGHT to topRState,
        ControlRegion.BOTTOM_RIGHT to bottomRState,
        ControlRegion.BOTTOM_LEFT to bottomLState,
        ControlRegion.PORTRAIT_BOTTOM to portraitBottomState,
      ).mapValues { (_, stored) -> appearancePrefs.parseButtons(stored, mutableSetOf()) }
    }
    val openEditor: (ControlRegion) -> Unit = { navigator.navigate(ControlLayoutEditorScreen(it)) }

    // Read here because the preview shows them all.
    val seekbarStyle by appearancePrefs.seekbarStyle.collectAsState()
    val showSeekbarChapters by appearancePrefs.showSeekbarChapters.collectAsState()
    val timerColor by appearancePrefs.seekbarTimerColor.collectAsState()
    val controlsPosition by appearancePrefs.controlsPosition.collectAsState()
    val controlShape by appearancePrefs.playerControlShape.collectAsState()
    val hideButtonBackground by appearancePrefs.hidePlayerButtonsBackground.collectAsState()
    val dimming by appearancePrefs.playerControlsScrimStrength.collectAsState()
    val showFileExtension by playerPrefs.showFileExtension.collectAsState()
    val showClockBattery by playerPrefs.showClockBattery.collectAsState()
    val playerTimeToDisappear by playerPrefs.playerTimeToDisappear.collectAsState()

    var showPortrait by rememberSaveable { mutableStateOf(false) }
    var showCustomTimeDialog by rememberSaveable { mutableStateOf(false) }
    var customTimeValue by rememberSaveable { mutableStateOf("") }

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
            ImageVector.vectorResource(R.drawable.ic_sym_restart_alt_fill),
            contentDescription = stringResource(R.string.pref_layout_reset_default),
          )
        }
      },
    ) { padding ->
      LazyColumn(
        modifier = Modifier.fillMaxSize().readableContentWidth(),
        contentPadding = preferenceListContentPadding(padding),
      ) {
        item(contentType = "layout") {
          Column {
            ChoiceButtons(
              options = listOf(false, true),
              selected = showPortrait,
              onSelect = { showPortrait = it },
              label = {
                stringResource(if (it) R.string.pref_player_orientation_portrait else R.string.pref_player_orientation_landscape)
              },
              modifier = Modifier.padding(horizontal = MaterialTheme.spacing.small),
            )
            PlayerLayoutPreview(
              isPortrait = showPortrait,
              buttons = regions,
              style = PlayerPreviewStyle(
                seekbar = seekbarStyle,
                showChapters = showSeekbarChapters,
                timerColor = timerColor,
                controlShape = controlShape,
                hideButtonBackground = hideButtonBackground,
                dimming = dimming,
                controlsPosition = controlsPosition,
                showFileExtension = showFileExtension,
                showClockBattery = showClockBattery,
              ),
              onRegionClick = openEditor,
              modifier = Modifier
                .padding(horizontal = MaterialTheme.spacing.small)
                .padding(top = MaterialTheme.spacing.small),
            )
            Text(
              text = stringResource(R.string.pref_layout_preview_hint),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(horizontal = PreferenceHeaderStartInset, vertical = MaterialTheme.spacing.smaller),
            )
            PreferenceCard {
              val shownRegions = if (showPortrait) {
                listOf(ControlRegion.PORTRAIT_BOTTOM)
              } else {
                listOf(ControlRegion.TOP_RIGHT, ControlRegion.BOTTOM_LEFT, ControlRegion.BOTTOM_RIGHT)
              }
              shownRegions.forEach { region ->
                RegionPreference(region, regions.getValue(region)) { openEditor(region) }
              }
              if (!showPortrait) {
                PreferenceChoice(
                  title = stringResource(R.string.pref_controls_position_title),
                  options = listOf(ControlsPosition.Above, ControlsPosition.Below),
                  selected = controlsPosition,
                  onSelect = { appearancePrefs.controlsPosition.set(it) },
                  label = {
                    stringResource(
                      if (it == ControlsPosition.Below) R.string.pref_controls_position_below else R.string.pref_controls_position_above,
                    )
                  },
                  optionIcon = {
                    if (it == ControlsPosition.Below) {
                      R.drawable.ic_sym_vertical_align_bottom_fill
                    } else {
                      R.drawable.ic_sym_vertical_align_top_fill
                    }
                  },
                )
              }
            }
          }
        }

        item(contentType = "section") {
          PreferenceSection(title = stringResource(R.string.pref_section_seekbar_style)) {
            Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller)) {
              SeekbarStyleCards(
                selected = seekbarStyle,
                showChapters = showSeekbarChapters,
                onSelect = { appearancePrefs.seekbarStyle.set(it) },
              )
              PreferenceCard {
                SwitchPreference(
                  title = stringResource(R.string.pref_seekbar_show_chapters_title),
                  value = showSeekbarChapters,
                  onValueChange = { appearancePrefs.showSeekbarChapters.set(it) },
                  icon = R.drawable.ic_sym_toc,
                  summary = stringResource(R.string.pref_seekbar_show_chapters_summary),
                )

                PreferenceChoice(
                  title = stringResource(R.string.pref_seekbar_timer_color_title),
                  icon = R.drawable.ic_sym_timer_fill,
                  options = TimerColor.entries,
                  selected = timerColor,
                  onSelect = { appearancePrefs.seekbarTimerColor.set(it) },
                  label = {
                    stringResource(
                      if (it == TimerColor.Primary) R.string.pref_seekbar_timer_color_primary else R.string.pref_seekbar_timer_color_white,
                    )
                  },
                )
              }
            }
          }
        }

        item(contentType = "section") {
          PreferenceSection(title = stringResource(R.string.pref_section_buttons)) {
            Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller)) {
              ControlShapeCards(
                selected = controlShape,
                onSelect = { appearancePrefs.playerControlShape.set(it) },
              )
              PreferenceCard {
                SwitchPreference(
                  title = stringResource(R.string.pref_appearance_hide_player_buttons_background_title),
                  value = hideButtonBackground,
                  onValueChange = { appearancePrefs.hidePlayerButtonsBackground.set(it) },
                  icon = R.drawable.ic_sym_visibility_off_fill,
                  summary = if (hideButtonBackground) stringResource(R.string.pref_button_shape_hidden_note) else null,
                )

                PreferenceSlider(
                  title = stringResource(R.string.pref_appearance_player_scrim_strength_title),
                  value = dimming,
                  onValueChangeFinished = { appearancePrefs.playerControlsScrimStrength.set(it) },
                  min = 0,
                  max = 100,
                  step = 10,
                  valueLabel = { stringResource(R.string.value_percent, it) },
                  icon = R.drawable.ic_sym_brightness_low_fill,
                  summary = stringResource(R.string.pref_appearance_player_scrim_strength_summary),
                )

                PreferenceSlider(
                  title = stringResource(R.string.pref_player_hide_controls_after),
                  value = playerTimeToDisappear,
                  onValueChangeFinished = { playerPrefs.playerTimeToDisappear.set(it) },
                  min = 500,
                  max = 5000,
                  step = 500,
                  valueLabel = { stringResource(R.string.value_seconds_text, secondsText(it)) },
                  icon = R.drawable.ic_sym_schedule_fill,
                  trailing = {
                    FilledTonalIconButton(
                      onClick = {
                        customTimeValue = playerTimeToDisappear.toString()
                        showCustomTimeDialog = true
                      },
                      shapes = IconButtonDefaults.shapes(),
                      modifier = Modifier.size(ComponentSize.badge),
                    ) {
                      Icon(
                        imageVector = ImageVector.vectorResource(R.drawable.ic_sym_edit_fill),
                        contentDescription = stringResource(R.string.pref_exact_value),
                        modifier = Modifier.size(IconSize.small),
                      )
                    }
                  },
                )
              }
            }
          }
        }

        item(contentType = "section") {
          PreferenceSection(title = stringResource(R.string.pref_section_shown_in_player)) {
            PreferenceCard {
              SwitchPreference(
                title = stringResource(R.string.pref_player_show_file_extension_title),
                value = showFileExtension,
                onValueChange = { playerPrefs.showFileExtension.set(it) },
                icon = R.drawable.ic_sym_draft_fill,
                summary = stringResource(R.string.pref_player_show_file_extension_summary),
              )

              SwitchPreference(
                title = stringResource(R.string.pref_player_show_clock_battery_title),
                value = showClockBattery,
                onValueChange = { playerPrefs.showClockBattery.set(it) },
                icon = R.drawable.ic_sym_battery_full_fill,
                summary = stringResource(R.string.pref_player_show_clock_battery_summary),
              )

              val onlineSkipTimes by playerPrefs.onlineSkipTimes.collectAsState()
              SwitchPreference(
                title = stringResource(R.string.pref_player_online_skip_times_title),
                value = onlineSkipTimes,
                onValueChange = { playerPrefs.onlineSkipTimes.set(it) },
                icon = R.drawable.ic_sym_fast_forward,
                summary = stringResource(R.string.pref_player_online_skip_times_summary),
              )
            }
          }
        }
      }
    }

    if (showCustomTimeDialog) {
      AlertDialog(
        onDismissRequest = { showCustomTimeDialog = false },
        title = { Text(text = stringResource(R.string.pref_player_hide_controls_after)) },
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

  /** One button region: its name, the icons in it, how many, and a way into its editor. */
  @OptIn(ExperimentalLayoutApi::class)
  @Composable
  private fun RegionPreference(region: ControlRegion, buttons: List<PlayerButton>, onClick: () -> Unit) {
    Preference(
      title = { Text(text = stringResource(region.title)) },
      summary = {
        if (buttons.isEmpty()) {
          Text(text = stringResource(R.string.pref_layout_region_empty))
        } else {
          FlowRow(
            modifier = Modifier.padding(top = MaterialTheme.spacing.extraSmall),
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium),
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
          ) {
            buttons.forEach { button ->
              PlayerButtonIcon(button, size = IconSize.small, contentDescription = getPlayerButtonLabel(button))
            }
          }
        }
      },
      trailingContent = {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall),
        ) {
          Text(
            text = buttons.size.toString(),
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.clearAndSetSemantics { },
          )
          PreferenceRowIcon(PreferenceTrailing.Page.icon)
        }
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
        .padding(horizontal = MaterialTheme.spacing.small)
        .selectableGroup(),
      horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
    ) {
      SeekbarStyle.entries.forEach { style ->
        val checked = style == selected
        Surface(
          selected = checked,
          onClick = { onSelect(style) },
          shape = MaterialTheme.shapes.largeIncreased,
          color = if (checked) MaterialTheme.colorScheme.secondaryContainer else preferenceCardColor(),
          contentColor = if (checked) {
            MaterialTheme.colorScheme.onSecondaryContainer
          } else {
            MaterialTheme.colorScheme.onSurface
          },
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
    onSelect: (PlayerControlShape) -> Unit,
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = MaterialTheme.spacing.small)
        .selectableGroup(),
      horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
    ) {
      PlayerControlShape.entries.forEach { shape ->
        val checked = shape == selected
        var isPlaying by remember { mutableStateOf(false) }
        Surface(
          selected = checked,
          onClick = { if (checked) isPlaying = !isPlaying else onSelect(shape) },
          shape = MaterialTheme.shapes.largeIncreased,
          color = if (checked) MaterialTheme.colorScheme.secondaryContainer else preferenceCardColor(),
          contentColor = if (checked) {
            MaterialTheme.colorScheme.onSecondaryContainer
          } else {
            MaterialTheme.colorScheme.onSurface
          },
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
              text = stringResource(shape.titleRes),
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

/** "4" or "3.5" for a time in milliseconds. */
private fun secondsText(milliseconds: Int): String =
  java.math.BigDecimal(milliseconds).movePointLeft(3).stripTrailingZeros().toPlainString()
