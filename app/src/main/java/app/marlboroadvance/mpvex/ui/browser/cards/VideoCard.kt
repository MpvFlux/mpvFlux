@file:OptIn(
  androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
  androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
)

package app.marlboroadvance.mpvex.ui.browser.cards

import app.marlboroadvance.mpvex.ui.theme.Spacing
import app.marlboroadvance.mpvex.ui.theme.spacing
import android.content.Context
import android.net.Uri
import android.text.format.DateUtils
import androidx.compose.ui.platform.LocalContext
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material3.ripple
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.SegmentedListItem
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.domain.media.model.Video
import app.marlboroadvance.mpvex.domain.thumbnail.ThumbnailRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import app.marlboroadvance.mpvex.ui.utils.videoFileTitle
import app.marlboroadvance.mpvex.utils.media.ExternalSubtitleIndex
import app.marlboroadvance.mpvex.utils.media.HardwareDecoderSupport
import org.koin.compose.koinInject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private val DATE_FORMATTER by lazy { SimpleDateFormat("MMM d", Locale.getDefault()) }

@Immutable
data class VideoCardSettings(
  val unlimitedNameLines: Boolean = false,
  val showThumbnails: Boolean = true,
  val showVideoExtension: Boolean = false,
  val showSizeChip: Boolean = true,
  val showResolutionChip: Boolean = true,
  val showFramerateInResolution: Boolean = false,
  val showProgressBar: Boolean = true,
  val showDateChip: Boolean = true,
  // Decoder badge (HW+/SW). tryHwDecoding mirrors the player's "Try hardware decoding" setting.
  val showDecoderChip: Boolean = false,
  val tryHwDecoding: Boolean = true,
  val showUnplayedOldVideoLabel: Boolean = true,
  val unplayedOldVideoDays: Int = 7
)

