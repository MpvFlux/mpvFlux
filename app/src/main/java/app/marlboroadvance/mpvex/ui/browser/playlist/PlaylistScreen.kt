package app.marlboroadvance.mpvex.ui.browser.playlist

import app.marlboroadvance.mpvex.ui.browser.cards.rememberBrowserCardDimens
import app.marlboroadvance.mpvex.ui.utils.horizontalContentInsets
import androidx.compose.ui.res.vectorResource
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.rememberCoroutineScope
import app.marlboroadvance.mpvex.ui.browser.dialogs.RenameSheet
import app.marlboroadvance.mpvex.ui.player.PlayerActivity
import app.marlboroadvance.mpvex.ui.preferences.PreferencesScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Text
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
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
import app.marlboroadvance.mpvex.ui.browser.dialogs.DeleteConfirmationSheet
import app.marlboroadvance.mpvex.ui.browser.components.rememberActionFeedbackState
import app.marlboroadvance.mpvex.ui.browser.selection.rememberSelectionManager
import app.marlboroadvance.mpvex.ui.browser.sheets.PlaylistActionSheet
import app.marlboroadvance.mpvex.ui.browser.states.EmptyState
import app.marlboroadvance.mpvex.ui.utils.rememberNavigator
import app.marlboroadvance.mpvex.ui.utils.readableContentWidth
import kotlinx.serialization.Serializable
import org.koin.compose.koinInject

@Serializable
data object PlaylistScreen : Screen {
  @OptIn(ExperimentalMaterial3ExpressiveApi::class)
  @Composable
  override fun Content() {
    val context = LocalContext.current
    val navigator = rememberNavigator()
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
      onRenameItem = { item, newName ->
        runCatching { repository.updatePlaylist(item.playlist.copy(name = newName.trim())) }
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
    var showActionSheet by rememberSaveable { mutableStateOf(false) }
    val deleteDialogOpen = rememberSaveable { mutableStateOf(false) }
    val renameDialogOpen = rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val playFailedMessage = stringResource(R.string.playlist_play_failed)
    
    val navBarHeight = LocalNavigationBarHeight.current

    SideEffect(selectionManager.isInSelectionMode) {
      showFloatingBottomBar = selectionManager.isInSelectionMode
      // updateSelectionState resets the hide flag, so it runs first.
      NavigationBarState.updateSelectionState(
        inSelectionMode = selectionManager.isInSelectionMode,
        onlyVideos = false
      )
      NavigationBarState.updateBottomBarVisibility(!selectionManager.isInSelectionMode)
    }

    BackHandler(enabled = selectionManager.isInSelectionMode) { selectionManager.clear() }

    // Worked out once for the list instead of in every row.
    val cardDimens = rememberBrowserCardDimens()
    val listState = rememberLazyListState()
    ScrollToTopOnReselect(listState)
    // Fills the bar once the list is scrolled under it.
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior(listState)

    Scaffold(
      modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
      // Sides only: the lists clear the bottom themselves (LocalNavigationBarHeight), so they can
      // scroll under the floating bar.
      contentWindowInsets = horizontalContentInsets,
      topBar = {
        BrowserTopBar(
          scrollBehavior = scrollBehavior,
          title = stringResource(R.string.playlists_title),
          isInSelectionMode = selectionManager.isInSelectionMode,
          selectedCount = selectionManager.selectedCount,
          totalCount = playlistsWithCount.size,
          onCancelSelection = { selectionManager.clear() },
          onSettingsClick = { navigator.navigate(PreferencesScreen) },
          // Selection actions live in the floating SelectionToolbar.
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
            icon = { Icon(ImageVector.vectorResource(R.drawable.ic_sym_add_fill), contentDescription = null) },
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
            icon = ImageVector.vectorResource(R.drawable.ic_sym_playlist_play),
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
            itemsIndexed(items = playlistsWithCount, key = { _, item -> item.playlist.id }, contentType = { _, _ -> "playlist" }) { index, item ->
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
                  else navigator.navigate(PlaylistDetailScreen(item.playlist.id))
                },
                onLongClick = { selectionManager.toggle(item) },
                inSelectionMode = selectionManager.isInSelectionMode,
                dimens = cardDimens,
              )
            }
          }
        }

        val playIcon = ImageVector.vectorResource(R.drawable.ic_sym_play_arrow_fill)
        val playLabel = stringResource(R.string.cd_play)
        val renameIcon = ImageVector.vectorResource(R.drawable.ic_sym_drive_file_rename_outline_fill)
        val renameLabel = stringResource(R.string.rename)
        SelectionToolbar(
          visible = showFloatingBottomBar,
          modifier = Modifier.align(Alignment.BottomCenter),
          primaryAction = SelectionAction(
            icon = ImageVector.vectorResource(R.drawable.ic_sym_delete_fill),
            label = stringResource(R.string.delete),
            onClick = { deleteDialogOpen.value = true },
            destructive = true,
          ),
          actions = buildList {
            add(
              SelectionAction(playIcon, playLabel, {
                val selected = selectionManager.getSelectedItems()
                scope.launch {
                  if (playPlaylists(context, repository, selected)) {
                    selectionManager.clear()
                  } else {
                    feedback.show(playFailedMessage, isError = true)
                  }
                }
              }),
            )
            // Rename only appears for a single playlist; it is hidden, not disabled, otherwise.
            if (selectionManager.isSingleSelection) {
              add(SelectionAction(renameIcon, renameLabel, { renameDialogOpen.value = true }))
            }
          },
        )
      }

