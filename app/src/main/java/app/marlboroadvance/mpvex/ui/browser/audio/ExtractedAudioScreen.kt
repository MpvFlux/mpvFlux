package app.marlboroadvance.mpvex.ui.browser.audio

import app.marlboroadvance.mpvex.ui.utils.horizontalContentInsets
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.TopAppBarDefaults
import app.marlboroadvance.mpvex.ui.theme.spacing
import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.preferences.BrowserPreferences
import app.marlboroadvance.mpvex.preferences.PlayerPreferences
import app.marlboroadvance.mpvex.ui.browser.LocalNavigationBarHeight
import app.marlboroadvance.mpvex.ui.browser.ScrollToTopOnReselect
import app.marlboroadvance.mpvex.ui.browser.cards.BrowserCardDimens
import app.marlboroadvance.mpvex.ui.browser.cards.MetaTag
import app.marlboroadvance.mpvex.ui.browser.cards.rememberBrowserCardDimens
import app.marlboroadvance.mpvex.ui.browser.components.BrowserTopBar
import app.marlboroadvance.mpvex.ui.browser.components.TopBarIconButton
import app.marlboroadvance.mpvex.ui.browser.components.rememberActionFeedbackState
import app.marlboroadvance.mpvex.ui.browser.dialogs.DeleteConfirmationSheet
import app.marlboroadvance.mpvex.ui.browser.dialogs.RenameSheet
import app.marlboroadvance.mpvex.ui.browser.sheets.rememberAudioFolderPicker
import app.marlboroadvance.mpvex.ui.browser.states.DelayedLoadingIndicator
import app.marlboroadvance.mpvex.ui.browser.states.EmptyState
import app.marlboroadvance.mpvex.ui.browser.states.ErrorState
import app.marlboroadvance.mpvex.ui.player.PlayerActivity
import app.marlboroadvance.mpvex.ui.utils.readableContentWidth
import app.marlboroadvance.mpvex.utils.media.MediaUtils
import app.marlboroadvance.mpvex.utils.storage.AudioFolderStore
import app.marlboroadvance.mpvex.utils.storage.VideoScanUtils
import org.koin.compose.koinInject
import java.text.DateFormat
import java.util.Date
import app.marlboroadvance.mpvex.ui.browser.cards.browserRowColors
import app.marlboroadvance.mpvex.ui.browser.cards.browserRowShapes

