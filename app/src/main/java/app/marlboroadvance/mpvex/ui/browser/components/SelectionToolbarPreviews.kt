package app.marlboroadvance.mpvex.ui.browser.components

import app.marlboroadvance.mpvex.R
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.graphics.vector.ImageVector
import android.content.res.Configuration
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

// Previews use a plain MaterialTheme: MpvexTheme reads preferences through Koin, which isn't
// available in the preview renderer.

@Composable
private fun PreviewTheme(content: @Composable () -> Unit) {
  MaterialTheme(colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
    Surface { content() }
  }
}

@Composable
private fun ToolbarFrame(content: @Composable () -> Unit) {
  Box(Modifier.fillMaxWidth().height(140.dp), contentAlignment = Alignment.BottomCenter) { content() }
}

private val play: SelectionAction @Composable get() = SelectionAction(ImageVector.vectorResource(R.drawable.ic_sym_play_arrow_fill), "Play", {})
private val share: SelectionAction @Composable get() = SelectionAction(ImageVector.vectorResource(R.drawable.ic_sym_share_fill), "Share", {})
private val playlist: SelectionAction @Composable get() = SelectionAction(ImageVector.vectorResource(R.drawable.ic_sym_playlist_add_fill), "Add to Playlist", {})
private val rename: SelectionAction @Composable get() = SelectionAction(ImageVector.vectorResource(R.drawable.ic_sym_drive_file_rename_outline_fill), "Rename", {})
private val send: SelectionAction @Composable get() = SelectionAction(ImageVector.vectorResource(R.drawable.ic_sym_drive_file_move_fill), "Copy or move", {})
private val delete: SelectionAction @Composable get() = SelectionAction(ImageVector.vectorResource(R.drawable.ic_sym_delete_fill), "Delete", {}, destructive = true)
private val info: SelectionAction @Composable get() = SelectionAction(ImageVector.vectorResource(R.drawable.ic_sym_info_fill), "Info", {})
private val markAs: SelectionAction @Composable get() = SelectionAction(ImageVector.vectorResource(R.drawable.ic_sym_done_all), "Mark as", {})
private val hide: SelectionAction @Composable get() = SelectionAction(ImageVector.vectorResource(R.drawable.ic_sym_visibility_off_fill), "Hide from library", {})

@Composable
private fun VideoToolbar(single: Boolean, expanded: Boolean = true) {
  SelectionToolbar(
    visible = true,
    expanded = expanded,
    primaryAction = play,
    actions = listOf(share, playlist, if (single) rename else send, delete),
    overflowActions = if (single) listOf(info, markAs, send) else listOf(markAs),
  )
}

@Preview(name = "Videos · one selected", showBackground = true)
@Composable
private fun VideoSingleSelectionPreview() = PreviewTheme { ToolbarFrame { VideoToolbar(single = true) } }

@Preview(name = "Videos · several selected · dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun VideoMultiSelectionDarkPreview() = PreviewTheme { ToolbarFrame { VideoToolbar(single = false) } }

@Preview(name = "Videos · collapsed while scrolling", showBackground = true)
@Composable
private fun VideoCollapsedPreview() = PreviewTheme { ToolbarFrame { VideoToolbar(single = false, expanded = false) } }

@Preview(name = "Folders · one selected", showBackground = true)
@Composable
private fun FolderSelectionPreview() =
  PreviewTheme {
    ToolbarFrame {
      SelectionToolbar(
        visible = true,
        primaryAction = play,
        actions = listOf(markAs, playlist, rename, delete),
        overflowActions = listOf(hide),
      )
    }
  }

@Preview(name = "Videos · RTL", showBackground = true, locale = "ar")
@Composable
private fun VideoRtlPreview() =
  PreviewTheme {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
      ToolbarFrame { VideoToolbar(single = true) }
    }
  }

@Preview(name = "Videos · tablet (labels)", showBackground = true, device = "spec:width=1280dp,height=800dp,dpi=240")
@Composable
private fun VideoTabletPreview() = PreviewTheme { ToolbarFrame { VideoToolbar(single = false) } }

@Composable
private fun SelectionTopBarSamples() =
  PreviewTheme {
    Column {
      // Several selected, no top bar actions.
      BrowserTopBar(
        title = "Movies",
        isInSelectionMode = true,
        selectedCount = 3,
        totalCount = 48,
        onCancelSelection = {},
        selectionSummary = "3.2 GB · 4h 12m",
        onSelectAll = {},
        onDeselectAll = {},
      )
      // One video: Extract audio and Info in the bar.
      BrowserTopBar(
        title = "Movies",
        isInSelectionMode = true,
        selectedCount = 1,
        totalCount = 48,
        onCancelSelection = {},
        selectionSummary = "1.1 GB · 1h 32m",
        isSingleSelection = true,
        onInfoClick = {},
        onExtractAudioClick = {},
        onSelectAll = {},
        onDeselectAll = {},
      )
    }
  }

@Preview(name = "Top bar · selection", showBackground = true, widthDp = 360)
@Composable
private fun SelectionTopBarPreview() = SelectionTopBarSamples()

@Preview(name = "Top bar · selection · dark", showBackground = true, widthDp = 360, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun SelectionTopBarDarkPreview() = SelectionTopBarSamples()