@Composable
fun VideoCard(
  video: Video,
  settings: VideoCardSettings,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  onLongClick: (() -> Unit)? = null,
  isSelected: Boolean = false,
  progressPercentage: Float? = null,
  isOldAndUnplayed: Boolean = false,
  // Marked as New from the "Mark as" sheet: shows the NEW chip whatever the file date.
  isMarkedNew: Boolean = false,
  // Precomputed NEW state from the list's badge snapshot. When null, it is worked out here
  // from the other flags and settings.
  isNew: Boolean? = null,
  isWatched: Boolean = false,
  isRecentlyPlayed: Boolean = false,
  onThumbClick: () -> Unit = {},
  showSubtitleIndicator: Boolean = true,
  overrideShowSizeChip: Boolean? = null,
  overrideShowResolutionChip: Boolean? = null,
  useFolderNameStyle: Boolean = false, // Ignored, kept for API compatibility
  allowThumbnailGeneration: Boolean = true,
  // Where this row sits in a run of rows; picks the segmented list corner shapes.
  groupPosition: VideoCardGroupPosition = VideoCardGroupPosition.Single,
  // True while multi-select is active: every thumbnail shows a selection circle.
  inSelectionMode: Boolean = false,
  // Sizes for this screen. Lists can compute this once and pass it to every row.
  dimens: BrowserCardDimens = rememberBrowserCardDimens(),
) {
  val showNew = isNew ?: remember(video.dateModified, settings.showUnplayedOldVideoLabel, isOldAndUnplayed, isMarkedNew, settings.unplayedOldVideoDays) {
    if (isMarkedNew) {
      true
    } else if (settings.showUnplayedOldVideoLabel && isOldAndUnplayed) {
      val currentTime = System.currentTimeMillis()
      val videoAge = currentTime - (video.dateModified * 1000)
      val thresholdMillis = settings.unplayedOldVideoDays * 24 * 60 * 60 * 1000L
      videoAge <= thresholdMillis
    } else false
  }

  // The raw file name as stored on disk; the extension follows the "Show file extension" option.
  val displayTitle = remember(video.displayName, settings.showVideoExtension) {
    videoFileTitle(video.displayName, settings.showVideoExtension)
  }
  val showSizeChip = overrideShowSizeChip ?: settings.showSizeChip
  val showResolutionChip = overrideShowResolutionChip ?: settings.showResolutionChip

  val colors = MaterialTheme.colorScheme
  // Segmented list shapes: the outer corners of a run of rows are rounded, joins stay tight.
  val (groupIndex, groupCount) = when (groupPosition) {
    VideoCardGroupPosition.Single -> 0 to 1
    VideoCardGroupPosition.First -> 0 to 2
    VideoCardGroupPosition.Middle -> 1 to 3
    VideoCardGroupPosition.Last -> 2 to 3
  }
  val shapes = ListItemDefaults.segmentedShapes(index = groupIndex, count = groupCount)
  // Thumbnail width: a share of the screen, kept within the limits for this screen size.
  val screenWidthDp = LocalConfiguration.current.screenWidthDp
  val thumbnailWidth = remember(dimens, screenWidthDp) {
    (screenWidthDp.dp * dimens.thumbnailFraction).coerceIn(dimens.thumbnailMinWidth, dimens.thumbnailMaxWidth)
  }

  val context = LocalContext.current
  val date = if (settings.showDateChip && video.dateModified > 0) {
    remember(video.dateModified, context) { formatVideoDate(context, video.dateModified) }
  } else {
    null
  }
  // File facts as one plain line ("500 MB · May 1, 2024"); chips are kept for the format.
  val detailLine = listOfNotNull(
    video.sizeFormatted.takeIf { showSizeChip && video.size > 0 },
    date,
  ).joinToString(" · ")
  val quality = if (showResolutionChip) {
    remember(video.width, video.height, video.fps, settings.showFramerateInResolution) {
      qualityLabel(video, settings.showFramerateInResolution)
    }
  } else {
    null
  }
  val is4K = video.width >= 3840 || video.height >= 2160
  // Predicted decoder: false (software) when hardware decoding is off or the phone can't decode
  // this codec, otherwise true (first in the player's mediacodec -> mediacodec-copy -> no fallback chain).
  val decoderIsHardware by produceState<Boolean?>(
    initialValue = null,
    settings.showDecoderChip, settings.tryHwDecoding, video.videoCodec, video.videoProfile, video.width, video.height,
  ) {
    value = if (settings.showDecoderChip && video.videoCodec.isNotEmpty()) {
      withContext(Dispatchers.Default) {
        if (!settings.tryHwDecoding) {
          false
        } else {
          when (HardwareDecoderSupport.check(video.videoCodec, video.videoProfile, video.width, video.height)) {
            is HardwareDecoderSupport.Result.Available -> true
            is HardwareDecoderSupport.Result.Unavailable -> false
            HardwareDecoderSupport.Result.Unknown -> null
          }
        }
      }
    } else {
      null
    }
  }
  // Embedded subtitle names as reported by the file ("SRT · ASS").
  val subtitleNames = if (showSubtitleIndicator && video.hasEmbeddedSubtitles) {
    remember(video.subtitleCodec) {
      video.subtitleCodec.split(" ", ",").filter { it.isNotBlank() }.joinToString(" · ")
    }.ifBlank { stringResource(R.string.cd_embedded_subtitles) }
  } else {
    null
  }
  // Formats of subtitle files stored next to the video ("SRT · VTT"), shown in a second colour.
  val externalSubtitleNames = rememberExternalSubtitleNames(video.path, showSubtitleIndicator)

  val thumbnail: @Composable (Modifier) -> Unit = { thumbModifier ->
    VideoThumbnail(
      video = video,
      isNew = showNew,
      isSelected = isSelected,
      inSelectionMode = inSelectionMode,
      isWatched = isWatched,
      progressPercentage = progressPercentage,
      showThumbnails = settings.showThumbnails,
      showProgressBar = settings.showProgressBar,
      allowThumbnailGeneration = allowThumbnailGeneration,
      onThumbClick = onThumbClick,
      onLongClick = onLongClick,
      modifier = thumbModifier,
    )
  }

  val title: @Composable () -> Unit = {
    Text(
      text = displayTitle,
      style = MaterialTheme.typography.titleMediumEmphasized,
      // Watched rows dim the title; the row container already shows selection.
      color = if (isWatched) colors.onSurfaceVariant else Color.Unspecified,
      maxLines = if (settings.unlimitedNameLines) Int.MAX_VALUE else 2,
      overflow = TextOverflow.Ellipsis,
    )
  }

  val details: @Composable () -> Unit = {
    Column(verticalArrangement = Arrangement.spacedBy(dimens.detailsSpacing)) {
      if (detailLine.isNotEmpty()) {
        Text(text = detailLine, style = MaterialTheme.typography.bodySmall)
      }
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(dimens.chipSpacing),
        verticalArrangement = Arrangement.spacedBy(dimens.chipSpacing),
      ) {
        // Picture quality first, then how it decodes, then subtitles.
        quality?.let {
          UnifiedChip(
            text = it,
            isPrimary = is4K,
            bold = is4K,
            isSelected = isSelected,
            size = dimens.chipSize,
          )
        }
        // Software decoding keeps the error colours even on a selected row: it is a warning.
        decoderIsHardware?.let { isHardware ->
          UnifiedChip(
            text = stringResource(
              if (isHardware) R.string.decoder_chip_hardware else R.string.decoder_chip_software,
            ),
            bold = true,
            isAccent = isHardware,
            isSelected = isSelected,
            containerOverride = if (isHardware) null else colors.errorContainer,
            contentOverride = if (isHardware) null else colors.onErrorContainer,
            size = dimens.chipSize,
          )
        }
        // Embedded subtitles are tertiary, files next to the video secondary.
        subtitleNames?.let {
          UnifiedChip(
            text = it,
            bold = true,
            isSelected = isSelected,
            containerOverride = if (isSelected) null else colors.tertiaryContainer,
            contentOverride = if (isSelected) null else colors.onTertiaryContainer,
            size = dimens.chipSize,
          )
        }
        externalSubtitleNames?.let {
          UnifiedChip(text = it, isAccent = true, bold = true, isSelected = isSelected, size = dimens.chipSize)
        }
      }
    }
  }

  // Very large fonts on a phone: full-width thumbnail on top of the title instead of beside it.
  val stacked = dimens.stackThumbnail
  val leading: (@Composable () -> Unit)? = if (stacked) {
    null
  } else {
    { thumbnail(Modifier.width(thumbnailWidth).aspectRatio(BrowserCardMotion.ThumbnailAspect)) }
  }

  SegmentedListItem(
    selected = isSelected,
    onClick = onClick,
    onLongClick = onLongClick,
    shapes = shapes,
    modifier = modifier.fillMaxWidth(),
    verticalAlignment = Alignment.Top,
    leadingContent = leading,
    supportingContent = details,
  ) {
    if (stacked) {
      Column(verticalArrangement = Arrangement.spacedBy(dimens.thumbTextGap)) {
        thumbnail(Modifier.fillMaxWidth().aspectRatio(BrowserCardMotion.ThumbnailAspect))
        title()
      }
    } else {
      title()
    }
  }
}