/** Audio tab: the files in the folder chosen for Extract audio. */
object ExtractedAudioScreen {
  @OptIn(ExperimentalMaterial3ExpressiveApi::class)
  @Composable
  fun Content() {
    val context = LocalContext.current
    val navigator = app.marlboroadvance.mpvex.ui.utils.rememberNavigator()
    val preferences = koinInject<BrowserPreferences>()
    val playerPreferences = koinInject<PlayerPreferences>()
    val viewModel: ExtractedAudioViewModel = viewModel(
      factory = ExtractedAudioViewModel.factory(context.applicationContext as android.app.Application, preferences),
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val pickFolder = rememberAudioFolderPicker()
    val navBarHeight = LocalNavigationBarHeight.current
    val listState = rememberLazyListState()
    ScrollToTopOnReselect(listState)
    val dimens = rememberBrowserCardDimens()

    // Files can change outside the app (file manager, other apps).
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
      val observer = LifecycleEventObserver { _, event ->
        if (event == Lifecycle.Event.ON_RESUME) viewModel.refresh()
      }
      lifecycleOwner.lifecycle.addObserver(observer)
      onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val feedback = rememberActionFeedbackState()
    LaunchedEffect(viewModel) {
      viewModel.events.collect { event ->
        when (event) {
          ExtractedAudioViewModel.Event.Renamed ->
            feedback.show(context.getString(R.string.rename_success))
          ExtractedAudioViewModel.Event.RenameFailed ->
            feedback.show(context.getString(R.string.rename_failed), isError = true)
          ExtractedAudioViewModel.Event.Deleted ->
            feedback.show(context.resources.getQuantityString(R.plurals.delete_result_items, 1, 1))
          ExtractedAudioViewModel.Event.DeleteFailed ->
            feedback.show(context.getString(R.string.delete_result_failed), isError = true)
        }
      }
    }

    var renameTarget by remember { mutableStateOf<AudioFolderStore.AudioFile?>(null) }
    var deleteTarget by remember { mutableStateOf<AudioFolderStore.AudioFile?>(null) }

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
          title = stringResource(R.string.audio_tab_title),
          subtitle = state.folderName,
          isInSelectionMode = false,
          selectedCount = 0,
          totalCount = state.files.size,
          onCancelSelection = {},
          onSettingsClick = { navigator.navigate(app.marlboroadvance.mpvex.ui.preferences.PreferencesScreen) },
          additionalActions = {
            TopBarIconButton(
              icon = ImageVector.vectorResource(R.drawable.ic_sym_folder_open_fill),
              contentDescription = stringResource(R.string.pref_audio_folder_title),
              onClick = pickFolder,
            )
          },
        )
      },
    ) { padding ->
      Box(modifier = Modifier.padding(padding).fillMaxSize()) {
        when {
          !state.hasLoaded && state.files.isEmpty() -> DelayedLoadingIndicator()

          state.folderUri == null || !state.hasAccess -> EmptyState(
            icon = ImageVector.vectorResource(R.drawable.ic_sym_folder_open_fill),
            title = stringResource(
              if (state.folderUri == null) R.string.audio_no_folder_title else R.string.audio_access_lost_title,
            ),
            message = stringResource(
              if (state.folderUri == null) R.string.audio_no_folder_message else R.string.audio_access_lost_message,
            ),
            modifier = Modifier.fillMaxSize(),
            bottomPadding = navBarHeight,
            action = {
              FilledTonalButton(onClick = pickFolder, shapes = ButtonDefaults.shapes()) { Text(stringResource(R.string.extract_audio_choose_folder)) }
            },
          )

          state.loadFailed -> ErrorState(
            title = stringResource(R.string.audio_load_error_title),
            message = stringResource(R.string.audio_load_error_message),
            onRetry = viewModel::refresh,
            bottomPadding = navBarHeight,
          )

          state.files.isEmpty() -> EmptyState(
            icon = ImageVector.vectorResource(R.drawable.ic_sym_library_music_fill),
            title = stringResource(R.string.audio_empty_title),
            message = stringResource(R.string.audio_empty_message),
            modifier = Modifier.fillMaxSize(),
            bottomPadding = navBarHeight,
          )

          else -> LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().readableContentWidth(),
            contentPadding = PaddingValues(start = MaterialTheme.spacing.small, top = MaterialTheme.spacing.smaller, end = MaterialTheme.spacing.small, bottom = navBarHeight + MaterialTheme.spacing.larger),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
          ) {
            itemsIndexed(state.files, key = { _, file -> file.uri.toString() }, contentType = { _, _ -> "audio" }) { index, file ->
              AudioFileRow(
                file = file,
                index = index,
                count = state.files.size,
                dimens = dimens,
                onPlay = { playAudio(context, state.files, index, playerPreferences.playlistMode.get()) },
                onShare = {
                  val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "audio/*"
                    putExtra(Intent.EXTRA_STREAM, file.uri)
                    clipData = ClipData.newRawUri(file.name, file.uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                  }
                  context.startActivity(Intent.createChooser(intent, file.name))
                },
                onRename = { renameTarget = file },
                onDelete = { deleteTarget = file },
              )
            }
          }
        }
      }
    }

    renameTarget?.let { file ->
      RenameSheet(
        isOpen = true,
        onDismiss = { renameTarget = null },
        onConfirm = { newName ->
          viewModel.rename(file, newName)
          renameTarget = null
        },
        currentName = file.baseName,
        titleRes = R.string.rename_title_file,
        icon = R.drawable.ic_sym_music_note,
        // As written on disk: the lower-cased [AudioFile.extension] would rename "Song.MP3".
        extension = file.name.removePrefix(file.baseName).takeIf { it.isNotEmpty() },
        existingNames = remember(state.files) { state.files.mapTo(HashSet()) { it.name } },
      )
    }

    deleteTarget?.let { file ->
      DeleteConfirmationSheet(
        isOpen = true,
        onDismiss = { deleteTarget = null },
        onConfirm = {
          viewModel.delete(file)
          deleteTarget = null
        },
        titleRes = R.plurals.delete_title_file,
        itemCount = 1,
        itemNames = listOf(file.name),
        itemIcon = R.drawable.ic_sym_music_note,
      )
    }
  }
}

