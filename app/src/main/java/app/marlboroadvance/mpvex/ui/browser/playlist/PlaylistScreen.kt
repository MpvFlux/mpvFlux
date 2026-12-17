package app.marlboroadvance.mpvex.ui.browser.playlist

import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Add
import app.marlboroadvance.mpvex.R
import androidx.compose.ui.res.stringResource
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Text
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import app.marlboroadvance.mpvex.ui.theme.spacing
import androidx.lifecycle.viewmodel.compose.viewModel
import app.marlboroadvance.mpvex.database.repository.PlaylistRepository
import app.marlboroadvance.mpvex.preferences.AppearancePreferences
import app.marlboroadvance.mpvex.preferences.preference.collectAsState
import app.marlboroadvance.mpvex.presentation.Screen
import app.marlboroadvance.mpvex.ui.browser.LocalNavigationBarHeight
import app.marlboroadvance.mpvex.ui.browser.ScrollToTopOnReselect
import app.marlboroadvance.mpvex.ui.browser.NavigationBarState
import app.marlboroadvance.mpvex.ui.browser.cards.FolderCardSettings
import app.marlboroadvance.mpvex.ui.browser.cards.PlaylistCard
import app.marlboroadvance.mpvex.ui.browser.components.SelectionAction
import app.marlboroadvance.mpvex.ui.browser.components.SelectionToolbar
import app.marlboroadvance.mpvex.ui.browser.components.SelectionToolbarDefaults
import app.marlboroadvance.mpvex.ui.browser.components.BrowserTopBar
import app.marlboroadvance.mpvex.ui.browser.components.actionFeedbackClearance
import app.marlboroadvance.mpvex.ui.browser.dialogs.DeleteConfirmationDialog
import app.marlboroadvance.mpvex.ui.browser.components.rememberActionFeedbackState
import app.marlboroadvance.mpvex.ui.browser.selection.rememberSelectionManager
import app.marlboroadvance.mpvex.ui.browser.sheets.PlaylistActionSheet
import app.marlboroadvance.mpvex.ui.browser.states.EmptyState
import app.marlboroadvance.mpvex.ui.utils.LocalBackStack
import app.marlboroadvance.mpvex.ui.utils.readableContentWidth
import kotlinx.serialization.Serializable
import org.koin.compose.koinInject

