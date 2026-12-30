package app.marlboroadvance.mpvex.ui.browser.playlist

import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.computedStateOf
import app.marlboroadvance.mpvex.ui.browser.cards.rememberBrowserCardDimens
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.runtime.getValue
import androidx.compose.runtime.derivedStateOf
import androidx.compose.material3.TopAppBarDefaults
import app.marlboroadvance.mpvex.ui.theme.Elevation
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.animation.core.animateDpAsState
import app.marlboroadvance.mpvex.ui.theme.spacing
import app.marlboroadvance.mpvex.R
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.pluralStringResource
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import app.marlboroadvance.mpvex.preferences.BrowserPreferences
import app.marlboroadvance.mpvex.preferences.GesturePreferences
import app.marlboroadvance.mpvex.preferences.preference.collectAsState
import app.marlboroadvance.mpvex.presentation.Screen
import app.marlboroadvance.mpvex.presentation.components.pullrefresh.PullRefreshBox
import app.marlboroadvance.mpvex.ui.browser.cards.VideoCard
import app.marlboroadvance.mpvex.ui.browser.cards.videoCardGroupPosition
import app.marlboroadvance.mpvex.ui.browser.components.BrowserTopBar
import app.marlboroadvance.mpvex.ui.browser.components.TopBarIconButton
import app.marlboroadvance.mpvex.ui.browser.components.SelectionAction
import app.marlboroadvance.mpvex.ui.browser.components.SelectionToolbar
import app.marlboroadvance.mpvex.ui.browser.components.SelectionToolbarDefaults
import app.marlboroadvance.mpvex.ui.browser.components.selectionToolbarScroll
import app.marlboroadvance.mpvex.ui.browser.selection.SelectionHaptics
import app.marlboroadvance.mpvex.ui.browser.selection.playVideosAsQueue
import androidx.compose.ui.unit.Dp
import app.marlboroadvance.mpvex.ui.browser.selection.SelectionManager
import app.marlboroadvance.mpvex.ui.browser.selection.SelectionSummary
import app.marlboroadvance.mpvex.ui.browser.components.rememberActionFeedbackState
import app.marlboroadvance.mpvex.ui.browser.selection.rememberSelectionManager
import app.marlboroadvance.mpvex.ui.browser.states.EmptyState
import app.marlboroadvance.mpvex.ui.browser.states.DelayedLoadingIndicator
import app.marlboroadvance.mpvex.ui.player.PlayerActivity
import app.marlboroadvance.mpvex.ui.utils.rememberNavigator
import app.marlboroadvance.mpvex.ui.utils.readableContentWidth
import app.marlboroadvance.mpvex.utils.media.ExternalSubtitleIndex
import app.marlboroadvance.mpvex.utils.media.MediaUtils
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import my.nanihadesuka.compose.LazyColumnScrollbar
import app.marlboroadvance.mpvex.ui.browser.components.browserScrollbarSettings
import org.koin.compose.koinInject
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

