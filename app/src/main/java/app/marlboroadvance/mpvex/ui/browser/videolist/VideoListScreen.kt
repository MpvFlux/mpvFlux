package app.marlboroadvance.mpvex.ui.browser.videolist

import androidx.compose.runtime.computedStateOf
import app.marlboroadvance.mpvex.ui.browser.cards.ContinueWatchingCard
import app.marlboroadvance.mpvex.ui.browser.cards.rememberBrowserCardDimens
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.material3.MotionScheme
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.node.Ref
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.IntOffset
import app.marlboroadvance.mpvex.ui.browser.states.NoSearchResultsState
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import android.content.Intent
import android.os.Environment
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.animation.EnterExitState
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import app.marlboroadvance.mpvex.ui.browser.cards.videoCardGroupPosition
import app.marlboroadvance.mpvex.ui.browser.sheets.rememberSortOrderLabels
import app.marlboroadvance.mpvex.ui.browser.sheets.SortOption
import app.marlboroadvance.mpvex.ui.utils.fadeThroughTransition
import app.marlboroadvance.mpvex.ui.utils.readableContentWidth
import app.marlboroadvance.mpvex.utils.media.OpenDocumentTreeContract
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import app.marlboroadvance.mpvex.ui.browser.components.ThumbnailPrefetchEffect
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.first
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.unit.dp
import app.marlboroadvance.mpvex.ui.theme.spacing
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import app.marlboroadvance.mpvex.domain.media.model.Video
import app.marlboroadvance.mpvex.domain.thumbnail.ThumbnailRepository
import app.marlboroadvance.mpvex.preferences.AppearancePreferences
import app.marlboroadvance.mpvex.preferences.BrowserPreferences
import app.marlboroadvance.mpvex.preferences.DecoderPreferences
import app.marlboroadvance.mpvex.preferences.GesturePreferences
import app.marlboroadvance.mpvex.preferences.PlayerPreferences
import app.marlboroadvance.mpvex.preferences.SortOrder
import app.marlboroadvance.mpvex.preferences.VideoSortType
import app.marlboroadvance.mpvex.preferences.preference.collectAsState
import app.marlboroadvance.mpvex.presentation.Screen
import app.marlboroadvance.mpvex.presentation.components.pullrefresh.PullRefreshBox
import app.marlboroadvance.mpvex.ui.browser.cards.VideoCard
import app.marlboroadvance.mpvex.ui.browser.components.SelectionAction
import app.marlboroadvance.mpvex.ui.browser.components.SelectionToolbar
import app.marlboroadvance.mpvex.ui.browser.components.SelectionToolbarDefaults
import app.marlboroadvance.mpvex.ui.browser.dialogs.CopyOrMoveSheet
import app.marlboroadvance.mpvex.ui.browser.selection.SelectionHaptics
import app.marlboroadvance.mpvex.ui.browser.components.selectionToolbarScroll
import app.marlboroadvance.mpvex.ui.browser.components.BrowserTopBar
import app.marlboroadvance.mpvex.ui.browser.dialogs.AddToPlaylistSheet
import app.marlboroadvance.mpvex.ui.browser.dialogs.DeleteConfirmationSheet
import app.marlboroadvance.mpvex.ui.browser.dialogs.DeleteProgressDialog
import app.marlboroadvance.mpvex.ui.browser.dialogs.FileOperationProgressDialog
import app.marlboroadvance.mpvex.ui.browser.dialogs.FolderPickerSheet
import app.marlboroadvance.mpvex.ui.browser.dialogs.LoadingDialog
import app.marlboroadvance.mpvex.ui.browser.dialogs.RenameSheet
import app.marlboroadvance.mpvex.ui.browser.sheets.SortBottomSheet
import app.marlboroadvance.mpvex.ui.browser.dialogs.VisibilityToggle
import app.marlboroadvance.mpvex.ui.browser.selection.SelectionManager
import app.marlboroadvance.mpvex.ui.browser.selection.SelectionSummary
import app.marlboroadvance.mpvex.ui.browser.components.rememberActionFeedbackState
import app.marlboroadvance.mpvex.ui.browser.selection.rememberSelectionManager
import app.marlboroadvance.mpvex.ui.browser.sheets.LinkTargetSheet
import app.marlboroadvance.mpvex.repository.introdb.canLinkVideo
import app.marlboroadvance.mpvex.ui.browser.sheets.MarkAsHost
import app.marlboroadvance.mpvex.ui.browser.states.EmptyState
import app.marlboroadvance.mpvex.ui.browser.states.DelayedLoadingIndicator
import app.marlboroadvance.mpvex.ui.browser.states.ErrorState
import app.marlboroadvance.mpvex.ui.utils.rememberNavigator
import app.marlboroadvance.mpvex.utils.media.CopyPasteOps
import app.marlboroadvance.mpvex.utils.media.ExternalSubtitleIndex
import app.marlboroadvance.mpvex.utils.media.MediaUtils
import app.marlboroadvance.mpvex.utils.sort.SortUtils
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import app.marlboroadvance.mpvex.ui.browser.components.FadingLazyColumnScrollbar
import app.marlboroadvance.mpvex.ui.browser.components.holdDrawUntil
import org.koin.compose.koinInject
import java.io.File
import kotlin.math.roundToInt
import app.marlboroadvance.mpvex.R