/** Loads faster than this show no spinner and no fade-in. */
private const val SpinnerDelayMs = 150L

private val SelectionRingWidth = 2.dp

/** Where a row sits in a run of consecutive video rows (Material 3 connected list). */
enum class VideoCardGroupPosition { Single, First, Middle, Last }

/** Group position from whether the rows above and below are also video rows. */
fun videoCardGroupPosition(hasPrevious: Boolean, hasNext: Boolean): VideoCardGroupPosition = when {
  hasPrevious && hasNext -> VideoCardGroupPosition.Middle
  hasPrevious -> VideoCardGroupPosition.Last
  hasNext -> VideoCardGroupPosition.First
  else -> VideoCardGroupPosition.Single
}

/**
 * Round checkbox drawn over the thumbnail: a white ring on a dark tint when off (readable
 * on any image), filled primary with a check when on.
 */
@Composable
private fun SelectionCircle(
  checked: Boolean,
  size: Dp,
  iconSize: Dp,
  modifier: Modifier = Modifier,
) {
  val colors = MaterialTheme.colorScheme
  val motion = MaterialTheme.motionScheme
  val fill by animateColorAsState(
    targetValue = if (checked) colors.primary else Color.Black.copy(alpha = BrowserCardMotion.SelectionCircleFillAlpha),
    animationSpec = motion.fastEffectsSpec(),
    label = "selection_fill",
  )
  val outline by animateColorAsState(
    targetValue = if (checked) colors.primary else Color.White,
    animationSpec = motion.fastEffectsSpec(),
    label = "selection_outline",
  )
  val checkAlpha by animateFloatAsState(
    targetValue = if (checked) 1f else 0f,
    animationSpec = motion.fastEffectsSpec(),
    label = "selection_check",
  )
  // Colours and check alpha are read while drawing, so the fade doesn't recompose this.
  Box(
    modifier = modifier
      .size(size)
      .drawBehind {
        drawCircle(fill)
        val stroke = SelectionRingWidth.toPx()
        drawCircle(outline, radius = (this.size.minDimension - stroke) / 2f, style = Stroke(stroke))
      },
    contentAlignment = Alignment.Center,
  ) {
    Icon(
      imageVector = Icons.Rounded.Check,
      contentDescription = if (checked) stringResource(R.string.card_cd_selected) else null,
      tint = colors.onPrimary,
      modifier = Modifier
        .size(iconSize)
        .graphicsLayer { alpha = checkAlpha },
    )
  }
}

