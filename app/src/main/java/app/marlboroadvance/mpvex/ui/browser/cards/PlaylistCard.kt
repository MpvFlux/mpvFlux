package app.marlboroadvance.mpvex.ui.browser.cards

import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.database.entities.PlaylistEntity
import app.marlboroadvance.mpvex.domain.media.model.VideoFolder

/**
 * Card for displaying a playlist item, drawn with [FolderCard].
 *
 * @param playlist The playlist entity to display
 * @param itemCount Number of items in the playlist
 * @param settings Chip and name options, shared with folder rows
 * @param onClick Action to perform when the card is clicked
 * @param onLongClick Action to perform when the card is long-pressed
 * @param onThumbClick Action to perform when the icon tile is clicked
 * @param modifier Optional modifier for the card
 * @param isSelected Whether the card is in a selected state
 * @param dimens Sizes for this screen, shared with video and folder rows
 */
@Composable
fun PlaylistCard(
  playlist: PlaylistEntity,
  itemCount: Int,
  settings: FolderCardSettings,
  onClick: () -> Unit,
  onLongClick: () -> Unit,
  onThumbClick: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
  isSelected: Boolean = false,
  dimens: BrowserCardDimens = rememberBrowserCardDimens(),
  groupIndex: Int = 0,
  groupCount: Int = 1,
  inSelectionMode: Boolean = false,
) {
  // Playlist shown as a folder for FolderCard. Rebuilt only when a shown field changes, so
  // FolderCard sees the same instance between unrelated recompositions.
  val folderModel = remember(playlist.id, playlist.name, playlist.updatedAt, itemCount) {
    VideoFolder(
      bucketId = playlist.id.toString(),
      name = playlist.name,
      path = "", // Not used for playlists
      videoCount = itemCount,
      totalSize = 0, // Not tracked for playlists
      totalDuration = 0, // Not tracked for playlists
      lastModified = playlist.updatedAt / 1000,
    )
  }

  // Network (M3U) or Local chip, using the same chip as every other row.
  val isM3u = playlist.isM3uPlaylist
  val typeChip = remember(isM3u, isSelected, dimens) {
    @Composable {
      UnifiedChip(
        text = stringResource(if (isM3u) R.string.network else R.string.playlist_type_local),
        isTertiary = isM3u,
        isOutlined = !isM3u,
        isSelected = isSelected,
        size = dimens.chipSize,
      )
    }
  }

  FolderCard(
    folder = folderModel,
    settings = settings,
    isSelected = isSelected,
    onClick = onClick,
    onLongClick = onLongClick,
    onThumbClick = onThumbClick,
    customIcon = ImageVector.vectorResource(R.drawable.ic_sym_playlist_play),
    modifier = modifier,
    customChipContent = typeChip,
    dimens = dimens,
    groupIndex = groupIndex,
    groupCount = groupCount,
    inSelectionMode = inSelectionMode,
  )
}