@Serializable
data class VideoListScreen(
  private val bucketId: String,
  private val folderName: String,
) : Screen {
  @OptIn(ExperimentalMaterial3ExpressiveApi::class)
  @Composable
  override fun Content() {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val navigator = rememberNavigator()
    val browserPreferences = koinInject<BrowserPreferences>()
    val appearancePreferences = koinInject<AppearancePreferences>()
    val decoderPreferences = koinInject<DecoderPreferences>()
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current

    // ViewModel
    val viewModel: VideoListViewModel =
      viewModel(
        key = "VideoListViewModel_$bucketId",
        factory = VideoListViewModel.factory(context.applicationContext as android.app.Application, bucketId),
      )
    val videosWithPlaybackInfo by viewModel.videosWithPlaybackInfo.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    val loadError by viewModel.loadError.collectAsStateWithLifecycle()
    val isLeaving by viewModel.isLeaving.collectAsStateWithLifecycle()
    val recentlyPlayedFilePath by viewModel.recentlyPlayedFilePath.collectAsStateWithLifecycle()
    val lastPlayedInFolderPath by viewModel.lastPlayedInFolderPath.collectAsStateWithLifecycle()
    val showSubtitleIndicator by browserPreferences.showSubtitleIndicator.collectAsState()

    // VideoCard settings
    val unlimitedNameLines by appearancePreferences.unlimitedNameLines.collectAsState()
    val showThumbnails by browserPreferences.showVideoThumbnails.collectAsState()
    val showVideoExtension by browserPreferences.showVideoExtension.collectAsState()
    val showSizeChip by browserPreferences.showSizeChip.collectAsState()
    val showResolutionChip by browserPreferences.showResolutionChip.collectAsState()
    val showFramerateInResolution by browserPreferences.showFramerateInResolution.collectAsState()
    val showProgressBar by browserPreferences.showProgressBar.collectAsState()
    val showDateChip by browserPreferences.showDateChip.collectAsState()
    val showDecoderChip by browserPreferences.showDecoderChip.collectAsState()
    val tryHwDecoding by decoderPreferences.tryHWDecoding.collectAsState()
    val showUnplayedOldVideoLabel by appearancePreferences.showUnplayedOldVideoLabel.collectAsState()
    val unplayedOldVideoDays by appearancePreferences.unplayedOldVideoDays.collectAsState()

    val videoCardSettings = remember(
      unlimitedNameLines, showThumbnails, showVideoExtension, showSizeChip,
      showResolutionChip, showFramerateInResolution, showProgressBar,
      showDateChip, showDecoderChip, tryHwDecoding, showUnplayedOldVideoLabel, unplayedOldVideoDays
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
        showDecoderChip = showDecoderChip,
        tryHwDecoding = tryHwDecoding,
        showUnplayedOldVideoLabel = showUnplayedOldVideoLabel,
        unplayedOldVideoDays = unplayedOldVideoDays
      )
    }

    // Sorting
    val videoSortType by browserPreferences.videoSortType.collectAsState()
    val videoSortOrder by browserPreferences.videoSortOrder.collectAsState()
    val allSortedVideosWithInfo =
      remember(videosWithPlaybackInfo, videoSortType, videoSortOrder) {
        val infoById = videosWithPlaybackInfo.associateBy { it.video.id }
        val sortedVideos = SortUtils.sortVideos(videosWithPlaybackInfo.map { it.video }, videoSortType, videoSortOrder)
        sortedVideos.map { video ->
          infoById[video.id] ?: VideoWithPlaybackInfo(video)
        }
      }

    // Search filters the folder's already-loaded videos in memory by filename only.
    var searchActive by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    val sortedVideosWithInfo = remember(allSortedVideosWithInfo, searchQuery) {
      val query = searchQuery.trim()
      if (query.isEmpty()) {
        allSortedVideosWithInfo
      } else {
        allSortedVideosWithInfo.filter { it.video.displayName.contains(query, ignoreCase = true) }
      }
    }
    val noSearchResults =
      searchQuery.isNotBlank() && sortedVideosWithInfo.isEmpty() && allSortedVideosWithInfo.isNotEmpty()

    // Top bar subtitle, e.g. "12 videos · 8 watched" (M3 Expressive top app bar subtitle).
    val videoCountLabel = pluralStringResource(
      R.plurals.card_video_count,
      sortedVideosWithInfo.size,
      sortedVideosWithInfo.size,
    )
    val watchedCount = remember(sortedVideosWithInfo) { sortedVideosWithInfo.count { it.isWatched } }
    val watchedLabel = stringResource(R.string.topbar_subtitle_watched, videoCountLabel, watchedCount)
    val topBarSubtitle = when {
      sortedVideosWithInfo.isEmpty() -> null
      watchedCount > 0 -> watchedLabel
      else -> videoCountLabel
    }

    val playerPreferences = koinInject<PlayerPreferences>()
    val onlineSkipTimes by playerPreferences.onlineSkipTimes.collectAsState()
    val linkedShows by playerPreferences.linkedShows.collectAsState()
    val linkShowOpen = rememberSaveable { mutableStateOf(false) }

    val feedback = rememberActionFeedbackState()

    // Selection manager
    val sortedVideos = remember(sortedVideosWithInfo) { sortedVideosWithInfo.map { it.video } }
    val selectionManager =
      rememberSelectionManager(
        items = sortedVideos,
        getId = { it.id },
        onDeleteItems = { items, _ -> viewModel.deleteVideosWithProgress(items) },
        onRenameItem = { video, newName -> viewModel.renameVideo(video, newName) },
        feedback = feedback,
        deletedMessage = R.plurals.delete_result_videos,
      )
    val deleteProgress by viewModel.deleteProgress.collectAsStateWithLifecycle()

    // UI State
    val isRefreshing = remember { mutableStateOf(false) }
    val sortDialogOpen = rememberSaveable { mutableStateOf(false) }
    val deleteDialogOpen = rememberSaveable { mutableStateOf(false) }
    val markAsOpen = rememberSaveable { mutableStateOf(false) }
    val renameDialogOpen = rememberSaveable { mutableStateOf(false) }
    val addToPlaylistDialogOpen = rememberSaveable { mutableStateOf(false) }
    val copyOrMoveOpen = rememberSaveable { mutableStateOf(false) }

    // Copy/Move state
    val folderPickerOpen = rememberSaveable { mutableStateOf(false) }
    val operationType = remember { mutableStateOf<CopyPasteOps.OperationType?>(null) }
    val progressDialogOpen = rememberSaveable { mutableStateOf(false) }
    val treePickerLauncher =
      rememberLauncherForActivityResult(OpenDocumentTreeContract()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val selectedVideos = selectionManager.getSelectedItems()
        if (selectedVideos.isEmpty() || operationType.value == null) return@rememberLauncherForActivityResult

        val _ = runCatching {
          context.contentResolver.takePersistableUriPermission(
            uri,
            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
          )
        }

        progressDialogOpen.value = true
        coroutineScope.launch {
          when (operationType.value) {
            is CopyPasteOps.OperationType.Copy -> {
              CopyPasteOps.copyFilesToTreeUri(context, selectedVideos, uri)
            }

            is CopyPasteOps.OperationType.Move -> {
              CopyPasteOps.moveFilesToTreeUri(context, selectedVideos, uri)
            }

            else -> {}
          }
        }
      }

    // Private space state
    val movingToPrivateSpace = rememberSaveable { mutableStateOf(false) }
    val showPrivateSpaceCompletionDialog = rememberSaveable { mutableStateOf(false) }
    val privateSpaceMovedCount = remember { mutableIntStateOf(0) }

    val displayFolderName = videosWithPlaybackInfo.firstOrNull()?.video?.bucketDisplayName ?: folderName

    // Selection toolbar state. It collapses to just the Delete FAB while scrolling down.
    val showFloatingBottomBar = selectionManager.isInSelectionMode
    var toolbarExpanded by rememberSaveable { mutableStateOf(true) }
    SideEffect(selectionManager.isInSelectionMode) {
      if (selectionManager.isInSelectionMode) toolbarExpanded = true
    }
    SelectionHaptics(selectionManager)

    DisposableEffect(lifecycleOwner) {
      val observer =
        LifecycleEventObserver { _, event ->
          if (event == Lifecycle.Event.ON_RESUME) {
            viewModel.ensureDataLoaded()
          }
        }
      lifecycleOwner.lifecycle.addObserver(observer)
      onDispose {
        lifecycleOwner.lifecycle.removeObserver(observer)
      }
    }

    // False until the first enter transition has finished. Saved with the back-stack entry, so
    // coming back to this screen shows the list at once.
    var hasEntered by rememberSaveable { mutableStateOf(false) }
    val navTransition = LocalNavAnimatedContentScope.current.transition
    LaunchedEffect(navTransition) {
      snapshotFlow { navTransition.currentState }.first { it == EnterExitState.Visible }
      hasEntered = true
    }

    // On return, videos deleted outside the app are dropped before anything is drawn. Not on the
    // first open: holding the draw there would stall the enter transition.
    val view = LocalView.current
    LifecycleStartEffect(viewModel) {
      val check = viewModel.onScreenStarted()
      if (hasEntered) view.holdDrawUntil(check)
      onStopOrDispose { viewModel.onScreenStopped() }
    }

    // The folder lost its last video (move/delete): it is gone from the folder list, so leave it.
    // While the move/copy result dialog is open we wait: leaving happens when it is dismissed.
    val leaveAfterOperationDialog = remember { mutableStateOf(false) }
    LaunchedEffect(viewModel) {
      viewModel.folderEmptied.collect {
        if (operationType.value != null) {
          leaveAfterOperationDialog.value = true
        } else {
          selectionManager.clear()
          navigator.close(this@VideoListScreen)
        }
      }
    }

    BackHandler(enabled = selectionManager.isInSelectionMode) {
      selectionManager.clear()
    }
    // Back closes search first (selection, when active, takes the back press before this).
    BackHandler(enabled = searchActive && !selectionManager.isInSelectionMode) {
      searchActive = false
      searchQuery = ""
    }

    val focusManager = LocalFocusManager.current

    val extractAudio = app.marlboroadvance.mpvex.ui.browser.sheets.rememberExtractAudioController()

    // Compact titles use the small pinned bar; otherwise the name wraps in a taller, collapsing one.
    val compactTitles by appearancePreferences.compactTitles.collectAsState()
    // Reported by the list, so the pinned bar knows when content is scrolled under it.
    var videoListState by remember { mutableStateOf<LazyListState?>(null) }
    val scrollBehavior =
      if (compactTitles) {
        TopAppBarDefaults.pinnedScrollBehavior(videoListState ?: rememberLazyListState())
      } else {
        TopAppBarDefaults.exitUntilCollapsedScrollBehavior(
          canScroll = { !selectionManager.isInSelectionMode && !searchActive },
        )
      }
    // Pull to refresh waits until the bar is fully expanded, or it would take the drag that reopens it.
    val isBarExpanded by remember(scrollBehavior) { computedStateOf { scrollBehavior.state.collapsedFraction == 0f } }

    Scaffold(
      modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
      topBar = {
        val selectionSummary =
          if (selectionManager.isInSelectionMode) {
            remember(selectionManager, selectionManager.state) {
              SelectionSummary.ofVideos(context, selectionManager.getSelectedItems())
            }
          } else {
            null
          }
        val selectedPath =
          if (onlineSkipTimes) selectionManager.getSelectedItems().singleOrNull()?.path else null
        BrowserTopBar(
          scrollBehavior = scrollBehavior,
          wrapTitle = !compactTitles,
          title = displayFolderName,
          subtitle = topBarSubtitle,
          isInSelectionMode = selectionManager.isInSelectionMode,
          selectionSummary = selectionSummary,
          selectedCount = selectionManager.selectedCount,
          totalCount = sortedVideosWithInfo.size,
          onBackClick = {
            if (selectionManager.isInSelectionMode) {
              selectionManager.clear()
            } else {
              navigator.goBack()
            }
          },
          onCancelSelection = { selectionManager.clear() },
          onSearchClick = { searchActive = true },
          searchActive = searchActive,
          searchQuery = searchQuery,
          onSearchQueryChange = { searchQuery = it },
          onSearchClose = {
            searchActive = false
            searchQuery = ""
          },
          searchPlaceholder = stringResource(R.string.search_videos),
          onSortClick = { sortDialogOpen.value = true },
          onSettingsClick = {
            navigator.navigate(app.marlboroadvance.mpvex.ui.preferences.PreferencesScreen)
          },
          isSingleSelection = selectionManager.isSingleSelection,
          // Single-video actions sit in the top bar (shown only when one video is selected);
          // everything else lives in the floating SelectionToolbar below.
          onInfoClick = {
            val video = selectionManager.getSelectedItems().firstOrNull()
            if (video != null) {
              context.startActivity(
                app.marlboroadvance.mpvex.ui.mediainfo.MediaInfoActivity.createIntent(context, video.uri, video.path),
              )
              selectionManager.clear()
            }
          },
          onExtractAudioClick = {
            if (extractAudio.open(selectionManager.getSelectedItems().singleOrNull())) {
              selectionManager.clear()
            }
          },
          extractAudioEnabled = !extractAudio.isRunning,
          onLinkShowClick =
            if (selectedPath != null && (selectedPath in linkedShows || canLinkVideo(selectedPath))) {
              { linkShowOpen.value = true }
            } else {
              null
            },
          linkShowLabel =
            stringResource(if (selectedPath in linkedShows) R.string.link_show_change else R.string.link_show_title),
          showSelectAllWithActions = true,
          onSelectAll = { selectionManager.selectAll() },
          onDeselectAll = { selectionManager.clear() },
        )
      },
    ) { padding ->
      app.marlboroadvance.mpvex.ui.browser.sheets.ExtractAudioHost(extractAudio)
      val autoScrollToLastPlayed by browserPreferences.autoScrollToLastPlayed.collectAsState()

      Box(
        modifier =
          Modifier
            .fillMaxSize()
            .selectionToolbarScroll(
              onExpand = { toolbarExpanded = true },
              onCollapse = { toolbarExpanded = false },
            ),
      ) {
        // The thumbnail batch waits for the first enter transition, so that work can't stall the
        // animation. The list itself is shown straight away.
        VideoListContent(
          startThumbnails = hasEntered,
          onListState = { videoListState = it },
          folderId = bucketId,
          videosWithInfo = sortedVideosWithInfo,
          searchActive = searchActive,
          searchQuery = searchQuery,
          noSearchResults = noSearchResults,
          onClearSearch = { searchQuery = "" },
          videoCardSettings = videoCardSettings,
          isLoading = isLoading && videosWithPlaybackInfo.isEmpty(),
          loadError = loadError,
          isLeaving = isLeaving,
          onRetry = { viewModel.refresh() },
          isRefreshing = isRefreshing,
          refreshEnabled = isBarExpanded || searchActive || selectionManager.isInSelectionMode,
          lastPlayedInFolderPath = lastPlayedInFolderPath,
          recentlyPlayedFilePath = lastPlayedInFolderPath ?: recentlyPlayedFilePath,
          autoScrollToLastPlayed = autoScrollToLastPlayed,
          onRefresh = { viewModel.refresh() },
          selectionManager = selectionManager,
          onVideoClick = remember(selectionManager) {
            { video ->
              // So the keyboard isn't back when the player closes.
              focusManager.clearFocus()
              if (selectionManager.isInSelectionMode) {
                selectionManager.toggle(video)
              } else {
                MediaUtils.playFile(video, context, "video_list")
              }
            }
          },
          onVideoLongClick = remember(selectionManager) {
            { video -> selectionManager.toggle(video) }
          },
          modifier =
            if (searchActive) {
              Modifier.padding(padding).consumeWindowInsets(padding).imePadding()
            } else {
              Modifier.padding(padding)
            },
          showFloatingBottomBar = showFloatingBottomBar,
        )

        // Strings are read here (not inside the action lambdas) so they follow the locale.
        val playlistLabel = stringResource(R.string.add_to_playlist)
        val renameLabel = stringResource(R.string.rename)
        val sendLabel = stringResource(R.string.selection_send_to_folder)
        val deleteLabel = stringResource(R.string.delete)
        val markAsLabel = stringResource(R.string.mark_as_title)

        val isSingle = selectionManager.isSingleSelection
        val markAs = SelectionAction(ImageVector.vectorResource(R.drawable.ic_sym_done_all), markAsLabel, { markAsOpen.value = true })

        // One video:  Copy/Move · Add to playlist · Rename · Mark as   [Delete]
        // Several:    Copy/Move · Add to playlist · Mark as            [Delete]
        // Info and Extract audio are in the top bar for a single video.
        SelectionToolbar(
          visible = showFloatingBottomBar,
          expanded = toolbarExpanded,
          modifier = Modifier.align(Alignment.BottomCenter),
          primaryAction = SelectionAction(ImageVector.vectorResource(R.drawable.ic_sym_delete_fill), deleteLabel, { deleteDialogOpen.value = true }, destructive = true),
          actions = buildList {
            add(SelectionAction(ImageVector.vectorResource(R.drawable.ic_sym_drive_file_move_fill), sendLabel, { copyOrMoveOpen.value = true }))
            add(SelectionAction(ImageVector.vectorResource(R.drawable.ic_sym_playlist_add_fill), playlistLabel, { addToPlaylistDialogOpen.value = true }))
            if (isSingle) {
              add(SelectionAction(ImageVector.vectorResource(R.drawable.ic_sym_drive_file_rename_outline_fill), renameLabel, { renameDialogOpen.value = true }))
            }
            add(markAs)
          },
        )
      }

      if (linkShowOpen.value) {
        val video = selectionManager.getSelectedItems().singleOrNull()
        if (video != null) {
          LinkTargetSheet(
            path = video.path,
            name = video.displayName,
            isFolder = false,
            onDismiss = { linkShowOpen.value = false },
            onChanged = { message ->
              linkShowOpen.value = false
              selectionManager.clear()
              feedback.show(message = message)
            },
          )
        } else {
          // The video left the selection; without this the sheet would open on the next one selected.
          SideEffect(Unit) { linkShowOpen.value = false }
        }
      }

      DeleteProgressDialog(
        progress = deleteProgress,
        onCancel = { viewModel.cancelDeletion() },
      )

      CopyOrMoveSheet(
        isOpen = copyOrMoveOpen.value,
        // Only read while the sheet is open, so taps in the list don't re-run this block for it.
        itemCount = if (copyOrMoveOpen.value) selectionManager.selectedCount else 0,
        onDismiss = { copyOrMoveOpen.value = false },
        onCopy = {
          operationType.value = CopyPasteOps.OperationType.Copy
          if (CopyPasteOps.canUseDirectFileOperations()) folderPickerOpen.value = true else treePickerLauncher.launch(null)
        },
        onMove = {
          operationType.value = CopyPasteOps.OperationType.Move
          if (CopyPasteOps.canUseDirectFileOperations()) folderPickerOpen.value = true else treePickerLauncher.launch(null)
        },
      )

      // All overlays (sort/delete/rename/copy-move/private-space/playlist) live in their
      // own composable so their driving state stays out of the main Content scope.
      VideoListDialogs(
        selectionManager = selectionManager,
        viewModel = viewModel,
        browserPreferences = browserPreferences,
        videoSortType = videoSortType,
        videoSortOrder = videoSortOrder,
        firstVideoPath = videosWithPlaybackInfo.firstOrNull()?.video?.path,
        sortDialogOpen = sortDialogOpen,
        deleteDialogOpen = deleteDialogOpen,
        renameDialogOpen = renameDialogOpen,
        addToPlaylistDialogOpen = addToPlaylistDialogOpen,
        folderPickerOpen = folderPickerOpen,
        progressDialogOpen = progressDialogOpen,
        operationType = operationType,
        movingToPrivateSpace = movingToPrivateSpace,
        showPrivateSpaceCompletionDialog = showPrivateSpaceCompletionDialog,
        privateSpaceMovedCount = privateSpaceMovedCount,
        onOperationDialogClosed = {
          if (leaveAfterOperationDialog.value) {
            leaveAfterOperationDialog.value = false
            navigator.close(this@VideoListScreen)
          }
        },
      )

      // "Mark as" sheet (New / Last played / Finished / Unwatched) with Undo.
      MarkAsHost(
        open = markAsOpen,
        selectedVideos = { selectionManager.getSelectedItems() },
        allFinished = if (markAsOpen.value) {
          val selectedIds = selectionManager.getSelectedItems().map { it.id }.toSet()
          val selected = videosWithPlaybackInfo.filter { it.video.id in selectedIds }
          selected.isNotEmpty() && selected.all { it.isWatched }
        } else {
          false
        },
        feedback = feedback,
        onApplied = { selectionManager.clear() },
      )
    }
  }
}

