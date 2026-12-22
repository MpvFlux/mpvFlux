package app.marlboroadvance.mpvex.ui.browser.dialogs

import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.graphics.vector.ImageVector
import android.text.format.DateUtils
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import app.marlboroadvance.mpvex.presentation.components.sheetContainerColor
import app.marlboroadvance.mpvex.ui.theme.IconSize
import app.marlboroadvance.mpvex.ui.theme.ComponentSize
import app.marlboroadvance.mpvex.ui.theme.spacing
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.database.entities.PlaylistEntity
import app.marlboroadvance.mpvex.database.repository.PlaylistRepository
import app.marlboroadvance.mpvex.domain.media.model.Video
import app.marlboroadvance.mpvex.ui.browser.components.rememberActionFeedbackState
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddToPlaylistSheet(
  isOpen: Boolean,
  videos: List<Video>,
  onDismiss: () -> Unit,
  onSuccess: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val repository = koinInject<PlaylistRepository>()
  val scope = rememberCoroutineScope()
  val context = LocalContext.current
  val feedback = rememberActionFeedbackState()

  if (!isOpen) return

  // Playlists with their item counts, only queried while the sheet is open. Null until loaded.
  val playlists by remember(repository) {
    combine(repository.observeAllPlaylists(), repository.observePlaylistItemCounts()) { all, counts ->
      all.sortedBy { it.name.lowercase() }.map { it to (counts[it.id] ?: 0) }
    }
  }.collectAsStateWithLifecycle(initialValue = null)

  var isCreating by rememberSaveable { mutableStateOf(false) }
  // Set once a choice is made: blocks a second tap and lets the sheet hide over the keyboard.
  var closing by remember { mutableStateOf(false) }
  val focusManager = LocalFocusManager.current
  val keyboardController = LocalSoftwareKeyboardController.current
  val density = LocalDensity.current
  val ime = WindowInsets.ime

  val sheetState = rememberBottomSheetState(
    initialValue = SheetValue.Hidden,
    confirmValueChange = { targetValue ->
      if (targetValue == SheetValue.Hidden && !closing && ime.getBottom(density) > 0) {
        focusManager.clearFocus()
        keyboardController?.hide()
        false
      } else {
        true
      }
    },
  )

  // The form must not open half off screen.
  LaunchedEffect(isCreating) { if (isCreating) sheetState.expand() }
  val close = rememberSheetCloser(sheetState)

  fun addVideosTo(createPlaylist: suspend () -> Pair<Int, String>) {
    if (closing) return
    closing = true
    keyboardController?.hide()
    scope.launch {
      val (playlistId, name) = createPlaylist()
      val items = videos.map { video -> video.path to video.displayName }
      repository.addItemsToPlaylist(playlistId, items)
      val message = context.resources.getQuantityString(R.plurals.playlist_videos_added, videos.size, videos.size, name)
      try {
        sheetState.hide()
      } finally {
        onSuccess()
        onDismiss()
        // After the sheet is gone, or the snackbar would be drawn underneath it.
        feedback.show(message)
      }
    }
  }

  ModalBottomSheet(
    containerColor = sheetContainerColor(),
    onDismissRequest = {
      when {
        ime.getBottom(density) > 0 -> {
          focusManager.clearFocus()
          keyboardController?.hide()
        }
        // Dismissing the create form returns to the list instead of closing.
        isCreating -> {
          isCreating = false
          scope.launch { sheetState.show() }
        }
        else -> onDismiss()
      }
    },
    sheetState = sheetState,
    dragHandle = { BottomSheetDefaults.DragHandle() },
    modifier = modifier,
  ) {
    BackHandler(enabled = isCreating) { isCreating = false }

    AnimatedContent(
      targetState = isCreating,
      transitionSpec = {
        if (targetState) {
          (slideInHorizontally { it } + fadeIn()) togetherWith (slideOutHorizontally { -it } + fadeOut())
        } else {
          (slideInHorizontally { -it } + fadeIn()) togetherWith (slideOutHorizontally { it } + fadeOut())
        }
      },
      label = "addToPlaylistContent",
    ) { creating ->
      if (creating) {
        CreatePlaylistForm(
          title = stringResource(R.string.create_new_playlist),
          cancelLabel = stringResource(R.string.back),
          onCancel = { isCreating = false },
          onConfirm = { name ->
            addVideosTo { repository.createPlaylist(name).toInt() to name }
          },
        )
      } else {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = MaterialTheme.spacing.large)
            .padding(bottom = MaterialTheme.spacing.larger),
          verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium),
        ) {
          // Header Section
          Column(modifier = Modifier.fillMaxWidth()) {
            Text(
              text = stringResource(R.string.add_to_playlist),
              style = MaterialTheme.typography.titleLarge,
            )
            Text(
              text = pluralStringResource(R.plurals.add_to_playlist_adding, videos.size, videos.size),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }

          // Create new playlist button
          OutlinedButton(
            onClick = { isCreating = true },
            modifier = Modifier.fillMaxWidth(),
            shapes = ButtonDefaults.shapes(),
          ) {
            Icon(
              imageVector = ImageVector.vectorResource(R.drawable.ic_sym_add_fill),
              contentDescription = null,
              modifier = Modifier.size(IconSize.small),
            )
            Spacer(modifier = Modifier.width(MaterialTheme.spacing.smaller))
            Text(
              text = stringResource(R.string.create_new_playlist),
            )
          }

          // Existing playlists
          val loadedPlaylists = playlists
          if (loadedPlaylists == null) {
            // Nothing yet, so the "no playlists" message doesn't flash while loading.
          } else if (loadedPlaylists.isNotEmpty()) {
            Text(
              text = stringResource(R.string.existing_playlists),
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.primary,
            )

            LazyColumn(
              modifier = Modifier.heightIn(max = ComponentSize.sheetListHeightTall),
              verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
              contentPadding = PaddingValues(vertical = MaterialTheme.spacing.extraSmall),
            ) {
              itemsIndexed(loadedPlaylists, key = { _, (playlist, _) -> playlist.id }, contentType = { _, _ -> "playlist" }) { index, (playlist, itemCount) ->
                PlaylistRow(
                  playlist = playlist,
                  index = index,
                  count = loadedPlaylists.size,
                  itemCount = itemCount,
                  onClick = { addVideosTo { playlist.id to playlist.name } },
                )
              }
            }
          } else {
            EmptyPlaylistsMessage()
          }
        }
      }
    }
  }
}