@Serializable
data class PlaylistDetailScreen(val playlistId: Int) : Screen {
  @OptIn(ExperimentalMaterial3Api::class)
  @Composable
  override fun Content() {
    val context = LocalContext.current
    val navigator = rememberNavigator()
    val coroutineScope = rememberCoroutineScope()

    val viewModel: PlaylistDetailViewModel = viewModel(
        key = "PlaylistDetailViewModel_$playlistId",
        factory = PlaylistDetailViewModel.factory(context.applicationContext as android.app.Application, playlistId),
      )

    val playlist by viewModel.playlist.collectAsStateWithLifecycle()
    val browserPreferences = koinInject<BrowserPreferences>()
    val appearancePreferences = koinInject<app.marlboroadvance.mpvex.preferences.AppearancePreferences>()
    val videoItems by viewModel.videoItems.collectAsStateWithLifecycle()
    val videos = videoItems.map { it.video }
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    val showSubtitleIndicator by browserPreferences.showSubtitleIndicator.collectAsState()

    val unlimitedNameLines by appearancePreferences.unlimitedNameLines.collectAsState()
    val showThumbnails by browserPreferences.showVideoThumbnails.collectAsState()
    val showVideoExtension by browserPreferences.showVideoExtension.collectAsState()
    val showSizeChip by browserPreferences.showSizeChip.collectAsState()
    val showResolutionChip by browserPreferences.showResolutionChip.collectAsState()
    val showFramerateInResolution by browserPreferences.showFramerateInResolution.collectAsState()
    val showProgressBar by browserPreferences.showProgressBar.collectAsState()
    val showDateChip by browserPreferences.showDateChip.collectAsState()
    val showUnplayedOldVideoLabel by appearancePreferences.showUnplayedOldVideoLabel.collectAsState()
    val unplayedOldVideoDays by appearancePreferences.unplayedOldVideoDays.collectAsState()

    val videoCardSettings = remember(
      unlimitedNameLines, showThumbnails, showVideoExtension, showSizeChip,
      showResolutionChip, showFramerateInResolution, showProgressBar,
      showDateChip, showUnplayedOldVideoLabel, unplayedOldVideoDays
    ) {
      app.marlboroadvance.mpvex.ui.browser.cards.VideoCardSettings(
        unlimitedNameLines = unlimitedNameLines,
        showThumbnails = showThumbnails,
        showVideoExtension = showVideoExtension,
        showSizeChip = showSizeChip,
        showResolutionChip = showResolutionChip,
        showFramerateInResolution = showFramerateInResolution,
        showProgressBar = showProgressBar,
        showDateChip = showDateChip,
        showUnplayedOldVideoLabel = showUnplayedOldVideoLabel,
        unplayedOldVideoDays = unplayedOldVideoDays
      )
    }

    val feedback = rememberActionFeedbackState()

    val selectionManager = rememberSelectionManager(
      items = videoItems,
      getId = { it.playlistItem.id },
      onDeleteItems = { itemsToDelete, _ ->
        viewModel.removePlaylistItems(itemsToDelete.map { it.playlistItem })
        Pair(itemsToDelete.size, 0)
      },
      onOperationComplete = { viewModel.refresh() },
      feedback = feedback,
    )

    val listState = rememberLazyListState()
    val deleteDialogOpen = rememberSaveable { mutableStateOf(false) }
    var showUrlDialog by rememberSaveable { mutableStateOf(false) }
    var urlDialogContent by rememberSaveable { mutableStateOf("") }
    var isReorderMode by rememberSaveable { mutableStateOf(false) }
    // Each drop saves the order. This covers leaving in the middle of a drag.
    DisposableEffect(isReorderMode, viewModel) { onDispose { viewModel.saveOrder() } }
    var toolbarExpanded by rememberSaveable { mutableStateOf(true) }
    SideEffect(selectionManager.isInSelectionMode) {
      if (selectionManager.isInSelectionMode) toolbarExpanded = true
    }
    SelectionHaptics(selectionManager)

    BackHandler(enabled = selectionManager.isInSelectionMode || isReorderMode) {
      when {
        isReorderMode -> isReorderMode = false
        selectionManager.isInSelectionMode -> selectionManager.clear()
      }
    }

    val urlCopiedText = stringResource(R.string.url_copied)

    val extractAudio = app.marlboroadvance.mpvex.ui.browser.sheets.rememberExtractAudioController()
    app.marlboroadvance.mpvex.ui.browser.sheets.ExtractAudioHost(extractAudio)

    // Compact titles use the small pinned bar; otherwise the name wraps in a taller, collapsing one.
    val compactTitles by appearancePreferences.compactTitles.collectAsState()
    val scrollBehavior =
      if (compactTitles) {
        TopAppBarDefaults.pinnedScrollBehavior(listState)
      } else {
        TopAppBarDefaults.exitUntilCollapsedScrollBehavior(canScroll = { !selectionManager.isInSelectionMode })
      }
    // Pull to refresh waits until the bar is fully expanded, or it would take the drag that reopens it.
    val isBarExpanded by remember(scrollBehavior) { computedStateOf { scrollBehavior.state.collapsedFraction == 0f } }

    Scaffold(
      modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
      topBar = {
        val selectionSummary =
          if (selectionManager.isInSelectionMode) {
            remember(selectionManager, selectionManager.state) {
              SelectionSummary.ofVideos(context, selectionManager.getSelectedItems().map { it.video })
            }
          } else {
            null
          }
        BrowserTopBar(
          scrollBehavior = scrollBehavior,
          wrapTitle = !compactTitles,
          title = playlist?.name ?: stringResource(R.string.playlist_default_title),
          subtitle = if (videos.isEmpty()) null else pluralStringResource(R.plurals.card_video_count, videos.size, videos.size),
          isInSelectionMode = selectionManager.isInSelectionMode,
          selectionSummary = selectionSummary,
          selectedCount = selectionManager.selectedCount,
          totalCount = videos.size,
          onBackClick = {
            when {
              isReorderMode -> isReorderMode = false
              selectionManager.isInSelectionMode -> selectionManager.clear()
              else -> navigator.goBack()
            }
          },
          onCancelSelection = { selectionManager.clear() },
          isSingleSelection = selectionManager.isSingleSelection,
          // Selection actions live in the floating SelectionToolbar.
          onSelectAll = { selectionManager.selectAll() },
          onDeselectAll = { selectionManager.clear() },
          additionalActions = {
            when {
              isReorderMode -> {
                TopBarIconButton(
                  icon = ImageVector.vectorResource(R.drawable.ic_sym_check_fill),
                  contentDescription = stringResource(R.string.cd_reorder_done),
                  onClick = { isReorderMode = false },
                  containerColor = MaterialTheme.colorScheme.primary,
                  contentColor = MaterialTheme.colorScheme.onPrimary,
                )
              }
              !selectionManager.isInSelectionMode && videos.isNotEmpty() -> {
                Row(verticalAlignment = Alignment.CenterVertically) {
                  if (playlist?.isM3uPlaylist != true) {
                    TopBarIconButton(
                      icon = ImageVector.vectorResource(R.drawable.ic_sym_swap_vert_fill),
                      contentDescription = stringResource(R.string.cd_reorder),
                      onClick = { isReorderMode = true },
                    )
                    Spacer(Modifier.width(MaterialTheme.spacing.smaller))
                  }

                  Button(
                    onClick = {
                      if (playlist?.isM3uPlaylist == true) {
                        val mostRecentlyPlayedItem = videoItems.filter { it.playlistItem.lastPlayedAt > 0 }.maxByOrNull { it.playlistItem.lastPlayedAt }
                        val itemToPlay = mostRecentlyPlayedItem ?: videoItems.firstOrNull()
                        if (itemToPlay != null) {
                          coroutineScope.launch { viewModel.updatePlayHistory(itemToPlay.video.path) }
                          MediaUtils.playFile(itemToPlay.video, context, "m3u_playlist")
                        }
                      } else if (videos.isNotEmpty()) {
                          val firstVideo = videos.first()
                          val intent = Intent(Intent.ACTION_VIEW, firstVideo.uri).apply {
                              setClass(context, PlayerActivity::class.java)
                              putExtra("internal_launch", true)
                              putParcelableArrayListExtra("playlist", ArrayList(videos.map { it.uri }))
                              putExtra("playlist_index", 0)
                              putExtra("launch_source", "playlist")
                              putExtra("title", firstVideo.displayName)
                              putExtra("absolute_path", firstVideo.path)
                              putExtra("video_id", firstVideo.id)
                              putExtra("date_modified", firstVideo.dateModified)
                              putExtra("size", firstVideo.size)
                          }
                          context.startActivity(intent)
                      }
                    },
                    shapes = ButtonDefaults.shapes(shape = MaterialTheme.shapes.medium)
                  ) {
                    Icon(ImageVector.vectorResource(R.drawable.ic_sym_play_arrow_fill), contentDescription = null, Modifier.size(18.dp))
                    Spacer(Modifier.width(MaterialTheme.spacing.smaller))
                    Text(stringResource(R.string.play_all), style = MaterialTheme.typography.labelLargeEmphasized)
                  }
                }
              }
            }
          },
        )
      }
    ) { padding ->
     Box(
       modifier =
         Modifier
           .fillMaxSize()
           .selectionToolbarScroll(
             onExpand = { toolbarExpanded = true },
             onCollapse = { toolbarExpanded = false },
           ),
     ) {
      PullRefreshBox(
        isRefreshing = remember { mutableStateOf(false) },
        enabled = !selectionManager.isInSelectionMode && !isReorderMode && isBarExpanded,
        listState = listState,
        modifier = Modifier.fillMaxSize().padding(padding),
        onRefresh = { viewModel.refreshNow() },
      ) {
        PlaylistVideoListContent(
          videoItems = videoItems,
          isLoading = isLoading && videoItems.isEmpty(),
          selectionManager = selectionManager,
          videoCardSettings = videoCardSettings,
          isM3uPlaylist = playlist?.isM3uPlaylist == true,
          isReorderMode = isReorderMode,
          onMoveItem = viewModel::moveItem,
          onMoveFinished = viewModel::saveOrder,
          onVideoItemClick = { item ->
            if (selectionManager.isInSelectionMode) selectionManager.toggle(item)
            else {
              coroutineScope.launch { viewModel.updatePlayHistory(item.video.path) }
              val startIndex = videoItems.indexOfFirst { it.playlistItem.id == item.playlistItem.id }
              if (startIndex >= 0) {
                if (videos.size == 1) MediaUtils.playFile(item.video, context, "playlist_detail")
                else {
                  val targetVideo = videos[startIndex]
                  val intent = Intent(Intent.ACTION_VIEW, targetVideo.uri).apply {
                      setClass(context, PlayerActivity::class.java)
                      putExtra("internal_launch", true)
                      putExtra("playlist_index", startIndex)
                      putExtra("launch_source", "playlist")
                      putExtra("playlist_id", playlistId)
                      putExtra("title", targetVideo.displayName)
                      putExtra("absolute_path", targetVideo.path)
                      putExtra("video_id", targetVideo.id)
                      putExtra("date_modified", targetVideo.dateModified)
                      putExtra("size", targetVideo.size)
                  }
                  context.startActivity(intent)
                }
              } else MediaUtils.playFile(item.video, context, "playlist_detail")
            }
          },
          onVideoItemLongClick = { selectionManager.toggle(it) },
          listState = listState,
          modifier = Modifier.fillMaxSize(),
          bottomPadding =
            if (selectionManager.isInSelectionMode) SelectionToolbarDefaults.contentBottomPadding() else MaterialTheme.spacing.larger,
        )
      }

      // Selection toolbar: Play the selected items in order, Share, Remove from playlist.
      val isM3u = playlist?.isM3uPlaylist == true
      val isSingle = selectionManager.isSingleSelection
      val playLabel = stringResource(R.string.cd_play)
      val shareLabel = stringResource(R.string.generic_share)
      val removeLabel = stringResource(R.string.remove)
      val infoLabel = stringResource(R.string.info)
      val extractLabel = stringResource(R.string.extract_audio)
      SelectionToolbar(
        visible = selectionManager.isInSelectionMode && !isReorderMode,
        expanded = toolbarExpanded,
        modifier = Modifier.align(Alignment.BottomCenter),
        primaryAction =
          SelectionAction(ImageVector.vectorResource(R.drawable.ic_sym_play_arrow_fill), playLabel, {
            val selected = selectionManager.getSelectedItems().map { it.video }
            playVideosAsQueue(context, selected)
            selectionManager.clear()
          }),
        actions = buildList {
          if (!isM3u) {
            add(
              SelectionAction(ImageVector.vectorResource(R.drawable.ic_sym_share_fill), shareLabel, {
                MediaUtils.shareVideos(context, selectionManager.getSelectedItems().map { it.video })
              }),
            )
          }
          if (isSingle) {
            add(
              SelectionAction(ImageVector.vectorResource(R.drawable.ic_sym_info_fill), infoLabel, {
                val item = selectionManager.getSelectedItems().firstOrNull()
                if (item != null) {
                  if (isM3u) {
                    urlDialogContent = item.video.path
                    showUrlDialog = true
                  } else {
                    context.startActivity(
                      app.marlboroadvance.mpvex.ui.mediainfo.MediaInfoActivity.createIntent(context, item.video.uri, item.video.path),
                    )
                  }
                  selectionManager.clear()
                }
              }),
            )
          }
          add(SelectionAction(ImageVector.vectorResource(R.drawable.ic_sym_do_not_disturb_on_fill), removeLabel, { deleteDialogOpen.value = true }, destructive = true))
        },
        overflowActions = buildList {
          if (isSingle && !isM3u) {
            add(
              SelectionAction(
                ImageVector.vectorResource(R.drawable.ic_sym_music_note),
                extractLabel,
                {
                  if (extractAudio.open(selectionManager.getSelectedItems().singleOrNull()?.video)) {
                    selectionManager.clear()
                  }
                },
                enabled = !extractAudio.isRunning,
              ),
            )
          }
        },
      )
     }
    }

    if (deleteDialogOpen.value) {
        AlertDialog(
            onDismissRequest = { deleteDialogOpen.value = false },
            title = { Text(stringResource(R.string.dialog_remove_from_playlist_title)) },
            text = { Text(stringResource(R.string.dialog_remove_from_playlist_message), style = MaterialTheme.typography.bodyMedium) },
            confirmButton = {
              TextButton(onClick = { selectionManager.deleteSelected(); deleteDialogOpen.value = false }, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(R.string.remove), color = MaterialTheme.colorScheme.error)
              }
            },
            dismissButton = { TextButton(onClick = { deleteDialogOpen.value = false }, shapes = ButtonDefaults.shapes()) { Text(stringResource(R.string.cancel)) } },
            shape = MaterialTheme.shapes.extraLarge
        )
    }

