@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package app.marlboroadvance.mpvex.ui.player.controls.components.sheets

import app.marlboroadvance.mpvex.ui.player.controls.PlayerChrome
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import app.marlboroadvance.mpvex.presentation.components.sheetContainerColor
import app.marlboroadvance.mpvex.ui.theme.LocalAmoledMode
import app.marlboroadvance.mpvex.ui.theme.Spacing
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.domain.media.model.Video
import app.marlboroadvance.mpvex.domain.thumbnail.ThumbnailRepository
import app.marlboroadvance.mpvex.presentation.components.PlayerSheet
import app.marlboroadvance.mpvex.presentation.components.PlayerSideSheet
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject
import java.io.File
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

/**
 * Every size, alpha and timing used by the playlist sheet, in one place.
 * Tweak a value here and the whole sheet follows.
 */
private val Grid = Spacing.Default

private object PlaylistDimens {
  // --- Sheet frame --------------------------------------------------------
  val SheetMaxWidth = 560.dp
  const val SheetMaxHeightFraction = 0.75f
  val SideSheetMaxWidth = 400.dp
  const val SideSheetWidthFraction = 0.45f
  val SideSheetTopPadding = Grid.smaller
  val CompactListItemSpacing = Grid.extraSmall
  val CompactRowThumbnailWidth = 112.dp

  // --- Filter row ---------------------------------------------------------
  val FilterPaddingHorizontal = Grid.small
  val FilterPaddingVertical = Grid.smaller

  // --- Now playing card ---------------------------------------------------
  val CardPaddingHorizontal = Grid.small
  val CardPaddingVertical = 2.dp
  val CardContentPadding = Grid.smaller
  val CardContentGap = Grid.smaller
  val CardThumbnailWidth = 104.dp
  val TextGap = 2.dp

  // --- List ---------------------------------------------------------------
  val ListPaddingHorizontal = Grid.small
  val ListPaddingTop = 2.dp
  val ListPaddingBottom = Grid.small
  val ListItemSpacing = 2.dp

  // --- Episode row --------------------------------------------------------
  val RowPaddingHorizontal = Grid.smaller
  val RowPaddingVertical = Grid.smaller
  val RowContentGap = Grid.smaller
  val RowThumbnailWidth = 96.dp
  val RowStatusIconSize = 18.dp
  val RowLoadingSize = 20.dp

  // --- Thumbnail ----------------------------------------------------------
  const val ThumbnailAspectRatio = 16f / 9f
  val ThumbnailPlaceholderIconSize = 20.dp
  const val ThumbnailDimmedAlpha = 0.6f
  val DurationPillInset = Grid.extraSmall
  val DurationPillLift = 12.dp
  val DurationPillPaddingHorizontal = 4.dp
  val DurationPillPaddingVertical = 1.dp
  val ProgressInset = Grid.extraSmall
  val ProgressHeight = 3.dp
  const val ProgressTrackAlpha = 0.4f
  const val ProgressPercentMax = 100f

  // --- Thumbnail request size (kept above display size so it stays sharp) --
  val ThumbnailRequestWidth = 160.dp
  val ThumbnailRequestHeight = 90.dp

}

// ---------------------------------------------------------------------------
// Data
// ---------------------------------------------------------------------------

data class PlaylistItem(
  val uri: Uri,
  val title: String,
  val index: Int,
  val isPlaying: Boolean,
  val progressPercent: Float = 0f,
  val isWatched: Boolean = false,
  val path: String = "",
  val duration: String = "",
  val resolution: String = "",
)

/** Which part of the playlist the list shows. */
private enum class PlaylistFilter(val labelRes: Int) {
  All(R.string.playlist_filter_all),
  UpNext(R.string.playlist_filter_up_next),
  Watched(R.string.playlist_filter_watched),
}

// ---------------------------------------------------------------------------
// PlaylistSheet
// ---------------------------------------------------------------------------

/**
 * Playlist for the player.
 *
 * Portrait: bottom sheet. Landscape: side sheet from the end edge, so the video stays visible.
 * The landscape layout is [CompactPlaylistContent]; the one described below is portrait.
 * Layout: header with the episode count and an *All · Up next · Watched* segmented button,
 * a "Now playing" card, then one row per episode (thumbnail with duration and progress, a
 * cleaned-up title, resolution · length, watched check). Opens scrolled to the current
 * episode. Watched episodes are always reachable (they used to be hidden in portrait).
 *
 * [playerPreferences] is kept for the call site; the old grid view is gone.
 */
