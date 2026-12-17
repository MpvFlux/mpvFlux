package app.marlboroadvance.mpvex.ui.browser.sheets

import app.marlboroadvance.mpvex.presentation.components.sheetContainerColor
import app.marlboroadvance.mpvex.ui.theme.ComponentSize
import app.marlboroadvance.mpvex.ui.theme.IconSize
import app.marlboroadvance.mpvex.ui.theme.spacing
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.domain.media.model.Video
import app.marlboroadvance.mpvex.ui.browser.components.ActionFeedbackState
import app.marlboroadvance.mpvex.utils.media.VideoMark
import app.marlboroadvance.mpvex.utils.media.VideoMarkOps
import kotlinx.coroutines.launch

/**
 * "Mark as" sheet for the selected videos: New, Last played, Finished or Unwatched.
 * Same header as the Delete sheet; options use the M3 Expressive segmented list style
 * (separate rounded tiles with a small gap, larger corners at the ends).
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
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = MaterialTheme.spacing.medium)
        .padding(bottom = MaterialTheme.spacing.larger),
    ) {
      Column(modifier = Modifier.padding(start = MaterialTheme.spacing.smaller, end = MaterialTheme.spacing.smaller, bottom = MaterialTheme.spacing.medium)) {
        Text(
          text = stringResource(R.string.mark_as_title),
          style = MaterialTheme.typography.titleLarge,
        )
        Text(
          text = pluralStringResource(R.plurals.mark_as_selected_count, selectedCount, selectedCount),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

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

      Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall / 2)) {
        options.forEachIndexed { index, option ->
          MarkOptionRow(
            option = option,
            shape = segmentShape(index, options.size),
            onClick = { onMark(option.mark) },
          )
        }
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
  // Vector icons can only be loaded in composition, so resolve them up front.
  val icons = VideoMark.values().associateWith { ImageVector.vectorResource(markIcon(it)) }
  val errorIcon = Icons.Rounded.ErrorOutline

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
          feedback.show(resources.getString(R.string.mark_as_failed), errorIcon, isError = true)
        } else {
          val plural = when (mark) {
            VideoMark.New -> R.plurals.mark_as_done_new
            VideoMark.LastPlayed -> R.plurals.mark_as_done_last_played
            VideoMark.Finished -> R.plurals.mark_as_done_finished
            VideoMark.Unwatched -> R.plurals.mark_as_done_unwatched
          }
          feedback.show(
            message = resources.getQuantityString(plural, videos.size, videos.size),
            icon = icons.getValue(mark),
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
// Sheet rows
// ---------------------------------------------------------------------------------------

@Immutable
private class MarkOption(
  val mark: VideoMark,
  val icon: Int,
  val title: Int,
  val summary: Int,
  val enabled: Boolean = true,
)

/** Larger outer corners on the first and last tile, small corners between tiles. */
@Composable
private fun segmentShape(index: Int, count: Int): RoundedCornerShape {
  val outer = MaterialTheme.shapes.large
  val inner = MaterialTheme.shapes.extraSmall
  return RoundedCornerShape(
    topStart = if (index == 0) outer.topStart else inner.topStart,
    topEnd = if (index == 0) outer.topEnd else inner.topEnd,
    bottomStart = if (index == count - 1) outer.bottomStart else inner.bottomStart,
    bottomEnd = if (index == count - 1) outer.bottomEnd else inner.bottomEnd,
  )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MarkOptionRow(
  option: MarkOption,
  shape: RoundedCornerShape,
  onClick: () -> Unit,
) {
  Surface(
    onClick = onClick,
    enabled = option.enabled,
    shape = shape,
    color = MaterialTheme.colorScheme.surfaceContainerHighest,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier
        .padding(horizontal = MaterialTheme.spacing.medium, vertical = MaterialTheme.spacing.medium)
        .alpha(if (option.enabled) 1f else 0.38f),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium),
    ) {
      Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = Modifier.size(ComponentSize.container),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = ImageVector.vectorResource(option.icon),
            contentDescription = null,
            modifier = Modifier.size(IconSize.medium),
          )
        }
      }
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = stringResource(option.title),
          style = MaterialTheme.typography.titleMediumEmphasized,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = stringResource(option.summary),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}
