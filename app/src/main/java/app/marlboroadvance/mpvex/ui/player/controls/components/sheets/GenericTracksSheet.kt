@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package app.marlboroadvance.mpvex.ui.player.controls.components.sheets

import androidx.compose.ui.res.vectorResource
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.presentation.components.PlayerSideSheet
import app.marlboroadvance.mpvex.presentation.components.rememberSideSheetWidth
import app.marlboroadvance.mpvex.presentation.components.sheetContainerColor
import app.marlboroadvance.mpvex.ui.player.TrackNode
import app.marlboroadvance.mpvex.ui.theme.IconSize
import app.marlboroadvance.mpvex.ui.theme.LocalAmoledMode
import app.marlboroadvance.mpvex.ui.theme.Spacing
import app.marlboroadvance.mpvex.ui.theme.spacing
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.launch

/**
 * Single source of truth for every size, alpha and motion value used by the player sheets
 * (Chapters, Audio, Subtitles, Decoders, ...). Tweak a value here and every sheet follows.
 */
private val Grid = Spacing.Default

internal object SheetDimens {
  // --- Overlay host -------------------------------------------------------
  const val SheetMaxHeightFraction = 0.75f
  // Must stay above 0.5 so the bottom sheet keeps its half-height stop for short content.
  const val SheetMinHeightFraction = 0.6f

  // --- List ---------------------------------------------------------------
  // Rows of a group sit close together; their shared corners are small (see RowPosition).
  val ListItemSpacing = 2.dp

  // --- Header -------------------------------------------------------------
  val HeaderLabelGap = 2.dp

  // --- Panels -------------------------------------------------------------
  val SwatchBorderWidth = 1.dp
  val HeaderBackGap = Grid.smaller

  // --- Sheet <-> sub-view slide -------------------------------------------
  const val SlideMillis = 280
  const val SlideFadeInMillis = 200
  const val SlideFadeOutMillis = 120
  /** Share of the content width the outgoing content travels. */
  const val SlideOutFraction = 0.3f

  // --- Section divider ("EMBEDDED" / "EXTERNAL") --------------------------
  val SectionPaddingTop = Grid.small
  val SectionPaddingBottom = 2.dp
  val SectionPaddingHorizontal = Grid.small

  // --- Track row ----------------------------------------------------------
  val RowPaddingHorizontal = Grid.small
  val RowPaddingVertical = Grid.smaller
  val RowMinHeight = 48.dp
  val RowContentGap = Grid.smaller
  val RowCornerOuter = 16.dp
  val RowCornerInner = 4.dp
  val RowCornerPressed = 22.dp
  val RowCornerSelected = 28.dp
  const val RowPressScale = 0.98f
  const val RowDisabledAlpha = 0.5f
  val RowTitleMetadataGap = Grid.extraSmall
  val RowMetadataGap = Grid.extraSmall

  // --- Round badges / selection indicator ---------------------------------
  val BadgeSize = 20.dp
  val BadgeIconSize = 12.dp
  val CheckIconSize = 14.dp
  val RingStroke = 1.5.dp

  // --- Metadata tag -------------------------------------------------------
  val TagPaddingHorizontal = Grid.smaller
  val TagPaddingVertical = 1.dp

  // --- Count pill ---------------------------------------------------------
  val CountPillPaddingHorizontal = Grid.smaller
  val CountPillPaddingVertical = 2.dp

  // --- Status badge (chapter count, audio channels) -----------------------
  val StatusBadgePaddingHorizontal = Grid.smaller
  val StatusBadgePaddingVertical = Grid.extraSmall
  val StatusBadgeGap = Grid.extraSmall
  val StatusBadgeDotSize = 5.dp
  val StatusBadgeChevronSize = 12.dp
  const val StatusBadgePressScale = 0.97f

  // --- Action buttons -----------------------------------------------------
  val MinTouchTarget = 48.dp
  val ActionButtonSize = MinTouchTarget
  val ActionGroupGap = Grid.smaller
  val ActionIconSize = 18.dp
  val AddButtonPaddingVertical = Grid.smaller
  val AddButtonIconSize = 18.dp