@Suppress("UNUSED_PARAMETER")
@Composable
fun PlaylistSheet(
  playlist: ImmutableList<PlaylistItem>,
  onDismissRequest: () -> Unit,
  onItemClick: (PlaylistItem) -> Unit,
  playerPreferences: app.marlboroadvance.mpvex.preferences.PlayerPreferences,
  modifier: Modifier = Modifier,
  isM3UPlaylist: Boolean = false,
  loadingItemIndex: Int = -1,
) {
  val isPortrait =
    LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_PORTRAIT
  val windowSize = LocalWindowInfo.current.containerSize
  val density = LocalDensity.current
  val screenWidth = with(density) { windowSize.width.toDp() }
  val screenHeight = with(density) { windowSize.height.toDp() }

  // Same AMOLED rule as the overlay host of the other player sheets.
  val amoled = LocalAmoledMode.current

  CompositionLocalProvider(LocalSheetAmoled provides amoled) {
    if (isPortrait) {
      PlayerSheet(
        onDismissRequest = onDismissRequest,
        modifier = Modifier.fillMaxWidth(),
        customMaxWidth = PlaylistDimens.SheetMaxWidth,
        customMaxHeight = screenHeight * PlaylistDimens.SheetMaxHeightFraction,
      ) {
        Column(modifier = modifier) {
          val closeThenPlay: (PlaylistItem) -> Unit = { item ->
            onDismissRequest()
            onItemClick(item)
          }
          PlaylistContent(playlist, closeThenPlay, isM3UPlaylist, loadingItemIndex)
        }
      }
    } else {
      PlayerSideSheet(
        onDismissRequest = onDismissRequest,
        sheetWidth = minOf(PlaylistDimens.SideSheetMaxWidth, screenWidth * PlaylistDimens.SideSheetWidthFraction),
        surfaceColor = sheetContainerColor(),
        paneTitle = stringResource(R.string.playlist_title),
      ) { dismiss ->
        CompositionLocalProvider(
          LocalOverlayDismiss provides dismiss,
          LocalSheetShowsClose provides true,
        ) {
          // One pick only: the rows stay tappable while the sheet slides out.
          var picked by remember { mutableStateOf(false) }
          CompactPlaylistContent(
            playlist,
            { item ->
              if (!picked) {
                picked = true
                dismiss()
                onItemClick(item)
              }
            },
            isM3UPlaylist,
            loadingItemIndex,
            Modifier
              .padding(top = PlaylistDimens.SideSheetTopPadding)
              .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)),
          )
        }
      }
    }
  }
}

@Composable
private fun PlaylistContent(
  playlist: ImmutableList<PlaylistItem>,
  onItemClick: (PlaylistItem) -> Unit,
  skipThumbnails: Boolean,
  loadingItemIndex: Int,
  modifier: Modifier = Modifier,
) {
  val thumbnailRepository = koinInject<ThumbnailRepository>()
  val current = remember(playlist) { playlist.firstOrNull { it.isPlaying } }
  var filter by rememberSaveable { mutableStateOf(PlaylistFilter.All) }

  val visible = remember(playlist, filter, current) {
    when (filter) {
      PlaylistFilter.All -> playlist.filterNot { it.isPlaying }
      PlaylistFilter.UpNext -> playlist.filter {
        !it.isPlaying && (if (current != null) it.index > current.index else !it.isWatched)
      }
      PlaylistFilter.Watched -> playlist.filter { it.isWatched && !it.isPlaying }
    }
  }

  // Open (and switch filters) with the episode after the current one at the top.
  val listState = rememberLazyListState()
  LaunchedEffect(filter, current?.index) {
    val target = if (filter == PlaylistFilter.All && current != null) {
      visible.indexOfFirst { it.index > current.index }.takeIf { it > 0 } ?: 0
    } else {
      0
    }
    listState.scrollToItem(target)
  }

  Column(modifier = modifier.fillMaxWidth()) {
    PlaylistHeader(count = playlist.size)

    PlaylistFilterRow(
      selected = filter,
      onSelect = { filter = it },
      modifier = Modifier.padding(
        horizontal = PlaylistDimens.FilterPaddingHorizontal,
        vertical = PlaylistDimens.FilterPaddingVertical,
      ),
    )

    if (current != null) {
      NowPlayingCard(
        item = current,
        thumbnailRepository = thumbnailRepository,
        skipThumbnail = skipThumbnails,
        onClick = { onItemClick(current) },
      )
    }

    if (visible.isEmpty()) {
      EmptyState(filter)
    } else {
      LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(
          start = PlaylistDimens.ListPaddingHorizontal,
          end = PlaylistDimens.ListPaddingHorizontal,
          top = PlaylistDimens.ListPaddingTop,
          bottom = PlaylistDimens.ListPaddingBottom,
        ),
        verticalArrangement = Arrangement.spacedBy(PlaylistDimens.ListItemSpacing),
      ) {
        itemsIndexed(visible, key = { _, item -> item.index }, contentType = { _, _ -> "episode" }) { index, item ->
          PlaylistRow(
            item = item,
            position = rowPosition(index, visible.size),
            thumbnailRepository = thumbnailRepository,
            skipThumbnail = skipThumbnails,
            isLoading = item.index == loadingItemIndex,
            onClick = { onItemClick(item) },
          )
        }
      }
    }
  }
}