/** How many neighbouring files go to the player, so the intent stays under Android's size limit. */
private const val MaxPlaylistSize = 500

/** Plays [files] from [index] with Next/Previous, or just that file when playlist mode is off. */
private fun playAudio(
  context: Context,
  files: List<AudioFolderStore.AudioFile>,
  index: Int,
  playlistMode: Boolean,
) {
  if (!playlistMode || files.size == 1) {
    MediaUtils.playFile(files[index].uri, context, "audio_tab")
    return
  }
  val start = (index - MaxPlaylistSize / 2).coerceIn(0, maxOf(0, files.size - MaxPlaylistSize))
  val uris = files.subList(start, minOf(files.size, start + MaxPlaylistSize)).map { it.uri }
  val intent = Intent(Intent.ACTION_VIEW, files[index].uri).apply {
    setClass(context, PlayerActivity::class.java)
    addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_GRANT_READ_URI_PERMISSION)
    putParcelableArrayListExtra("playlist", ArrayList(uris))
    putExtra("playlist_index", index - start)
    putExtra("launch_source", "playlist")
  }
  context.startActivity(intent)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AudioFileRow(
  file: AudioFolderStore.AudioFile,
  index: Int,
  count: Int,
  dimens: BrowserCardDimens,
  onPlay: () -> Unit,
  onShare: () -> Unit,
  onRename: () -> Unit,
  onDelete: () -> Unit,
) {
  var showMenu by remember { mutableStateOf(false) }
  val format = file.extension.uppercase()
  val detailLine = remember(file) {
    listOfNotNull(
      VideoScanUtils.formatFileSize(file.size),
      file.lastModified.takeIf { it > 0 }?.let { DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(it)) },
    ).joinToString(" · ")
  }

  // Same connected-list row and leading tile as the video and folder cards.
  SegmentedListItem(
    onClick = onPlay,
    onLongClick = { showMenu = true },
    shapes = browserRowShapes(index = index, count = count),
    colors = browserRowColors(),
    verticalAlignment = Alignment.CenterVertically,
    contentPadding = PaddingValues(dimens.rowPadding),
    leadingContent = {
      Box(
        modifier = Modifier
          .size(dimens.folderTileSize)
          .clip(CircleShape)
          .background(MaterialTheme.colorScheme.secondaryContainer),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          ImageVector.vectorResource(R.drawable.ic_sym_music_note),
          contentDescription = null,
          modifier = Modifier.size(dimens.folderIconSize),
          tint = MaterialTheme.colorScheme.onSecondaryContainer,
        )
      }
    },
    supportingContent = {
      Column(verticalArrangement = Arrangement.spacedBy(dimens.detailsSpacing)) {
        Text(detailLine, style = MaterialTheme.typography.bodySmall)
        if (format.isNotEmpty()) MetaTag(text = format)
      }
    },
    trailingContent = {
      Box {
        IconButton(onClick = { showMenu = true }, shapes = IconButtonDefaults.shapes()) {
          Icon(ImageVector.vectorResource(R.drawable.ic_sym_more_vert), contentDescription = stringResource(R.string.cd_more_options))
        }
        DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
          DropdownMenuItem(
            text = { Text(stringResource(R.string.generic_share)) },
            leadingIcon = { Icon(ImageVector.vectorResource(R.drawable.ic_sym_share_fill), contentDescription = null) },
            onClick = { showMenu = false; onShare() },
          )
          DropdownMenuItem(
            text = { Text(stringResource(R.string.rename)) },
            leadingIcon = { Icon(ImageVector.vectorResource(R.drawable.ic_sym_drive_file_rename_outline_fill), contentDescription = null) },
            onClick = { showMenu = false; onRename() },
          )
          DropdownMenuItem(
            text = { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) },
            leadingIcon = { Icon(ImageVector.vectorResource(R.drawable.ic_sym_delete_fill), contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            onClick = { showMenu = false; onDelete() },
          )
        }
      }
    },
  ) {
    Text(file.name, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium)
  }
}