@Composable
private fun VideoListDialogs(
  selectionManager: SelectionManager<Video, Long>,
  viewModel: VideoListViewModel,
  browserPreferences: BrowserPreferences,
  videoSortType: VideoSortType,
  videoSortOrder: SortOrder,
  firstVideoPath: String?,
  sortDialogOpen: androidx.compose.runtime.MutableState<Boolean>,
  deleteDialogOpen: androidx.compose.runtime.MutableState<Boolean>,
  renameDialogOpen: androidx.compose.runtime.MutableState<Boolean>,
  addToPlaylistDialogOpen: androidx.compose.runtime.MutableState<Boolean>,
  folderPickerOpen: androidx.compose.runtime.MutableState<Boolean>,
  progressDialogOpen: androidx.compose.runtime.MutableState<Boolean>,
  operationType: androidx.compose.runtime.MutableState<CopyPasteOps.OperationType?>,
  movingToPrivateSpace: androidx.compose.runtime.MutableState<Boolean>,
  showPrivateSpaceCompletionDialog: androidx.compose.runtime.MutableState<Boolean>,
  privateSpaceMovedCount: androidx.compose.runtime.MutableIntState,
  onOperationDialogClosed: () -> Unit,
) {
  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()

  // Sort Sheet
  VideoSortBottomSheet(
    isOpen = sortDialogOpen.value,
    onDismiss = { sortDialogOpen.value = false },
    sortType = videoSortType,
    sortOrder = videoSortOrder,
    onSortTypeChange = { type -> browserPreferences.videoSortType.set(type) },
    onSortOrderChange = { order -> browserPreferences.videoSortOrder.set(order) },
  )

  // Delete Dialog (Sheet) — gated so getSelectedItems()/map only runs while the
  // sheet is actually open, not on every Content recomposition.
  if (deleteDialogOpen.value) {
    val selectedForDelete = selectionManager.getSelectedItems()
    DeleteConfirmationSheet(
      isOpen = true,
      onDismiss = { deleteDialogOpen.value = false },
      onConfirm = { selectionManager.deleteSelected() },
      titleRes = R.plurals.delete_title_video,
      itemCount = selectedForDelete.size,
      itemNames = selectedForDelete.map { it.displayName },
    )
  }

  // Rename Dialog
  if (renameDialogOpen.value && selectionManager.isSingleSelection) {
    val video = selectionManager.getSelectedItems().firstOrNull()
    if (video != null) {
      val baseName = video.displayName.substringBeforeLast('.')
      val extension = "." + video.displayName.substringAfterLast('.', "")
      val siblingVideos by viewModel.videosWithPlaybackInfo.collectAsStateWithLifecycle()
      RenameSheet(
        isOpen = true,
        onDismiss = { renameDialogOpen.value = false },
        onConfirm = { newName -> selectionManager.renameSelected(newName) },
        currentName = baseName,
        titleRes = R.string.rename_title_file,
        extension = if (extension != ".") extension else null,
        existingNames = remember(siblingVideos) {
          siblingVideos.mapTo(HashSet<String>()) { it.video.displayName }
        },
      )
    }
  }

  // Folder Picker (Sheet)
  FolderPickerSheet(
    isOpen = folderPickerOpen.value,
    currentPath =
      firstVideoPath?.let { File(it).parent }
        ?: Environment.getExternalStorageDirectory().absolutePath,
    titlePrefix = stringResource(if (operationType.value is CopyPasteOps.OperationType.Copy) R.string.copy_to else R.string.move_to),
    confirmLabel = stringResource(if (operationType.value is CopyPasteOps.OperationType.Copy) R.string.copy_here else R.string.move_here),
    onDismiss = { folderPickerOpen.value = false },
    onFolderSelected = { destinationPath ->
      folderPickerOpen.value = false
      val selectedVideos = selectionManager.getSelectedItems()
      if (selectedVideos.isNotEmpty() && operationType.value != null) {
        progressDialogOpen.value = true
        coroutineScope.launch {
          when (operationType.value) {
            is CopyPasteOps.OperationType.Copy -> {
              CopyPasteOps.copyFiles(context, selectedVideos, destinationPath)
            }

            is CopyPasteOps.OperationType.Move -> {
              CopyPasteOps.moveFiles(context, selectedVideos, destinationPath)
            }

            else -> {}
          }
        }
      }
    },
  )

  // File Operation Progress (Sheet)
  if (operationType.value != null) {
    // Collected here (not at Content scope) so frequent progress emissions during a
    // copy/move only recompose this dialog, not the whole screen body.
    val operationProgress by CopyPasteOps.operationProgress.collectAsStateWithLifecycle()
    FileOperationProgressDialog(
      isOpen = progressDialogOpen.value,
      operationType = operationType.value!!,
      progress = operationProgress,
      onCancel = { CopyPasteOps.cancelOperation() },
      onDismiss = {
        progressDialogOpen.value = false
        operationType.value = null
        selectionManager.clear()
        viewModel.refresh()
        onOperationDialogClosed()
      },
    )
  }

  // Private Space Loading Dialog
  LoadingDialog(
    isOpen = movingToPrivateSpace.value,
    message = stringResource(R.string.moving_to_private_space),
  )

  // Private Space Completion Dialog
  if (showPrivateSpaceCompletionDialog.value) {
    androidx.compose.material3.AlertDialog(
      onDismissRequest = { showPrivateSpaceCompletionDialog.value = false },
      title = { Text(text = stringResource(R.string.dialog_moved_private_title), style = MaterialTheme.typography.headlineSmall) },
      text = {
        Text(
          text = pluralStringResource(
            R.plurals.private_space_moved,
            privateSpaceMovedCount.intValue,
            privateSpaceMovedCount.intValue,
          ),
          style = MaterialTheme.typography.bodyMedium,
        )
      },
      confirmButton = {
        androidx.compose.material3.Button(
          onClick = { showPrivateSpaceCompletionDialog.value = false },
        ) {
          Text(stringResource(R.string.close))
        }
      },
    )
  }

  // Add to Playlist Dialog
  AddToPlaylistSheet(
    isOpen = addToPlaylistDialogOpen.value,
    videos = if (addToPlaylistDialogOpen.value) selectionManager.getSelectedItems() else emptyList(),
    onDismiss = { addToPlaylistDialogOpen.value = false },
    onSuccess = {
      selectionManager.clear()
      viewModel.refresh()
    },
  )
}