  // --- Trailing action inside a row (e.g. remove subtitle) ----------------
  // --- Settings panels (delay, subtitle, video) ---------------------------
  val PanelHeaderIconSize = 24.dp
  val PanelSectionIconSize = 18.dp
  val PanelRowPaddingVertical = 12.dp
  val PanelToggleIconSize = 32.dp
  val PanelCardsEndInset = 32.dp
  val PanelPreferenceIconWidth = 64.dp
  val PreviewMinHeight = 88.dp
  val PreviewTextPaddingHorizontal = 8.dp
  val PreviewTextPaddingVertical = 2.dp
  const val PreviewScrimAlpha = 0.85f

  val TrailingActionSize = MinTouchTarget
  val TrailingIconSize = 20.dp
}

enum class MetadataType {
  DEFAULT, PRIMARY, WARNING
}

data class TrackMetadata(
  val text: String,
  val type: MetadataType = MetadataType.DEFAULT
)

/** Where a row sits in its group; decides which of its corners are large. */
data class RowPosition(
  val isFirst: Boolean = true,
  val isLast: Boolean = true,
)

fun rowPosition(index: Int, count: Int) = RowPosition(isFirst = index == 0, isLast = index == count - 1)

/**
 * Shape of a grouped row: large corners on the outside of the group, small ones between
 * rows, and fully rounded when selected or pressed.
 */
@Composable
internal fun groupedRowShape(
  position: RowPosition,
  isSelected: Boolean,
  isPressed: Boolean,
): Shape {
  fun target(isOuter: Boolean): Dp = when {
    isPressed -> SheetDimens.RowCornerPressed
    isSelected -> SheetDimens.RowCornerSelected
    isOuter -> SheetDimens.RowCornerOuter
    else -> SheetDimens.RowCornerInner
  }

  val top = animateDpAsState(
    targetValue = target(position.isFirst),
    animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
    label = "grouped_row_top_corner",
  )
  val bottom = animateDpAsState(
    targetValue = target(position.isLast),
    animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
    label = "grouped_row_bottom_corner",
  )
  // One shape that reads the corners when its outline is drawn, so the morph doesn't recompose the row.
  return remember(top, bottom) {
    object : Shape {
      override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        // The spatial spring can overshoot, and a negative corner size throws.
        val safeTop = top.value.coerceAtLeast(0.dp)
        val safeBottom = bottom.value.coerceAtLeast(0.dp)
        return RoundedCornerShape(
          topStart = safeTop,
          topEnd = safeTop,
          bottomEnd = safeBottom,
          bottomStart = safeBottom,
        ).createOutline(size, layoutDirection, density)
      }
    }
  }
}

/**
 * Forward / back slide shared by the player overlay's content swaps: [direction] is 1 when
 * going deeper and -1 when going back.
 */
internal fun sheetSlideTransition(direction: Int): ContentTransform =
  (
    slideInHorizontally(tween(SheetDimens.SlideMillis, easing = FastOutSlowInEasing)) { width ->
      width * direction
    } + fadeIn(tween(SheetDimens.SlideFadeInMillis))
  ) togetherWith (
    slideOutHorizontally(tween(SheetDimens.SlideMillis, easing = FastOutSlowInEasing)) { width ->
      (-width * SheetDimens.SlideOutFraction * direction).toInt()
    } + fadeOut(tween(SheetDimens.SlideFadeOutMillis))
  )

@Composable
fun getTrackTitle(track: TrackNode): String {
  val title = if (track.external == true) {
    track.title?.substringBeforeLast(".")
  } else {
    track.title
  }

  return if (!title.isNullOrBlank()) {
    title
  } else {
    if (track.type == "audio") {
      stringResource(R.string.player_sheets_chapter_title_substitute_audio, track.id)
    } else {
      stringResource(R.string.player_sheets_chapter_title_substitute_subtitle, track.id)
    }
  }
}

/**
 * Animated dismiss of the surrounding [PlayerOverlayHost]. Content calls it for
 * programmatic dismissal (e.g. after picking an option) so the overlay slides out
 * before the state is cleared, instead of popping instantly.
 */
internal val LocalOverlayDismiss = staticCompositionLocalOf<() -> Unit> { {} }

/** True in a side sheet, where headers carry a close button (bottom sheets have a drag handle). */
internal val LocalSheetShowsClose = staticCompositionLocalOf { false }