/**
 * Landscape list. Height is scarce there, so only the header stays pinned: the filters scroll
 * with the list, and the current episode is a highlighted row instead of a separate card.
 */
@Composable
private fun CompactPlaylistContent(
  playlist: ImmutableList<PlaylistItem>,
  onItemClick: (PlaylistItem) -> Unit,
  skipThumbnails: Boolean,
  loadingItemIndex: Int,
  modifier: Modifier = Modifier,
) {
  val thumbnailRepository = koinInject<ThumbnailRepository>()
  var filter by rememberSaveable { mutableStateOf(PlaylistFilter.All) }
  val currentIndex = remember(playlist) { playlist.firstOrNull { it.isPlaying }?.index }

  val visible = remember(playlist, filter, currentIndex) {
    when (filter) {
      PlaylistFilter.All -> playlist
      PlaylistFilter.UpNext -> playlist.filter {
        !it.isPlaying && (if (currentIndex != null) it.index > currentIndex else !it.isWatched)
      }
      PlaylistFilter.Watched -> playlist.filter { it.isWatched && !it.isPlaying }
    }
  }

  // Opens with the current episode at the top. Changing filters leaves the position alone,
  // so the filter row doesn't jump out from under the finger.
  val listState = rememberLazyListState()
  LaunchedEffect(currentIndex) {
    if (filter != PlaylistFilter.All) return@LaunchedEffect
    val position = visible.indexOfFirst { it.isPlaying }
    // +1 skips the filter row; the first episode keeps the filters on screen.
    if (position > 0) listState.scrollToItem(position + 1)
  }

  Column(modifier = modifier.fillMaxWidth()) {
    PlaylistHeader(count = playlist.size)

    LazyColumn(
      state = listState,
      modifier = Modifier.fillMaxWidth(),
      contentPadding = PaddingValues(
        start = PlaylistDimens.ListPaddingHorizontal,
        end = PlaylistDimens.ListPaddingHorizontal,
        bottom = PlaylistDimens.ListPaddingBottom,
      ),
      verticalArrangement = Arrangement.spacedBy(PlaylistDimens.CompactListItemSpacing),
    ) {
      item(key = "filter", contentType = "filter") {
        PlaylistFilterRow(
          selected = filter,
          onSelect = { filter = it },
          modifier = Modifier.padding(vertical = PlaylistDimens.FilterPaddingVertical),
        )
      }
      if (visible.isEmpty()) {
        item(key = "empty", contentType = "empty") { EmptyState(filter) }
      }
      itemsIndexed(visible, key = { _, item -> item.index }, contentType = { _, _ -> "episode" }) { index, item ->
        PlaylistRow(
          item = item,
          position = rowPosition(index, visible.size),
          thumbnailRepository = thumbnailRepository,
          skipThumbnail = skipThumbnails,
          isLoading = item.index == loadingItemIndex,
          onClick = { onItemClick(item) },
          thumbnailWidth = PlaylistDimens.CompactRowThumbnailWidth,
          isCurrent = item.isPlaying,
        )
      }
    }
  }
}