@Composable
private fun PlaylistRow(
  playlist: PlaylistEntity,
  index: Int,
  count: Int,
  itemCount: Int,
  onClick: () -> Unit,
) {
  SegmentedListItem(
    onClick = onClick,
    shapes = ListItemDefaults.segmentedShapes(index = index, count = count),
    colors = ListItemDefaults.segmentedColors(
      containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
      leadingContentColor = MaterialTheme.colorScheme.primary,
    ),
    modifier = Modifier.fillMaxWidth(),
    leadingContent = {
      Icon(
        imageVector = ImageVector.vectorResource(R.drawable.ic_sym_playlist_play),
        contentDescription = null,
        modifier = Modifier.size(ComponentSize.container),
      )
    },
    supportingContent = {
      Text(
        text = stringResource(
          R.string.playlist_row_subtitle,
          pluralStringResource(R.plurals.card_video_count, itemCount, itemCount),
          DateUtils.formatDateTime(
            LocalContext.current,
            playlist.updatedAt,
            DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_YEAR or DateUtils.FORMAT_ABBREV_MONTH,
          ),
        ),
        style = MaterialTheme.typography.bodySmall,
      )
    },
  ) {
    Text(
      text = playlist.name,
      style = MaterialTheme.typography.titleMedium,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
private fun EmptyPlaylistsMessage() {
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .padding(MaterialTheme.spacing.large),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
  ) {
    Icon(
      imageVector = ImageVector.vectorResource(R.drawable.ic_sym_playlist_add_fill),
      contentDescription = null,
      modifier = Modifier.size(ComponentSize.containerLarge),
      tint = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
      text = stringResource(R.string.no_playlists_yet),
      style = MaterialTheme.typography.titleMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
      text = stringResource(R.string.create_first_playlist_hint),
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}