/** Close button for side sheet headers; draws nothing elsewhere. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SheetCloseButton() {
  if (!LocalSheetShowsClose.current) return
  FilledTonalIconButton(
    onClick  = LocalOverlayDismiss.current,
    shapes   = IconButtonDefaults.shapes(),
    colors   = sheetTonalIconButtonColors(),
    modifier = Modifier.size(SheetDimens.ActionButtonSize),
  ) {
    Icon(
      imageVector        = ImageVector.vectorResource(R.drawable.ic_sym_close),
      contentDescription = stringResource(R.string.close),
      modifier           = Modifier.size(SheetDimens.PanelHeaderIconSize),
    )
  }
}

/** True when the hosting sheet is drawn on pure black (AMOLED mode). */
internal val LocalSheetAmoled = staticCompositionLocalOf { false }

/** Tonal fill for rows, sections and buttons that sit on the sheet: steps off black / grey. */
@Composable
internal fun sheetTonalContainerColor(): Color =
  if (LocalSheetAmoled.current) {
    MaterialTheme.colorScheme.surfaceContainerHigh
  } else {
    MaterialTheme.colorScheme.surfaceContainerHighest
  }

/** Tonal button colors shared by every sheet and panel button. */
@Composable
internal fun sheetTonalButtonColors() = ButtonDefaults.filledTonalButtonColors(
  containerColor = sheetTonalContainerColor(),
  contentColor   = MaterialTheme.colorScheme.onSurface,
)

@Composable
internal fun sheetTonalIconButtonColors() = IconButtonDefaults.filledTonalIconButtonColors(
  containerColor = sheetTonalContainerColor(),
  contentColor   = MaterialTheme.colorScheme.onSurface,
)

/** Plain holder (not snapshot state) recording the orientation the overlay opened in. */
private class OrientationTracker(val opened: Boolean) {
  var rotated: Boolean = false
}

/**
 * Single orientation-aware host for every sheet and panel the player shows in a
 * sheet-style overlay — one source of truth for anchoring, shape, scrim, insets,
 * motion and dismissal.
 *
 *  - Landscape → right-anchored [PlayerSideSheet] so the video stays watchable.
 *  - Portrait  → canonical M3 [ModalBottomSheet] with built-in drag handle.
 *
 * The host owns its entrance/exit animation. The content slot receives a `dismiss`
 * lambda (also exposed as [LocalOverlayDismiss]) that animates the overlay out
 * **before** [onDismissRequest] clears the state; the raw `onDismissRequest` pops
 * instantly.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlayerOverlayHost(
  onDismissRequest: () -> Unit,
  content: @Composable (dismiss: () -> Unit) -> Unit,
) {
  val useSideSheet =
    LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE

  // AMOLED = pure black sheet; otherwise the regular grey container. Same preference Theme.kt uses.
  val amoled = LocalAmoledMode.current
  val sheetColor = sheetContainerColor()

  // Remembered at host level, so it survives the portrait <-> landscape branch switch.
  // Once the orientation differs from the one the overlay opened in, the overlay was
  // already on screen: the side sheet then starts open instead of replaying its entrance.
  val orientationTracker = remember { OrientationTracker(useSideSheet) }
  if (orientationTracker.opened != useSideSheet) orientationTracker.rotated = true

  if (useSideSheet) {
    PlayerSideSheet(
      onDismissRequest = onDismissRequest,
      sheetWidth       = rememberSideSheetWidth(),
      surfaceColor     = sheetColor,
      animateEntrance  = !orientationTracker.rotated,
    ) { dismiss ->
      CompositionLocalProvider(
        LocalOverlayDismiss provides dismiss,
        LocalSheetAmoled provides amoled,
        LocalSheetShowsClose provides true,
      ) { content(dismiss) }
    }
  } else {
    // Partial expansion kept (default enabled values): the sheet opens at
    // half height so the video stays visible while picking a track; drag up
    // reveals the rest of the list at the capped full height.
    val sheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden)
    val scope = rememberCoroutineScope()
    // Even fully expanded the sheet stops short of the screen height, so it never
    // reads as a full-screen takeover of the player.
    val maxSheetHeight = LocalConfiguration.current.screenHeightDp.dp * SheetDimens.SheetMaxHeightFraction
    val minSheetHeight = LocalConfiguration.current.screenHeightDp.dp * SheetDimens.SheetMinHeightFraction
    // One-shot: a second tap/drag while hide() is running must not start another hide
    // or call onDismissRequest twice.
    val dismissing = remember { java.util.concurrent.atomic.AtomicBoolean(false) }
    val dismiss: () -> Unit = {
      if (dismissing.compareAndSet(false, true)) {
        scope.launch { sheetState.hide() }.invokeOnCompletion { onDismissRequest() }
      }
    }
    ModalBottomSheet(
      onDismissRequest = onDismissRequest,
      sheetState       = sheetState,
      // Translucent "glass" container — MPV's SurfaceView can't be backdrop-blurred,
      // so glass is approximated by letting the video glow through a high-alpha
      // surface tint, matching the translucent track rows it hosts.
      containerColor   = sheetColor,
      dragHandle       = { BottomSheetDefaults.DragHandle() },
    ) {
      // The minimum keeps the content taller than half the screen, which the sheet needs
      // to keep its half-height stop. Without it a short panel (e.g. audio delay) drops
      // that stop and the sheet reopens fully expanded when returning to the track list.
      Box(modifier = Modifier.heightIn(min = minSheetHeight, max = maxSheetHeight)) {
        CompositionLocalProvider(
          LocalOverlayDismiss provides dismiss,
          LocalSheetAmoled provides amoled,
        ) { content(dismiss) }
      }
    }
  }
}

@Composable
fun <T> GenericTracksSheet(
  tracks: ImmutableList<T>,
  modifier: Modifier = Modifier,
  lazyListState: LazyListState? = null,
  header: @Composable () -> Unit = {},
  track: @Composable (index: Int, item: T) -> Unit = { _, _ -> },
  trackKey: ((T) -> Any)? = null,
  footer: @Composable () -> Unit = {},
  trackContentType: (T) -> Any? = { null },
) {
  GenericTracksSheetContent(
    tracks        = tracks,
    modifier      = modifier,
    lazyListState = lazyListState,
    header        = header,
    track         = track,
    trackKey      = trackKey,
    footer        = footer,
    trackContentType = trackContentType,
  )
}

/**
 * Inner content of the tracks sheet — header + scrollable track list + footer.
 * Hosted by [PlayerOverlayHost] (`ModalBottomSheet` in portrait, side sheet in landscape).
 */
