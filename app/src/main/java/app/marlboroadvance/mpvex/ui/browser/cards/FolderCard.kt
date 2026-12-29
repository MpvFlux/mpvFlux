@file:OptIn(
  androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
  androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
)

package app.marlboroadvance.mpvex.ui.browser.cards

import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.vectorResource
import android.content.Context
import android.text.format.DateUtils
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColor
import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.domain.media.model.VideoFolder
import app.marlboroadvance.mpvex.utils.storage.VideoScanUtils

// Sample text for loading chips: sized like a real size/duration chip but drawn invisibly.
private const val PlaceholderChipText = "00.0 GB"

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
  customChipContent: (@Composable () -> Unit)? = null,
  // Shows placeholder chips while the folder's size and duration are still being scanned.
  isScanning: Boolean = false,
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
  // Date rides on the path line as plain text, so the chips stay on one row.
  val context = LocalContext.current
  val dateText = remember(folder.lastModified, settings.showDateChip) {
    if (settings.showDateChip && folder.lastModified > 0) formatDate(context, folder.lastModified) else null
  }
  val detailLine = remember(displayPath, dateText, settings.showFolderPath) {
    listOfNotNull(displayPath.takeIf { settings.showFolderPath && it.isNotEmpty() }, dateText)
      .joinToString(" · ")
  }

  // Drives the tile colours only; the row container and its selection state come from
  // SelectableListRow.
  val selectionTransition = updateTransition(targetState = isSelected, label = "folder_selection")
  val shapes = ListItemDefaults.segmentedShapes(index = groupIndex, count = groupCount)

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
    supportingContent = {
      Column(verticalArrangement = Arrangement.spacedBy(dimens.detailsSpacing)) {
        if (detailLine.isNotEmpty()) {
          Text(
            text = detailLine,
            style = MaterialTheme.typography.bodySmall,
            maxLines = dimens.folderPathMaxLines,
            overflow = TextOverflow.Ellipsis,
          )
        }
        FolderMetadataChips(folder, settings, customChipContent, dimens, isSelected, isScanning)
      }
    },
  ) {
    Text(
      text = folder.name,
      style = MaterialTheme.typography.titleMediumEmphasized,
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
  // turns secondaryContainer, so the tile has to differ), rounds into a circle and swaps
  // the folder icon for a check.
  val motion = MaterialTheme.motionScheme
  val tileColor by selectionTransition.animateColor(
    transitionSpec = { motion.fastEffectsSpec() },
    label = "folder_tile_color",
  ) { selected ->
    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest
  }
  val iconTint = selectionTransition.animateColor(
    transitionSpec = { motion.fastEffectsSpec() },
    label = "folder_tile_icon_tint",
  ) { selected ->
    if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
  }
  val selectLabel = stringResource(R.string.select)
  // Tile is 48dp or more on every size tier; the floor keeps it a valid touch target.
  val tileSize = maxOf(dimens.folderTileSize, BrowserCardMotion.MinTouchTarget)
  // Corner radius in px: the theme's large corner at rest, half the side when selected.
  val restShape = MaterialTheme.shapes.large
  val density = LocalDensity.current
  val tileCorner by selectionTransition.animateFloat(
    transitionSpec = { motion.fastSpatialSpec() },
    label = "folder_tile_corner",
  ) { selected ->
    with(density) {
      val side = tileSize.toPx()
      if (selected) side / 2f else restShape.topStart.toPx(Size(side, side), this)
    }
  }

  Box(
    modifier = Modifier
      .size(tileSize)
      // Read in the layer block, so the shape morph doesn't recompose the tile.
      .graphicsLayer {
        shape = RoundedCornerShape(CornerSize(tileCorner.coerceAtLeast(0f)))
        clip = true
      }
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FolderMetadataChips(
  folder: VideoFolder,
  settings: FolderCardSettings,
  customChipContent: (@Composable () -> Unit)?,
  dimens: BrowserCardDimens,
  isSelected: Boolean,
  isScanning: Boolean,
) {
  val context = LocalContext.current

  // Formatted once per value instead of on every recomposition.
  val sizeText = remember(folder.totalSize, settings.showTotalSizeChip) {
    if (settings.showTotalSizeChip && folder.totalSize > 0) {
      VideoScanUtils.formatFileSize(folder.totalSize)
    } else {
      null
    }
  }
  val durationText = remember(folder.totalDuration, settings.showTotalDurationChip) {
    if (settings.showTotalDurationChip && folder.totalDuration > 0) {
      formatTotalDuration(context, folder.totalDuration)
    } else {
      null
    }
  }
  // One row only, in priority order (count, custom, size, duration): chips that don't fit
  // are dropped so every folder row keeps the same height.
  FlowRow(
    horizontalArrangement = Arrangement.spacedBy(dimens.chipSpacing),
    verticalArrangement = Arrangement.spacedBy(dimens.chipSpacing),
    maxLines = 1,
  ) {
    if (settings.showTotalVideosChip && folder.videoCount > 0) {
      UnifiedChip(
        text = pluralStringResource(R.plurals.card_video_count, folder.videoCount, folder.videoCount),
        isAccent = true,
        isSelected = isSelected,
        size = dimens.chipSize,
      )
    }

    customChipContent?.invoke()

    if (sizeText != null) {
      UnifiedChip(text = sizeText, isSelected = isSelected, size = dimens.chipSize)
    } else if (isScanning && settings.showTotalSizeChip) {
      PlaceholderChip(isSelected, dimens.chipSize)
    }

    if (durationText != null) {
      UnifiedChip(text = durationText, isSelected = isSelected, size = dimens.chipSize)
    } else if (isScanning && settings.showTotalDurationChip) {
      PlaceholderChip(isSelected, dimens.chipSize)
    }
  }
}

/** Empty chip of real-chip size, so values arriving after a scan don't move the row. */
@Composable
private fun PlaceholderChip(isSelected: Boolean, size: UnifiedChipSize) {
  UnifiedChip(
    text = PlaceholderChipText,
    isSelected = isSelected,
    size = size,
    contentOverride = Color.Transparent,
  )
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
