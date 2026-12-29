package app.marlboroadvance.mpvex.ui.theme

import androidx.annotation.StringRes
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.marlboroadvance.mpvex.R

/** Corner size in percent, so the squircle keeps its look on buttons and pills of any size. */
private val SquircleShape = RoundedCornerShape(percent = 30)
private val SquirclePressedShape = RoundedCornerShape(percent = 20)

/**
 * Shape style of the controls drawn over the video. Stored by name, so only append new entries.
 *
 * [iconShape] and [pressedShape] are the resting and pressed shapes of icon buttons (null = the
 * M3 default for round buttons). [shape] is for pills, groups, Previous/Next and other surfaces,
 * and [innerShape] for a pill nested inside one. The 64dp Play/Pause button animates between
 * [playPausedCorner] and [playPlayingCorner].
 *
 * [Expressive] replaces the Previous, Play/Pause and Next shapes with Material cookie shapes
 * (see rememberPlayerPlayShape and playerTransportShape), so its corner values are not used.
 */
enum class PlayerControlShape(
  @StringRes val titleRes: Int,
  val iconShape: Shape?,
  val pressedShape: Shape?,
  val shape: Shape,
  val innerShape: Shape,
  val playPausedCorner: Dp,
  val playPlayingCorner: Dp,
) {
  Standard(R.string.pref_button_shape_standard, null, null, CircleShape, CircleShape, 32.dp, 19.dp),
  Squircle(
    R.string.pref_button_shape_squircle,
    SquircleShape,
    SquirclePressedShape,
    SquircleShape,
    SquircleShape,
    22.dp,
    16.dp,
  ),
  Expressive(R.string.pref_button_shape_expressive, AppShapes.large, CircleShape, CircleShape, CircleShape, 32.dp, 19.dp),
}

/** The control shape the user picked, provided by [MpvexTheme]. */
val LocalPlayerControlShape = staticCompositionLocalOf { PlayerControlShape.Standard }
