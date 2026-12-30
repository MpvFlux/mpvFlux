@file:Suppress("DEPRECATION")

package app.marlboroadvance.mpvex.presentation.components

import android.annotation.SuppressLint
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.rememberSplineBasedDecay
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.DraggableAnchors
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.anchoredDraggable
import androidx.compose.foundation.gestures.animateTo
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.ZeroCornerSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scrim
import androidx.compose.material3.ScrimDefaults
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.dialog
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.ui.player.controls.playerControlsEnterAnimationSpec
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.roundToInt

// Spring shared with the player overlay (see PlayerControls.kt) so the sheet and
// its scrim settle with the same fluid motion as the rest of the controls,
// instead of the flat 350ms tween it previously used.
private val sideSheetAnimationSpec: FiniteAnimationSpec<Float> = playerControlsEnterAnimationSpec()

/** M3 maximum width for a side sheet. */
private val SideSheetMaxWidth = 400.dp

// How far the sheet pulls in from each side at the end of a predictive back gesture.
internal val PredictiveBackShrinkX = 24.dp
internal val PredictiveBackShrinkY = 48.dp

/**
 * Modal side sheet on the end edge for the player overlay, so the video stays watchable
 * while the user picks a track. The landscape counterpart of the modal bottom sheet.
 *
 * Dismiss gestures:
 *  - Drag toward the end edge past the positional threshold
 *  - Tap on the scrim
 *  - Back gesture (with a predictive back preview)
 *
 * Sizing:
 *  - `sheetWidth` is the visible width; consumers should compute based on screen
 *    size (e.g. min(360.dp, screenWidth × 0.5f)).
 *  - Height fills the screen; content is inset for system bars, cutouts and keyboard.
 *
 * Shape: only the start corners are rounded (the end side is the screen edge).
 *
 * The content slot receives `requestDismiss` — an animated dismissal that slides
 * the sheet off-screen before invoking [onDismissRequest]. Content should call it
 * (rather than [onDismissRequest] directly) when dismissing programmatically,
 * e.g. after the user picks an option, so the sheet never pops out of composition.
 */
