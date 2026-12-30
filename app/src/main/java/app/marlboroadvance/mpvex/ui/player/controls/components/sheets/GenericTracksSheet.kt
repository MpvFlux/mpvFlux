@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package app.marlboroadvance.mpvex.ui.player.controls.components.sheets

import androidx.annotation.DrawableRes
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ScrimDefaults
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.presentation.components.LocalSheetAmoled
import app.marlboroadvance.mpvex.presentation.components.PlayerSideSheet
import app.marlboroadvance.mpvex.presentation.components.SheetAction
import app.marlboroadvance.mpvex.presentation.components.SheetActionGroup
import app.marlboroadvance.mpvex.presentation.components.SheetBackButton
import app.marlboroadvance.mpvex.presentation.components.SheetIconButton
import app.marlboroadvance.mpvex.presentation.components.SheetRow
import app.marlboroadvance.mpvex.presentation.components.SheetRowAction
import app.marlboroadvance.mpvex.presentation.components.SheetTitleBar
import app.marlboroadvance.mpvex.presentation.components.rememberSideSheetWidth
import app.marlboroadvance.mpvex.presentation.components.sheetContainerColor
import app.marlboroadvance.mpvex.presentation.components.sheetRowSpacing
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
  /** Cap for sheets sized to their content; they scroll beyond it. */
  const val SheetWrapMaxHeightFraction = 0.9f

  // --- Panels -------------------------------------------------------------
  val SwatchBorderWidth = 1.dp

  // --- Sheet <-> sub-view slide -------------------------------------------
  const val SlideMillis = 280
  const val SlideFadeInMillis = 200
  const val SlideFadeOutMillis = 120
  /** Share of the content width the outgoing content travels. */
  const val SlideOutFraction = 0.3f

  val MinTouchTarget = 48.dp

  // --- Settings panels (delay, subtitle, video) ---------------------------
  val PreviewMinHeight = 88.dp
  val PreviewTextPaddingHorizontal = 8.dp
  val PreviewTextPaddingVertical = 2.dp
  const val PreviewScrimAlpha = 0.85f
}

/** Where a row sits in its group; decides which of its corners are large. */
data class RowPosition(
  val index: Int = 0,
  val count: Int = 1,
)

fun rowPosition(index: Int, count: Int) = RowPosition(index, count)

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
  SheetIconButton(
    icon = R.drawable.ic_sym_close,
    contentDescription = stringResource(R.string.close),
    onClick = LocalOverlayDismiss.current,
  )
}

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
 *
 * @param wrapContent the bottom sheet is as tall as its content and opens fully, instead of
 *   stopping at half height first. For short option sheets.
 * @param dimBackground false keeps the video undimmed, for options judged by looking at it.
 * @param maxHeightFraction tallest the bottom sheet gets, as a share of the screen height.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlayerOverlayHost(
  onDismissRequest: () -> Unit,
  wrapContent: Boolean = false,
  dimBackground: Boolean = true,
  maxHeightFraction: Float = SheetDimens.SheetMaxHeightFraction,
  sideSheetWidth: Dp = rememberSideSheetWidth(),
  paneTitle: String = stringResource(R.string.player_side_sheet_pane),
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
      sheetWidth       = sideSheetWidth,
      surfaceColor     = sheetColor,
      animateEntrance  = !orientationTracker.rotated,
      scrimColor       = if (dimBackground) ScrimDefaults.color else Color.Transparent,
      paneTitle        = paneTitle,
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
    // reveals the rest of the list at the capped full height. Sheets that wrap their
    // content are short, so they skip the half-height stop.
    val sheetState = if (wrapContent) {
      rememberBottomSheetState(
        initialValue  = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
      )
    } else {
      rememberBottomSheetState(initialValue = SheetValue.Hidden)
    }
    val scope = rememberCoroutineScope()
    // Even fully expanded the sheet stops short of the screen height, so it never
    // reads as a full-screen takeover of the player.
    val screenHeight = LocalConfiguration.current.screenHeightDp.dp
    val maxSheetHeight = screenHeight * maxHeightFraction
    val minSheetHeight = if (wrapContent) 0.dp else screenHeight * SheetDimens.SheetMinHeightFraction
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
      scrimColor       = if (dimBackground) BottomSheetDefaults.ScrimColor else Color.Transparent,
      dragHandle       = { BottomSheetDefaults.DragHandle() },
    ) {
      // For track lists the minimum keeps the content taller than half the screen, which the sheet needs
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

/**
 * [PlayerOverlayHost] for the option sheets (speed, more, zoom, aspect ratio, frame
 * navigation): sized to the content, which scrolls under the pinned header when it doesn't fit.
 */
@Composable
internal fun PlayerOptionsSheet(
  title: String,
  onDismissRequest: () -> Unit,
  modifier: Modifier = Modifier,
  dimBackground: Boolean = true,
  trailing: (@Composable RowScope.() -> Unit)? = null,
  content: @Composable ColumnScope.() -> Unit,
) {
  PlayerOverlayHost(
    onDismissRequest  = onDismissRequest,
    wrapContent       = true,
    dimBackground     = dimBackground,
    maxHeightFraction = SheetDimens.SheetWrapMaxHeightFraction,
    paneTitle         = title,
  ) {
    // Skips whatever the bottom sheet has already applied, so the bar is not padded twice.
    Column(modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))) {
      SheetHeader(title = title, trailing = trailing)
      Column(
        modifier = modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = MaterialTheme.spacing.medium)
          .padding(bottom = MaterialTheme.spacing.medium),
        content = content,
      )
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
        start = MaterialTheme.spacing.medium,
        end = MaterialTheme.spacing.medium,
        bottom = MaterialTheme.spacing.small,
      ),
      verticalArrangement = sheetRowSpacing,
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

