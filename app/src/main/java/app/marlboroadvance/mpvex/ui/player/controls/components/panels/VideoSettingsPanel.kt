package app.marlboroadvance.mpvex.ui.player.controls.components.panels

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.preferences.DecoderPreferences
import app.marlboroadvance.mpvex.presentation.components.SheetChoiceGroup
import org.koin.compose.koinInject

/** Tabs of the video settings; each holds one of the former cards. */
private enum class VideoSettingsTab(@StringRes val titleRes: Int) {
  Presets(R.string.filter_presets_ui),
  Filters(R.string.player_sheets_filters_title),
  Deband(R.string.player_sheets_deband_title),
}

@Composable
fun VideoSettingsPanel(
  modifier: Modifier = Modifier,
  onBack: (() -> Unit)? = null,
) {
  val preferences = koinInject<DecoderPreferences>()
  var tab by rememberSaveable { mutableStateOf(VideoSettingsTab.Presets) }

  OverlayPanelContent(
    modifier = modifier,
    title = stringResource(R.string.player_sheets_video_settings_title),
    onBack = onBack,
    // Presets only set the filters, so both of those tabs reset the filters.
    onReset = {
      when (tab) {
        VideoSettingsTab.Presets, VideoSettingsTab.Filters -> resetFilters(preferences)
        VideoSettingsTab.Deband -> resetDeband(preferences)
      }
    },
    pinned = {
      SheetChoiceGroup(
        options = VideoSettingsTab.entries,
        selected = tab,
        onSelect = { tab = it },
        label = { stringResource(it.titleRes) },
      )
    },
  ) {
    when (tab) {
      VideoSettingsTab.Presets -> VideoFilterPresets()
      VideoSettingsTab.Filters -> VideoFilterSettings()
      VideoSettingsTab.Deband -> VideoDebandSettings()
    }
  }
}
