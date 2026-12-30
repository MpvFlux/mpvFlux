package app.marlboroadvance.mpvex.ui.player.controls.components.sheets

import `is`.xyz.mpv.Utils
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.presentation.components.SheetPrimaryBadge
import app.marlboroadvance.mpvex.presentation.components.sheetButtonColor
import app.marlboroadvance.mpvex.ui.theme.ComponentSize
import dev.vivvvek.seeker.Segment
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Short pause between the tap and the animated dismiss, so the selection change is visible. */
private const val CHAPTER_DISMISS_DELAY_MS = 220L

@Composable
fun ChaptersSheet(
  chapters: ImmutableList<Segment>,
  currentChapter: Segment,
  onClick: (Segment) -> Unit,
  modifier: Modifier = Modifier,
) {
  val listState = rememberLazyListState()
  val dismiss = LocalOverlayDismiss.current
  val scope = rememberCoroutineScope()

  // The tapped chapter is highlighted immediately (before mpv reports the new chapter),
  // then the sheet is dismissed through the host's animated dismiss.
  var pendingChapter by remember { mutableStateOf<Segment?>(null) }

  LaunchedEffect(currentChapter, chapters) {
    val index = chapters.indexOf(currentChapter)
    if (index >= 0) {
      listState.scrollToItem(index)
    }
  }

  GenericTracksSheet(
    chapters,
    lazyListState = listState,
    header = {
      SheetHeader(
        title = stringResource(R.string.player_sheets_chapters_title),
        subtitle = pluralStringResource(R.plurals.player_chapter_count, chapters.size, chapters.size),
        subtitleIcon = R.drawable.ic_sym_bookmark_fill,
      )
    },
    track = { index, chapter ->
      val startTime = remember(chapter) { Utils.prettyTime(chapter.start.toInt()) }
      val isSelected = (pendingChapter ?: currentChapter) == chapter

      TrackSelectableBar(
        title = chapter.name,
        isSelected = isSelected,
        showCheck = false,
        onClick = {
          if (pendingChapter == null) {
            pendingChapter = chapter
            // Seek first, then let the selection settle before the animated dismiss.
            onClick(chapter)
            scope.launch {
              delay(CHAPTER_DISMISS_DELAY_MS)
              dismiss()
            }
          }
        },
        leading = {
          if (isSelected) SheetPrimaryBadge(R.drawable.ic_sym_play_arrow_fill) else NumberBadge(index + 1)
        },
        trailing = {
          Text(text = startTime, style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"))
        },
        position = rowPosition(index, chapters.size),
      )
    },
    modifier = modifier,
  )
}

@Composable
private fun NumberBadge(number: Int) {
  Surface(
    shape = CircleShape,
    color = sheetButtonColor(),
    contentColor = MaterialTheme.colorScheme.onSurface,
    modifier = Modifier.size(ComponentSize.container),
  ) {
    Box(contentAlignment = Alignment.Center) {
      Text(text = number.toString(), style = MaterialTheme.typography.labelLarge)
    }
  }
}