/** Quality tag text: "4K", "1080p", with the frame rate appended when enabled ("1080p@60"). */
private fun qualityLabel(video: Video, showFramerate: Boolean): String? {
  if (video.height <= 0 && video.width <= 0) return null
  val base = when {
    video.width >= 3840 || video.height >= 2160 -> "4K"
    video.width >= 2560 || video.height >= 1440 -> "1440p"
    video.width >= 1920 || video.height >= 1080 -> "1080p"
    video.width >= 1280 || video.height >= 720 -> "720p"
    video.width >= 854 || video.height >= 480 -> "480p"
    else -> "${video.height}p"
  }
  return if (showFramerate && video.fps > 0) "$base@${video.fps.roundToInt()}" else base
}

@Deprecated("Video rows now use UnifiedChip; kept only so old references still compile.")
enum class InfoPillStyle { Neutral, Accent, Subtitles }

private enum class ThumbnailTier { Small, Regular, Large }

/** Sizes of everything drawn over the thumbnail, picked from the thumbnail's own width. */
@Immutable
private data class ThumbnailOverlayDimens(
  val tier: ThumbnailTier,
  val inset: Dp,
  val gap: Dp,
  val badgeSize: Dp,
  val badgeIconSize: Dp,
  val progressHeight: Dp,
  val placeholderIconSize: Dp,
  val pillHorizontalPadding: Dp,
) {
  companion object {
    fun forWidth(width: Dp, spacing: Spacing): ThumbnailOverlayDimens = when {
      width < 136.dp -> ThumbnailOverlayDimens(
        tier = ThumbnailTier.Small, inset = spacing.extraSmall, gap = spacing.extraSmall,
        badgeSize = 22.dp, badgeIconSize = 14.dp,
        progressHeight = 4.dp, placeholderIconSize = 28.dp, pillHorizontalPadding = spacing.smaller,
      )
      width < 208.dp -> ThumbnailOverlayDimens(
        tier = ThumbnailTier.Regular, inset = spacing.smaller, gap = spacing.extraSmall,
        badgeSize = 26.dp, badgeIconSize = 16.dp,
        progressHeight = 5.dp, placeholderIconSize = 32.dp, pillHorizontalPadding = spacing.smaller,
      )
      else -> ThumbnailOverlayDimens(
        tier = ThumbnailTier.Large, inset = spacing.smaller, gap = spacing.smaller,
        badgeSize = 32.dp, badgeIconSize = 20.dp,
        progressHeight = 6.dp, placeholderIconSize = 40.dp, pillHorizontalPadding = spacing.small,
      )
    }
  }
}

/** Pill drawn over the thumbnail image. */
@Composable
private fun ThumbnailPill(
  text: String,
  container: Color,
  content: Color,
  overlay: ThumbnailOverlayDimens,
  modifier: Modifier = Modifier,
) {
  val baseStyle = when (overlay.tier) {
    ThumbnailTier.Small -> MaterialTheme.typography.labelSmallEmphasized
    ThumbnailTier.Regular -> MaterialTheme.typography.labelMediumEmphasized
    ThumbnailTier.Large -> MaterialTheme.typography.labelLargeEmphasized
  }
  Surface(modifier = modifier, color = container, contentColor = content, shape = CircleShape) {
    Text(
      text = text,
      style = baseStyle.copy(fontFeatureSettings = "tnum"),
      maxLines = 1,
      modifier = Modifier.padding(
        horizontal = overlay.pillHorizontalPadding,
        vertical = MaterialTheme.spacing.extraSmall / 2,
      ),
    )
  }
}

