package app.marlboroadvance.mpvex.ui.preferences

import app.marlboroadvance.mpvex.ui.theme.spacing
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.NorthEast
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.outlined.SouthEast
import androidx.compose.material.icons.outlined.SouthWest
import androidx.compose.material.icons.outlined.VerticalAlignBottom
import androidx.compose.material.icons.outlined.VerticalAlignTop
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.preferences.AppearancePreferences
import app.marlboroadvance.mpvex.preferences.ControlsPosition
import app.marlboroadvance.mpvex.preferences.PlayerButton
import app.marlboroadvance.mpvex.preferences.PlayerPreferences
import app.marlboroadvance.mpvex.preferences.SeekbarStyle
import app.marlboroadvance.mpvex.preferences.preference.collectAsState
import app.marlboroadvance.mpvex.presentation.Screen
import app.marlboroadvance.mpvex.ui.utils.LocalBackStack
import app.marlboroadvance.mpvex.ui.utils.readableContentWidth
import kotlinx.serialization.Serializable
import me.zhanghai.compose.preference.ProvidePreferenceLocals
import app.marlboroadvance.mpvex.ui.preferences.components.SwitchPreference
import app.marlboroadvance.mpvex.ui.preferences.components.PlayerButtonChip
import app.marlboroadvance.mpvex.ui.preferences.components.PreferenceChoice
import app.marlboroadvance.mpvex.ui.preferences.components.PreferenceSlider
import app.marlboroadvance.mpvex.ui.player.controls.components.SeekbarStylePreview
import org.koin.compose.koinInject

/** Number of placed buttons a region row shows as chips before the rest collapse into "+N". */
private const val MaxRegionChips = 4

/** Enlarges the seekbar style preview so the styles are easy to tell apart. */
private const val SeekbarPreviewScale = 1.5f

