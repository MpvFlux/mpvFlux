package app.marlboroadvance.mpvex.ui.player.controls.components.panels

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.ui.player.controls.components.sheets.SheetDimens
import app.marlboroadvance.mpvex.ui.player.controls.components.sheets.SheetTitleText
import app.marlboroadvance.mpvex.ui.player.controls.components.sheets.sheetTonalIconButtonColors
import app.marlboroadvance.mpvex.ui.theme.spacing

/**
 * Content layout for player panels: a compact fixed header above scrollable content.
 *
 * Presentation (anchoring, shape, scrim, drag and dismissal) belongs to the shared
 * PlayerOverlayHost, so this holds only the panel's own layout.
 *
 * @param title Panel title shown in the header
 * @param onClose Dismisses the overlay (close icon, always shown)
 * @param modifier Modifier for the panel
 * @param onBack When set, the header shows a back arrow that calls it (return to the
 * sheet the panel was opened from)
 * @param pinned Optional content kept below the header while the body scrolls
 * (e.g. a live preview)
 * @param content The scrollable content of the panel
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun OverlayPanelContent(
  title: String,
  onClose: () -> Unit,
  modifier: Modifier = Modifier,
  onBack: (() -> Unit)? = null,
  pinned: (@Composable () -> Unit)? = null,
  content: @Composable () -> Unit,
) {
  Column(modifier = modifier.fillMaxWidth()) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = MaterialTheme.spacing.medium, vertical = MaterialTheme.spacing.small),
      horizontalArrangement = Arrangement.spacedBy(SheetDimens.HeaderBackGap),
    ) {
      if (onBack != null) {
        FilledTonalIconButton(
          onClick = onBack,
          shapes = IconButtonDefaults.shapes(),
          colors = sheetTonalIconButtonColors(),
          modifier = Modifier.size(SheetDimens.ActionButtonSize),
        ) {
          Icon(
            Icons.AutoMirrored.Rounded.ArrowBack,
            stringResource(R.string.back),
            modifier = Modifier.size(SheetDimens.PanelHeaderIconSize),
          )
        }
      }
      // Same title style as the track sheets' SheetHeader.
      SheetTitleText(
        text = title,
        modifier = Modifier.weight(1f),
      )
      FilledTonalIconButton(
        onClick = onClose,
        shapes = IconButtonDefaults.shapes(),
        colors = sheetTonalIconButtonColors(),
        modifier = Modifier.size(SheetDimens.ActionButtonSize),
      ) {
        Icon(
          Icons.Rounded.Close,
          stringResource(R.string.close),
          modifier = Modifier.size(SheetDimens.PanelHeaderIconSize),
        )
      }
    }

    pinned?.invoke()

    Column(
      modifier = Modifier
        .weight(1f, fill = false)
        .verticalScroll(rememberScrollState())
        // Skips whatever the bottom sheet has already applied, so the bar is not padded twice.
        .windowInsetsPadding(
          WindowInsets.navigationBars
            .union(WindowInsets(bottom = MaterialTheme.spacing.medium))
            .only(WindowInsetsSides.Bottom),
        ),
    ) {
      content()
    }
  }
}