@Serializable
object PlaylistScreen : Screen {
  @OptIn(ExperimentalMaterial3ExpressiveApi::class)
  @Composable
  override fun Content() {
    val context = LocalContext.current
    val backstack = LocalBackStack.current
    val appearancePreferences = koinInject<AppearancePreferences>()
    val repository = koinInject<PlaylistRepository>()
    
    val viewModel: PlaylistViewModel = viewModel(
      factory = PlaylistViewModel.factory(context.applicationContext as android.app.Application)
    )

    val playlistsWithCount by viewModel.playlistsWithCount.collectAsStateWithLifecycle()
    val hasCompletedInitialLoad by viewModel.hasCompletedInitialLoad.collectAsStateWithLifecycle()
    val feedback = rememberActionFeedbackState()

    val selectionManager = rememberSelectionManager(
      items = playlistsWithCount,
      getId = { it.playlist.id },
      onDeleteItems = { playlistsToDelete, _ -> 
        playlistsToDelete.forEach { viewModel.deletePlaylist(it.playlist) }
        Pair(playlistsToDelete.size, 0)
      },
      onRenameItem = { _, _ -> 
        Result.success(Unit)
      },
      onOperationComplete = { viewModel.refresh() },
      feedback = feedback,
      deletedMessage = R.plurals.delete_result_playlists,
    )

    val unlimitedNameLines by appearancePreferences.unlimitedNameLines.collectAsState()
    val folderCardSettings = remember(unlimitedNameLines) {
      FolderCardSettings(
        unlimitedNameLines = unlimitedNameLines,
        showTotalVideosChip = true,
        showTotalDurationChip = false,
        showTotalSizeChip = false,
        showDateChip = true,
        showFolderPath = false
      )
    }

    var showFloatingBottomBar by remember { mutableStateOf(false) }
    var showActionSheet by remember { mutableStateOf(false) }
    val deleteDialogOpen = rememberSaveable { mutableStateOf(false) }
    
    val navBarHeight = LocalNavigationBarHeight.current

    LaunchedEffect(selectionManager.isInSelectionMode) {
      showFloatingBottomBar = selectionManager.isInSelectionMode
      // updateSelectionState resets the hide flag, so it runs first.
      NavigationBarState.updateSelectionState(
        inSelectionMode = selectionManager.isInSelectionMode,
        onlyVideos = false
      )
      NavigationBarState.updateBottomBarVisibility(!selectionManager.isInSelectionMode)
    }

    BackHandler(enabled = selectionManager.isInSelectionMode) { selectionManager.clear() }

    val listState = rememberLazyListState()
    ScrollToTopOnReselect(listState)
    // Fills the bar once the list is scrolled under it.
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior(listState)

    Scaffold(
      modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
      topBar = {
        BrowserTopBar(
          scrollBehavior = scrollBehavior,
          title = stringResource(R.string.playlists_title),
          isInSelectionMode = selectionManager.isInSelectionMode,
          selectedCount = selectionManager.selectedCount,
          totalCount = playlistsWithCount.size,
          onCancelSelection = { selectionManager.clear() },
          // Delete lives in the floating SelectionToolbar.
          onRenameClick = null,
          isSingleSelection = selectionManager.isSingleSelection,
          onSelectAll = { selectionManager.selectAll() },
          onDeselectAll = { selectionManager.clear() },
        )
      },
      floatingActionButton = {
        if (!selectionManager.isInSelectionMode) {
          // Extended FAB with a label: the action is clear at a glance and it opens the
          // create form directly (the old sheet only had this one option left).
          ExtendedFloatingActionButton(
            onClick = { showActionSheet = true },
            icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
            text = { Text(stringResource(R.string.playlist_new)) },
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(bottom = navBarHeight).actionFeedbackClearance(),
          )
        }
      }
    ) { padding ->
      Box(modifier = Modifier.padding(padding).fillMaxSize()) {
        if (playlistsWithCount.isEmpty() && !hasCompletedInitialLoad) {
          // First read of the database is still running: show nothing instead of a brief "empty".
        } else if (playlistsWithCount.isEmpty()) {
          EmptyState(
            icon = Icons.AutoMirrored.Rounded.PlaylistPlay,
            title = stringResource(R.string.playlists_empty_title),
            message = stringResource(R.string.playlists_empty_message),
            modifier = Modifier.fillMaxSize(),
            bottomPadding = navBarHeight
          )
        } else {
          LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().readableContentWidth(),
            contentPadding = PaddingValues(
              start = MaterialTheme.spacing.smaller,
              top = MaterialTheme.spacing.smaller,
              end = MaterialTheme.spacing.smaller,
              bottom = if (showFloatingBottomBar) SelectionToolbarDefaults.contentBottomPadding() else navBarHeight + MaterialTheme.spacing.larger
            ),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)
          ) {
            itemsIndexed(items = playlistsWithCount, key = { _, item -> item.playlist.id }) { index, item ->
              val isSelected by remember(selectionManager, item.playlist.id) {
                derivedStateOf { selectionManager.isSelected(item) }
              }
              PlaylistCard(
                playlist = item.playlist,
                itemCount = item.itemCount,
                settings = folderCardSettings,
                isSelected = isSelected,
                groupIndex = index,
                groupCount = playlistsWithCount.size,
                onClick = {
                  if (selectionManager.isInSelectionMode) selectionManager.toggle(item)
                  else backstack.add(PlaylistDetailScreen(item.playlist.id))
                },
                onLongClick = { selectionManager.toggle(item) },
                onThumbClick = { 
                  if (selectionManager.isInSelectionMode) selectionManager.toggle(item)
                  else backstack.add(PlaylistDetailScreen(item.playlist.id))
                }
              )
            }
          }
        }

        SelectionToolbar(
          visible = showFloatingBottomBar,
          modifier = Modifier.align(Alignment.BottomCenter),
          actions = listOf(
            SelectionAction(
              icon = Icons.Rounded.Delete,
              label = stringResource(R.string.delete),
              onClick = { deleteDialogOpen.value = true },
              destructive = true,
            ),
          ),
        )
      }

      // Gated so getSelectedItems()/map only runs while the sheet is open.
      if (deleteDialogOpen.value) {
        val selectedForDelete = selectionManager.getSelectedItems()
        DeleteConfirmationDialog(
          isOpen = true,
          onDismiss = { deleteDialogOpen.value = false },
          onConfirm = { selectionManager.deleteSelected() },
          titleRes = R.plurals.delete_title_playlist,
          itemCount = selectedForDelete.size,
          itemNames = selectedForDelete.map { it.playlist.name }
        )
      }

      PlaylistActionSheet(
        isOpen = showActionSheet,
        onDismiss = { showActionSheet = false },
        repository = repository,
        context = context,
      )
    }
  }
}