@Serializable
object PlayerControlsPreferencesScreen : Screen {
  @OptIn(ExperimentalMaterial3Api::class)
  @Composable
  override fun Content() {
    val backstack = LocalBackStack.current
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

    var showResetDialog by remember { mutableStateOf(false) }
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
          ) {
            Text(stringResource(R.string.generic_reset))
          }
        },
        dismissButton = {
          TextButton(onClick = { showResetDialog = false }) {
            Text(stringResource(R.string.generic_cancel))
          }
        },
        shape = MaterialTheme.shapes.extraLarge,
      )
    }

    PreferenceScreenScaffold(
      title = { Text(text = stringResource(R.string.pref_layout_title)) },
      onBack = backstack::removeLastOrNull,
      actions = {
        IconButton(onClick = { showResetDialog = true }) {
          Icon(
            Icons.Outlined.Restore,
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
          item {
            PreferenceSection(title = stringResource(R.string.pref_section_landscape_controls)) {

              PreferenceCard {
                LayoutRegionPreference(
                  title = stringResource(R.string.pref_layout_top_right_controls),
                  icon = Icons.Outlined.NorthEast,
                  buttons = topRightButtons,
                  onClick = { backstack.add(ControlLayoutEditorScreen(ControlRegion.TOP_RIGHT)) },
                )
                LayoutRegionPreference(
                  title = stringResource(R.string.pref_layout_bottom_right_controls),
                  icon = Icons.Outlined.SouthEast,
                  buttons = bottomRightButtons,
                  onClick = { backstack.add(ControlLayoutEditorScreen(ControlRegion.BOTTOM_RIGHT)) },
                )
                LayoutRegionPreference(
                  title = stringResource(R.string.pref_layout_bottom_left_controls),
                  icon = Icons.Outlined.SouthWest,
                  buttons = bottomLeftButtons,
                  onClick = { backstack.add(ControlLayoutEditorScreen(ControlRegion.BOTTOM_LEFT)) },
                )
              }
            }
          }

          item {
            PreferenceSection(title = stringResource(R.string.pref_section_portrait_controls)) {

              PreferenceCard {
                LayoutRegionPreference(
                  title = stringResource(R.string.pref_layout_portrait_bottom_controls),
                  icon = Icons.Outlined.Smartphone,
                  buttons = portraitBottomButtons,
                  onClick = { backstack.add(ControlLayoutEditorScreen(ControlRegion.PORTRAIT_BOTTOM)) },
                )
              }
            }
          }

          item {
            PreferenceSection(title = stringResource(R.string.pref_section_seekbar_style)) {

              val seekbarStyle by appearancePrefs.seekbarStyle.collectAsState()
              val showSeekbarChapters by appearancePrefs.showSeekbarChapters.collectAsState()
              val controlsPosition by appearancePrefs.controlsPosition.collectAsState()
              val aboveText = stringResource(R.string.pref_controls_position_above)
              val belowText = stringResource(R.string.pref_controls_position_below)

              // The style picker with its live preview is one card; the remaining seekbar options
              // form a second card right below it.
              Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller)) {
              PreferenceCard {
                // The three styles as connected buttons, with a live preview of the selected
                // one on a tonal surface. The preview crossfades on style change and drops its
                // chapter gaps when "show chapters" is off.
                PreferenceChoice(
                  options = SeekbarStyle.entries.toList(),
                  selected = seekbarStyle,
                  onSelect = { appearancePrefs.seekbarStyle.set(it) },
                  label = { seekbarStyleLabel(it) },
                  footer = {
                    Crossfade(
                      targetState = seekbarStyle,
                      modifier = Modifier.fillMaxWidth(),
                      label = "seekbar_style_preview",
                    ) { style ->
                      Box(
                        modifier = Modifier.fillMaxWidth().padding(vertical = MaterialTheme.spacing.small),
                        contentAlignment = Alignment.Center,
                      ) {
                        SeekbarStylePreview(
                          style = style,
                          showChapters = showSeekbarChapters,
                          modifier = Modifier.scale(SeekbarPreviewScale),
                        )
                      }
                    }
                  },
                )
              }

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
                PreferenceChoice(
                  options = ControlsPosition.entries.toList(),
                  selected = controlsPosition,
                  onSelect = { appearancePrefs.controlsPosition.set(it) },
                  label = { if (it == ControlsPosition.Below) belowText else aboveText },
                  icon = {
                    if (it == ControlsPosition.Below) Icons.Outlined.VerticalAlignBottom else Icons.Outlined.VerticalAlignTop
                  },
                  title = { Text(text = stringResource(R.string.pref_controls_position_title)) },
                )
              }
              }
            }
          }

          item {
            PreferenceSection(title = stringResource(R.string.pref_appearance_title)) {

              val hidePlayerButtonsBackground by appearancePrefs.hidePlayerButtonsBackground.collectAsState()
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
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                  },
                  valueLabel = { stringResource(R.string.value_percent, it) },
                )
              }
            }
          }

          item {
            PreferenceSection(title = stringResource(R.string.pref_section_behavior)) {

              val playerTimeToDisappear by playerPrefs.playerTimeToDisappear.collectAsState()
              val predefinedTimeValues = listOf(500, 1000, 1500, 2000, 2500, 3000, 3500, 4000, 4500, 5000)
              val isCustomTimeValue = !predefinedTimeValues.contains(playerTimeToDisappear)

              var showCustomTimeDialog by remember { mutableStateOf(false) }
              var customTimeValue by remember { mutableStateOf("") }

              PreferenceCard {
                val showFileExtension by playerPrefs.showFileExtension.collectAsState()
                SwitchPreference(
                  value = showFileExtension,
                  onValueChange = playerPrefs.showFileExtension::set,
                  title = { Text(stringResource(R.string.pref_player_show_file_extension_title)) },
                  summary = { Text(stringResource(R.string.pref_player_show_file_extension_summary)) },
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
                    ) {
                      Icon(
                        imageVector = Icons.Outlined.Edit,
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
                    ) {
                      Text(stringResource(R.string.generic_ok))
                    }
                  },
                  dismissButton = {
                    TextButton(onClick = { showCustomTimeDialog = false }) {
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

  /** One tappable row per control region: icon, name, the buttons placed there, and a chevron. */
  @OptIn(ExperimentalLayoutApi::class)
  @Composable
  private fun LayoutRegionPreference(
    title: String,
    icon: ImageVector,
    buttons: List<PlayerButton>,
    onClick: () -> Unit,
  ) {
    Preference(
      title = { Text(text = title) },
      icon = { PreferenceIcon(imageVector = icon) },
      summary = {
        if (buttons.isEmpty()) {
          Text(text = stringResource(R.string.pref_layout_region_empty))
        } else {
          Column {
            Text(text = pluralStringResource(R.plurals.pref_layout_button_count, buttons.size, buttons.size))
            // The first few placed buttons sit directly on the card, with no tile behind them;
            // the rest are summed up in a "+N" pill.
            FlowRow(
              modifier = Modifier.fillMaxWidth().padding(top = MaterialTheme.spacing.smaller),
              horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
              verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller, Alignment.CenterVertically),
            ) {
              buttons.take(MaxRegionChips).forEach { button ->
                PlayerButtonChip(
                  button = button,
                  enabled = true,
                  onClick = null,
                  badgeIcon = null,
                  badgeColor = null,
                  compact = true,
                )
              }
              if (buttons.size > MaxRegionChips) {
                Surface(
                  shape = CircleShape,
                  color = MaterialTheme.colorScheme.surfaceContainerHighest,
                ) {
                  Text(
                    text = "+${buttons.size - MaxRegionChips}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = MaterialTheme.spacing.small, vertical = MaterialTheme.spacing.smaller),
                  )
                }
              }
            }
          }
        }
      },
      trailingContent = {
        Icon(
          imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      },
      onClick = onClick,
    )
  }

  @Composable
  private fun seekbarStyleLabel(style: SeekbarStyle): String = stringResource(
    when (style) {
      SeekbarStyle.Standard -> R.string.seekbar_style_standard
      SeekbarStyle.Thick -> R.string.seekbar_style_thick
      SeekbarStyle.Expressive -> R.string.seekbar_style_expressive
    },
  )
}
