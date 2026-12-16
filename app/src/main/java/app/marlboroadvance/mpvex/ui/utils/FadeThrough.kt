package app.marlboroadvance.mpvex.ui.utils

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable

private const val INCOMING_SCALE = 0.92f

/** M3 fade-through for swapping one pane for another, driven by the theme's motion springs. */
@Composable
fun <S> fadeThroughTransition(): AnimatedContentTransitionScope<S>.() -> ContentTransform {
  val fadeInSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
  val scaleInSpec = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
  val fadeOutSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
  return {
    (fadeIn(fadeInSpec) + scaleIn(scaleInSpec, initialScale = INCOMING_SCALE))
      .togetherWith(fadeOut(fadeOutSpec))
  }
}