@Composable
private fun <T> GenericTracksSheetContent(
  tracks: ImmutableList<T>,
  modifier: Modifier = Modifier,
  lazyListState: LazyListState? = null,
  header: @Composable () -> Unit = {},
  track: @Composable (index: Int, item: T) -> Unit = { _, _ -> },
  trackKey: ((T) -> Any)? = null,
  footer: @Composable () -> Unit = {},
  trackContentType: (T) -> Any? = { null },
) {
  val listState = lazyListState ?: rememberLazyListState()

  Column(
    modifier = modifier
      .fillMaxWidth()
      // Skips whatever the bottom sheet has already applied, so the bar is not padded twice.
      .windowInsetsPadding(
        WindowInsets.navigationBars
          .union(WindowInsets(bottom = MaterialTheme.spacing.medium))
          .only(WindowInsetsSides.Bottom),
      )
  ) {
    header()
    LazyColumn(
      // fill = true so the list takes all remaining vertical space inside the
      // sheet, giving room to scroll all tracks regardless of sheet height.
      state = listState,
      modifier = Modifier.weight(1f),
      contentPadding = PaddingValues(
        horizontal = MaterialTheme.spacing.medium,
        vertical = MaterialTheme.spacing.small
      ),
      verticalArrangement = Arrangement.spacedBy(SheetDimens.ListItemSpacing)
    ) {
      itemsIndexed(
        items = tracks,
        key = trackKey?.let { keyOf -> { _: Int, item: T -> keyOf(item) } },
        contentType = { _, item -> trackContentType(item) },
      ) { index, item ->
        track(index, item)
      }
    }

    Box(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = MaterialTheme.spacing.medium)
    ) {
      footer()
    }
  }
}

/** Sheet title line. Shared by [SheetHeader] and sub-views that need the same look. */
@Composable
internal fun SheetTitleText(
  text: String,
  modifier: Modifier = Modifier,
) {
  Text(
    text     = text,
    modifier = modifier,
    style    = MaterialTheme.typography.titleLargeEmphasized,
    color    = MaterialTheme.colorScheme.onSurface,
  )
}

