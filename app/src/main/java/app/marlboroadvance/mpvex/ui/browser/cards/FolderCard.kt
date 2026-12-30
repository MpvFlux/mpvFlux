@file:OptIn(
  androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
)

package app.marlboroadvance.mpvex.ui.browser.cards

import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.vectorResource
import android.content.Context
import android.text.format.DateUtils
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColor
import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.domain.media.model.VideoFolder
import app.marlboroadvance.mpvex.ui.theme.IconSize
import app.marlboroadvance.mpvex.utils.storage.VideoScanUtils

@Immutable
data class FolderCardSettings(
  val unlimitedNameLines: Boolean = false,
  val showTotalVideosChip: Boolean = true,
  val showTotalDurationChip: Boolean = true,
  val showTotalSizeChip: Boolean = true,
  val showDateChip: Boolean = true,
  val showFolderPath: Boolean = true,
)

@Composable
fun FolderCard(
  folder: VideoFolder,
  settings: FolderCardSettings,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  isSelected: Boolean = false,
  onLongClick: (() -> Unit)? = null,
  // Set only when tapping the icon tile selects; otherwise the row handles the tap.
  onThumbClick: (() -> Unit)? = null,
  customIcon: ImageVector? = null,
  // Extra word after the video count, e.g. a playlist's "Local" or "Network".
  extraDetail: String? = null,
  // Optional preview (e.g. a video frame) drawn in the tile instead of the folder icon.
  thumbnail: (@Composable () -> Unit)? = null,
  // Sizes for this screen, shared with video rows. Lists can compute this once.
  dimens: BrowserCardDimens = rememberBrowserCardDimens(),
  // Position of this row in the list, so SegmentedListItem rounds the outer corners of the group.
  groupIndex: Int = 0,
  groupCount: Int = 1,
  // True while multi-select is active, so unselected rows are announced as unchecked.
  inSelectionMode: Boolean = false,
) {
  val internalLabel = stringResource(R.string.card_storage_internal)
  val externalLabel = stringResource(R.string.generic_external)
  val displayPath = remember(folder.path, folder.name, internalLabel, externalLabel) {
    shortenPath(folder.path, folder.name, internalLabel, externalLabel)
  }
  val context = LocalContext.current
  // "28 videos · 14.2 GB", in the order the options are listed.
  val countText = if (settings.showTotalVideosChip && folder.videoCount > 0) {
    pluralStringResource(R.plurals.card_video_count, folder.videoCount, folder.videoCount)
  } else {
    null
  }
  val summary = remember(
    countText, extraDetail, folder.totalSize, folder.totalDuration,
    settings.showTotalSizeChip, settings.showTotalDurationChip,
  ) {
    listOfNotNull(
      countText,
      extraDetail,
      if (settings.showTotalSizeChip && folder.totalSize > 0) VideoScanUtils.formatFileSize(folder.totalSize) else null,
      if (settings.showTotalDurationChip && folder.totalDuration > 0) formatTotalDuration(context, folder.totalDuration) else null,
    ).joinToString(" · ")
  }
  // Where the folder is, and when it last changed.
  val locationLine = remember(displayPath, folder.lastModified, settings.showFolderPath, settings.showDateChip) {
    listOfNotNull(
      displayPath.takeIf { settings.showFolderPath && it.isNotEmpty() },
      if (settings.showDateChip && folder.lastModified > 0) formatDate(context, folder.lastModified) else null,
    ).joinToString(" · ")
  }

  // Drives the tile colours only; the row container and its selection state come from
  // SelectableListRow.
  val selectionTransition = updateTransition(targetState = isSelected, label = "folder_selection")
  val shapes = browserRowShapes(index = groupIndex, count = groupCount)

  SelectableListRow(
    isSelected = isSelected,
    inSelectionMode = inSelectionMode,
    onClick = onClick,
    onLongClick = onLongClick,
    shapes = shapes,
    modifier = modifier.fillMaxWidth(),
    leadingContent = {
      FolderIconContainer(
        isSelected = isSelected,
        selectionTransition = selectionTransition,
        customIcon = customIcon,
        thumbnail = thumbnail,
        onThumbClick = onThumbClick,
        onLongClick = onLongClick,
        dimens = dimens,
      )
    },
    supportingContent = if (summary.isEmpty() && locationLine.isEmpty()) {
      null
    } else {
      {
        Column {
          if (summary.isNotEmpty()) {
            Text(
              text = summary,
              style = MaterialTheme.typography.bodyMedium,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
          }
          if (locationLine.isNotEmpty()) {
            Text(
              text = locationLine,
              style = MaterialTheme.typography.bodySmall,
              maxLines = dimens.folderPathMaxLines,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    },
    // The space is kept on a selected row, so its text doesn't wrap differently.
    trailingContent = {
      when {
        isSelected -> Spacer(Modifier.size(IconSize.medium))
        inSelectionMode -> Box(Modifier.size(IconSize.medium), Alignment.Center) { RowSelectionMark(checked = false) }
        else -> {
          val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
          Icon(
            imageVector = ImageVector.vectorResource(R.drawable.ic_sym_chevron_right),
            contentDescription = null,
            // The drawable isn't mirrored by itself, because the player uses it for seeking.
            modifier = if (isRtl) Modifier.scale(scaleX = -1f, scaleY = 1f) else Modifier,
          )
        }
      }
    },
    verticalAlignment = Alignment.CenterVertically,
    contentPadding = PaddingValues(dimens.rowPadding),
  ) {
    Text(
      text = folder.name,
      style = MaterialTheme.typography.titleMedium,
      maxLines = if (settings.unlimitedNameLines) Int.MAX_VALUE else 2,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
private fun FolderIconContainer(
  isSelected: Boolean,
  selectionTransition: Transition<Boolean>,
  customIcon: ImageVector?,
  thumbnail: (@Composable () -> Unit)?,
  onThumbClick: (() -> Unit)?,
  onLongClick: (() -> Unit)?,
  dimens: BrowserCardDimens,
) {
  // When selected, the whole tile becomes the tick: it fills with primary (the row itself
  // turns secondaryContainer, so the tile has to differ) and swaps the folder icon for a check.
  val motion = MaterialTheme.motionScheme
  val tileColor by selectionTransition.animateColor(
    transitionSpec = { motion.fastEffectsSpec() },
    label = "folder_tile_color",
  ) { selected ->
    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer
  }
  val iconTint = selectionTransition.animateColor(
    transitionSpec = { motion.fastEffectsSpec() },
    label = "folder_tile_icon_tint",
  ) { selected ->
    if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondaryContainer
  }
  val selectLabel = stringResource(R.string.select)
  // Tile is 48dp or more on every size tier; the floor keeps it a valid touch target.
  val tileSize = maxOf(dimens.folderTileSize, BrowserCardMotion.MinTouchTarget)

  Box(
    modifier = Modifier
      .size(tileSize)
      .clip(CircleShape)
      .drawBehind { drawRect(tileColor) }
      .then(
        if (onThumbClick != null) {
          Modifier.combinedClickable(
            onClick = onThumbClick,
            onClickLabel = selectLabel,
            role = Role.Button,
            // Long press on the tile behaves like long press on the row.
            onLongClick = onLongClick,
            indication = ripple(bounded = true),
            interactionSource = remember { MutableInteractionSource() },
          )
        } else {
          Modifier
        },
      ),
    contentAlignment = Alignment.Center,
  ) {
    AnimatedContent(
      targetState = isSelected,
      transitionSpec = {
        val enter = fadeIn(motion.fastEffectsSpec()) + scaleIn(
          animationSpec = motion.fastSpatialSpec(),
          initialScale = BrowserCardMotion.BadgeScale,
        )
        val exit = fadeOut(motion.fastEffectsSpec()) + scaleOut(
          animationSpec = motion.fastEffectsSpec(),
          targetScale = BrowserCardMotion.BadgeScale,
        )
        enter togetherWith exit
      },
      contentAlignment = Alignment.Center,
      label = "folder_tile_icon",
    ) { selected ->
      if (!selected && thumbnail != null) {
        // Preview fills the tile; the tile's clip keeps its corners.
        Box(modifier = Modifier.size(tileSize), contentAlignment = Alignment.Center) { thumbnail() }
      } else {
        Icon(
          painter = rememberVectorPainter(
            if (selected) ImageVector.vectorResource(R.drawable.ic_sym_check_fill) else customIcon ?: ImageVector.vectorResource(R.drawable.ic_sym_folder_fill),
          ),
          // Read while drawing, so the colour change doesn't recompose the tile.
          tint = { iconTint.value },
          // The row itself already reports "selected" to screen readers.
          contentDescription = null,
          modifier = Modifier.size(dimens.folderIconSize),
        )
      }
    }
  }
}

/**
 * Turns "/storage/emulated/0/Anime/Frieren" (folder "Frieren") into "Internal › Anime".
 * Any other volume under /storage (SD card, USB drive) is shown as [externalLabel].
 * Paths that aren't under /storage are shown as-is, minus the folder name.
 */
private fun shortenPath(
  path: String,
  name: String,
  internalLabel: String,
  externalLabel: String,
): String {
  val parent = path.removeSuffix("/").removeSuffix(name).removeSuffix("/")
  if (parent.isEmpty()) return ""
  if (!parent.startsWith("/storage/")) return parent

  // "emulated/0/Anime" -> volume "emulated", rest "0/Anime".
  val afterStorage = parent.removePrefix("/storage/")
  val volume = afterStorage.substringBefore('/')
  val rest = afterStorage.substringAfter('/', "")

  val (rootLabel, folders) = if (volume == "emulated") {
    // Internal storage of any user (/storage/emulated/0, /storage/emulated/10, ...):
    // the first segment is the user id, not a folder.
    internalLabel to rest.substringAfter('/', "")
  } else {
    externalLabel to rest
  }

  return (listOf(rootLabel) + folders.split('/'))
    .filter { it.isNotBlank() }
    .joinToString(" › ")
}

internal fun formatTotalDuration(context: Context, duration: Long): String {
  val hours = duration / 3_600_000
  val minutes = (duration % 3_600_000) / 60_000
  return when {
    hours > 0 -> context.getString(R.string.card_duration_hours_minutes, hours, minutes)
    minutes > 0 -> context.getString(R.string.card_duration_minutes, minutes)
    else -> context.getString(R.string.card_duration_less_than_minute)
  }
}

private fun formatDate(context: Context, timestampSeconds: Long): String {
  return DateUtils.formatDateTime(
    context,
    timestampSeconds * 1000,
    DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_YEAR or DateUtils.FORMAT_ABBREV_MONTH,
  )
}