private const val ContinueWatchingKey = "continue_watching"

/** List items before the first video: the "Continue watching" slot. */
private const val LeadingItems = 1

@Composable
private fun VideoListContent(
  folderId: String,
  videosWithInfo: List<VideoWithPlaybackInfo>,
  searchActive: Boolean,
  searchQuery: String,
  noSearchResults: Boolean,
  onClearSearch: () -> Unit,
  videoCardSettings: app.marlboroadvance.mpvex.ui.browser.cards.VideoCardSettings,
  isLoading: Boolean,
  loadError: Boolean,
  isLeaving: Boolean,
  onRetry: () -> Unit,
  isRefreshing: androidx.compose.runtime.MutableState<Boolean>,
  refreshEnabled: Boolean,
  lastPlayedInFolderPath: String?,
  recentlyPlayedFilePath: String?,
  autoScrollToLastPlayed: Boolean,
  onRefresh: suspend () -> Unit,
  selectionManager: SelectionManager<Video, Long>,
  onVideoClick: (Video) -> Unit,
  onVideoLongClick: (Video) -> Unit,
  modifier: Modifier = Modifier,
  showFloatingBottomBar: Boolean = false,
  startThumbnails: Boolean = true,
  onListState: (LazyListState) -> Unit = {},
) {
  val thumbnailRepository = koinInject<ThumbnailRepository>()
  val gesturePreferences = koinInject<GesturePreferences>()
  val browserPreferences = koinInject<BrowserPreferences>()
  val tapThumbnailToSelect by gesturePreferences.tapThumbnailToSelect.collectAsState()
  val showSubtitleIndicator by browserPreferences.showSubtitleIndicator.collectAsState()
  // Collected once here instead of in every row.
  val subtitleIndexVersion by ExternalSubtitleIndex.version.collectAsStateWithLifecycle()
  val showVideoThumbnails by browserPreferences.showVideoThumbnails.collectAsState()
  val density = LocalDensity.current
  val navigationBarHeight = app.marlboroadvance.mpvex.ui.browser.LocalNavigationBarHeight.current
  val thumbWidthDp = 160.dp
  val aspect = 16f / 9f
  val thumbWidthPx = with(density) { thumbWidthDp.roundToPx() }
  val thumbHeightPx = (thumbWidthPx / aspect).roundToInt()


  // Leaving the folder stops its thumbnail batch (progress is kept for next time).
  DisposableEffect(folderId) {
    onDispose { thumbnailRepository.stopFolderGeneration(folderId) }
  }

  // Not restarted for every filtered subset while searching; it resumes with the full list on close.
  SideEffect(folderId, showVideoThumbnails, videosWithInfo.size, thumbWidthPx, thumbHeightPx, searchActive, startThumbnails) {
    if (startThumbnails && showVideoThumbnails && videosWithInfo.isNotEmpty() && !searchActive) {
      thumbnailRepository.startFolderThumbnailGeneration(
        folderId = folderId,
        videos = videosWithInfo.map { it.video },
        widthPx = thumbWidthPx,
        heightPx = thumbHeightPx,
      )
    }
  }

  when {
    // Nothing is left and the screen is closing: no "empty folder" message on the way out.
    isLeaving && videosWithInfo.isEmpty() -> Unit
    isLoading && videosWithInfo.isEmpty() -> {
      DelayedLoadingIndicator(modifier = modifier)
    }
    loadError && videosWithInfo.isEmpty() -> {
      ErrorState(
        title = stringResource(R.string.error_loading_videos),
        message = stringResource(R.string.error_loading_videos_message),
        onRetry = onRetry,
        modifier = modifier.fillMaxSize(),
      )
    }
    videosWithInfo.isEmpty() && !isLoading && !noSearchResults -> {
      PullRefreshBox(isRefreshing = isRefreshing, onRefresh = onRefresh, enabled = refreshEnabled, modifier = modifier.fillMaxSize()) {
        EmptyState(
          icon = ImageVector.vectorResource(R.drawable.ic_sym_video_library_fill),
          title = stringResource(R.string.no_videos_in_folder),
          message = stringResource(R.string.no_videos_in_folder_message),
        )
      }
    }
    else -> {
      // Only used the first time: the list state saves and restores its own position.
      val initialListIndex = remember {
        if (autoScrollToLastPlayed && recentlyPlayedFilePath != null) {
          val lastPlayedIndex = videosWithInfo.indexOfFirst { it.video.path == recentlyPlayedFilePath }
          // The first video opens at the very top, with the "Continue watching" card.
          if (lastPlayedIndex > 0) lastPlayedIndex + LeadingItems else 0
        } else {
          0
        }
      }
      val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialListIndex)
      SideEffect(listState) { onListState(listState) }
      // Search keeps the browsing position: it is saved when search opens and restored when it
      // closes; typing scrolls the matches to the top.
      var preSearchScroll by rememberSaveable { mutableStateOf<Pair<Int, Int>?>(null) }
      var scrolledQuery by rememberSaveable { mutableStateOf("") }
      LaunchedEffect(searchActive) {
        if (searchActive) {
          // Already set when returning to a search that was left open.
          if (preSearchScroll == null) preSearchScroll = listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset
        } else {
          preSearchScroll?.let { (index, offset) -> listState.scrollToItem(index, offset) }
          preSearchScroll = null
        }
      }
      LaunchedEffect(searchQuery) {
        if (searchQuery == scrolledQuery) return@LaunchedEffect
        scrolledQuery = searchQuery
        if (searchActive) listState.scrollToItem(0)
      }
      // Dragging the results puts the keyboard away.
      val focusManager = LocalFocusManager.current
      LaunchedEffect(listState, searchActive) {
        if (!searchActive) return@LaunchedEffect
        listState.interactionSource.interactions.collect {
          if (it is DragInteraction.Start) focusManager.clearFocus()
        }
      }
      // Kept so the no-match message doesn't blank out while it fades away.
      val unmatchedQuery = remember { Ref<String>() }
      if (noSearchResults) unmatchedQuery.value = searchQuery.trim()
      // Rows glide while the filter changes; standard motion, so the list doesn't bounce.
      val rowFadeSpec = remember { MotionScheme.standard().defaultEffectsSpec<Float>() }
      val rowPlacementSpec = remember { MotionScheme.standard().defaultSpatialSpec<IntOffset>() }
      val isAtTop by remember { computedStateOf { listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0 } }
      val hasEnoughItems = videosWithInfo.size > 20
      // Worked out once for the list instead of in every row.
      val cardDimens = rememberBrowserCardDimens()

      // The video last played in this folder, while it is only partly watched.
      val continueWatching = remember(videosWithInfo, lastPlayedInFolderPath) {
        if (lastPlayedInFolderPath == null || videosWithInfo.size < 2) {
          null
        } else {
          videosWithInfo.firstOrNull { it.video.path == lastPlayedInFolderPath }
            ?.takeIf { !it.isWatched && (it.progressPercentage ?: 0f) > 0f }
        }
      }

      // Same fade-through as the Home folder list.
      AnimatedContent(
        targetState = noSearchResults,
        modifier = modifier.fillMaxSize(),
        transitionSpec = fadeThroughTransition(),
        label = "videoSearchResults",
      ) { noMatch ->
        if (noMatch) {
          NoSearchResultsState(
            query = unmatchedQuery.value.orEmpty(),
            onClearSearch = onClearSearch,
          )
        } else PullRefreshBox(isRefreshing = isRefreshing, onRefresh = onRefresh, enabled = refreshEnabled, listState = listState, modifier = Modifier.fillMaxSize()) {
          Box(modifier = Modifier.fillMaxSize().padding(bottom = navigationBarHeight)) {
            ThumbnailPrefetchEffect(
              listState = listState,
              videoCount = videosWithInfo.size,
              leadingItems = LeadingItems,
              videoAt = { videosWithInfo.getOrNull(it)?.video },
            )
            FadingLazyColumnScrollbar(
              state = listState,
              visible = !isAtTop && hasEnoughItems,
            ) {
              LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().readableContentWidth(),
                contentPadding = PaddingValues(top = MaterialTheme.spacing.smaller, start = MaterialTheme.spacing.small, end = MaterialTheme.spacing.small, bottom = if (showFloatingBottomBar) SelectionToolbarDefaults.contentBottomPadding() else MaterialTheme.spacing.medium),
                // Video rows carry their own 8dp padding, so only a small gap is needed.
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
              ) {
                // Always in the list, even when there is nothing to continue: a card added above the
                // first row later would otherwise stay scrolled out of sight.
                item(key = ContinueWatchingKey, contentType = ContinueWatchingKey) {
                  if (continueWatching != null && !searchActive) {
                    ContinueWatchingCard(
                      video = continueWatching.video,
                      progress = continueWatching.progressPercentage,
                      settings = videoCardSettings,
                      // Stays in place while selecting, so the rows don't jump under the finger.
                      enabled = !selectionManager.isInSelectionMode,
                      onClick = { onVideoClick(continueWatching.video) },
                      dimens = cardDimens,
                      modifier = Modifier.padding(bottom = MaterialTheme.spacing.small),
                    )
                  }
                }
                items(
                  count = videosWithInfo.size,
                  key = { index -> videosWithInfo[index].video.id },
                  contentType = { "video" },
                ) { index ->
                  val videoWithInfo = videosWithInfo[index]
                  val video = videoWithInfo.video

                  // Keyed by the whole video: a rename keeps the id but changes the path and URI.
                  val currentOnClick = remember(video, onVideoClick) {
                    { onVideoClick(video) }
                  }
                  val currentOnLongClick = remember(video, onVideoLongClick) {
                    { onVideoLongClick(video) }
                  }
                  val currentOnThumbClick: (() -> Unit)? = remember(video, tapThumbnailToSelect, onVideoLongClick) {
                    if (tapThumbnailToSelect) {
                      { onVideoLongClick(video) }
                    } else {
                      null
                    }
                  }

                  // Read selection through a keyed derivedStateOf so toggling one card
                  // only recomposes that card, not every visible item that reads the
                  // shared SelectionManager state.
                  val isSelected by remember(selectionManager, video.id) {
                    derivedStateOf { selectionManager.isSelected(video) }
                  }

                  VideoCard(
                    modifier =
                      if (searchActive) {
                        Modifier.animateItem(
                          fadeInSpec = rowFadeSpec,
                          placementSpec = rowPlacementSpec,
                          fadeOutSpec = rowFadeSpec,
                        )
                      } else {
                        Modifier
                      },
                    video = video,
                    settings = videoCardSettings,
                    progressPercentage = videoWithInfo.progressPercentage,
                    isRecentlyPlayed = recentlyPlayedFilePath?.let { video.path == it } ?: false,
                    isSelected = isSelected,
                    isOldAndUnplayed = videoWithInfo.isOldAndUnplayed,
                    isMarkedNew = videoWithInfo.isMarkedNew,
                    isNew = videoWithInfo.isNew,
                    isWatched = videoWithInfo.isWatched,
                    onClick = currentOnClick,
                    onLongClick = currentOnLongClick,
                    onThumbClick = currentOnThumbClick,
                    showSubtitleIndicator = showSubtitleIndicator,
                    subtitleIndexVersion = subtitleIndexVersion,
                    allowThumbnailGeneration = true,
                    groupPosition = videoCardGroupPosition(
                      hasPrevious = index > 0,
                      hasNext = index < videosWithInfo.lastIndex,
                    ),
                    inSelectionMode = selectionManager.isInSelectionMode,
                    dimens = cardDimens,
                  )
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
private fun VideoSortBottomSheet(
  isOpen: Boolean,
  onDismiss: () -> Unit,
  sortType: VideoSortType,
  sortOrder: SortOrder,
  onSortTypeChange: (VideoSortType) -> Unit,
  onSortOrderChange: (SortOrder) -> Unit,
) {
  // SortBottomSheet draws nothing while closed, so skip collecting the toggle preferences too.
  if (!isOpen) return

  val browserPreferences = koinInject<BrowserPreferences>()
  val appearancePreferences = koinInject<AppearancePreferences>()
  val showThumbnails by browserPreferences.showVideoThumbnails.collectAsState()
  val showVideoExtension by browserPreferences.showVideoExtension.collectAsState()
  val showSizeChip by browserPreferences.showSizeChip.collectAsState()
  val showResolutionChip by browserPreferences.showResolutionChip.collectAsState()
  val showFramerateInResolution by browserPreferences.showFramerateInResolution.collectAsState()
  val showDateChip by browserPreferences.showDateChip.collectAsState()
  val showDecoderChip by browserPreferences.showDecoderChip.collectAsState()
  val showSubtitleIndicator by browserPreferences.showSubtitleIndicator.collectAsState()
  val unlimitedNameLines by appearancePreferences.unlimitedNameLines.collectAsState()

  val sortLabels = rememberSortOrderLabels()
  SortBottomSheet(
    isOpen = isOpen,
    onDismiss = onDismiss,
    title = stringResource(R.string.sort_view_options),
    sortType = sortType.name,
    onSortTypeChange = { key -> VideoSortType.entries.find { it.name == key }?.let(onSortTypeChange) },
    sortOrderAsc = sortOrder.isAscending,
    onSortOrderChange = { isAsc -> onSortOrderChange(if (isAsc) SortOrder.Ascending else SortOrder.Descending) },
    onReset = {
      onSortTypeChange(VideoSortType.Title)
      onSortOrderChange(SortOrder.Ascending)
      browserPreferences.showVideoThumbnails.set(true)
      browserPreferences.showVideoExtension.set(false)
      browserPreferences.showSubtitleIndicator.set(true)
      appearancePreferences.unlimitedNameLines.set(false)
      browserPreferences.showSizeChip.set(true)
      browserPreferences.showResolutionChip.set(true)
      browserPreferences.showFramerateInResolution.set(false)
      browserPreferences.showDateChip.set(true)
      browserPreferences.showDecoderChip.set(false)
    },
    options = listOf(
      SortOption(
        key = VideoSortType.Title.name,
        label = stringResource(R.string.sort_type_title),
        icon = ImageVector.vectorResource(id = R.drawable.ic_sym_sort_by_alpha_fill),
      ),
      SortOption(VideoSortType.Duration.name, stringResource(R.string.sort_type_duration), ImageVector.vectorResource(R.drawable.ic_sym_schedule_fill)),
      SortOption(VideoSortType.Date.name, stringResource(R.string.sort_type_date), ImageVector.vectorResource(R.drawable.ic_sym_calendar_today_fill)),
      SortOption(VideoSortType.Size.name, stringResource(R.string.sort_type_size), ImageVector.vectorResource(R.drawable.ic_sym_swap_vert_fill)),
    ),
    getLabelForType = { key, _ ->
      when (key) {
        VideoSortType.Title.name -> Pair(sortLabels.aToZ, sortLabels.zToA)
        VideoSortType.Duration.name -> Pair(sortLabels.shortest, sortLabels.longest)
        VideoSortType.Date.name -> Pair(sortLabels.oldest, sortLabels.newest)
        VideoSortType.Size.name -> Pair(sortLabels.smallest, sortLabels.largest)
        else -> Pair(sortLabels.asc, sortLabels.desc)
      }
    },
    visibilityToggles = listOf(
      VisibilityToggle(label = stringResource(R.string.pref_storage_thumbnails_title), checked = showThumbnails, onCheckedChange = { browserPreferences.showVideoThumbnails.set(it) }),
      VisibilityToggle(label = stringResource(R.string.view_toggle_show_extension), checked = showVideoExtension, onCheckedChange = { browserPreferences.showVideoExtension.set(it) }),
      VisibilityToggle(label = stringResource(R.string.pref_subtitles), checked = showSubtitleIndicator, onCheckedChange = { browserPreferences.showSubtitleIndicator.set(it) }),
      VisibilityToggle(label = stringResource(R.string.view_toggle_full_name), checked = unlimitedNameLines, onCheckedChange = { appearancePreferences.unlimitedNameLines.set(it) }),
      VisibilityToggle(label = stringResource(R.string.media_info_size), checked = showSizeChip, onCheckedChange = { browserPreferences.showSizeChip.set(it) }),
      VisibilityToggle(label = stringResource(R.string.media_info_resolution), checked = showResolutionChip, onCheckedChange = { browserPreferences.showResolutionChip.set(it) }),
      VisibilityToggle(label = stringResource(R.string.view_toggle_framerate), checked = showFramerateInResolution, onCheckedChange = { browserPreferences.showFramerateInResolution.set(it) }),
      VisibilityToggle(label = stringResource(R.string.view_toggle_date), checked = showDateChip, onCheckedChange = { browserPreferences.showDateChip.set(it) }),
      VisibilityToggle(label = stringResource(R.string.view_toggle_decoder), checked = showDecoderChip, onCheckedChange = { browserPreferences.showDecoderChip.set(it) }),
    ),
  )
}
