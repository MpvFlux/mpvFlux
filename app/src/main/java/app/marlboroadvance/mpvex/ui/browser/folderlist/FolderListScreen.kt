package app.marlboroadvance.mpvex.ui.browser.folderlist

import androidx.compose.runtime.computedStateOf
import androidx.compose.ui.res.pluralStringResource
import app.marlboroadvance.mpvex.utils.storage.VideoScanUtils
import app.marlboroadvance.mpvex.ui.browser.cards.rememberBrowserCardDimens
import app.marlboroadvance.mpvex.ui.utils.horizontalContentInsets
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MotionScheme
import androidx.compose.ui.node.Ref
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.IntOffset
import app.marlboroadvance.mpvex.ui.browser.states.NoSearchResultsState
import app.marlboroadvance.mpvex.ui.theme.spacing
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.domain.media.model.VideoFolder
import app.marlboroadvance.mpvex.preferences.AppearancePreferences
import app.marlboroadvance.mpvex.preferences.BrowserPreferences
import app.marlboroadvance.mpvex.preferences.FolderSortType
import app.marlboroadvance.mpvex.preferences.FolderViewMode
import app.marlboroadvance.mpvex.preferences.GesturePreferences
import app.marlboroadvance.mpvex.preferences.SortOrder
import app.marlboroadvance.mpvex.preferences.PlayerPreferences
import app.marlboroadvance.mpvex.preferences.preference.collectAsState
import app.marlboroadvance.mpvex.presentation.Screen
import app.marlboroadvance.mpvex.presentation.components.pullrefresh.PullRefreshBox
import app.marlboroadvance.mpvex.ui.browser.LocalIsCurrentTab
import app.marlboroadvance.mpvex.ui.browser.LocalNavigationBarHeight
import app.marlboroadvance.mpvex.ui.browser.ScrollToTopOnReselect
import app.marlboroadvance.mpvex.ui.browser.NavigationBarState
import app.marlboroadvance.mpvex.ui.browser.cards.FolderCard
import app.marlboroadvance.mpvex.ui.browser.cards.FolderCardSettings
import app.marlboroadvance.mpvex.ui.browser.components.BrowserTopBar
import app.marlboroadvance.mpvex.ui.browser.components.SelectionAction
import app.marlboroadvance.mpvex.ui.browser.components.SelectionToolbar
import app.marlboroadvance.mpvex.ui.browser.components.SelectionToolbarDefaults
import app.marlboroadvance.mpvex.ui.browser.dialogs.AddToPlaylistSheet
import app.marlboroadvance.mpvex.ui.browser.selection.SelectionHaptics
import app.marlboroadvance.mpvex.ui.browser.sheets.LinkTargetSheet
import app.marlboroadvance.mpvex.repository.introdb.canLinkFolder
import app.marlboroadvance.mpvex.ui.browser.sheets.MarkAsHost
import app.marlboroadvance.mpvex.domain.media.model.Video
import app.marlboroadvance.mpvex.ui.browser.components.selectionToolbarScroll
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.unit.Dp
import app.marlboroadvance.mpvex.ui.utils.fadeThroughTransition
import kotlinx.coroutines.launch
import app.marlboroadvance.mpvex.ui.browser.dialogs.DeleteConfirmationSheet
import app.marlboroadvance.mpvex.ui.browser.dialogs.DeleteProgressDialog
import app.marlboroadvance.mpvex.ui.browser.dialogs.RenameSheet
import app.marlboroadvance.mpvex.ui.browser.dialogs.VisibilityToggle
import app.marlboroadvance.mpvex.ui.browser.selection.SelectionManager
import app.marlboroadvance.mpvex.ui.browser.selection.SelectionSummary
import app.marlboroadvance.mpvex.ui.browser.components.rememberActionFeedbackState
import app.marlboroadvance.mpvex.ui.browser.selection.rememberSelectionManager
import app.marlboroadvance.mpvex.ui.browser.sheets.SortBottomSheet
import app.marlboroadvance.mpvex.ui.browser.sheets.SortOption
import app.marlboroadvance.mpvex.ui.browser.sheets.rememberSortOrderLabels
import app.marlboroadvance.mpvex.ui.browser.states.EmptyState
import app.marlboroadvance.mpvex.ui.browser.states.ErrorState
import app.marlboroadvance.mpvex.ui.browser.states.LoadingState
import app.marlboroadvance.mpvex.ui.browser.states.PermissionDeniedState
import app.marlboroadvance.mpvex.ui.browser.videolist.VideoListScreen
import app.marlboroadvance.mpvex.ui.preferences.FoldersPreferencesScreen
import app.marlboroadvance.mpvex.ui.preferences.PreferencesScreen
import app.marlboroadvance.mpvex.ui.preferences.openSetting
import app.marlboroadvance.mpvex.ui.utils.rememberNavigator
import app.marlboroadvance.mpvex.ui.utils.readableContentWidth
import app.marlboroadvance.mpvex.utils.permission.PermissionUtils
import app.marlboroadvance.mpvex.utils.permission.rememberStorageAccessRequest
import app.marlboroadvance.mpvex.utils.sort.SortUtils
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.PermissionStatus
import kotlinx.serialization.Serializable
import my.nanihadesuka.compose.LazyColumnScrollbar
import app.marlboroadvance.mpvex.ui.browser.components.browserScrollbarSettings
import app.marlboroadvance.mpvex.ui.browser.components.holdDrawUntil
import org.koin.compose.koinInject