@Composable
fun PlayerSideSheet(
  onDismissRequest: () -> Unit,
  sheetWidth: Dp,
  modifier: Modifier = Modifier,
  tonalElevation: Dp = 0.dp,
  surfaceColor: Color? = null,
  // False when the overlay was already on screen (e.g. orientation change): the sheet
  // then starts open instead of replaying the slide-in and scrim fade.
  animateEntrance: Boolean = true,
  // Transparent keeps the video undimmed; tapping outside still closes the sheet.
  scrimColor: Color = ScrimDefaults.color,
  // Announced by screen readers when the sheet opens.
  paneTitle: String = stringResource(R.string.player_side_sheet_pane),
  content: @Composable (requestDismiss: () -> Unit) -> Unit,
) {
  val scope = rememberCoroutineScope()
  val density = LocalDensity.current
  val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
  val latestOnDismissRequest by rememberUpdatedState(onDismissRequest)

  val sheetWidthPx = with(density) { sheetWidth.toPx() }

  // Survives sheetWidthPx changes (which rebuild the drag state) so a resize after the
  // entrance never re-closes the sheet.
  var entered by remember { mutableStateOf(!animateEntrance) }
  var dismissing by remember { mutableStateOf(false) }
  // 0 = no back gesture, 1 = gesture fully pulled.
  val backProgress = remember { Animatable(0f) }

  val decayAnimationSpec = rememberSplineBasedDecay<Float>()
  // 0 = Open (sheet fully visible), 1 = Closed (sheet pushed off the end edge).
  val anchoredDraggableState = remember(sheetWidthPx) {
    AnchoredDraggableState(
      initialValue        = if (entered) 0 else 1,
      snapAnimationSpec   = sideSheetAnimationSpec,
      decayAnimationSpec  = decayAnimationSpec,
      positionalThreshold = { with(density) { 56.dp.toPx() } },
      velocityThreshold   = { with(density) { 125.dp.toPx() } },
    ).also {
      it.updateAnchors(
        DraggableAnchors {
          0 at 0f
          1 at sheetWidthPx
        },
      )
    }
  }

  val internalOnDismissRequest: () -> Unit = {
    // Ignore repeat taps/back while the close animation is already running.
    if (!dismissing && anchoredDraggableState.targetValue == 0) {
      dismissing = true
      scope.launch {
        try {
          anchoredDraggableState.animateTo(1)
        } catch (e: CancellationException) {
          // The user grabbed the sheet mid-close; let them dismiss it again.
          dismissing = false
          throw e
        }
        latestOnDismissRequest()
      }
    }
  }

  Box(
    modifier = Modifier.fillMaxSize(),
    contentAlignment = Alignment.CenterEnd,
  ) {
    Scrim(
      contentDescription = stringResource(R.string.close),
      onClick = internalOnDismissRequest,
      // Follows the sheet, so it fades with the slide and with a drag.
      alpha = {
        val offset = anchoredDraggableState.offset
        if (offset.isFinite()) 1f - offset / sheetWidthPx else 0f
      },
      color = scrimColor,
    )

    Surface(
      modifier = Modifier
        .fillMaxHeight()
        .width(sheetWidth)
        .semantics {
          this.paneTitle = paneTitle
          dialog()
        }
        .then(modifier)
        .offset {
          IntOffset(
            anchoredDraggableState.offset
              .takeIf { it.isFinite() }
              ?.roundToInt()
              ?: 0,
            0,
          )
        }
        .anchoredDraggable(
          state       = anchoredDraggableState,
          orientation = Orientation.Horizontal,
        )
        .graphicsLayer {
          val progress = backProgress.value
          scaleX = 1f - progress * PredictiveBackShrinkX.toPx() / size.width
          scaleY = 1f - progress * PredictiveBackShrinkY.toPx() / size.height
          // Pinned to the screen edge the sheet is anchored to.
          transformOrigin = TransformOrigin(if (isRtl) 0f else 1f, 0.5f)
        },
      shape          = MaterialTheme.shapes.extraLarge.copy(
        topEnd = ZeroCornerSize,
        bottomEnd = ZeroCornerSize,
      ),
      color          = surfaceColor ?: MaterialTheme.colorScheme.surface,
      tonalElevation = tonalElevation,
      content = {
        // Registered before the content, so a back handler inside it takes priority.
        PredictiveBackHandler(enabled = anchoredDraggableState.targetValue == 0) { events ->
          try {
            events.collect { backProgress.snapTo(it.progress) }
            internalOnDismissRequest()
          } catch (e: CancellationException) {
            scope.launch { backProgress.animateTo(0f, sideSheetAnimationSpec) }
            throw e
          }
        }
        // Insets sit inside the surface so its color still reaches the screen edges.
        Box(
          modifier = Modifier
            .windowInsetsPadding(
              WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.End),
            )
            .imePadding(),
        ) {
          content(internalOnDismissRequest)
        }
      },
    )

    LaunchedEffect(anchoredDraggableState) {
      if (!entered) {
        scope.launch {
          anchoredDraggableState.animateTo(0)
          entered = true
        }
      }
      // Dismissal by drag; programmatic dismissal reports itself above.
      snapshotFlow { anchoredDraggableState.settledValue }
        .drop(1)
        .filter { it == 1 && !dismissing }
        .collectLatest { latestOnDismissRequest() }
    }
  }
}

/**
 * Helper for sheet-width sizing. Phones get ~360dp or half the screen, whichever
 * is smaller; tablets get 40% of the screen, up to the M3 maximum of 400dp.
 */
@Composable
@SuppressLint("ConfigurationScreenWidthHeight")
fun rememberSideSheetWidth(): Dp {
  val configuration = LocalConfiguration.current
  val screenWidthDp = configuration.screenWidthDp.dp
  // Tablets typically have screenWidthDp ≥ 600
  val isTablet = configuration.screenWidthDp >= 600
  return remember(screenWidthDp, isTablet) {
    if (isTablet) {
      minOf(SideSheetMaxWidth, screenWidthDp * 0.4f)
    } else {
      minOf(360.dp, screenWidthDp * 0.5f)
    }
  }
}
