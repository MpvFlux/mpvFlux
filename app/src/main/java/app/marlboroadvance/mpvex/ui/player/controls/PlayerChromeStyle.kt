package app.marlboroadvance.mpvex.ui.player.controls

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconButtonShapes
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.toPath
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.marlboroadvance.mpvex.ui.theme.LocalPlayerControlShape
import app.marlboroadvance.mpvex.ui.theme.PlayerControlShape
import androidx.graphics.shapes.Morph

// ---------------------------------------------------------------------------
// Player chrome style — the single source of truth for every control drawn
// over the video (buttons, chips, timers, title pill, transport, sliders,
// and the locked-player unlock button).
//
// MPV draws to a SurfaceView, which can't be sampled for a real backdrop blur,
// so "glass" is approximated with a translucent tonal fill. There are exactly
// two weights:
//
//   Standard → fill only. Icon buttons, value chips, button groups, timers,
//              title pill. These are small and numerous; a rim on each would
//              be visual noise.
//   Strong   → denser fill + white rim light. Prev/Next, volume/brightness
//              sliders, the locked-player unlock button (ThumbZoneUnlock).
//              Fixed-shape, larger surfaces that sit alone over the video
//              and need a defined edge.
//
// Play/Pause is the one exception: it stays a solid `primary` focal.
// ---------------------------------------------------------------------------

enum class GlassWeight { Standard, Strong }

object PlayerChrome {
  const val StandardFillAlpha = 0.55f
  const val StrongFillAlpha = 0.72f

  /** M3 disabled-content alpha. */
  const val DisabledAlpha = 0.38f

  /** Black scrim behind white text over video (>= 4.5:1). */
  const val ScrimAlpha = 0.6f

  /** Faint white fill for pills sitting on the black audio-only backdrop. */
  const val SubtleOverlayAlpha = 0.12f

  /** Top and bottom edge scrims that keep chrome readable over bright video. */
  const val EdgeScrimAlpha = 0.55f

  /** Centre-out vignette behind the transport cluster. */
  const val VignetteAlpha = 0.20f

  /** Rim light alpha at the top edge of a chrome surface. */
  const val RimTopAlpha = 0.25f

  /** Rim light alpha at the bottom edge of a chrome surface. */
  const val RimBottomAlpha = 0.05f

  /** Vertical padding for small pills/chips (4dp, on the 4/8 grid). */
  val PillVerticalPadding: Dp = 4.dp

  val RimWidth: Dp = 1.dp

  /** Vertical rim light: brighter at the top edge, fading towards the bottom. */
  val RimBrush: Brush = Brush.verticalGradient(
    listOf(
      Color.White.copy(alpha = RimTopAlpha),
      Color.White.copy(alpha = RimBottomAlpha),
    ),
  )
}

/** Fill colour for a glass surface of the given [weight]. */
@Composable
@ReadOnlyComposable
fun playerGlassFill(weight: GlassWeight = GlassWeight.Standard): Color =
  MaterialTheme.colorScheme.surfaceContainerHighest.copy(
    alpha = when (weight) {
      GlassWeight.Standard -> PlayerChrome.StandardFillAlpha
      GlassWeight.Strong -> PlayerChrome.StrongFillAlpha
    },
  )

/**
 * Text and icon colour for player chrome. On the glass fill it is the theme's onSurface.
 * With "hide button background" on there is no fill, so content sits straight on the
 * (dark-scrimmed) video and must stay light in every theme; in light theme onSurface is
 * near-black and disappears.
 */
@Composable
@ReadOnlyComposable
fun playerChromeContentColor(hideBackground: Boolean): Color =
  if (hideBackground) Color.White else MaterialTheme.colorScheme.onSurface

/** Resting and pressed shapes of the player's icon buttons, from Settings > Player Layout. */
@Composable
fun playerIconButtonShapes(): IconButtonShapes {
  val controlShape = LocalPlayerControlShape.current
  return if (controlShape.iconShape == null) {
    IconButtonDefaults.shapes()
  } else {
    IconButtonDefaults.shapes(shape = controlShape.iconShape, pressedShape = controlShape.pressedShape)
  }
}

/** Shape of the Previous and Next buttons. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun playerTransportShape(): Shape {
  val controlShape = LocalPlayerControlShape.current
  return if (controlShape == PlayerControlShape.Expressive) {
    MaterialShapes.Cookie9Sided.toShape()
  } else {
    controlShape.shape
  }
}

/**
 * Shape of the Play/Pause button, animated between the paused and playing states. Expressive
 * morphs a 9-sided cookie into a 4-sided one; the other styles tighten the corners, a little
 * more while [pressed]. [size] is the button's size, so a smaller preview keeps the proportions.
 *
 * Call the returned lambda inside a `graphicsLayer` block: the animation is then read while
 * drawing, and its frames recompose nothing.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun rememberPlayerPlayShape(
  isPlaying: Boolean,
  pressed: Boolean = false,
  size: Dp = PlayButtonSize,
): () -> Shape {
  val controlShape = LocalPlayerControlShape.current
  val animationSpec = spring<Float>(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow)

  if (controlShape == PlayerControlShape.Expressive) {
    val morph = remember { Morph(MaterialShapes.Cookie9Sided, MaterialShapes.Cookie4Sided) }
    val progress = animateFloatAsState(
      targetValue = if (isPlaying) 1f else 0f,
      animationSpec = animationSpec,
      label = "play_morph",
    )
    return {
      // Read here, not inside the shape, so every animation frame builds a new shape and redraws.
      val fraction = progress.value
      GenericShape { bounds, _ ->
        // The morph is defined on a 1x1 square.
        val path = morph.toPath(progress = fraction)
        path.transform(Matrix().apply { scale(x = bounds.width, y = bounds.height) })
        addPath(path)
      }
    }
  }

  val baseCorner = if (isPlaying) controlShape.playPlayingCorner else controlShape.playPausedCorner
  val corner = animateDpAsState(
    targetValue = if (pressed) baseCorner - 5.dp else baseCorner,
    animationSpec = spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow),
    label = "play_corner",
  )
  return { RoundedCornerShape(corner.value * (size / PlayButtonSize)) }
}

/** Size of the Play/Pause button that the corner sizes are written for. */
private val PlayButtonSize = 64.dp

/**
 * Clips to [shape] and paints the player glass behind the content. With
 * [hideBackground] on (Settings → "hide button background") only the clip is applied,
 * so ripples stay shaped but nothing is drawn over the video.
 */
@Composable
fun Modifier.playerGlass(
  shape: Shape,
  hideBackground: Boolean,
  weight: GlassWeight = GlassWeight.Standard,
): Modifier {
  if (hideBackground) return this.clip(shape)
  val filled = this
    .clip(shape)
    .background(playerGlassFill(weight), shape)
  return if (weight == GlassWeight.Strong) {
    filled.border(width = PlayerChrome.RimWidth, brush = PlayerChrome.RimBrush, shape = shape)
  } else {
    filled
  }
}