/**
 * Sheet header. Renders the title plus an optional back button, dim eyebrow line and
 * trailing slot.
 *
 *   label  → small `labelSmall` eyebrow line above the title. Omit (or pass `null`)
 *            when the eyebrow would just repeat the title.
 *   trailing → composable slot at the end of the title row (e.g. the Audio
 *              sheet's channel-status badge).
 *   onBack → when set, a back button leads the row (for a sub-view of a sheet).
 */
@Composable
fun SheetHeader(
  title: String,
  modifier: Modifier = Modifier,
  label: String? = null,
  trailing: (@Composable () -> Unit)? = null,
  onBack: (() -> Unit)? = null,
) {
  Row(
    modifier = modifier
      .fillMaxWidth()
      .padding(
        top   = MaterialTheme.spacing.medium,
        start = MaterialTheme.spacing.medium,
        end   = MaterialTheme.spacing.medium,
      ),
    verticalAlignment     = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(SheetDimens.HeaderBackGap),
  ) {
    if (onBack != null) {
      FilledTonalIconButton(
        onClick  = onBack,
        shapes   = IconButtonDefaults.shapes(),
        colors   = sheetTonalIconButtonColors(),
        modifier = Modifier.size(SheetDimens.ActionButtonSize),
      ) {
        Icon(
          imageVector        = ImageVector.vectorResource(R.drawable.ic_sym_arrow_back),
          contentDescription = stringResource(R.string.back),
          modifier           = Modifier.size(SheetDimens.PanelHeaderIconSize),
        )
      }
    }
    Column(modifier = Modifier.weight(1f)) {
      if (label != null) {
        Text(
          text  = label,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(SheetDimens.HeaderLabelGap))
      }
      SheetTitleText(text = title)
    }
    trailing?.invoke()
    SheetCloseButton()
  }
}

/**
 * Compact count chip — "4 TRACKS" — sits in `SheetHeader`'s trailing slot.
 * Same rounded mini-tag visual language as `TrackMetadataTag`, so the
 * counter reads as a piece of metadata about the list rather than another control.
 */