@Serializable
data object FolderListScreen : Screen {
  @OptIn(ExperimentalPermissionsApi::class, ExperimentalMaterial3Api::class)
  @Composable
  override fun Content() {
    val browserPreferences = koinInject<BrowserPreferences>()
    val folderViewMode by browserPreferences.folderViewMode.collectAsState()

    when (folderViewMode) {
      FolderViewMode.AlbumView -> MediaStoreFolderListContent()
    }
  }

  @OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalPermissionsApi::class, ExperimentalMaterial3Api::class)
  @Composable
  private fun MediaStoreFolderListContent() {
    val context = LocalContext.current
    val resources = LocalResources.current
    val navigator = rememberNavigator()

    val viewModel: FolderListViewModel = viewModel(
      factory = FolderListViewModel.factory(context.applicationContext as android.app.Application)
    )
    val browserPreferences = koinInject<BrowserPreferences>()
    val appearancePreferences = koinInject<AppearancePreferences>()
    val gesturePreferences = koinInject<GesturePreferences>()

    val videoFolders by viewModel.videoFolders.collectAsStateWithLifecycle()
    val loadError by viewModel.loadError.collectAsStateWithLifecycle()
    val isRescanning by viewModel.isRescanning.collectAsStateWithLifecycle()
    val hasCompletedInitialLoad by viewModel.hasCompletedInitialLoad.collectAsStateWithLifecycle()
    val hasCheckedIndex by viewModel.hasCheckedIndex.collectAsStateWithLifecycle()
    val deleteProgress by viewModel.deleteProgress.collectAsStateWithLifecycle()

    val folderSortType by browserPreferences.folderSortType.collectAsState()
    val folderSortOrder by browserPreferences.folderSortOrder.collectAsState()
    val tapThumbnailToSelect by gesturePreferences.tapThumbnailToSelect.collectAsState()

    val listState = rememberLazyListState()
    ScrollToTopOnReselect(listState)
    val navigationBarHeight = LocalNavigationBarHeight.current
    val isRefreshing = remember { mutableStateOf(false) }
    val sortDialogOpen = rememberSaveable { mutableStateOf(false) }
    val deleteDialogOpen = rememberSaveable { mutableStateOf(false) }
    val renameDialogOpen = rememberSaveable { mutableStateOf(false) }
    val markAsOpen = rememberSaveable { mutableStateOf(false) }
    val addToPlaylistOpen = rememberSaveable { mutableStateOf(false) }
    val feedback = rememberActionFeedbackState()
    val scope = rememberCoroutineScope()
    // Videos of the selected folders, resolved when an action needs them (Play, Mark as, Playlist).
    var folderVideos by remember { mutableStateOf<List<Video>>(emptyList()) }
    var toolbarExpanded by rememberSaveable { mutableStateOf(true) }

    val allSortedFolders = remember(videoFolders, folderSortType, folderSortOrder) {
      SortUtils.sortFolders(videoFolders, folderSortType, folderSortOrder)
    }

    // Search filters the already-indexed folders in memory by name only.
    var searchActive by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    val sortedFolders = remember(allSortedFolders, searchQuery) {
      val query = searchQuery.trim()
      if (query.isEmpty()) allSortedFolders else allSortedFolders.filter { it.name.contains(query, ignoreCase = true) }
    }
    val noSearchResults = searchQuery.isNotBlank() && sortedFolders.isEmpty() && allSortedFolders.isNotEmpty()

    // The browsing position is restored when search closes; typing scrolls matches to the top.
    var preSearchScroll by rememberSaveable { mutableStateOf<Pair<Int, Int>?>(null) }
    // Saved with the scroll position, so coming back to an active search doesn't jump to the top.
    var scrolledQuery by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(searchActive) {
      if (!searchActive) {
        preSearchScroll?.let { (index, offset) -> listState.scrollToItem(index, offset) }
        preSearchScroll = null
      }
    }
    LaunchedEffect(searchQuery) {
      if (searchQuery == scrolledQuery) return@LaunchedEffect
      scrolledQuery = searchQuery
      if (searchActive) listState.scrollToItem(0)
    }

    // The keyboard is put away when the results are dragged or Home is swiped off screen.
    val focusManager = LocalFocusManager.current
    LaunchedEffect(listState) {
      listState.interactionSource.interactions.collect {
        if (it is DragInteraction.Start && searchActive) focusManager.clearFocus()
      }
    }
    val isCurrentTab = LocalIsCurrentTab.current
    SideEffect(isCurrentTab) {
      if (!isCurrentTab && searchActive) focusManager.clearFocus()
    }

    val playerPreferences = koinInject<PlayerPreferences>()
    val onlineSkipTimes by playerPreferences.onlineSkipTimes.collectAsState()
    val linkedShows by playerPreferences.linkedShows.collectAsState()
    val linkShowOpen = rememberSaveable { mutableStateOf(false) }

    val unlimitedNameLines by appearancePreferences.unlimitedNameLines.collectAsState()
    val showTotalVideosChip by browserPreferences.showTotalVideosChip.collectAsState()
    val showTotalDurationChip by browserPreferences.showTotalDurationChip.collectAsState()
    val showTotalSizeChip by browserPreferences.showTotalSizeChip.collectAsState()
    val showDateChip by browserPreferences.showDateChip.collectAsState()
    val showFolderPath by browserPreferences.showFolderPath.collectAsState()

    val folderCardSettings = remember(
      unlimitedNameLines, showTotalVideosChip, showTotalDurationChip,
      showTotalSizeChip, showDateChip, showFolderPath
    ) {
      FolderCardSettings(
        unlimitedNameLines = unlimitedNameLines,
        showTotalVideosChip = showTotalVideosChip,
        showTotalDurationChip = showTotalDurationChip,
        showTotalSizeChip = showTotalSizeChip,
        showDateChip = showDateChip,
        showFolderPath = showFolderPath
      )
    }

    val selectionManager = rememberSelectionManager(
      items = sortedFolders,
      getId = { it.bucketId },
      onDeleteItems = { folders, _ ->
        viewModel.deleteFolders(folders)
      },
      onRenameItem = { folder, newName ->
        viewModel.renameFolder(folder, newName)
      },
      onOperationComplete = { viewModel.refresh() },
      feedback = feedback,
    )

    // The app's navigation bar steps aside while folders are selected so the selection
    // toolbar can take its place. (updateSelectionState resets the hide flag, so it runs first.)
    SideEffect(selectionManager.isInSelectionMode) {
      NavigationBarState.updateSelectionState(selectionManager.isInSelectionMode, false)
      NavigationBarState.updateBottomBarVisibility(!selectionManager.isInSelectionMode)
      if (selectionManager.isInSelectionMode) toolbarExpanded = true
    }
    SelectionHaptics(selectionManager)

    /** Loads the selected folders' videos, then runs [action] with them (skipped when empty). */
    fun withSelectedFolderVideos(action: (List<Video>) -> Unit) {
      val folders = selectionManager.getSelectedItems()
      if (folders.isEmpty()) return
      scope.launch {
        val videos = viewModel.videosInFolders(folders)
        if (videos.isNotEmpty()) action(videos)
      }
    }

    val permissionState = PermissionUtils.handleStoragePermission(
      onPermissionGranted = { viewModel.onPermissionGranted() },
    )

    // On return the folders are checked before anything is drawn. Rows don't glide during that
    // check, so a removed folder never leaves a visible gap that closes afterwards.
    val view = LocalView.current
    var isCheckingFolders by remember { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_START) {
      isCheckingFolders = true
      view.holdDrawUntil(viewModel.onScreenStarted()) { isCheckingFolders = false }
    }

    // Bar visibility per storage mode, and the welcome screen, are handled by MainScreen.
    val requestStorageAccess = rememberStorageAccessRequest()

    // Granting counts as a choice, so a later revoke lands in streaming-only mode.
    SideEffect(permissionState.status) {
      if (permissionState.status == PermissionStatus.Granted) {
        browserPreferences.storageChoiceMade.set(true)
      }
    }

    BackHandler(enabled = selectionManager.isInSelectionMode) {
      selectionManager.clear()
    }
    // Back closes search first (selection, when active, takes the back press before this).
    // Only while Home is the visible tab: this page stays composed next to Recents.
    BackHandler(enabled = LocalIsCurrentTab.current && searchActive && !selectionManager.isInSelectionMode) {
      searchActive = false
      searchQuery = ""
    }

    val onRefresh: suspend () -> Unit = remember(viewModel) { { viewModel.refreshAndAwait() } }

    val currentTapThumbnailToSelect by androidx.compose.runtime.rememberUpdatedState(tapThumbnailToSelect)

    // Fills the bar once the list is scrolled under it.
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior(listState)

    Scaffold(
      // Sides only: the lists clear the bottom themselves (LocalNavigationBarHeight), so they can
      // scroll under the floating bar.
      contentWindowInsets = horizontalContentInsets,
      topBar = {
        if (permissionState.status !is PermissionStatus.Denied) {
          // Folder totals come from the scan; nothing is measured here.
          val selectionSummary =
            if (selectionManager.isInSelectionMode) {
              remember(selectionManager, selectionManager.state) {
                SelectionSummary.format(context, selectionManager.getSelectedItems().map { SelectionSummary.entry(it) })
              }
            } else {
              null
            }
          val selectedPath =
            if (onlineSkipTimes) selectionManager.getSelectedItems().singleOrNull()?.path else null
          // "7 folders · 107 GB" for the folders shown.
          val folderCountLabel =
            pluralStringResource(R.plurals.topbar_folder_count, sortedFolders.size, sortedFolders.size)
          val librarySummary = remember(sortedFolders, folderCountLabel) {
            val totalSize = sortedFolders.sumOf { it.totalSize }
            when {
              sortedFolders.isEmpty() -> null
              totalSize > 0 -> folderCountLabel + " · " + VideoScanUtils.formatFileSize(totalSize)
              else -> folderCountLabel
            }
          }
          BrowserTopBar(
            scrollBehavior = scrollBehavior,
            title = stringResource(R.string.app_name),
            subtitle = librarySummary,
            isInSelectionMode = selectionManager.isInSelectionMode,
            selectionSummary = selectionSummary,
            selectedCount = selectionManager.selectedCount,
            totalCount = sortedFolders.size,
            onCancelSelection = { selectionManager.clear() },
            onSearchClick = {
              preSearchScroll = listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset
              searchActive = true
            },
            searchActive = searchActive,
            searchQuery = searchQuery,
            onSearchQueryChange = { searchQuery = it },
            onSearchClose = {
              searchActive = false
              searchQuery = ""
            },
            searchPlaceholder = stringResource(R.string.search_folders),
            onSortClick = { sortDialogOpen.value = true },
            onSettingsClick = { navigator.navigate(PreferencesScreen) },
            isSingleSelection = selectionManager.isSingleSelection,
            // A link made earlier can always be changed, whatever the folder is called.
            onLinkShowClick =
              if (selectedPath != null && (selectedPath in linkedShows || canLinkFolder(selectedPath))) {
                { linkShowOpen.value = true }
              } else {
                null
              },
            linkShowLabel =
              stringResource(if (selectedPath in linkedShows) R.string.link_show_change else R.string.link_show_title),
            // The other folder actions live in the floating SelectionToolbar below.
            onSelectAll = { selectionManager.selectAll() },
            onDeselectAll = { selectionManager.clear() },
          )
        }
      },
    ) { padding ->
      Box(
        modifier =
          Modifier
            .padding(padding)
            .fillMaxSize()
            .selectionToolbarScroll(
              onExpand = { toolbarExpanded = true },
              onCollapse = { toolbarExpanded = false },
            ),
      ) {
        when (permissionState.status) {
          PermissionStatus.Granted -> {
            FolderListContent(
              folders = sortedFolders,
              noSearchResults = noSearchResults,
              searchActive = searchActive,
              searchQuery = searchQuery,
              onClearSearch = { searchQuery = "" },
              // Only the part of the keyboard above the navigation bar: the list already clears that.
              modifier =
                if (searchActive) {
                  Modifier.windowInsetsPadding(
                    WindowInsets.ime.exclude(WindowInsets(bottom = navigationBarHeight)),
                  )
                } else {
                  Modifier
                },
              loadError = loadError,
              isRescanning = isRescanning,
              hasCompletedInitialLoad = hasCompletedInitialLoad,
              hasCheckedIndex = hasCheckedIndex,
              tapThumbnailToSelect = { currentTapThumbnailToSelect },
              bottomPadding =
                if (selectionManager.isInSelectionMode) {
                  SelectionToolbarDefaults.contentBottomPadding()
                } else {
                  navigationBarHeight + MaterialTheme.spacing.small
                },
              navigationBarHeight = navigationBarHeight,
              listState = listState,
              isRefreshing = isRefreshing,
              selectionManager = selectionManager,
              folderCardSettings = folderCardSettings,
              onRefresh = onRefresh,
              onRescan = { viewModel.rescan() },
              onOpenFolderSettings = {
                navigator.navigate(PreferencesScreen)
                navigator.openSetting(FoldersPreferencesScreen)
              },
              onFolderClick = { folder ->
                if (searchActive) focusManager.clearFocus()
                if (selectionManager.isInSelectionMode) selectionManager.toggle(folder)
                else navigator.navigate(VideoListScreen(folder.bucketId, folder.name))
              },
              onFolderLongClick = { selectionManager.toggle(it) },
              isCheckingFolders = isCheckingFolders,
            )
          }
          is PermissionStatus.Denied -> {
            // Shared request: also handles "denied permanently" on Android 10 and below.
            PermissionDeniedState(onRequestPermission = requestStorageAccess)
          }
        }

        val markAsLabel = stringResource(R.string.mark_as_title)
        val playlistLabel = stringResource(R.string.add_to_playlist)
        val renameLabel = stringResource(R.string.rename)
        val deleteLabel = stringResource(R.string.delete)
        val hideLabel = stringResource(R.string.selection_hide_folder)
        val markAsIcon = ImageVector.vectorResource(R.drawable.ic_sym_done_all)
        val hideIcon = ImageVector.vectorResource(R.drawable.ic_sym_visibility_off_fill)

        // One folder:  Hide · Add to playlist · Rename · Mark as   [Delete]
        // Several:     Hide · Add to playlist · Mark as            [Delete]
        // Matches the video toolbar; Hide takes the slot Copy/Move has there.
        SelectionToolbar(
          visible = selectionManager.isInSelectionMode,
          expanded = toolbarExpanded,
          modifier = Modifier.align(Alignment.BottomCenter),
          primaryAction = SelectionAction(ImageVector.vectorResource(R.drawable.ic_sym_delete_fill), deleteLabel, { deleteDialogOpen.value = true }, destructive = true),
          actions = buildList {
            add(
              SelectionAction(hideIcon, hideLabel, {
                val folders = selectionManager.getSelectedItems()
                if (folders.isNotEmpty()) {
                  val previous = viewModel.hideFolders(folders)
                  selectionManager.clear()
                  feedback.show(
                    message = resources.getQuantityString(R.plurals.selection_folders_hidden, folders.size, folders.size),
                    onUndo = { viewModel.restoreBlacklist(previous) },
                  )
                }
              }),
            )
            add(
              SelectionAction(ImageVector.vectorResource(R.drawable.ic_sym_playlist_add_fill), playlistLabel, {
                withSelectedFolderVideos { videos ->
                  folderVideos = videos
                  addToPlaylistOpen.value = true
                }
              }),
            )
            // Rename only appears for a single folder; it is hidden, not disabled, otherwise.
            if (selectionManager.isSingleSelection) {
              add(SelectionAction(ImageVector.vectorResource(R.drawable.ic_sym_drive_file_rename_outline_fill), renameLabel, { renameDialogOpen.value = true }))
            }
            add(
              SelectionAction(markAsIcon, markAsLabel, {
                withSelectedFolderVideos { videos ->
                  folderVideos = videos
                  markAsOpen.value = true
                }
              }),
            )
          },
        )
      }

      if (linkShowOpen.value) {
        val folder = selectionManager.getSelectedItems().singleOrNull()
        if (folder != null) {
          LinkTargetSheet(
            path = folder.path,
            name = folder.name,
            isFolder = true,
            onDismiss = { linkShowOpen.value = false },
            onChanged = { message ->
              linkShowOpen.value = false
              selectionManager.clear()
              feedback.show(message = message)
            },
          )
        } else {
          // The folder left the selection; without this the sheet would open on the next one selected.
          SideEffect(Unit) { linkShowOpen.value = false }
        }
      }

      // "Mark as" for every video in the selected folders, with Undo.
      MarkAsHost(
        open = markAsOpen,
        selectedVideos = { folderVideos },
        allFinished = false,
        feedback = feedback,
        onApplied = { selectionManager.clear() },
      )

      AddToPlaylistSheet(
        isOpen = addToPlaylistOpen.value,
        videos = folderVideos,
        onDismiss = { addToPlaylistOpen.value = false },
        onSuccess = { selectionManager.clear() },
      )

      FolderSortDialog(
        isOpen = sortDialogOpen.value,
        onDismiss = { sortDialogOpen.value = false },
        sortType = folderSortType,
        sortOrder = folderSortOrder,
        unlimitedNameLines = unlimitedNameLines,
        showFolderPath = showFolderPath,
        showTotalVideosChip = showTotalVideosChip,
        showTotalDurationChip = showTotalDurationChip,
        showTotalSizeChip = showTotalSizeChip,
        showDateChip = showDateChip,
        onSortTypeChange = { browserPreferences.folderSortType.set(it) },
        onSortOrderChange = { browserPreferences.folderSortOrder.set(it) },
        onReset = {
          browserPreferences.folderSortType.set(FolderSortType.Title)
          browserPreferences.folderSortOrder.set(SortOrder.Ascending)
          appearancePreferences.unlimitedNameLines.set(false)
          browserPreferences.showFolderPath.set(false)
          browserPreferences.showTotalVideosChip.set(true)
          browserPreferences.showTotalDurationChip.set(false)
          browserPreferences.showTotalSizeChip.set(false)
          browserPreferences.showDateChip.set(false)
        },
        onUnlimitedNameLinesChange = { appearancePreferences.unlimitedNameLines.set(it) },
        onShowFolderPathChange = { browserPreferences.showFolderPath.set(it) },
        onShowTotalVideosChipChange = { browserPreferences.showTotalVideosChip.set(it) },
        onShowTotalDurationChipChange = { browserPreferences.showTotalDurationChip.set(it) },
        onShowTotalSizeChipChange = { browserPreferences.showTotalSizeChip.set(it) },
        onShowDateChipChange = { browserPreferences.showDateChip.set(it) },
      )

      // Gated so getSelectedItems()/map only runs while the sheet is open.
      if (deleteDialogOpen.value) {
        val selectedForDelete = selectionManager.getSelectedItems()
        DeleteConfirmationSheet(
          isOpen = true,
          onDismiss = { deleteDialogOpen.value = false },
          onConfirm = { selectionManager.deleteSelected() },
          titleRes = R.plurals.delete_title_folder,
          itemCount = selectedForDelete.size,
          itemNames = selectedForDelete.map { it.name },
          itemIcon = R.drawable.ic_sym_folder_fill,
        )
      }

      DeleteProgressDialog(
        progress = deleteProgress,
        onCancel = { viewModel.cancelDeletion() },
      )

      if (renameDialogOpen.value && selectionManager.isSingleSelection) {
        RenameSheet(
          isOpen = true,
          onDismiss = { renameDialogOpen.value = false },
          currentName = selectionManager.getSelectedItems().firstOrNull()?.name ?: "",
          onConfirm = { selectionManager.renameSelected(it) },
          titleRes = R.string.rename_title_folder,
          icon = R.drawable.ic_sym_folder_fill,
          existingNames = remember(videoFolders) { videoFolders.mapTo(HashSet()) { it.name } },
        )
      }
    }
  }
}

