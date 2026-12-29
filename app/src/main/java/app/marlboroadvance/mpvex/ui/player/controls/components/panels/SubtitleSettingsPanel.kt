package app.marlboroadvance.mpvex.ui.player.controls.components.panels

import app.marlboroadvance.mpvex.utils.media.loadCustomFontFamilies
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.ui.player.controls.components.panels.components.SubtitlePreview
import app.marlboroadvance.mpvex.ui.theme.spacing

@Composable
fun SubtitleSettingsPanel(
  onDismissRequest: () -> Unit,
  modifier: Modifier = Modifier,
  onBack: (() -> Unit)? = null,
) {
  val context = LocalContext.current
  // Loaded once here, off the main thread, for both the preview and the font menu.
  val fontFamilies by produceState(emptyMap<String, FontFamily?>(), context) { value = loadCustomFontFamilies(context) }

  OverlayPanelContent(
    modifier = modifier,
    title = stringResource(R.string.player_sheets_subtitles_settings_title),
    onClose = onDismissRequest,
    onBack = onBack,
    pinned = { SubtitlePreview(fontFamilies, Modifier.padding(vertical = MaterialTheme.spacing.small)) },
  ) {
    Column(
      Modifier.padding(horizontal = MaterialTheme.spacing.small, vertical = MaterialTheme.spacing.extraSmall),
      verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium),
    ) {
      SubtitleSettingsTypographyCard(fontFamilies)
      SubtitleSettingsColorsCard()
      SubtitlesMiscellaneousCard()
    }
  }
}