@Composable
fun VideoThumbnail(
  video: Video,
  isNew: Boolean,
  isSelected: Boolean,
  isWatched: Boolean,
  progressPercentage: Float?,
  showThumbnails: Boolean,
  showProgressBar: Boolean,
  allowThumbnailGeneration: Boolean,
  onThumbClick: () -> Unit,
  onLongClick: (() -> Unit)?,
  modifier: Modifier = Modifier,
  aspect: Float = BrowserCardMotion.ThumbnailAspect,
  // While multi-select is active the selection circle sits in the top-end corner.
  inSelectionMode: Boolean = false,
) {
  val isInspection = LocalInspectionMode.current
  val thumbnailRepository = if (isInspection) null else koinInject<ThumbnailRepository>()
  val density = LocalDensity.current
  val shape = MaterialTheme.shapes.small
  // Vertical videos (phone recordings) are fitted on black instead of cropped.
  val isPortrait = video.width > 0 && video.height > video.width

  Box(modifier = modifier) {
    BoxWithConstraints(
      modifier = Modifier
        .fillMaxSize()
        .clip(shape)
        .background(if (isPortrait) Color.Black else MaterialTheme.colorScheme.surfaceContainerHighest)
        .combinedClickable(
          onClick = onThumbClick,
          onLongClick = onLongClick,
          role = Role.Button,
        ),
      contentAlignment = Alignment.Center,
    ) {
      val spacing = MaterialTheme.spacing
      val overlay = remember(maxWidth, spacing) { ThumbnailOverlayDimens.forWidth(maxWidth, spacing) }
      val thumbWidthPx = with(density) { maxWidth.roundToPx() }
      // Request a size rounded up to a 64px step, so tiny layout changes don't trigger
      // a new decode, but a real change (rotation, unfolding) does.
      val requestWidthPx = ((thumbWidthPx + 63) / 64) * 64
      val requestHeightPx = (requestWidthPx / aspect).roundToInt()

      // Includes the file's identity and name, not just size and date, so a rename or move
      // re-keys the thumbnail state straight away instead of showing the old frame.
      val thumbnailKey = remember(video.id, video.path, video.displayName, video.size, video.dateModified) {
        "${thumbnailRepository?.thumbnailKey(video) ?: ""}|${video.id}|${video.path}|${video.displayName}"
      }

      var thumbnail by remember(thumbnailKey) {
        mutableStateOf(thumbnailRepository?.getThumbnailFromMemory(video))
      }

      var isLoading by remember(thumbnailKey) {
        mutableStateOf(thumbnail == null && showThumbnails && thumbnailRepository != null)
      }

      var loadFailed by remember(thumbnailKey) { mutableStateOf(false) }

      // Start already-visible when the bitmap is present synchronously from the memory
      // cache, so re-entering the folder (e.g. returning from the player) shows it
      // instantly with no shimmer/fade replay. Only thumbnails that must be loaded or
      // generated (thumbnail == null here) fade in.
      var thumbnailVisible by remember(thumbnailKey) { mutableStateOf(thumbnail != null) }

      // A load that finishes within SpinnerDelayMs (a disk-cache hit) shows no spinner and no
      // fade: the bitmap simply appears. Only slow loads (generation) get the spinner and fade.
      var spinnerDue by remember(thumbnailKey) { mutableStateOf(false) }
      var instantReveal by remember(thumbnailKey) { mutableStateOf(thumbnail != null) }
      LaunchedEffect(thumbnailKey, isLoading) {
        if (isLoading) {
          delay(SpinnerDelayMs)
          spinnerDue = true
        } else {
          spinnerDue = false
        }
      }

      // Step 3.2 — Animate alpha on the Image
      val imageAlpha by animateFloatAsState(
        targetValue = if (thumbnailVisible) 1f else 0f,
        animationSpec = if (instantReveal) snap() else tween(durationMillis = BrowserCardMotion.ThumbnailFadeMillis, easing = FastOutSlowInEasing),
        label = "thumbnail_fade"
      )
      // imageAlpha changes every frame of the fade. Composition only needs to know whether the
      // fade is still running (it flips once at the start and once at the end); the alpha
      // itself is applied in the draw phase below.
      val isFadingIn by remember { derivedStateOf { imageAlpha < 1f } }

      // Single effect replaces two competing ones. It also re-runs when the thumbnail
      // gets noticeably bigger, so a cached small bitmap isn't stretched and blurry.
      LaunchedEffect(thumbnailKey, allowThumbnailGeneration, showThumbnails, requestWidthPx) {
        val current = thumbnail
        val tooSmall = current != null &&
          current.width < requestWidthPx * 0.75f &&
          current.height < requestHeightPx * 0.75f
        if ((current == null || tooSmall) && showThumbnails && thumbnailRepository != null) {
          // Upgrading a too-small bitmap keeps showing it meanwhile: no shimmer.
          if (current == null) {
            isLoading = true
            loadFailed = false
          }
          val startedAt = System.nanoTime()
          val result = withContext(Dispatchers.IO) {
            if (allowThumbnailGeneration) {
              thumbnailRepository.getThumbnail(video, requestWidthPx, requestHeightPx)
            } else {
              thumbnailRepository.getCachedThumbnail(video, requestWidthPx, requestHeightPx)
            }
          }
          if (result != null && (current == null || result.width > current.width)) {
            // Fast hit: reveal without a fade. Set before thumbnailVisible flips below.
            if (current == null && (System.nanoTime() - startedAt) / 1_000_000L < SpinnerDelayMs) {
              instantReveal = true
            }
            thumbnail = result
          }
          if (current == null) {
            isLoading = false
            if (thumbnail == null) {
              loadFailed = true
            }
          }
        }
        // Guarantees Compose sees false -> true transition
        if (thumbnail != null) {
          thumbnailVisible = true
        }
      }

      if (showThumbnails) {
        // Step 3.3 — Ensure shimmer exits cleanly
        // Shimmer stays as long as we're loading OR the fade is in progress.
        // We also check !loadFailed and thumbnail != null to avoid indefinite shimmer if loading never starts or fails.
        if (((isLoading && spinnerDue) || (thumbnail != null && isFadingIn && !instantReveal)) && !loadFailed) {
          LoadingIndicator(modifier = Modifier.size(overlay.placeholderIconSize))
        }

        val currentThumbnail = thumbnail
        if (currentThumbnail != null) {
          val thumbnailImage = remember(currentThumbnail) { currentThumbnail.asImageBitmap() }
          Image(
            bitmap = thumbnailImage,
            contentDescription = null,
            modifier = Modifier
              .matchParentSize()
              .graphicsLayer { alpha = imageAlpha * (if (isWatched) BrowserCardMotion.WatchedAlpha else 1f) },
            contentScale = if (isPortrait) ContentScale.Fit else ContentScale.Crop,
          )
        } else if (!isLoading || loadFailed) {
          Icon(
            imageVector = ImageVector.vectorResource(R.drawable.ic_sym_movie),
            contentDescription = null,
            modifier = Modifier.size(overlay.placeholderIconSize),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      } else {
        Icon(
          imageVector = ImageVector.vectorResource(R.drawable.ic_sym_movie),
          contentDescription = null,
          modifier = Modifier.size(overlay.placeholderIconSize),
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      val showProgress =
        progressPercentage != null && progressPercentage > 0f && showProgressBar && !isWatched && video.duration > 0
      // Selected: a light dark tint over the image so the choice reads at a glance.
      val motion = MaterialTheme.motionScheme
      val selectedScrimAlpha by animateFloatAsState(
        targetValue = if (isSelected) BrowserCardMotion.SelectedScrimAlpha else 0f,
        animationSpec = motion.fastEffectsSpec(),
        label = "selection_scrim",
      )
      // Alpha is read while drawing, so the fade doesn't recompose the thumbnail.
      Box(
        modifier = Modifier
          .matchParentSize()
          .drawBehind { drawRect(Color.Black, alpha = selectedScrimAlpha) },
      )

      // Top end: selection circle. Drawn over the image, so the row never changes size.
      // Shown when either flag is set, so the long-pressed row appears already checked.
      AnimatedVisibility(
        visible = inSelectionMode || isSelected,
        enter = fadeIn(motion.fastEffectsSpec()) + scaleIn(
          motion.fastSpatialSpec(),
          initialScale = BrowserCardMotion.BadgeScale,
        ),
        exit = fadeOut(motion.fastEffectsSpec()) +
          scaleOut(motion.fastEffectsSpec(), targetScale = BrowserCardMotion.BadgeScale),
        modifier = Modifier
          .align(Alignment.TopEnd)
          .padding(overlay.inset),
      ) {
        SelectionCircle(
          checked = isSelected,
          size = overlay.badgeSize,
          iconSize = overlay.badgeIconSize,
        )
      }

      // Top start: NEW pill.
      if (isNew && !isWatched) {
        val newLabel = stringResource(R.string.video_status_new)
        ThumbnailPill(
          text = remember(newLabel) { newLabel.uppercase(Locale.getDefault()) },
          container = MaterialTheme.colorScheme.primary,
          content = MaterialTheme.colorScheme.onPrimary,
          overlay = overlay,
          modifier = Modifier
            .align(Alignment.TopStart)
            .padding(overlay.inset),
        )
      }

      // Bottom start: watched tick in a Material 3 Expressive cookie shape.
      if (isWatched) {
        Box(
          modifier = Modifier
            .align(Alignment.BottomStart)
            .padding(overlay.inset)
            .size(overlay.badgeSize)
            .clip(MaterialShapes.Cookie9Sided.toShape())
            .background(MaterialTheme.colorScheme.primary),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Rounded.Check,
            contentDescription = stringResource(R.string.video_status_watched),
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.size(overlay.badgeIconSize),
          )
        }
      }

      // Bottom: the length pill stacked above the progress bar. Laying them out together
      // keeps the pill clear of the bar whatever size either one is.
      val hasDuration = video.durationFormatted.isNotBlank()
      if (hasDuration || showProgress) {
        Column(
          modifier = Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .padding(overlay.inset),
          horizontalAlignment = Alignment.End,
          verticalArrangement = Arrangement.spacedBy(overlay.gap),
        ) {
          if (hasDuration) {
            ThumbnailPill(
              text = video.durationFormatted,
              container = Color.Black.copy(alpha = BrowserCardMotion.ScrimAlpha),
              content = Color.White,
              overlay = overlay,
            )
          }
          if (showProgress) {
            LinearProgressIndicator(
              progress = { progressPercentage!!.coerceIn(0f, 1f) },
              modifier = Modifier
                .fillMaxWidth()
                .height(overlay.progressHeight)
                .clip(CircleShape),
              color = MaterialTheme.colorScheme.primary,
              trackColor = Color.White.copy(alpha = BrowserCardMotion.ProgressTrackAlpha),
              strokeCap = StrokeCap.Round,
              gapSize = 0.dp,
              drawStopIndicator = {},
            )
          }
        }
      }
    }

  }
}


@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VideoMetadataChips(
  video: Video,
  showSubtitleIndicator: Boolean,
  showSizeChip: Boolean,
  showResolutionChip: Boolean,
  showFramerate: Boolean,
  showDateChip: Boolean,
  modifier: Modifier = Modifier
) {
  // 4K is the only quality tier we can derive — Video carries no HDR/dynamic-range
  // field, so HDR is intentionally out of scope until MediaStore provides it.
  val is4K = video.width >= 3840 || video.height >= 2160

  // Resolution as a normal chip; 4K gets its own highlighted chip instead.
  val resolutionLabel = if (showResolutionChip && video.height > 0 && !is4K) {
    val baseRes = when {
      video.width >= 2560 || video.height >= 1440 -> "1440p"
      video.width >= 1920 || video.height >= 1080 -> "1080p"
      video.width >= 1280 || video.height >= 720 -> "720p"
      video.width >= 854 || video.height >= 480 -> "480p"
      else -> "${video.height}p"
    }
    if (showFramerate && video.fps > 0) "$baseRes@${video.fps.roundToInt()}" else baseRes
  } else null

  // 4K becomes an emphasized "is this the version I want" badge, gated by the same
  // resolution toggle. Framerate rides along when the user opts in.
  val qualityLabel = if (showResolutionChip && is4K) {
    if (showFramerate && video.fps > 0) "4K@${video.fps.roundToInt()}" else "4K"
  } else null

  val subtitleCodecs = if (
    showSubtitleIndicator && video.hasEmbeddedSubtitles && video.subtitleCodec.isNotBlank()
  ) {
    video.subtitleCodec.split(" ").filter { it.isNotBlank() }
  } else {
    emptyList()
  }
  val externalSubtitleNames = rememberExternalSubtitleNames(video.path, showSubtitleIndicator)

  if (resolutionLabel == null && qualityLabel == null && subtitleCodecs.isEmpty() &&
    externalSubtitleNames == null &&
    !(showSizeChip && video.size > 0) && !(showDateChip && video.dateModified > 0)
  ) return

  // One row of pills, the same chips as the folder card; wraps on narrow screens.
  FlowRow(
    modifier = modifier,
    horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
    verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
  ) {
    qualityLabel?.let { UnifiedChip(text = it, isAccent = true, compact = true) }
    resolutionLabel?.let { UnifiedChip(text = it, compact = true) }
    if (showSizeChip && video.size > 0) UnifiedChip(text = video.sizeFormatted, compact = true)
    if (showDateChip && video.dateModified > 0) {
      UnifiedChip(text = remember(video.dateModified) { formatDate(video.dateModified) }, compact = true)
    }
    if (subtitleCodecs.isNotEmpty()) UnifiedChip(text = subtitleCodecs.joinToString(" · "), compact = true)
    externalSubtitleNames?.let { UnifiedChip(text = it, isAccent = true, compact = true) }
  }
}

/**
 * Formats of the external subtitle files next to [videoPath] ("SRT · VTT"), or null when there are
 * none or [enabled] is false. Reads from [ExternalSubtitleIndex]'s per-folder cache, so a card never
 * rescans the folder itself; the lookup re-runs when the library changes.
 */
@Composable
private fun rememberExternalSubtitleNames(videoPath: String, enabled: Boolean): String? {
  if (!enabled || LocalInspectionMode.current) return null
  val version by ExternalSubtitleIndex.version.collectAsState()
  val formats by produceState(
    initialValue = ExternalSubtitleIndex.peek(videoPath),
    videoPath,
    version,
  ) {
    value = ExternalSubtitleIndex.formatsFor(videoPath)
  }
  return if (formats.isEmpty()) null else formats.joinToString(" · ")
}

private fun formatDate(timestampSeconds: Long): String {
  return DATE_FORMATTER.format(Date(timestampSeconds * 1000))
}

/** Same date style as the folder rows, year included. */
private fun formatVideoDate(context: Context, timestampSeconds: Long): String {
  return DateUtils.formatDateTime(
    context,
    timestampSeconds * 1000,
    DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_YEAR or DateUtils.FORMAT_ABBREV_MONTH,
  )
}

@Preview(showBackground = true, name = "Video Card Default State")
@Composable
fun VideoCardDefaultPreview() {
  val sampleVideo = getSampleVideo()
  MaterialTheme {
    Box(modifier = Modifier.padding(MaterialTheme.spacing.medium)) {
      VideoCard(video = sampleVideo, settings = VideoCardSettings(), onClick = {})
    }
  }
}

@Preview(showBackground = true, name = "Video Card Selected")
@Composable
fun VideoCardSelectedPreview() {
  val sampleVideo = getSampleVideo()
  MaterialTheme {
    Box(modifier = Modifier.padding(MaterialTheme.spacing.medium)) {
      VideoCard(video = sampleVideo, settings = VideoCardSettings(), onClick = {}, isSelected = true)
    }
  }
}

@Preview(showBackground = true, name = "Video Card Watched + Progress + Subtitles")
@Composable
fun VideoCardFullPreview() {
  val sampleVideo = getSampleVideo()
  MaterialTheme {
    Box(modifier = Modifier.padding(MaterialTheme.spacing.medium)) {
      VideoCard(
        video = sampleVideo,
        settings = VideoCardSettings(),
        onClick = {},
        isWatched = true,
        progressPercentage = 0.7f
      )
    }
  }
}

@Preview(showBackground = true, name = "Video Card Continue Watching")
@Composable
fun VideoCardContinueWatchingPreview() {
  val sampleVideo = getSampleVideo()
  MaterialTheme {
    Box(modifier = Modifier.padding(MaterialTheme.spacing.medium)) {
      VideoCard(
        video = sampleVideo,
        settings = VideoCardSettings(),
        onClick = {},
        progressPercentage = 0.45f
      )
    }
  }
}

@Preview(showBackground = true, name = "Video Card Long Title")
@Composable
fun VideoCardLongTitlePreview() {
  val sampleVideo = getSampleVideo().copy(
    displayName = "This is a very very long video title that should definitely truncate after two lines of text in the information panel.mp4"
  )
  MaterialTheme {
    Box(modifier = Modifier.padding(MaterialTheme.spacing.medium)) {
      VideoCard(video = sampleVideo, settings = VideoCardSettings(), onClick = {})
    }
  }
}

@Preview(showBackground = true, name = "Small phone (320dp)", device = "spec:width=320dp,height=640dp")
@Composable
fun VideoCardSmallPhonePreview() {
  MaterialTheme {
    VideoCard(video = getSampleVideo(), settings = VideoCardSettings(), onClick = {}, progressPercentage = 0.45f)
  }
}

@Preview(showBackground = true, name = "Large font (1.5x)", fontScale = 1.5f, device = "spec:width=411dp,height=891dp")
@Composable
fun VideoCardLargeFontPreview() {
  MaterialTheme {
    VideoCard(video = getSampleVideo(), settings = VideoCardSettings(), onClick = {})
  }
}

@Preview(showBackground = true, name = "Huge font (2x, stacked)", fontScale = 2f, device = "spec:width=411dp,height=891dp")
@Composable
fun VideoCardHugeFontPreview() {
  MaterialTheme {
    VideoCard(video = getSampleVideo(), settings = VideoCardSettings(), onClick = {}, progressPercentage = 0.45f)
  }
}

@Preview(showBackground = true, name = "Landscape / foldable", device = "spec:width=891dp,height=411dp")
@Composable
fun VideoCardLandscapePreview() {
  MaterialTheme {
    VideoCard(video = getSampleVideo(), settings = VideoCardSettings(), onClick = {}, isWatched = true)
  }
}

private fun getSampleVideo() = Video(
  id = 1,
  title = "Sample Video File",
  displayName = "Sample Video File.mp4",
  path = "/storage/emulated/0/Movies/Sample.mp4",
  uri = Uri.EMPTY,
  duration = 3600000,
  durationFormatted = "01:00:00",
  size = 1024 * 1024 * 500,
  sizeFormatted = "500 MB",
  dateModified = 1714564800L, // Approx May 1 2024
  dateAdded = System.currentTimeMillis() / 1000,
  mimeType = "video/mp4",
  bucketId = "1",
  bucketDisplayName = "Movies",
  width = 1920,
  height = 1080,
  fps = 24f,
  resolution = "1920x1080 @ 24",
  hasEmbeddedSubtitles = true,
  subtitleCodec = "SRT ASS"
)
