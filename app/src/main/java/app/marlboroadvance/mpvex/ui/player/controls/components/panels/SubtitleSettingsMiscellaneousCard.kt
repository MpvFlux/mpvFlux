package app.marlboroadvance.mpvex.ui.player.controls.components.panels

import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AlignVerticalCenter
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.preferences.SubtitlesPreferences
import app.marlboroadvance.mpvex.preferences.preference.deleteAndGet
import app.marlboroadvance.mpvex.ui.player.controls.components.sheets.toFixed
import app.marlboroadvance.mpvex.ui.player.controls.components.panels.components.PanelResetButton
import app.marlboroadvance.mpvex.ui.player.controls.components.panels.components.PanelSection
import app.marlboroadvance.mpvex.ui.player.controls.components.panels.components.PanelSlider
import `is`.xyz.mpv.MPVLib
import me.zhanghai.compose.preference.ProvidePreferenceLocals
import app.marlboroadvance.mpvex.ui.preferences.components.SwitchPreference
import org.koin.compose.koinInject
@Composable
fun SubtitlesMiscellaneousCard(modifier: Modifier = Modifier) {
  val preferences = koinInject<SubtitlesPreferences>()
  var overrideAssSubs by remember {
    mutableStateOf(MPVLib.getPropertyString("sub-ass-override") == "force")
  }
  var scaleByWindow by remember {
    mutableStateOf(MPVLib.getPropertyString("sub-scale-by-window") == "yes")
  }
  PanelSection(
    modifier = modifier,
    title = stringResource(R.string.player_sheets_sub_misc_card_title),
    icon = Icons.Rounded.Tune,
    action = {
      PanelResetButton(
        onClick = {
          preferences.subPos.deleteAndGet().let {
            MPVLib.setPropertyInt("sub-pos", it)
          }
          preferences.subScale.deleteAndGet().let {
            MPVLib.setPropertyFloat("sub-scale", it)
          }
          val defaultOverride = preferences.overrideAssSubs.deleteAndGet()
          overrideAssSubs = defaultOverride
          MPVLib.setPropertyString("sub-ass-override", if (defaultOverride) "force" else "scale")
          MPVLib.setPropertyString("secondary-sub-ass-override", if (defaultOverride) "force" else "scale")
          val defaultScaleByWindow = preferences.scaleByWindow.deleteAndGet()
          scaleByWindow = defaultScaleByWindow
          val scaleValue = if (defaultScaleByWindow) "yes" else "no"
          MPVLib.setPropertyString("sub-scale-by-window", scaleValue)
          MPVLib.setPropertyString("sub-use-margins", scaleValue)
        },
      )
    },
  ) {
    ProvidePreferenceLocals {
      Column {
        val subScale by MPVLib.propFloat["sub-scale"].collectAsState()
        val subPos by MPVLib.propInt["sub-pos"].collectAsState()
        PanelSlider(
          label = stringResource(R.string.player_sheets_sub_scale),
          value = subScale ?: preferences.subScale.get(),
          valueText = (subScale ?: preferences.subScale.get()).toFixed(2).toString(),
          onChange = {
            preferences.subScale.set(it)
            MPVLib.setPropertyFloat("sub-scale", it)
          },
          max = 5f,
          icon = { Icon(Icons.Rounded.FormatSize, null) },
        )
        PanelSlider(
          label = stringResource(R.string.player_sheets_sub_position),
          value = subPos ?: preferences.subPos.get(),
          valueText = (subPos ?: preferences.subPos.get()).toString(),
          onChange = {
            preferences.subPos.set(it)
            MPVLib.setPropertyInt("sub-pos", it)
          },
          max = 150,
          icon = { Icon(Icons.Rounded.AlignVerticalCenter, null) },
        )
        SwitchPreference(
          overrideAssSubs,
          onValueChange = {
            overrideAssSubs = it
            preferences.overrideAssSubs.set(it)
            MPVLib.setPropertyString("sub-ass-override", if (it) "force" else "scale")
            MPVLib.setPropertyString("secondary-sub-ass-override", if (it) "force" else "scale")
          },
          { Text(stringResource(R.string.player_sheets_sub_override_ass)) },
        )
        SwitchPreference(
          scaleByWindow,
          onValueChange = {
            scaleByWindow = it
            preferences.scaleByWindow.set(it)
            val value = if (it) "yes" else "no"
            MPVLib.setPropertyString("sub-scale-by-window", value)
            MPVLib.setPropertyString("sub-use-margins", value)
          },
          { Text(stringResource(R.string.player_sheets_sub_scale_by_window)) },
          summary = { Text(stringResource(R.string.player_sheets_sub_scale_by_window_summary)) },
        )
      }
    }
  }
}
