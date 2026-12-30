package app.marlboroadvance.mpvex.ui.browser.sheets

import androidx.compose.foundation.layout.size
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.domain.media.model.Video
import app.marlboroadvance.mpvex.presentation.components.SheetContent
import app.marlboroadvance.mpvex.presentation.components.SheetTile
import app.marlboroadvance.mpvex.presentation.components.SheetTileGrid
import app.marlboroadvance.mpvex.presentation.components.SheetTitleBar
import app.marlboroadvance.mpvex.presentation.components.sheetContainerColor
import app.marlboroadvance.mpvex.ui.browser.components.ActionFeedbackState
import app.marlboroadvance.mpvex.utils.media.VideoMark
import app.marlboroadvance.mpvex.utils.media.VideoMarkOps
import kotlinx.coroutines.launch

/**
 * "Mark as" sheet for the selected videos: New, Last played, Finished or Unwatched.
 * The options are tiles in two columns.
 *
 * [allFinished] greys out "Finished" when every selected video is already finished.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MarkAsSheet(
  selectedCount: Int,
  allFinished: Boolean,
  onDismiss: () -> Unit,
  onMark: (VideoMark) -> Unit,
) {
  val sheetState = rememberBottomSheetState(
    initialValue = SheetValue.Hidden,
    enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
  )

  ModalBottomSheet(
    containerColor = sheetContainerColor(),
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    dragHandle = { BottomSheetDefaults.DragHandle() },
  ) {
    SheetContent {
      SheetTitleBar(
        title = stringResource(R.string.mark_as_title),
        subtitle = pluralStringResource(R.plurals.mark_as_selected_count, selectedCount, selectedCount),
        subtitleIcon = R.drawable.ic_sym_movie_fill,
      )

      val options = remember(allFinished) {
        listOf(
          MarkOption(VideoMark.New, markIcon(VideoMark.New), R.string.mark_as_new, R.string.mark_as_new_summary),
          MarkOption(VideoMark.LastPlayed, markIcon(VideoMark.LastPlayed), R.string.mark_as_last_played, R.string.mark_as_last_played_summary),
          MarkOption(
            VideoMark.Finished,
            markIcon(VideoMark.Finished),
            R.string.mark_as_finished,
            if (allFinished) R.string.mark_as_finished_already else R.string.mark_as_finished_summary,
            enabled = !allFinished,
          ),
          MarkOption(VideoMark.Unwatched, markIcon(VideoMark.Unwatched), R.string.mark_as_unwatched, R.string.mark_as_unwatched_summary),
        )
      }

      SheetTileGrid(count = options.size, columns = 2) { index, shape, tileModifier ->
        val option = options[index]
        SheetTile(
          title = stringResource(option.title),
          supporting = stringResource(option.summary),
          icon = option.icon,
          enabled = option.enabled,
          shape = shape,
          onClick = { onMark(option.mark) },
          modifier = tileModifier,
        )
      }
    }
  }
}

/**
 * Shows [MarkAsSheet] while [open] is true and runs the chosen mark on [selectedVideos].
 * Afterwards [onApplied] runs (to leave selection mode) and one [feedback] message is shown:
 * success (with Undo, since a mark is reversible) only after the mark succeeded, otherwise an error.
 *
 * The message is drawn by the app-wide `ActionFeedbackProvider`.
 */
@Composable
fun MarkAsHost(
  open: MutableState<Boolean>,
  selectedVideos: () -> List<Video>,
  allFinished: Boolean,
  feedback: ActionFeedbackState,
  onApplied: () -> Unit,
) {
  val scope = rememberCoroutineScope()
  val resources = LocalContext.current.resources

  if (!open.value) return
  val videos = selectedVideos()
  MarkAsSheet(
    selectedCount = videos.size,
    allFinished = allFinished,
    onDismiss = { open.value = false },
    onMark = { mark ->
      open.value = false
      scope.launch {
        val snapshot = VideoMarkOps.apply(videos, mark)
        onApplied()
        if (snapshot == null) {
          feedback.show(resources.getString(R.string.mark_as_failed), isError = true)
        } else {
          val plural = when (mark) {
            VideoMark.New -> R.plurals.mark_as_done_new
            VideoMark.LastPlayed -> R.plurals.mark_as_done_last_played
            VideoMark.Finished -> R.plurals.mark_as_done_finished
            VideoMark.Unwatched -> R.plurals.mark_as_done_unwatched
          }
          feedback.show(
            message = resources.getQuantityString(plural, videos.size, videos.size),
            onUndo = { feedback.launch { VideoMarkOps.undo(snapshot) } },
          )
        }
      }
    },
  )
}

private fun markIcon(mark: VideoMark): Int = when (mark) {
  VideoMark.New -> R.drawable.ic_sym_new_releases
  VideoMark.LastPlayed -> R.drawable.ic_sym_history
  VideoMark.Finished -> R.drawable.ic_sym_check_circle_fill
  VideoMark.Unwatched -> R.drawable.ic_sym_remove_done
}

// ---------------------------------------------------------------------------------------
// Sheet tiles
// ---------------------------------------------------------------------------------------

@Immutable
private class MarkOption(
  val mark: VideoMark,
  val icon: Int,
  val title: Int,
  val summary: Int,
  val enabled: Boolean = true,
)