      // Gated so getSelectedItems()/map only runs while the sheet is open.
      if (deleteDialogOpen.value) {
        val selectedForDelete = selectionManager.getSelectedItems()
        DeleteConfirmationSheet(
          isOpen = true,
          onDismiss = { deleteDialogOpen.value = false },
          onConfirm = { selectionManager.deleteSelected() },
          titleRes = R.plurals.delete_title_playlist,
          itemCount = selectedForDelete.size,
          itemNames = selectedForDelete.map { it.playlist.name },
          itemIcon = R.drawable.ic_sym_playlist_play,
        )
      }

      if (renameDialogOpen.value && selectionManager.isSingleSelection) {
        RenameSheet(
          isOpen = true,
          onDismiss = { renameDialogOpen.value = false },
          currentName = selectionManager.getSelectedItems().firstOrNull()?.playlist?.name ?: "",
          onConfirm = { selectionManager.renameSelected(it) },
          titleRes = R.string.rename_playlist,
          icon = R.drawable.ic_sym_playlist_play,
          existingNames = remember(playlistsWithCount) { playlistsWithCount.mapTo(HashSet()) { it.playlist.name } },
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

/**
 * Plays [playlists] in list order. One playlist is loaded by the player from its id, like a tap
 * inside it; several are handed over as one queue. Returns false if nothing could be started.
 */
private suspend fun playPlaylists(
  context: Context,
  repository: PlaylistRepository,
  playlists: List<PlaylistWithCount>,
): Boolean {
  val queue = withContext(Dispatchers.IO) {
    playlists
      .flatMap { repository.getPlaylistItems(it.playlist.id) }
      // Local files that no longer exist are skipped; streams are kept.
      .filter { Uri.parse(it.filePath).scheme != null || File(it.filePath).exists() }
  }
  val first = queue.firstOrNull() ?: return false

  // The player needs a scheme on the launch URI; local items are stored as plain paths.
  val firstUri = Uri.parse(first.filePath).let { if (it.scheme == null) Uri.fromFile(File(first.filePath)) else it }
  val intent = Intent(Intent.ACTION_VIEW, firstUri).apply {
    setClass(context, PlayerActivity::class.java)
    putExtra("internal_launch", true)
    putExtra("launch_source", "playlist")
    putExtra("title", first.fileName)
    putExtra("absolute_path", first.filePath)
    val single = playlists.singleOrNull()
    if (single != null) {
      val items = withContext(Dispatchers.IO) { repository.getPlaylistItems(single.playlist.id) }
      putExtra("playlist_id", single.playlist.id)
      putExtra("playlist_index", items.indexOfFirst { it.id == first.id }.coerceAtLeast(0))
    } else {
      putParcelableArrayListExtra("playlist", ArrayList(queue.map { Uri.parse(it.filePath) }))
      putExtra("playlist_index", 0)
    }
  }
  // A very large combined queue can exceed what an Intent can carry.
  return runCatching { context.startActivity(intent) }.isSuccess
}
