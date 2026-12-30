package app.marlboroadvance.mpvex.ui.player.controls.components.panels

import `is`.xyz.mpv.MPVLib
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.marlboroadvance.mpvex.preferences.DecoderPreferences
import app.marlboroadvance.mpvex.preferences.preference.collectAsState
import app.marlboroadvance.mpvex.preferences.preference.deleteAndGet
import app.marlboroadvance.mpvex.presentation.components.SheetChoiceGroup
import app.marlboroadvance.mpvex.presentation.components.SheetGroup
import app.marlboroadvance.mpvex.ui.player.DebandSettings
import app.marlboroadvance.mpvex.ui.player.Debanding
import app.marlboroadvance.mpvex.ui.player.controls.components.panels.components.PanelSlider
import app.marlboroadvance.mpvex.ui.theme.spacing
import org.koin.compose.koinInject

@Composable
fun VideoDebandSettings(modifier: Modifier = Modifier) {
  val decoderPreferences = koinInject<DecoderPreferences>()
  val deband by decoderPreferences.debanding.collectAsState()

  Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)) {
    SheetChoiceGroup(
      options = Debanding.entries,
      selected = deband,
      onSelect = {
        decoderPreferences.debanding.set(it)
        applyDebanding(it)
      },
      label = { stringResource(it.titleRes) },
    )

    SheetGroup {
      DebandSettings.entries.forEachIndexed { index, setting ->
        val value by setting.preference(decoderPreferences).collectAsState()
        PanelSlider(
          label = stringResource(setting.titleRes),
          value = value,
          valueText = value.toString(),
          onChange = {
            setting.preference(decoderPreferences).set(it)
            MPVLib.setPropertyInt(setting.mpvProperty, it)
          },
          min = setting.start,
          max = setting.end,
          index = index,
          count = DebandSettings.entries.size,
        )
      }
    }
  }
}

private fun applyDebanding(debanding: Debanding) {
  MPVLib.setOptionString("deband", if (debanding == Debanding.GPU) "yes" else "no")
  if (debanding == Debanding.CPU) {
    MPVLib.command("vf", "add", "@deband:gradfun=radius=12")
  } else {
    MPVLib.command("vf", "remove", "@deband")
  }
}

fun resetDeband(preferences: DecoderPreferences) {
  preferences.debanding.set(Debanding.None)
  applyDebanding(Debanding.None)
  DebandSettings.entries.forEach {
    MPVLib.setPropertyInt(it.mpvProperty, it.preference(preferences).deleteAndGet())
  }
}
