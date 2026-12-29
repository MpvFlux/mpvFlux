package app.marlboroadvance.mpvex.ui.browser.cards

import androidx.compose.ui.unit.coerceIn
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Row sizes shared by video and folder cards, chosen from the screen width and the
 * user's font size, so both kinds of row line up and grow together.
 *
 * Width tiers follow Material's window size classes (compact < 600dp, medium < 840dp,
 * expanded), with an extra tier for very small phones (< 360dp). Lists can call
 * [rememberBrowserCardDimens] once and pass the result to every row.
 */
@Immutable
data class BrowserCardDimens(
  val rowPadding: Dp,
  val thumbTextGap: Dp,
  // Video thumbnail: this share of the row, kept between the min and max widths.
  val thumbnailFraction: Float,
  val thumbnailMinWidth: Dp,
  val thumbnailMaxWidth: Dp,
  val detailsSpacing: Dp,
  val chipSpacing: Dp,
  val chipSize: UnifiedChipSize,
  // Very large fonts on a phone: video thumbnail on top, text underneath at full width.
  val stackThumbnail: Boolean,
  // Folder tile and its icon (the tile itself turns into the tick when selected).
  val folderTileSize: Dp,
  val folderIconSize: Dp,
  val folderPathMaxLines: Int,
  // Thumbnail width on this screen: the share above, kept within the limits. Set by [forScreen].
  val thumbnailWidth: Dp = thumbnailMinWidth,
) {
  companion object {
    fun forScreen(screenWidthDp: Int, fontScale: Float): BrowserCardDimens {
      val base = when {
        screenWidthDp < 360 -> BrowserCardDimens(
          rowPadding = 12.dp, thumbTextGap = 8.dp,
          thumbnailFraction = 0.40f, thumbnailMinWidth = 112.dp, thumbnailMaxWidth = 144.dp,
          // Gap between groups (path line, chip row) is 2x the gap inside a group.
          detailsSpacing = 8.dp, chipSpacing = 4.dp, chipSize = UnifiedChipSize.Compact,
          stackThumbnail = false,
          folderTileSize = 48.dp, folderIconSize = 24.dp, folderPathMaxLines = 2,
        )
        screenWidthDp < 600 -> BrowserCardDimens(
          rowPadding = 12.dp, thumbTextGap = 12.dp,
          thumbnailFraction = 0.40f, thumbnailMinWidth = 128.dp, thumbnailMaxWidth = 168.dp,
          detailsSpacing = 8.dp, chipSpacing = 4.dp, chipSize = UnifiedChipSize.Medium,
          stackThumbnail = false,
          folderTileSize = 56.dp, folderIconSize = 28.dp, folderPathMaxLines = 2,
        )
        screenWidthDp < 840 -> BrowserCardDimens(
          rowPadding = 12.dp, thumbTextGap = 16.dp,
          thumbnailFraction = 0.36f, thumbnailMinWidth = 176.dp, thumbnailMaxWidth = 240.dp,
          detailsSpacing = 16.dp, chipSpacing = 8.dp, chipSize = UnifiedChipSize.Medium,
          stackThumbnail = false,
          folderTileSize = 64.dp, folderIconSize = 32.dp, folderPathMaxLines = 2,
        )
        else -> BrowserCardDimens(
          rowPadding = 12.dp, thumbTextGap = 20.dp,
          thumbnailFraction = 0.30f, thumbnailMinWidth = 200.dp, thumbnailMaxWidth = 280.dp,
          detailsSpacing = 16.dp, chipSpacing = 8.dp, chipSize = UnifiedChipSize.Medium,
          stackThumbnail = false,
          folderTileSize = 72.dp, folderIconSize = 36.dp, folderPathMaxLines = 2,
        )
      }
      val sized = when {
        fontScale >= 1.7f && screenWidthDp < 600 -> base.copy(stackThumbnail = true, folderPathMaxLines = 1)
        // Bigger text needs more room beside the thumbnail, so the thumbnail gives some up,
        // and the folder path keeps to one line so the row doesn't get very tall.
        fontScale >= 1.3f -> base.copy(
          thumbnailFraction = base.thumbnailFraction * 0.85f,
          thumbnailMinWidth = base.thumbnailMinWidth - 16.dp,
          folderPathMaxLines = 1,
        )
        else -> base
      }
      return sized.copy(
        thumbnailWidth = (screenWidthDp.dp * sized.thumbnailFraction)
          .coerceIn(sized.thumbnailMinWidth, sized.thumbnailMaxWidth),
      )
    }
  }
}

/** Motion and sizing constants shared by video, folder and playlist rows, so they feel the same. */
object BrowserCardMotion {
  /** Scale while a row is pressed. */
  const val PressedScale: Float = 0.98f

  /** Soft bounce used for the press scale. */
  fun <T> pressSpring() = spring<T>(
    dampingRatio = Spring.DampingRatioLowBouncy,
    stiffness = Spring.StiffnessMediumLow,
  )

  /** Duration of selection tint, tile and badge colour changes. */
  const val SelectionMillis: Int = 150

  /** Alpha of the accent tint behind a selected row. */
  const val SelectedTintAlpha: Float = 0.5f

  /** Video thumbnail shape, locked so async loads never change the row height. */
  const val ThumbnailAspect: Float = 16f / 9f

  /** Black scrim behind text drawn over a thumbnail (white text on it stays above 4.5:1). */
  const val ScrimAlpha: Float = 0.6f

  /** Fill of the unchecked selection circle over a thumbnail. */
  const val SelectionCircleFillAlpha: Float = 0.35f

  /** Dark tint over a selected thumbnail. */
  const val SelectedScrimAlpha: Float = 0.25f

  /** Track behind the thumbnail progress bar. */
  const val ProgressTrackAlpha: Float = 0.4f

  /** Thumbnail opacity once a video is marked watched. */
  const val WatchedAlpha: Float = 0.6f

  /** Fade-in of a loaded thumbnail. */
  const val ThumbnailFadeMillis: Int = 300

  /** Quick exit of the selection icon swap. */
  const val ExitMillis: Int = 90

  /** Start/end scale for selection badges and icon swaps. */
  const val BadgeScale: Float = 0.6f

  /** Smallest touch target for tappable parts of a row. */
  val MinTouchTarget: Dp = 48.dp
}

/** Card sizes for the current screen width and font size; updates on rotation or resize. */
@Composable
fun rememberBrowserCardDimens(): BrowserCardDimens {
  val screenWidthDp = LocalConfiguration.current.screenWidthDp
  val fontScale = LocalDensity.current.fontScale
  return remember(screenWidthDp, fontScale) { BrowserCardDimens.forScreen(screenWidthDp, fontScale) }
}

/** Old name, kept so earlier callers still compile. */
typealias VideoCardDimens = BrowserCardDimens

/** Old name, kept so earlier callers still compile. */
@Composable
fun rememberVideoCardDimens(): BrowserCardDimens = rememberBrowserCardDimens()
