package app.marlboroadvance.mpvex.ui.player.controls.components.panels

import app.marlboroadvance.mpvex.ui.player.controls.components.sheets.SheetHeader
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.ui.theme.spacing

/**
 * Content layout for player panels: a fixed header above scrollable content.
 *
 * Presentation (anchoring, shape, scrim, drag and dismissal) belongs to the shared
 * PlayerOverlayHost, so this holds only the panel's own layout. Bottom sheets close by their
 * drag handle; [SheetHeader] adds a close button in side sheets.
 *
 * @param title Panel title shown in the header
 * @param modifier Modifier for the panel
 * @param onBack When set, the header shows a back arrow that calls it (return to the
 * sheet the panel was opened from)
 * @param onReset When set, the header shows a reset button that calls it
 * @param pinned Optional content kept below the header while the body scrolls
 * (e.g. a live preview)
 * @param content The scrollable content of the panel
 */
@Composable
fun OverlayPanelContent(
  title: String,
  modifier: Modifier = Modifier,
  onBack: (() -> Unit)? = null,
  onReset: (() -> Unit)? = null,
  pinned: (@Composable () -> Unit)? = null,
  content: @Composable ColumnScope.() -> Unit,
) {
  Column(modifier = modifier.fillMaxWidth()) {
    SheetHeader(
      title = title,
      onBack = onBack,
      trailing = onReset?.let { { PanelResetButton(onClick = it) } },
    )

    if (pinned != null) {
      Box(modifier = Modifier.padding(horizontal = MaterialTheme.spacing.medium).padding(bottom = MaterialTheme.spacing.small)) {
        pinned()
      }
    }

    Column(
      modifier = Modifier
        .weight(1f, fill = false)
        .verticalScroll(rememberScrollState())
        // Skips whatever the bottom sheet has already applied, so the bar is not padded twice.
        .windowInsetsPadding(
          WindowInsets.navigationBars
            .union(WindowInsets(bottom = MaterialTheme.spacing.medium))
            .only(WindowInsetsSides.Bottom),
        )
        .padding(horizontal = MaterialTheme.spacing.medium),
      content = content,
    )
  }
}

/** Resets everything on the tab that is showing. */
@Composable
private fun PanelResetButton(onClick: () -> Unit) {
  TextButton(onClick = onClick, shapes = ButtonDefaults.shapes()) {
    Icon(
      imageVector = ImageVector.vectorResource(R.drawable.ic_sym_restart_alt_fill),
      contentDescription = null,
      modifier = Modifier.size(ButtonDefaults.IconSize),
    )
    Spacer(Modifier.width(ButtonDefaults.IconSpacing))
    Text(stringResource(R.string.generic_reset), maxLines = 1)
  }
}