    if (showUrlDialog) {
      StreamUrlDialog(
        url = urlDialogContent,
        onDismiss = { showUrlDialog = false },
        onCopy = {
          val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
          cm.setPrimaryClip(ClipData.newPlainText("URL", urlDialogContent))
          feedback.show(urlCopiedText)
        }
      )
    }
  }
}

@Composable
private fun PlaylistVideoListContent(
  videoItems: List<PlaylistVideoItem>,
  isLoading: Boolean,
  selectionManager: SelectionManager<PlaylistVideoItem, Int>,
  videoCardSettings: app.marlboroadvance.mpvex.ui.browser.cards.VideoCardSettings,
  isReorderMode: Boolean,
  onMoveItem: (Int, Int) -> Unit,
  onMoveFinished: () -> Unit,
  onVideoItemClick: (PlaylistVideoItem) -> Unit,
  onVideoItemLongClick: (PlaylistVideoItem) -> Unit,
  listState: LazyListState,
  modifier: Modifier = Modifier,
  isM3uPlaylist: Boolean = false,
  bottomPadding: Dp = MaterialTheme.spacing.larger,
) {
  val gesturePreferences = koinInject<GesturePreferences>()
  val browserPreferences = koinInject<BrowserPreferences>()
  val tapThumbnailToSelect by gesturePreferences.tapThumbnailToSelect.collectAsState()
  val showSubtitleIndicator by browserPreferences.showSubtitleIndicator.collectAsState()
  // Collected once here instead of in every row.
  val subtitleIndexVersion by ExternalSubtitleIndex.version.collectAsStateWithLifecycle()

  val mostRecentlyPlayedItem = remember(videoItems) {
    videoItems.filter { it.playlistItem.lastPlayedAt > 0 }.maxByOrNull { it.playlistItem.lastPlayedAt }
  }

  if (isLoading) {
    DelayedLoadingIndicator(modifier = modifier)
  } else if (videoItems.isEmpty()) {
    EmptyState(icon = ImageVector.vectorResource(R.drawable.ic_sym_playlist_add_fill), title = stringResource(R.string.empty_playlist), message = stringResource(R.string.empty_playlist_message), modifier = modifier.fillMaxSize())
  } else {
    val reorderableState = rememberReorderableLazyListState(listState) { from, to ->
        if (isReorderMode) onMoveItem(from.index, to.index)
    }

    // Worked out once for the list instead of in every row.
    val cardDimens = rememberBrowserCardDimens()

    LazyColumnScrollbar(
      state = listState,
      settings = browserScrollbarSettings(),
      modifier = modifier.fillMaxSize(),
    ) {
      LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().readableContentWidth(),
        contentPadding = PaddingValues(top = MaterialTheme.spacing.small, start = MaterialTheme.spacing.small, end = MaterialTheme.spacing.small, bottom = bottomPadding),
        // Video rows carry their own 8dp padding, so only a small gap is needed.
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
      ) {
        items(count = videoItems.size, key = { videoItems[it].playlistItem.id }, contentType = { "video" }) { index ->
          ReorderableItem(reorderableState, key = videoItems[index].playlistItem.id) { isDragging ->
            val item = videoItems[index]
            val elevation = animateDpAsState(if (isDragging) Elevation.dragged else 0.dp, label = "drag_elevation")
            // Changes twice per drag (lifted, settled), unlike the animated elevation itself.
            val isLifted by remember(elevation) { computedStateOf { elevation.value > 0.dp } }
            // Rounded only while lifted, so the resting row keeps its own corners.
            val rowShape = if (isLifted) MaterialTheme.shapes.large else RectangleShape

            Surface(
                // The row paints its own container, so only a shadow can show the lift. It is read
                // while drawing, so the animation doesn't recompose the row being dragged.
                modifier = Modifier.graphicsLayer {
                  shadowElevation = elevation.value.toPx()
                  shape = rowShape
                },
                shape = rowShape,
                color = MaterialTheme.colorScheme.surface
            ) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  val isSelected by remember(selectionManager, item.playlistItem.id) {
                    derivedStateOf { selectionManager.isSelected(item) }
                  }
                  VideoCard(
                    video = item.video,
                    settings = videoCardSettings,
                    progressPercentage = if (item.playlistItem.lastPosition > 0 && item.video.duration > 0) item.playlistItem.lastPosition.toFloat() / item.video.duration.toFloat() else null,
                    isRecentlyPlayed = item.playlistItem.id == mostRecentlyPlayedItem?.playlistItem?.id,
                    isSelected = isSelected,
                    onClick = { onVideoItemClick(item) },
                    onLongClick = { onVideoItemLongClick(item) },
                    onThumbClick = if (tapThumbnailToSelect) {
                      { onVideoItemLongClick(item) }
                    } else {
                      null
                    },
                    showSubtitleIndicator = showSubtitleIndicator,
                    subtitleIndexVersion = subtitleIndexVersion,
                    modifier = Modifier.weight(1f),
                    groupPosition = videoCardGroupPosition(
                      hasPrevious = index > 0,
                      hasNext = index < videoItems.lastIndex,
                    ),
                    inSelectionMode = selectionManager.isInSelectionMode,
                    dimens = cardDimens,
                  )

                  if (isReorderMode) {
                    // Screen readers can't drag, so the handle also offers the moves as actions.
                    val moveUpLabel = stringResource(R.string.cd_move_up)
                    val moveDownLabel = stringResource(R.string.cd_move_down)
                    val moveActions = Modifier.semantics {
                      customActions = buildList {
                        if (index > 0) add(CustomAccessibilityAction(moveUpLabel) { onMoveItem(index, index - 1); onMoveFinished(); true })
                        if (index < videoItems.lastIndex) add(CustomAccessibilityAction(moveDownLabel) { onMoveItem(index, index + 1); onMoveFinished(); true })
                      }
                    }
                    IconButton(onClick = { }, modifier = Modifier.size(MaterialTheme.spacing.extraLarge).draggableHandle(onDragStopped = onMoveFinished).then(moveActions), shapes = IconButtonDefaults.shapes()) {
                      Icon(ImageVector.vectorResource(R.drawable.ic_sym_drag_handle_fill), contentDescription = stringResource(R.string.cd_drag_to_reorder), tint = MaterialTheme.colorScheme.primary)
                    }
                  }
                }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun StreamUrlDialog(url: String, onDismiss: () -> Unit, onCopy: () -> Unit) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.dialog_stream_url_title)) },
    text = { Text(text = url, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.fillMaxWidth()) },
    confirmButton = {
      TextButton(onClick = { onCopy(); onDismiss() }, shapes = ButtonDefaults.shapes()) {
        Icon(ImageVector.vectorResource(R.drawable.ic_sym_content_copy_fill), contentDescription = null, Modifier.size(18.dp))
        Spacer(Modifier.width(MaterialTheme.spacing.smaller))
        Text(stringResource(R.string.copy))
      }
    },
    dismissButton = { TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) { Text(stringResource(R.string.close)) } },
    shape = MaterialTheme.shapes.extraLarge
  )
}
