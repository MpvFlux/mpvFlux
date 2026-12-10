package app.marlboroadvance.mpvex.ui.utils

import androidx.activity.BackEventCompat
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.navigation3.scene.Scene
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import app.marlboroadvance.mpvex.presentation.Screen

/**
 * Stacked-card navigation motion for the app's NavDisplay.
 *
 * Push: the new screen slides in from the right at full height, while the old one stays put,
 * shrinks a little and dims, so it seems to move back.
 * Pop: the reverse. The leaving screen slides out to the right, on top, while the previous one
 * grows back.
 * Predictive back: same layers, linear, so they follow the finger (NavDisplay seeks the timeline
 * with gesture progress; cancelling runs it back, releasing finishes it).
 *
 * Push and pop use M3 "emphasized": a gentle start, so a late first frame doesn't show as a
 * jump, and a long, soft landing with no overshoot.
 */
private const val BACKGROUND_SCALE = 0.9f

/** Opacity of the background screen when it is furthest back. */
private const val BACKGROUND_ALPHA = 0.6f

/** Length and curve of push and pop. */
private const val SLIDE_MS = 400
private val EMPHASIZED = CubicBezierEasing(0.2f, 0f, 0f, 1f)

/** Length of the predictive-back timeline that the gesture progress seeks through. */
private const val PREDICTIVE_BACK_MS = 300

/** Corner radius of the moving top screen, so it reads as a layer above the one below. */
private val TOP_LAYER_CORNER = 16.dp

@Immutable
class NavMotionSpecs internal constructor() {
  private val slide: FiniteAnimationSpec<IntOffset> = tween(SLIDE_MS, easing = EMPHASIZED)
  private val depth: FiniteAnimationSpec<Float> = tween(SLIDE_MS, easing = EMPHASIZED)
  private val trackSlide: FiniteAnimationSpec<IntOffset> = tween(PREDICTIVE_BACK_MS, easing = LinearEasing)
  private val trackDepth: FiniteAnimationSpec<Float> = tween(PREDICTIVE_BACK_MS, easing = LinearEasing)

  /** Forward navigation. */
  val push: (AnimatedContentTransitionScope<Scene<Screen>>) -> ContentTransform = {
    slideInHorizontally(slide) { width -> width } togetherWith
            (
                    scaleOut(depth, targetScale = BACKGROUND_SCALE) +
                            fadeOut(depth, targetAlpha = BACKGROUND_ALPHA)
                    )
  }

  /** Back navigation (button or non-gesture). NavDisplay draws the leaving screen above. */
  val pop: (AnimatedContentTransitionScope<Scene<Screen>>) -> ContentTransform = {
    (
            scaleIn(depth, initialScale = BACKGROUND_SCALE) +
                    fadeIn(depth, initialAlpha = BACKGROUND_ALPHA)
            ).togetherWith(slideOutHorizontally(slide) { width -> width })
  }

  /** Predictive back: the pop motion on a linear timeline. Mirrors for right-edge swipes. */
  val predictivePop: (AnimatedContentTransitionScope<Scene<Screen>>, Int) -> ContentTransform = { _, swipeEdge ->
    val dir = if (swipeEdge == BackEventCompat.EDGE_RIGHT) -1 else 1
    (
            scaleIn(trackDepth, initialScale = BACKGROUND_SCALE) +
                    fadeIn(trackDepth, initialAlpha = BACKGROUND_ALPHA)
            ).togetherWith(slideOutHorizontally(trackSlide) { width -> dir * width })
  }
}

/** The navigation specs, built once. */
@Composable
fun rememberNavMotionSpecs(): NavMotionSpecs = remember { NavMotionSpecs() }

/**
 * Rounds the corners of the top layer: a new screen while it slides in, and a screen leaving by
 * going back. Screens underneath stay square, so [isLeavingByBack] must be false for a screen
 * that a forward navigation covers.
 * The radius follows the screen's NavDisplay transition (seeked by gesture progress) and is
 * read only in the graphics layer, so the screen content does not recompose per frame.
 */
@Composable
fun PredictiveBackCard(
  isLeavingByBack: () -> Boolean,
  content: @Composable () -> Unit,
) {
  val transition = LocalNavAnimatedContentScope.current.transition
  // Saved with the back-stack entry: false only the first time it is shown, i.e. on a push.
  // A screen that comes back after a pop has been shown before.
  var shownBefore by rememberSaveable { mutableStateOf(false) }
  val isNewEntry = remember { !shownBefore }
  SideEffect { shownBefore = true }
  val corner by transition.animateDp(
    transitionSpec = {
      val duration = if (initialState == EnterExitState.PreEnter) SLIDE_MS else PREDICTIVE_BACK_MS
      tween(duration, easing = LinearEasing)
    },
    label = "navTopLayerCorner",
  ) { state ->
    val isTopLayer = when (state) {
      EnterExitState.PreEnter -> isNewEntry
      EnterExitState.Visible -> false
      EnterExitState.PostExit -> isLeavingByBack()
    }
    if (isTopLayer) TOP_LAYER_CORNER else 0.dp
  }
  Box(
    modifier = Modifier
      .fillMaxSize()
      .graphicsLayer {
        val radius = corner.toPx()
        if (radius > 0f) {
          shape = RoundedCornerShape(radius)
          clip = true
        }
      },
  ) {
    content()
  }
}