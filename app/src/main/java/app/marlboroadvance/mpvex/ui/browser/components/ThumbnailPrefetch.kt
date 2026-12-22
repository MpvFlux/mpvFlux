package app.marlboroadvance.mpvex.ui.browser.components

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalInspectionMode
import app.marlboroadvance.mpvex.domain.media.model.Video
import app.marlboroadvance.mpvex.domain.thumbnail.ThumbnailRepository
import app.marlboroadvance.mpvex.utils.media.ExternalSubtitleIndex
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import org.koin.compose.koinInject

/**
 * Warms the in-memory thumbnail cache from disk in the background, a window of videos around
 * the first visible row, so rows compose with their bitmap already available and never flash
 * the loading indicator. Reads only the disk cache; it never generates thumbnails.
 *
 * [leadingItems] is the number of list items before the first video (breadcrumb, folders).
 */
@Composable
fun ThumbnailPrefetchEffect(
  listState: LazyListState,
  videoCount: Int,
  leadingItems: Int = 0,
  videoAt: (Int) -> Video?,
) {
  if (LocalInspectionMode.current) return
  val repository = koinInject<ThumbnailRepository>()
  val currentVideoAt by rememberUpdatedState(videoAt)

  // Re-runs when the list size changes (new scan, search, sort) as well as while scrolling.
  // Also re-runs when the subtitle index is cleared (library change), so it is re-warmed
  // before the visible rows look their subtitle chip up again.
  val subtitleIndexVersion by ExternalSubtitleIndex.version.collectAsStateWithLifecycle()
  LaunchedEffect(listState, repository, videoCount, leadingItems, subtitleIndexVersion) {
    snapshotFlow { (listState.firstVisibleItemIndex - leadingItems).coerceAtLeast(0) }
      .distinctUntilChanged()
      .collectLatest { first ->
        val start = (first - PREFETCH_BEHIND).coerceAtLeast(0)
        val end = minOf(videoCount, first + PREFETCH_AHEAD)
        val window = ArrayList<Video>(maxOf(end - start, 0))
        for (i in start until end) currentVideoAt(i)?.let(window::add)
        // One folder listing per distinct folder fills the subtitle chip cache, so the chip is
        // there on first composition instead of popping in after an async lookup.
        window.distinctBy { it.path.substringBeforeLast('/') }.forEach { ExternalSubtitleIndex.formatsFor(it.path) }
        repository.prefetchFromDisk(window)
      }
  }
}

private const val PREFETCH_BEHIND = 4
private const val PREFETCH_AHEAD = 28
