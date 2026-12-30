package app.marlboroadvance.mpvex.ui.player.controls.components.panels

import `is`.xyz.mpv.MPVLib
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.preferences.DecoderPreferences
import app.marlboroadvance.mpvex.preferences.preference.collectAsState
import app.marlboroadvance.mpvex.preferences.preference.deleteAndGet
import app.marlboroadvance.mpvex.presentation.components.SheetGroup
import app.marlboroadvance.mpvex.presentation.components.SheetMessage
import app.marlboroadvance.mpvex.ui.player.VideoFilters
import app.marlboroadvance.mpvex.ui.player.controls.components.panels.components.PanelSlider
import app.marlboroadvance.mpvex.ui.theme.spacing
import org.koin.compose.koinInject

@Composable
fun VideoFilterSettings(modifier: Modifier = Modifier) {
  val decoderPreferences = koinInject<DecoderPreferences>()

  SheetGroup(modifier = modifier) {
    VideoFilters.entries.forEachIndexed { index, filter ->
      val value by filter.preference(decoderPreferences).collectAsState()
      val centered = filter.min == -filter.max
      PanelSlider(
        label = stringResource(filter.titleRes),
        value = value,
        valueText = if (centered && value > 0) "+$value" else value.toString(),
        onChange = {
          filter.preference(decoderPreferences).set(it)
          MPVLib.setPropertyInt(filter.mpvProperty, it)
        },
        max = filter.max,
        min = filter.min,
        centered = centered,
        index = index,
        count = VideoFilters.entries.size,
      )
    }
  }

  if (!decoderPreferences.gpuNext.get()) {
    SheetMessage(
      text = stringResource(R.string.player_sheets_filters_warning),
      modifier = Modifier.padding(top = MaterialTheme.spacing.small),
    )
  }
}

fun resetFilters(preferences: DecoderPreferences) {
  VideoFilters.entries.forEach {
    MPVLib.setPropertyInt(it.mpvProperty, it.preference(preferences).deleteAndGet())
  }
}