// ---------------------------------------------------------------------------
// Pieces
// ---------------------------------------------------------------------------

@Composable
private fun PlaylistFilterRow(
  selected: PlaylistFilter,
  onSelect: (PlaylistFilter) -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
  ) {
    PlaylistFilter.entries.forEachIndexed { index, option ->
      ToggleButton(
        checked = selected == option,
        onCheckedChange = { onSelect(option) },
        shapes = when (index) {
          0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
          PlaylistFilter.entries.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
          else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
        },
        colors = ToggleButtonDefaults.colors(containerColor = sheetTonalContainerColor()),
        modifier = Modifier
          .weight(1f)
          .minimumInteractiveComponentSize()
          .semantics { role = Role.RadioButton },
      ) {
        Text(stringResource(option.labelRes), maxLines = 1)
      }
    }
  }
}

@Composable
private fun PlaylistHeader(count: Int) {
  SheetHeader(
    title = stringResource(R.string.playlist_title),
    trailing = {
      Surface(shape = MaterialTheme.shapes.small, color = sheetTonalContainerColor()) {
        Text(
          text = count.toString(),
          style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
          modifier = Modifier.padding(
            horizontal = SheetDimens.CountPillPaddingHorizontal,
            vertical = SheetDimens.CountPillPaddingVertical,
          ),
        )
      }
    },
  )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun NowPlayingCard(
  item: PlaylistItem,
  thumbnailRepository: ThumbnailRepository,
  skipThumbnail: Boolean,
  onClick: () -> Unit,
) {
  val thumbnail = rememberPlaylistThumbnail(item, thumbnailRepository, skipThumbnail)
  val haptics = LocalHapticFeedback.current
  Surface(
    onClick = {
      haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
      onClick()
    },
    modifier = Modifier
      .fillMaxWidth()
      .padding(
        horizontal = PlaylistDimens.CardPaddingHorizontal,
        vertical = PlaylistDimens.CardPaddingVertical,
      ),
    shape = MaterialTheme.shapes.extraLarge,
    color = MaterialTheme.colorScheme.primaryContainer,
    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
  ) {
    Row(
      modifier = Modifier.padding(PlaylistDimens.CardContentPadding),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(PlaylistDimens.CardContentGap),
    ) {
      Thumbnail(
        thumbnail = thumbnail,
        duration = item.duration,
        progressPercent = item.progressPercent,
        modifier = Modifier.width(PlaylistDimens.CardThumbnailWidth),
      )
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(PlaylistDimens.TextGap)) {
        Text(
          text = stringResource(R.string.playlist_now_playing),
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
        Text(
          text = item.title,
          style = MaterialTheme.typography.titleSmallEmphasized,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        DetailsLine(item, MaterialTheme.colorScheme.onPrimaryContainer)
      }
    }
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PlaylistRow(
  item: PlaylistItem,
  position: RowPosition,
  thumbnailRepository: ThumbnailRepository,
  skipThumbnail: Boolean,
  isLoading: Boolean,
  onClick: () -> Unit,
  thumbnailWidth: Dp = PlaylistDimens.RowThumbnailWidth,
  isCurrent: Boolean = false,
) {
  val thumbnail = rememberPlaylistThumbnail(item, thumbnailRepository, skipThumbnail)
  val haptics = LocalHapticFeedback.current
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val titleColor = when {
    isCurrent -> MaterialTheme.colorScheme.onSecondaryContainer
    item.isWatched -> MaterialTheme.colorScheme.onSurfaceVariant
    else -> MaterialTheme.colorScheme.onSurface
  }
  val detailsColor = if (isCurrent) {
    MaterialTheme.colorScheme.onSecondaryContainer
  } else {
    MaterialTheme.colorScheme.onSurfaceVariant
  }
  Surface(
    onClick = {
      haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
      onClick()
    },
    modifier = Modifier
      .fillMaxWidth()
      .semantics { if (isCurrent) selected = true },
    interactionSource = interactionSource,
    shape = groupedRowShape(position, isSelected = isCurrent, isPressed = isPressed),
    color = if (isCurrent) MaterialTheme.colorScheme.secondaryContainer else sheetTonalContainerColor(),
  ) {
    Row(
      modifier = Modifier.padding(
        horizontal = PlaylistDimens.RowPaddingHorizontal,
        vertical = PlaylistDimens.RowPaddingVertical,
      ),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(PlaylistDimens.RowContentGap),
    ) {
      Thumbnail(
        thumbnail = thumbnail,
        duration = item.duration,
        progressPercent = item.progressPercent,
        modifier = Modifier.width(thumbnailWidth),
        dimmed = item.isWatched && !isCurrent,
      )
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(PlaylistDimens.TextGap)) {
        if (isCurrent) {
          Text(
            text = stringResource(R.string.playlist_now_playing),
            style = MaterialTheme.typography.labelSmall,
            color = detailsColor,
          )
        }
        Text(
          text = item.title,
          style = MaterialTheme.typography.bodyMedium,
          color = titleColor,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        DetailsLine(item, detailsColor)
      }
      when {
        isLoading -> LoadingIndicator(modifier = Modifier.size(PlaylistDimens.RowLoadingSize))
        item.isWatched -> Icon(
          imageVector = ImageVector.vectorResource(R.drawable.ic_sym_check_circle_fill),
          contentDescription = stringResource(R.string.playlist_filter_watched),
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(PlaylistDimens.RowStatusIconSize),
        )
      }
    }
  }
}

/** The resolution under a title; left out when unknown. */
@Composable
private fun DetailsLine(item: PlaylistItem, color: Color) {
  // The length is shown on the thumbnail, so only the resolution goes here.
  val text = item.resolution
  if (text.isNotEmpty()) {
    Text(text = text, style = MaterialTheme.typography.labelSmall, color = color, maxLines = 1)
  }
}

/** A row's thumbnail. [isReady] is false while its file is still being looked up. */
private class PlaylistThumbnail(val bitmap: Bitmap?, val isReady: Boolean)

/** 16:9 thumbnail with an optional duration badge and a progress line along the bottom. */
@Composable
private fun Thumbnail(
  thumbnail: PlaylistThumbnail,
  duration: String,
  progressPercent: Float,
  modifier: Modifier = Modifier,
  dimmed: Boolean = false,
) {
  Box(
    modifier = modifier
      .aspectRatio(PlaylistDimens.ThumbnailAspectRatio)
      .clip(MaterialTheme.shapes.medium)
      .background(MaterialTheme.colorScheme.surfaceContainerLow),
    contentAlignment = Alignment.Center,
  ) {
    val bitmap = thumbnail.bitmap
    if (bitmap != null) {
      Image(
        bitmap = bitmap.asImageBitmap(),
        contentDescription = null,
        modifier = Modifier
          .fillMaxSize()
          .graphicsLayer { alpha = if (dimmed) PlaylistDimens.ThumbnailDimmedAlpha else 1f },
        contentScale = ContentScale.Crop,
      )
    } else if (thumbnail.isReady) {
      Icon(
        imageVector = ImageVector.vectorResource(R.drawable.ic_sym_movie),
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(PlaylistDimens.ThumbnailPlaceholderIconSize),
      )
    }

    // Same overlay as the video cards: length pill bottom-right, lifted above a rounded
    // progress bar inset from the edges.
    val showProgress = progressPercent > 0f
    if (duration.isNotEmpty()) {
      Surface(
        modifier = Modifier
          .align(Alignment.BottomEnd)
          .padding(
            end = PlaylistDimens.DurationPillInset,
            bottom = if (showProgress) PlaylistDimens.DurationPillLift else PlaylistDimens.DurationPillInset,
          ),
        shape = CircleShape,
        color = Color.Black.copy(alpha = PlayerChrome.ScrimAlpha),
        contentColor = Color.White,
      ) {
        Text(
          text = duration,
          style = MaterialTheme.typography.labelSmallEmphasized.copy(fontFeatureSettings = "tnum"),
          modifier = Modifier.padding(
            horizontal = PlaylistDimens.DurationPillPaddingHorizontal,
            vertical = PlaylistDimens.DurationPillPaddingVertical,
          ),
        )
      }
    }

    if (showProgress) {
      LinearProgressIndicator(
        progress = { (progressPercent / PlaylistDimens.ProgressPercentMax).coerceIn(0f, 1f) },
        modifier = Modifier
          .align(Alignment.BottomCenter)
          .padding(PlaylistDimens.ProgressInset)
          .fillMaxWidth()
          .height(PlaylistDimens.ProgressHeight)
          .clip(CircleShape),
        color = MaterialTheme.colorScheme.primary,
        trackColor = Color.White.copy(alpha = PlaylistDimens.ProgressTrackAlpha),
        strokeCap = StrokeCap.Round,
        gapSize = 0.dp,
        drawStopIndicator = {},
      )
    }
  }
}

@Composable
private fun EmptyState(filter: PlaylistFilter) {
  val watched = filter == PlaylistFilter.Watched
  SheetEmptyState(
    icon = if (watched) ImageVector.vectorResource(R.drawable.ic_sym_check_circle_fill) else ImageVector.vectorResource(R.drawable.ic_sym_playlist_play),
    title = stringResource(if (watched) R.string.playlist_empty_watched else R.string.playlist_empty_up_next),
  )
}

// ---------------------------------------------------------------------------
// Helpers
// ---------------------------------------------------------------------------

/**
 * Loads the thumbnail for a playlist item from the shared cache (the same one the browser
 * uses), generating it only if it isn't cached yet.
 */
@Composable
private fun rememberPlaylistThumbnail(
  item: PlaylistItem,
  thumbnailRepository: ThumbnailRepository,
  skipThumbnail: Boolean,
): PlaylistThumbnail {
  // Until the file is looked up, only the tonal background shows, so the icon doesn't flash.
  val video = rememberPlaylistVideo(item) ?: return PlaylistThumbnail(bitmap = null, isReady = skipThumbnail)
  val density = LocalDensity.current
  val widthPx = with(density) { PlaylistDimens.ThumbnailRequestWidth.roundToPx() }
  val heightPx = with(density) { PlaylistDimens.ThumbnailRequestHeight.roundToPx() }
  val key = remember(video.id, video.path) { thumbnailRepository.thumbnailKey(video) }
  var thumbnail by remember(key) { mutableStateOf(thumbnailRepository.getThumbnailFromMemory(video)) }

  LaunchedEffect(key) {
    thumbnailRepository.thumbnailReadyKeys.filter { it == key }.collect {
      thumbnail = thumbnailRepository.getThumbnailFromMemory(video)
    }
  }
  LaunchedEffect(key, skipThumbnail) {
    if (skipThumbnail) {
      thumbnail = null
      return@LaunchedEffect
    }
    if (thumbnail != null) return@LaunchedEffect
    val loaded = withContext(Dispatchers.IO) { thumbnailRepository.getThumbnail(video, widthPx, heightPx) }
    if (loaded != null) thumbnail = loaded
  }
  return PlaylistThumbnail(thumbnail, isReady = true)
}

// Reads size + last-modified from the file so the thumbnail key (size|dateModified) matches
// the one the browser computes, which lets the playlist reuse the browser's thumbnails.
// The file is read off the main thread; null until that is done.
@Composable
private fun rememberPlaylistVideo(item: PlaylistItem): Video? {
  val video by key(item.uri, item.path, item.title, item.index) {
    produceState<Video?>(initialValue = null) {
      value = withContext(Dispatchers.IO) { playlistVideo(item) }
    }
  }
  return video
}

private fun playlistVideo(item: PlaylistItem): Video {
  val cleanPath = run {
    val withoutPrefix = item.path.removePrefix("file://")
    try {
      URLDecoder.decode(withoutPrefix, StandardCharsets.UTF_8.toString())
    } catch (_: Exception) {
      withoutPrefix
    }
  }
  val file = runCatching { File(cleanPath) }.getOrNull()
  val exists = file?.exists() == true
  return Video(
    id = item.index.toLong(), uri = item.uri, displayName = item.title,
    title = item.title.substringBeforeLast("."), path = cleanPath,
    duration = 0L, durationFormatted = item.duration,
    size = if (exists) file.length() else 0L, sizeFormatted = "",
    dateModified = if (exists) file.lastModified() / 1000 else 0L,
    dateAdded = 0L, mimeType = "", bucketId = "", bucketDisplayName = "",
    width = 0, height = 0, fps = 0f, resolution = item.resolution,
    subtitleCodec = "", hasEmbeddedSubtitles = false,
  )
}