@Composable
fun TrackCountPill(count: Int) {
  Surface(
    shape = MaterialTheme.shapes.small,
    color = sheetTonalContainerColor(),
  ) {
    Text(
      text     = pluralStringResource(R.plurals.player_track_count, count, count),
      modifier = Modifier.padding(
        horizontal = SheetDimens.CountPillPaddingHorizontal,
        vertical   = SheetDimens.CountPillPaddingVertical,
      ),
      style    = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
      color    = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

/**
 * Status badge used in sheet headers: primaryContainer fill, leading dot, ExtraBold
 * tabular-figures label. Pass [onClick] (and optionally [trailingIcon]) to make it
 * tappable — it then spring-scales on press; without [onClick] it is a static pill.
 *
 * Used by the Chapters sheet (chapter count) and the Audio sheet (channel layout).
 */
@Composable
fun SheetStatusBadge(
  text: String,
  modifier: Modifier = Modifier,
  onClick: (() -> Unit)? = null,
  trailingIcon: ImageVector? = null,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val pressScale by animateFloatAsState(
    targetValue   = if (isPressed && onClick != null) SheetDimens.StatusBadgePressScale else 1f,
    animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
    label = "sheet_status_badge_press_scale",
  )

  val shape = MaterialTheme.shapes.small
  val color = MaterialTheme.colorScheme.primaryContainer
  val scaledModifier = modifier.graphicsLayer {
    scaleX = pressScale
    scaleY = pressScale
  }
  val badgeContent: @Composable () -> Unit = {
    Row(
      modifier = Modifier.padding(
        horizontal = SheetDimens.StatusBadgePaddingHorizontal,
        vertical   = SheetDimens.StatusBadgePaddingVertical,
      ),
      verticalAlignment     = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(SheetDimens.StatusBadgeGap),
    ) {
      Box(
        modifier = Modifier
          .size(SheetDimens.StatusBadgeDotSize)
          .background(MaterialTheme.colorScheme.primary, CircleShape),
      )
      Text(
        text  = text,
        style = MaterialTheme.typography.labelSmallEmphasized.copy(
          fontFeatureSettings = "tnum",
        ),
        color = MaterialTheme.colorScheme.onPrimaryContainer,
      )
      if (trailingIcon != null) {
        Icon(
          imageVector        = trailingIcon,
          contentDescription = null,
          modifier           = Modifier.size(SheetDimens.StatusBadgeChevronSize),
          tint               = MaterialTheme.colorScheme.onPrimaryContainer,
        )
      }
    }
  }

  if (onClick != null) {
    Surface(
      onClick           = onClick,
      interactionSource = interactionSource,
      shape             = shape,
      color             = color,
      modifier          = scaledModifier,
      content           = badgeContent,
    )
  } else {
    Surface(
      shape    = shape,
      color    = color,
      modifier = scaledModifier,
      content  = badgeContent,
    )
  }
}

/**
 * Section header divider — One UI–style label flanked by two short rules.
 * Replaces the previous Surface pill so groups read as clean breaks rather
 * than another tappable-looking container.
 */
@Composable
fun TrackHeaderPill(
  title: String,
  modifier: Modifier = Modifier,
) {
  Text(
    text     = title,
    modifier = modifier
      .fillMaxWidth()
      .padding(
        top    = SheetDimens.SectionPaddingTop,
        bottom = SheetDimens.SectionPaddingBottom,
        start  = SheetDimens.SectionPaddingHorizontal,
        end    = SheetDimens.SectionPaddingHorizontal,
      ),
    style    = MaterialTheme.typography.labelLarge,
    color    = MaterialTheme.colorScheme.onSurfaceVariant,
  )
}

/**
 * Circular badge slot used at the start of a track row. Filled with the primary colour
 * when selected, a faint tint otherwise. Callers supply the content (an id number, an icon…)
 * and can read the matching content colour from [trackBadgeContentColor].
 */
@Composable
fun TrackBadge(
  isSelected: Boolean,
  modifier: Modifier = Modifier,
  content: @Composable BoxScope.() -> Unit,
) {
  Box(
    modifier = modifier
      .size(SheetDimens.BadgeSize)
      .clip(CircleShape)
      .background(
        if (isSelected) {
          MaterialTheme.colorScheme.primary
        } else {
          // A step away from the row colour, so the circle shows on unselected rows.
          MaterialTheme.colorScheme.surfaceContainerLow
        },
      ),
    contentAlignment = Alignment.Center,
    content          = content,
  )
}

@Composable
fun trackBadgeContentColor(isSelected: Boolean): Color =
  if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TrackSelectableBar(
  id: Int,
  title: String,
  isSelected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  metadata: List<TrackMetadata> = emptyList(),
  trailingContent: @Composable (() -> Unit)? = null,
  badge: (@Composable () -> Unit)? = null,
  enabled: Boolean = true,
  position: RowPosition = RowPosition(),
  // Checkbox where several rows can be on at once.
  role: Role = Role.RadioButton,
) {
  val rowRole = role
  val haptic = LocalHapticFeedback.current
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()

  // Shape morph on selection and press + subtle scale — OxygenOS "settle"
  val pressScale by animateFloatAsState(
    targetValue   = if (isPressed) SheetDimens.RowPressScale else 1f,
    animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
    label         = "track_row_press_scale",
  )

  val shape = groupedRowShape(position, isSelected, isPressed)
  val indicatorScaleSpec = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
  val indicatorFadeSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()

  // Tonal pairs: idle rows step off the sheet (black in AMOLED, grey otherwise), secondaryContainer selected
  val containerColor = if (isSelected) {
    MaterialTheme.colorScheme.secondaryContainer
  } else if (LocalSheetAmoled.current) {
    MaterialTheme.colorScheme.surfaceContainerHigh
  } else {
    MaterialTheme.colorScheme.surfaceContainerHighest
  }

  Surface(
    onClick           = {
      haptic.performHapticFeedback(HapticFeedbackType.LongPress)
      onClick()
    },
    interactionSource = interactionSource,
    // Unavailable options (e.g. a hardware decoder this phone doesn't have) stay visible
    // but dimmed and can't be selected.
    enabled           = enabled,
    modifier          = modifier
      .fillMaxWidth()
      .semantics {
        selected = isSelected
        this.role = rowRole
      }
      .graphicsLayer {
        scaleX = pressScale
        scaleY = pressScale
        alpha = if (enabled) 1f else SheetDimens.RowDisabledAlpha
      },
    shape             = shape,
    color             = containerColor,
  ) {
    Row(
      modifier              = Modifier
        .fillMaxWidth()
        // Fill the 48dp touch-target height so the container covers the whole area inside the border.
        .heightIn(min = SheetDimens.RowMinHeight)
        .padding(
          horizontal = SheetDimens.RowPaddingHorizontal,
          vertical   = SheetDimens.RowPaddingVertical,
        ),
      verticalAlignment     = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(SheetDimens.RowContentGap),
    ) {
      // Badge slot — overridden by `badge` lambda when callers need a custom icon
      // (e.g. SubtitlesOff). Default is a circular ID chip with tabular figures.
      if (badge != null) {
        badge()
      } else {
        TrackBadge(isSelected = isSelected) {
          Text(
            text  = id.toString().padStart(2, '0'),
            style = MaterialTheme.typography.labelSmallEmphasized.copy(
              fontFeatureSettings = "tnum",
            ),
            color = trackBadgeContentColor(isSelected),
          )
        }
      }

      // Title + metadata column
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text       = title,
          style      = MaterialTheme.typography.titleMedium,
          color      = if (isSelected) {
            MaterialTheme.colorScheme.onSecondaryContainer
          } else {
            MaterialTheme.colorScheme.onSurface
          },
          maxLines   = 2,
          overflow   = TextOverflow.Ellipsis,
        )

        if (metadata.isNotEmpty()) {
          Spacer(modifier = Modifier.height(SheetDimens.RowTitleMetadataGap))
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(SheetDimens.RowMetadataGap),
            verticalArrangement   = Arrangement.spacedBy(SheetDimens.RowMetadataGap),
          ) {
            metadata.forEach { data ->
              TrackMetadataTag(data, isSelected)
            }
          }
        }
      }

      // Selection indicator — AnimatedContent morph between ring and filled-check disc
      if (isSelected || trailingContent == null) {
        AnimatedContent(
          targetState = isSelected,
          transitionSpec = {
            (scaleIn(indicatorScaleSpec) + fadeIn(indicatorFadeSpec)) togetherWith
              (scaleOut(indicatorScaleSpec) + fadeOut(indicatorFadeSpec))
          },
          label = "track_row_selection_indicator",
        ) { selected ->
          if (selected) {
            Box(
              modifier = Modifier
                .size(SheetDimens.BadgeSize)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector        = ImageVector.vectorResource(R.drawable.ic_sym_check_fill),
                contentDescription = null,
                tint               = MaterialTheme.colorScheme.onPrimary,
                modifier           = Modifier.size(SheetDimens.CheckIconSize),
              )
            }
          } else {
            Box(
              modifier = Modifier
                .size(SheetDimens.BadgeSize)
                .border(
                  SheetDimens.RingStroke,
                  MaterialTheme.colorScheme.outlineVariant,
                  CircleShape,
                ),
            )
          }
        }
      }

      if (trailingContent != null) {
        trailingContent()
      }
    }
  }
}

