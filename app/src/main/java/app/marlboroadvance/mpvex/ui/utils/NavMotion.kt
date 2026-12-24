package app.marlboroadvance.mpvex.ui.utils

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.navigation3.scene.Scene
import app.marlboroadvance.mpvex.presentation.Screen

/**
 * Shared-axis (sideways) navigation motion for the app's NavDisplay.
 *
 * Push: the old screen shifts a little to the left and fades out, then the new one fades in while
 * settling from the right. The two are never drawn on top of each other.
 * Pop: the reverse.
 * Predictive back: the leaving screen shrinks and fades as the finger moves, and the previous one
 * settles from slightly larger (Android's full-screen predictive back values). NavDisplay seeks
 * the timeline with gesture progress, so the fades switch at 35% of the gesture.
 */
private val AXIS_SHIFT = 30.dp

/** Length of push and pop; the old screen is gone after [FADE_OUT_MS]. */
private const val SHARED_AXIS_MS = 300
private const val FADE_OUT_MS = 90
private val EMPHASIZED = CubicBezierEasing(0.2f, 0f, 0f, 1f)

/** Length of the predictive-back timeline that the gesture progress seeks through. */
private const val PREDICTIVE_BACK_MS = 300

/** The point on that timeline (35%) where one screen has faded out and the other starts. */
private const val PREDICTIVE_SWITCH_MS = 105
private const val PREDICTIVE_EXIT_SCALE = 0.9f
private const val PREDICTIVE_ENTER_SCALE = 1.1f
private val PREDICTIVE_DECELERATE = CubicBezierEasing(0.1f, 0.1f, 0f, 1f)

@Immutable
class NavMotionSpecs internal constructor(private val shiftPx: Int) {
  /** Forward navigation. */
  val push: (AnimatedContentTransitionScope<Scene<Screen>>) -> ContentTransform = { sharedAxis(direction = 1) }

  /** Back navigation (button or non-gesture). */
  val pop: (AnimatedContentTransitionScope<Scene<Screen>>) -> ContentTransform = { sharedAxis(direction = -1) }

  /** Predictive back. The same for both swipe edges: nothing moves sideways. */
  val predictivePop: (AnimatedContentTransitionScope<Scene<Screen>>, Int) -> ContentTransform = { _, _ ->
    (
      scaleIn(tween(PREDICTIVE_BACK_MS, easing = PREDICTIVE_DECELERATE), initialScale = PREDICTIVE_ENTER_SCALE) +
        fadeIn(
          tween(
            durationMillis = PREDICTIVE_BACK_MS - PREDICTIVE_SWITCH_MS,
            delayMillis = PREDICTIVE_SWITCH_MS,
            easing = LinearEasing,
          ),
        )
    ).togetherWith(
      scaleOut(tween(PREDICTIVE_BACK_MS, easing = PREDICTIVE_DECELERATE), targetScale = PREDICTIVE_EXIT_SCALE) +
        fadeOut(tween(PREDICTIVE_SWITCH_MS, easing = LinearEasing)),
    )
  }

  /** [direction] is 1 going forward and -1 going back. */
  private fun sharedAxis(direction: Int): ContentTransform {
    val enter =
      slideInHorizontally(tween(SHARED_AXIS_MS, easing = EMPHASIZED)) { direction * shiftPx } +
        fadeIn(tween(SHARED_AXIS_MS - FADE_OUT_MS, delayMillis = FADE_OUT_MS, easing = LinearEasing))
    val exit =
      slideOutHorizontally(tween(SHARED_AXIS_MS, easing = EMPHASIZED)) { -direction * shiftPx } +
        fadeOut(tween(FADE_OUT_MS, easing = LinearEasing))
    return enter togetherWith exit
  }
}

/** The navigation specs, rebuilt only when the screen density changes. */
@Composable
fun rememberNavMotionSpecs(): NavMotionSpecs {
  val density = LocalDensity.current
  return remember(density) { NavMotionSpecs(shiftPx = with(density) { AXIS_SHIFT.roundToPx() }) }
}