@Composable
private fun FolderListContent(
  folders: List<VideoFolder>,
  noSearchResults: Boolean,
  searchActive: Boolean,
  searchQuery: String,
  onClearSearch: () -> Unit,
  loadError: Boolean,
  isRescanning: Boolean,
  hasCompletedInitialLoad: Boolean,
  hasCheckedIndex: Boolean,
  tapThumbnailToSelect: () -> Boolean,
  bottomPadding: Dp,
  navigationBarHeight: androidx.compose.ui.unit.Dp,
  listState: LazyListState,
  isRefreshing: androidx.compose.runtime.MutableState<Boolean>,
  selectionManager: SelectionManager<VideoFolder, String>,
  folderCardSettings: FolderCardSettings,
  onRefresh: suspend () -> Unit,
  onRescan: () -> Unit,
  onOpenFolderSettings: () -> Unit,
  onFolderClick: (VideoFolder) -> Unit,
  onFolderLongClick: (VideoFolder) -> Unit,
  isCheckingFolders: Boolean,
  modifier: Modifier = Modifier,
) {
  // Kept so the message doesn't blank out while it fades away.
  val unmatchedQuery = remember { Ref<String>() }
  if (noSearchResults) unmatchedQuery.value = searchQuery.trim()
  // Rows glide when folders are filtered, added or moved; standard motion, so no bounce.
  val rowFadeSpec = remember { MotionScheme.standard().defaultEffectsSpec<Float>() }
  val rowPlacementSpec = remember { MotionScheme.standard().defaultSpatialSpec<IntOffset>() }

  // Before the saved index has been read the draw is still held, so no spinner is needed that
  // would vanish a frame later. With nothing cached, the first scan shows the full screen.
  val showFullScreenLoading = hasCheckedIndex && folders.isEmpty() && !hasCompletedInitialLoad
  // A background scan or pull-to-refresh leaves the empty state in place (the pull spinner is
  // enough); only the Rescan button swaps it for the scanning screen.
  val showEmpty = folders.isEmpty() && hasCompletedInitialLoad

  val pane =
    when {
      noSearchResults -> FolderListPane.NoResults
      loadError && folders.isEmpty() && !isRescanning -> FolderListPane.Error
      (isRescanning && folders.isEmpty()) || showFullScreenLoading -> FolderListPane.Scanning
      showEmpty -> FolderListPane.Empty
      else -> FolderListPane.List
    }

  val scrollbarAlpha by remember(folders.size) {
    val hasEnoughItems = folders.size > 20
    computedStateOf {
      if (!hasEnoughItems || (listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0)) 0f else 1f
    }
  }

  // Worked out once for the list instead of in every row.
  val cardDimens = rememberBrowserCardDimens()

  PullRefreshBox(
    isRefreshing = isRefreshing,
    onRefresh = onRefresh,
    listState = listState,
    modifier = modifier.fillMaxSize(),
  ) {
    // Content swaps with the M3 fade-through: the old content fades out quickly, then the new
    // content fades in with a slight scale-up.
    AnimatedContent(
      targetState = pane,
      modifier = Modifier.fillMaxSize(),
      transitionSpec = fadeThroughTransition(),
      label = "folderListPane",
    ) { target ->
      when (target) {
        FolderListPane.NoResults -> NoSearchResultsState(
          query = unmatchedQuery.value.orEmpty(),
          onClearSearch = onClearSearch,
          bottomPadding = navigationBarHeight,
        )

        FolderListPane.Error -> ErrorState(
          title = stringResource(R.string.error_loading_folders),
          message = stringResource(R.string.error_loading_folders_message),
          onRetry = onRescan,
          bottomPadding = navigationBarHeight,
        )

        FolderListPane.Scanning -> LoadingState(
          title = stringResource(R.string.scanning_for_videos),
          message = stringResource(R.string.please_wait),
          modifier = Modifier.fillMaxSize(),
        )

        FolderListPane.Empty -> EmptyState(
          icon = ImageVector.vectorResource(R.drawable.ic_sym_video_library_fill),
          title = stringResource(R.string.no_video_folders),
          message = stringResource(R.string.no_video_folders_message),
          bottomPadding = navigationBarHeight,
          modifier = Modifier.fillMaxSize(),
          action = {
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
            ) {
              FilledTonalButton(onClick = onRescan, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(R.string.empty_folders_rescan))
              }
              TextButton(onClick = onOpenFolderSettings, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(R.string.empty_folders_settings))
              }
            }
          },
        )

        FolderListPane.List -> Box(modifier = Modifier.fillMaxSize()) {
          LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().readableContentWidth(),
            contentPadding = PaddingValues(
              start = MaterialTheme.spacing.small,
              end = MaterialTheme.spacing.small,
              top = MaterialTheme.spacing.small,
              bottom = bottomPadding,
            ),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
          ) {
            itemsIndexed(folders, key = { _, it -> it.bucketId }, contentType = { _, _ -> "folder" }) { index, folder ->
              val isSelected by remember(selectionManager, folder.bucketId) {
                derivedStateOf { selectionManager.isSelected(folder) }
              }
              FolderCard(
                // A removed folder only fades out while searching: otherwise it just goes.
                modifier = Modifier.animateItem(
                  fadeInSpec = rowFadeSpec,
                  placementSpec = if (isCheckingFolders) null else rowPlacementSpec,
                  fadeOutSpec = if (searchActive) rowFadeSpec else null,
                ),
                folder = folder,
                settings = folderCardSettings,
                isSelected = isSelected,
                groupIndex = index,
                groupCount = folders.size,
                inSelectionMode = selectionManager.isInSelectionMode,
                dimens = cardDimens,
                onClick = { onFolderClick(folder) },
                onLongClick = { onFolderLongClick(folder) },
                onThumbClick = if (tapThumbnailToSelect()) {
                  { onFolderLongClick(folder) }
                } else {
                  null
                },
              )
            }
          }

          Box(modifier = Modifier.fillMaxSize().padding(bottom = navigationBarHeight)) {
            LazyColumnScrollbar(
              state = listState,
              settings = browserScrollbarSettings(scrollbarAlpha),
            ) {}
          }
        }
      }
    }
  }
}