/**
 * Header of a player sheet or panel: the shared [SheetTitleBar], plus the close button when it
 * is in a side sheet. [onBack] adds a back button, for a sub-view of a sheet.
 */
@Composable
fun SheetHeader(
  title: String,
  modifier: Modifier = Modifier,
  subtitle: String? = null,
  @DrawableRes subtitleIcon: Int? = null,
  trailing: (@Composable RowScope.() -> Unit)? = null,
  onBack: (() -> Unit)? = null,
) {
  SheetTitleBar(
    title = title,
    subtitle = subtitle,
    subtitleIcon = subtitleIcon,
    subtitleModifier = Modifier.basicMarquee(),
    leading = onBack?.let { { SheetBackButton(onClick = it) } },
    trailing = {
      trailing?.invoke(this)
      SheetCloseButton()
    },
    modifier = modifier
      .padding(horizontal = MaterialTheme.spacing.medium)
      // A bottom sheet has its drag handle above the title.
      .padding(top = if (LocalSheetShowsClose.current) MaterialTheme.spacing.medium else 0.dp),
  )
}

/** Selectable row of a track list; only one row of the list is on. */
@Composable
fun TrackSelectableBar(
  title: String,
  isSelected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  supporting: String? = null,
  leading: (@Composable () -> Unit)? = null,
  trailing: (@Composable () -> Unit)? = null,
  enabled: Boolean = true,
  position: RowPosition = RowPosition(),
  showCheck: Boolean = true,
) {
  val haptic = LocalHapticFeedback.current
  SheetRow(
    title = title,
    supporting = supporting,
    leading = leading,
    trailing = trailing,
    // Unavailable options (e.g. a hardware decoder this phone doesn't have) stay visible
    // but dimmed and can't be selected.
    enabled = enabled,
    index = position.index,
    count = position.count,
    modifier = modifier,
    action = SheetRowAction.Choice(selected = isSelected, showCheck = showCheck) {
      haptic.performHapticFeedback(HapticFeedbackType.LongPress)
      onClick()
    },
  )
}

/** Connected action buttons under a sheet header. */
@Composable
fun TrackActionsRow(actions: List<SheetAction>, modifier: Modifier = Modifier) {
  val haptic = LocalHapticFeedback.current
  SheetActionGroup(
    actions = actions.map { action ->
      SheetAction(label = action.label, icon = action.icon, enabled = action.enabled) {
        haptic.performHapticFeedback(HapticFeedbackType.ContextClick)
        action.onClick()
      }
    },
    modifier = modifier.padding(horizontal = MaterialTheme.spacing.medium),
  )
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