@Composable
fun TrackMetadataTag(
  metadata: TrackMetadata,
  isSelected: Boolean,
) {
  // Map to the player's container/onContainer token pairs
  val (backgroundColor, contentColor) = when (metadata.type) {
    MetadataType.PRIMARY -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
    MetadataType.WARNING -> MaterialTheme.colorScheme.errorContainer  to MaterialTheme.colorScheme.onErrorContainer
    MetadataType.DEFAULT -> MaterialTheme.colorScheme.surfaceContainerLow to MaterialTheme.colorScheme.onSurfaceVariant
  }

  // Mini-tag: rounded, no border, compact padding, Medium weight
  Surface(
    color = backgroundColor,
    shape = MaterialTheme.shapes.small,
  ) {
    Text(
      text       = metadata.text,
      modifier   = Modifier.padding(
        horizontal = SheetDimens.TagPaddingHorizontal,
        vertical   = SheetDimens.TagPaddingVertical,
      ),
      style      = MaterialTheme.typography.labelSmall,
      color      = contentColor,
    )
  }
}

data class TrackAction(
  val label: String,
  val icon: ImageVector,
  val onClick: () -> Unit,
)

/**
 * Action row under a sheet header: [leadingActions] then [trailingActions], as equal-width
 * tonal buttons on one line. With three or more, the icon sits above the label so each
 * button keeps enough width for it.
 */