/** What the folder list area currently shows; changes animate with a fade-through. */
private enum class FolderListPane { NoResults, Error, Scanning, Empty, List }

@Composable
private fun FolderSortDialog(
  isOpen: Boolean,
  onDismiss: () -> Unit,
  sortType: FolderSortType,
  sortOrder: SortOrder,
  unlimitedNameLines: Boolean,
  showFolderPath: Boolean,
  showTotalVideosChip: Boolean,
  showTotalDurationChip: Boolean,
  showTotalSizeChip: Boolean,
  showDateChip: Boolean,
  onSortTypeChange: (FolderSortType) -> Unit,
  onSortOrderChange: (SortOrder) -> Unit,
  onReset: () -> Unit,
  onUnlimitedNameLinesChange: (Boolean) -> Unit,
  onShowFolderPathChange: (Boolean) -> Unit,
  onShowTotalVideosChipChange: (Boolean) -> Unit,
  onShowTotalDurationChipChange: (Boolean) -> Unit,
  onShowTotalSizeChipChange: (Boolean) -> Unit,
  onShowDateChipChange: (Boolean) -> Unit,
) {
  val sortLabels = rememberSortOrderLabels()
  SortBottomSheet(
    isOpen = isOpen,
    onDismiss = onDismiss,
    title = stringResource(R.string.sort_view_options),
    sortType = sortType.name,
    onSortTypeChange = { key ->
      FolderSortType.entries.find { it.name == key }?.let(onSortTypeChange)
    },
    sortOrderAsc = sortOrder.isAscending,
    onSortOrderChange = { onSortOrderChange(if (it) SortOrder.Ascending else SortOrder.Descending) },
    onReset = onReset,
    options = listOf(
      SortOption(
        key = FolderSortType.Title.name,
        label = stringResource(R.string.sort_type_title),
        icon = ImageVector.vectorResource(id = R.drawable.ic_sym_sort_by_alpha_fill),
      ),
      SortOption(FolderSortType.Date.name, stringResource(R.string.sort_type_date), ImageVector.vectorResource(R.drawable.ic_sym_calendar_today_fill)),
      SortOption(FolderSortType.Size.name, stringResource(R.string.sort_type_size), ImageVector.vectorResource(R.drawable.ic_sym_swap_vert_fill)),
      SortOption(FolderSortType.VideoCount.name, stringResource(R.string.sort_type_video_count), ImageVector.vectorResource(R.drawable.ic_sym_video_library_fill)),
    ),
    getLabelForType = { key, _ ->
      when (key) {
        FolderSortType.Title.name -> Pair(sortLabels.aToZ, sortLabels.zToA)
        FolderSortType.Date.name -> Pair(sortLabels.oldest, sortLabels.newest)
        FolderSortType.Size.name -> Pair(sortLabels.smallest, sortLabels.largest)
        FolderSortType.VideoCount.name -> Pair(sortLabels.fewest, sortLabels.most)
        else -> Pair(sortLabels.asc, sortLabels.desc)
      }
    },
    visibilityToggles = listOf(
      VisibilityToggle(label = stringResource(R.string.view_toggle_full_name), checked = unlimitedNameLines, onCheckedChange = onUnlimitedNameLinesChange),
      VisibilityToggle(label = stringResource(R.string.path), checked = showFolderPath, onCheckedChange = onShowFolderPathChange),
      VisibilityToggle(label = stringResource(R.string.view_toggle_total_videos), checked = showTotalVideosChip, onCheckedChange = onShowTotalVideosChipChange),
      VisibilityToggle(label = stringResource(R.string.view_toggle_total_duration), checked = showTotalDurationChip, onCheckedChange = onShowTotalDurationChipChange),
      VisibilityToggle(label = stringResource(R.string.view_toggle_folder_size), checked = showTotalSizeChip, onCheckedChange = onShowTotalSizeChipChange),
      VisibilityToggle(label = stringResource(R.string.view_toggle_date), checked = showDateChip, onCheckedChange = onShowDateChipChange),
    ),
  )
}
