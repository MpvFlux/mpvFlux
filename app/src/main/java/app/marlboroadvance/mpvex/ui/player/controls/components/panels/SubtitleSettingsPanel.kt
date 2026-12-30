package app.marlboroadvance.mpvex.ui.player.controls.components.panels

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.preferences.SubtitlesPreferences
import app.marlboroadvance.mpvex.presentation.components.SheetChoiceGroup
import app.marlboroadvance.mpvex.ui.player.controls.components.panels.components.SubtitlePreview
import app.marlboroadvance.mpvex.ui.theme.spacing
import app.marlboroadvance.mpvex.utils.media.loadCustomFontFamilies
import org.koin.compose.koinInject

/** Tabs of the subtitle settings; each holds one of the former sections. */
private enum class SubtitleSettingsTab(@StringRes val titleRes: Int) {
  Typography(R.string.player_sheets_sub_typography_card_title),
  Colors(R.string.player_sheets_sub_colors_card_title),
  Miscellaneous(R.string.player_sheets_sub_misc_card_title),
}

@Composable
fun SubtitleSettingsPanel(
  modifier: Modifier = Modifier,
  onBack: (() -> Unit)? = null,
) {
  val context = LocalContext.current
  val preferences = koinInject<SubtitlesPreferences>()
  // Loaded once here, off the main thread, for both the preview and the font menu.
  val fontFamilies by produceState(emptyMap<String, FontFamily?>(), context) { value = loadCustomFontFamilies(context) }
  var tab by rememberSaveable { mutableStateOf(SubtitleSettingsTab.Typography) }

  OverlayPanelContent(
    modifier = modifier,
    title = stringResource(R.string.player_sheets_subtitles_settings_title),
    onBack = onBack,
    // Resets only the tab that is showing.
    onReset = {
      when (tab) {
        SubtitleSettingsTab.Typography -> resetTypography(preferences)
        SubtitleSettingsTab.Colors -> SubColorType.entries.forEach { resetColors(preferences, it) }
        SubtitleSettingsTab.Miscellaneous -> resetMiscellaneous(preferences)
      }
    },
    pinned = {
      Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)) {
        SubtitlePreview(fontFamilies)
        SheetChoiceGroup(
          options = SubtitleSettingsTab.entries,
          selected = tab,
          onSelect = { tab = it },
          label = { stringResource(it.titleRes) },
        )
      }
    },
  ) {
    when (tab) {
      SubtitleSettingsTab.Typography -> SubtitleTypographySettings(fontFamilies)
      SubtitleSettingsTab.Colors -> SubtitleColorSettings()
      SubtitleSettingsTab.Miscellaneous -> SubtitleMiscellaneousSettings()
    }
  }
}