@Composable
fun TrackActionsRow(
  modifier: Modifier = Modifier,
  leadingActions: List<TrackAction> = emptyList(),
  trailingActions: List<TrackAction> = emptyList(),
) {
  if (leadingActions.isEmpty() && trailingActions.isEmpty()) return

  val actions = leadingActions + trailingActions
  val stacked = actions.size > 2

  Row(
    modifier              = modifier
      .fillMaxWidth()
      .padding(horizontal = MaterialTheme.spacing.medium, vertical = MaterialTheme.spacing.small),
    horizontalArrangement = Arrangement.spacedBy(SheetDimens.ActionGroupGap),
    verticalAlignment     = Alignment.CenterVertically,
  ) {
    actions.forEach { ActionChip(it, stacked, Modifier.weight(1f)) }
  }
}

@Composable
private fun ActionChip(action: TrackAction, stacked: Boolean, modifier: Modifier = Modifier) {
  val haptic = LocalHapticFeedback.current
  FilledTonalButton(
    onClick = {
      haptic.performHapticFeedback(HapticFeedbackType.ContextClick)
      action.onClick()
    },
    modifier = modifier.heightIn(
      min = if (stacked) MaterialTheme.spacing.largest else SheetDimens.MinTouchTarget,
    ),
    // Expressive press morph. Tall stacked buttons rest as rounded squares, not stadiums.
    shapes = if (stacked) {
      ButtonDefaults.shapes(shape = MaterialTheme.shapes.large, pressedShape = MaterialTheme.shapes.small)
    } else {
      ButtonDefaults.shapes()
    },
    colors = sheetTonalButtonColors(),
    contentPadding = PaddingValues(
      horizontal = if (stacked) MaterialTheme.spacing.extraSmall else MaterialTheme.spacing.small,
      vertical   = MaterialTheme.spacing.smaller,
    ),
  ) {
    val icon: @Composable () -> Unit = {
      Icon(
        imageVector        = action.icon,
        contentDescription = null,
        modifier           = Modifier.size(SheetDimens.ActionIconSize),
      )
    }
    val label: @Composable () -> Unit = {
      Text(
        text     = action.label,
        style    = if (stacked) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
    if (stacked) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall),
      ) {
        icon()
        label()
      }
    } else {
      icon()
      Spacer(modifier = Modifier.width(MaterialTheme.spacing.extraSmall))
      label()
    }
  }
}

/** Centred icon and message for a list with nothing to show. */
@Composable
internal fun SheetEmptyState(
  icon: ImageVector,
  title: String,
  modifier: Modifier = Modifier,
  message: String? = null,
) {
  Column(
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = MaterialTheme.spacing.medium, vertical = MaterialTheme.spacing.larger),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
  ) {
    Icon(
      imageVector        = icon,
      contentDescription = null,
      modifier           = Modifier.size(IconSize.hero),
      tint               = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
      text      = title,
      style     = MaterialTheme.typography.titleMedium,
      color     = MaterialTheme.colorScheme.onSurface,
      textAlign = TextAlign.Center,
    )
    if (message != null) {
      Text(
        text      = message,
        style     = MaterialTheme.typography.bodyMedium,
        color     = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )
    }
  }
}

@Composable
fun AddTrackRow(
  title: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  actions: @Composable RowScope.() -> Unit = {},
) {
  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .padding(MaterialTheme.spacing.medium),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium),
  ) {
    FilledTonalButton(
      onClick = onClick,
      modifier = Modifier.weight(1f),
      shapes = ButtonDefaults.shapes(shape = MaterialTheme.shapes.extraLarge),
      contentPadding = PaddingValues(
        horizontal = MaterialTheme.spacing.medium,
        vertical = SheetDimens.AddButtonPaddingVertical,
      )
    ) {
      Icon(
        ImageVector.vectorResource(R.drawable.ic_sym_add_fill),
        contentDescription = null,
        modifier = Modifier.size(SheetDimens.AddButtonIconSize),
      )
      Spacer(modifier = Modifier.size(MaterialTheme.spacing.small))
      Text(
        text = title,
        style = MaterialTheme.typography.labelLargeEmphasized
      )
    }

    Row(
      horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      actions()
    }
  }
}
