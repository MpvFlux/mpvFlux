package app.marlboroadvance.mpvex.ui.player.controls.components.panels

import app.marlboroadvance.mpvex.preferences.preference.collectAsState
import `is`.xyz.mpv.MPVLib
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.preferences.SubtitlesPreferences
import app.marlboroadvance.mpvex.preferences.preference.deleteAndGet
import app.marlboroadvance.mpvex.presentation.components.SheetGroup
import app.marlboroadvance.mpvex.presentation.components.SheetRow
import app.marlboroadvance.mpvex.presentation.components.SheetRowAction
import app.marlboroadvance.mpvex.ui.player.controls.components.panels.components.PanelSlider
import app.marlboroadvance.mpvex.ui.player.controls.components.sheets.toFixed
import org.koin.compose.koinInject

/** Rows in the group below. */
private const val MISC_ROWS = 4

@Composable
fun SubtitleMiscellaneousSettings(modifier: Modifier = Modifier) {
  val preferences = koinInject<SubtitlesPreferences>()
  val overrideAssSubs by preferences.overrideAssSubs.collectAsState()
  val scaleByWindow by preferences.scaleByWindow.collectAsState()
  val mpvScale by MPVLib.propFloat["sub-scale"].collectAsState()
  val mpvPosition by MPVLib.propInt["sub-pos"].collectAsState()
  val subScale = mpvScale ?: preferences.subScale.get()
  val subPosition = mpvPosition ?: preferences.subPos.get()

  SheetGroup(modifier = modifier) {
    PanelSlider(
      label = stringResource(R.string.player_sheets_sub_scale),
      value = subScale,
      valueText = subScale.toFixed(2).toString(),
      onChange = {
        preferences.subScale.set(it)
        MPVLib.setPropertyFloat("sub-scale", it)
      },
      max = 5f,
      icon = R.drawable.ic_sym_format_size_fill,
      index = 0,
      count = MISC_ROWS,
    )
    PanelSlider(
      label = stringResource(R.string.player_sheets_sub_position),
      value = subPosition,
      valueText = subPosition.toString(),
      onChange = {
        preferences.subPos.set(it)
        MPVLib.setPropertyInt("sub-pos", it)
      },
      max = 150,
      icon = R.drawable.ic_sym_align_vertical_center_fill,
      index = 1,
      count = MISC_ROWS,
    )
    SheetRow(
      title = stringResource(R.string.player_sheets_sub_override_ass),
      titleStyle = MaterialTheme.typography.bodyLarge,
      index = 2,
      count = MISC_ROWS,
      action = SheetRowAction.Toggle(overrideAssSubs) {
        preferences.overrideAssSubs.set(it)
        applyAssOverride(it)
      },
    )
    SheetRow(
      title = stringResource(R.string.player_sheets_sub_scale_by_window),
      titleStyle = MaterialTheme.typography.bodyLarge,
      supporting = stringResource(R.string.player_sheets_sub_scale_by_window_summary),
      index = 3,
      count = MISC_ROWS,
      action = SheetRowAction.Toggle(scaleByWindow) {
        preferences.scaleByWindow.set(it)
        applyScaleByWindow(it)
      },
    )
  }
}

private fun applyAssOverride(override: Boolean) {
  val value = if (override) "force" else "scale"
  MPVLib.setPropertyString("sub-ass-override", value)
  MPVLib.setPropertyString("secondary-sub-ass-override", value)
}

private fun applyScaleByWindow(scale: Boolean) {
  val value = if (scale) "yes" else "no"
  MPVLib.setPropertyString("sub-scale-by-window", value)
  MPVLib.setPropertyString("sub-use-margins", value)
}

fun resetMiscellaneous(preferences: SubtitlesPreferences) {
  MPVLib.setPropertyInt("sub-pos", preferences.subPos.deleteAndGet())
  MPVLib.setPropertyFloat("sub-scale", preferences.subScale.deleteAndGet())
  applyAssOverride(preferences.overrideAssSubs.deleteAndGet())
  applyScaleByWindow(preferences.scaleByWindow.deleteAndGet())
}
