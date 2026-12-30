package app.marlboroadvance.mpvex.ui.browser.cards

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.domain.media.model.Video
import app.marlboroadvance.mpvex.presentation.components.SheetPrimaryBadge
import app.marlboroadvance.mpvex.ui.utils.videoFileTitle

private const val DisabledAlpha = 0.5f

/** Highlighted card above a folder's videos that resumes the one last played there. */
@Composable
fun ContinueWatchingCard(
  video: Video,
  progress: Float?,
  settings: VideoCardSettings,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  // Off while videos are being selected.
  enabled: Boolean = true,
  dimens: BrowserCardDimens = rememberBrowserCardDimens(),
) {
  val colors = MaterialTheme.colorScheme
  val timeLeft = rememberTimeLeft(video.duration, progress, isWatched = false)

  SegmentedListItem(
    onClick = onClick,
    enabled = enabled,
    shapes = ListItemDefaults.shapes(shape = MaterialTheme.shapes.largeIncreased),
    colors = ListItemDefaults.segmentedColors(
      containerColor = colors.secondaryContainer,
      contentColor = colors.onSecondaryContainer,
      overlineContentColor = colors.onSecondaryContainer,
      supportingContentColor = colors.onSecondaryContainer,
      disabledContainerColor = colors.secondaryContainer,
      disabledContentColor = colors.onSecondaryContainer,
      disabledOverlineContentColor = colors.onSecondaryContainer,
      disabledSupportingContentColor = colors.onSecondaryContainer,
    ),
    modifier = modifier.fillMaxWidth().alpha(if (enabled) 1f else DisabledAlpha),
    verticalAlignment = Alignment.CenterVertically,
    contentPadding = PaddingValues(dimens.rowPadding),
    // Very large fonts need the whole width for the text.
    leadingContent = if (dimens.stackThumbnail) {
      null
    } else {
      {
        VideoThumbnail(
          video = video,
          width = dimens.thumbnailWidth,
          isNew = false,
          isWatched = false,
          progressPercentage = progress,
          showThumbnails = settings.showThumbnails,
          showProgressBar = settings.showProgressBar,
          allowThumbnailGeneration = true,
          onThumbClick = null,
          onLongClick = null,
          modifier = Modifier.width(dimens.thumbnailWidth).aspectRatio(BrowserCardMotion.ThumbnailAspect),
        )
      }
    },
    overlineContent = { Text(stringResource(R.string.continue_watching), style = MaterialTheme.typography.labelMedium) },
    supportingContent = timeLeft?.let { { Text(it, style = MaterialTheme.typography.bodySmall) } },
    trailingContent = { SheetPrimaryBadge(R.drawable.ic_sym_play_arrow_fill) },
  ) {
    Text(
      text = remember(video.displayName, settings.showVideoExtension) {
        videoFileTitle(video.displayName, settings.showVideoExtension)
      },
      style = MaterialTheme.typography.titleSmall,
      maxLines = 2,
      overflow = TextOverflow.Ellipsis,
    )
  }
}
