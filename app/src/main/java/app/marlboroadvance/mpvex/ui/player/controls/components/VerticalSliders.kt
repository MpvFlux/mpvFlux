@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package app.marlboroadvance.mpvex.ui.player.controls.components

import androidx.compose.ui.graphics.vector.rememberVectorPainter
import app.marlboroadvance.mpvex.ui.player.controls.rememberReduceMotion
import app.marlboroadvance.mpvex.ui.theme.spacing
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import app.marlboroadvance.mpvex.R
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.animation.core.Animatable
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.VerticalSlider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import kotlin.math.roundToInt
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics

fun percentage(
  value: Float,
  range: ClosedFloatingPointRange<Float>,
): Float = ((value - range.start) / (range.endInclusive - range.start)).coerceIn(0f, 1f)

fun percentage(
  value: Int,
  range: ClosedRange<Int>,
): Float = ((value - range.start - 0f) / (range.endInclusive - range.start)).coerceIn(0f, 1f)

// ---------------------------------------------------------------------------
// M3 Expressive floating tonal capsule, shared by the volume and brightness
// gesture sliders:
//
//   [ value pill ]   <- current value, stable above the capsule, never under the fill
//   (  capsule    )  <- M3 VerticalSlider without a thumb: the track fills the capsule and
//   (   fill      )     grows up from the bottom, volume boost overlays in the error red
//   (   icon      )  <- 24dp Material Symbols icon pinned near the capsule's bottom
//
// The bars only show the level while the finger swipes over the video, so the slider is
// disabled for touch and has no thumb.
//
// The capsule is a solid tonal surface (no glass, borders, gradients or shadows) so
// it stays readable over bright and dark video in both themes. The value itself
// updates instantly; only the fill glides.
// ---------------------------------------------------------------------------

private val SliderCapsuleWidth = 48.dp
private val SliderCapsuleHeight = 200.dp
private val SliderInnerPadding = 4.dp
private val SliderTrackWidth = SliderCapsuleWidth - SliderInnerPadding * 2
private val SliderIconSize = 24.dp
private val SliderIconBottomPadding = 12.dp
private val SliderBorderWidth = 1.dp
private val SliderCrossStroke = 2.dp

/**
 * Height of the icon's vertical centre above the bottom of the inner track:
 * icon bottom padding + half icon - inner padding. Once the fill passes it the icon is
 * mostly over the fill, so its tint flips to match the fill.
 */
private val SliderIconCentreInTrack = 20.dp

/** What the slider icon currently sits on. */
private enum class IconBackdrop { Track, Fill, Overflow }

/** Value text of the pill. Reads its animated [color] itself, so the fade only recomposes this. */
@Composable
private fun SliderPillText(text: String, color: () -> Color) {
  Text(
    text = text,
    style = MaterialTheme.typography.labelLargeEmphasized.copy(
      fontFeatureSettings = "tnum",
    ),
    color = color(),
    textAlign = TextAlign.Center,
    maxLines = 1,
  )
}

@Composable
fun PlayerLevelBar(
  value: Float,
  range: ClosedFloatingPointRange<Float>,
  modifier: Modifier = Modifier,
  icon: ImageVector? = null,
  label: String? = null,
  overflowValue: Float? = null,
  overflowRange: ClosedFloatingPointRange<Float>? = null,
  isBoost: Boolean = false,
  isZero: Boolean = false,
  contentDescription: String? = null,
) {
  val coercedValue = value.coerceIn(range)
  val currentPercentage = percentage(coercedValue, range)
  val capsuleColor = MaterialTheme.colorScheme.surfaceContainerHigh
  val borderColor = MaterialTheme.colorScheme.outlineVariant

  val motionScheme = MaterialTheme.motionScheme

  // The value pill carries the boost signal: red warning container while boosted.
  val pillColor by animateColorAsState(
    targetValue = if (isBoost) MaterialTheme.colorScheme.errorContainer else capsuleColor,
    animationSpec = motionScheme.fastEffectsSpec(),
    label = "vsliderpillcolor",
  )
  val pillTextColor by animateColorAsState(
    targetValue = if (isBoost) {
      MaterialTheme.colorScheme.onErrorContainer
    } else {
      MaterialTheme.colorScheme.onSurface
    },
    animationSpec = motionScheme.fastEffectsSpec(),
    label = "vsliderpilltext",
  )

  // One-shot scale pulse when boost starts; skipped when motion is reduced.
  val reduceMotion = rememberReduceMotion()
  val pillScale = remember { Animatable(1f) }
  LaunchedEffect(isBoost) {
    if (isBoost && !reduceMotion) {
      pillScale.animateTo(1.08f, spring(stiffness = Spring.StiffnessMedium))
      pillScale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
    }
  }

  var trackHeightPx by remember { mutableIntStateOf(0) }

  // Fill height glides; the gesture's value (and the label) update immediately. Both fractions
  // are read while drawing, so the glide doesn't recompose the slider.
  val fillFraction = animateFloatAsState(
    targetValue = currentPercentage,
    animationSpec = motionScheme.fastEffectsSpec(),
    label = "vsliderheight",
  )

  val sliderState = remember { SliderState(value = currentPercentage) }
  LaunchedEffect(sliderState) {
    snapshotFlow { fillFraction.value.coerceIn(0f, 1f) }.collect { sliderState.value = it }
  }

  val overflowPercentage = if (overflowRange != null && overflowValue != null) {
    percentage(overflowValue, overflowRange)
  } else {
    0f
  }
  val overflowFraction = animateFloatAsState(
    targetValue = overflowPercentage,
    animationSpec = motionScheme.fastEffectsSpec(),
    label = "vslideroverflowheight",
  )

  Column(
    modifier = modifier.semantics(mergeDescendants = true) {
      progressBarRangeInfo = ProgressBarRangeInfo(coercedValue, range)
      if (contentDescription != null) this.contentDescription = contentDescription
      if (label != null) stateDescription = label
    },
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    // Value indicator: a small tonal pill at a stable position above the capsule, so
    // it never collides with the moving fill and stays readable over the video.
    if (label != null) {
      Box(
        modifier = Modifier
          .padding(bottom = MaterialTheme.spacing.smaller)
          .graphicsLayer {
            scaleX = pillScale.value
            scaleY = pillScale.value
          }
          .clip(CircleShape)
          .drawBehind { drawRect(pillColor) }
          .border(SliderBorderWidth, borderColor, CircleShape)
          .padding(horizontal = MaterialTheme.spacing.small, vertical = MaterialTheme.spacing.extraSmall),
        contentAlignment = Alignment.Center,
      ) {
        SliderPillText(text = label, color = { pillTextColor })
      }
    }

    // weight(fill = false) lets the capsule shrink on short screens so it is never clipped.
    Box(
      modifier = Modifier
        .weight(1f, fill = false)
        .width(SliderCapsuleWidth)
        .height(SliderCapsuleHeight)
        // The column above already announces the level.
        .clearAndSetSemantics {}
        .clip(CircleShape)
        .background(capsuleColor)
        .border(SliderBorderWidth, borderColor, CircleShape),
      contentAlignment = Alignment.BottomCenter,
    ) {
      val overflowColor = MaterialTheme.colorScheme.error
      val showOverflow = overflowRange != null && overflowValue != null
      VerticalSlider(
        state = sliderState,
        onValueChange = {},
        modifier = Modifier.fillMaxSize(),
        enabled = false,
        topToBottom = false,
        thumb = {},
        track = { state ->
          // Inset so the fill reads as floating inside the capsule. The clip gives the round
          // ends, so the fill keeps a straight top edge at every level.
          SliderDefaults.Track(
            sliderState = state,
            trackCornerSize = 0.dp,
            modifier = Modifier
              .padding(vertical = SliderInnerPadding)
              .width(SliderTrackWidth)
              .clip(CircleShape)
              .onSizeChanged { trackHeightPx = it.height }
              .drawWithContent {
                drawContent()
                // Volume boost above 100%: a red warning band capping the top of the fill, so the
                // boosted amount reads as extra capacity beyond it rather than a recolored base.
                if (showOverflow) {
                  val fillHeight = size.height * state.value
                  drawRect(
                    color = overflowColor,
                    topLeft = Offset(0f, size.height - fillHeight),
                    size = Size(size.width, fillHeight * overflowFraction.value.coerceIn(0f, 1f)),
                  )
                }
              },
            colors = SliderDefaults.colors(
              activeTrackColor = MaterialTheme.colorScheme.primary,
              // Keeps the unfilled part distinct from the fill and the capsule edge.
              inactiveTrackColor = MaterialTheme.colorScheme.secondaryContainer,
            ),
            drawStopIndicator = null,
            thumbTrackGapSize = 0.dp,
            trackInsideCornerSize = 0.dp,
          )
        },
      )

      if (icon != null) {
        // The icon sits near the capsule's bottom; its tint follows whatever is behind
        // it (track or primary fill) so it stays readable at any level.
        // The capsule can shrink on short screens, so the icon's position in the track is
        // derived from the measured height.
        val density = LocalDensity.current
        val iconCentre = with(density) { SliderIconCentreInTrack.toPx() }
        // Used until the track is measured, so the first frame already has the right colour.
        val fullTrackHeight = with(density) { (SliderCapsuleHeight - SliderInnerPadding * 2).toPx() }
        // Derived, so composition only runs when the icon's backdrop changes, not on every frame.
        val iconBackdrop by remember(iconCentre, fullTrackHeight, isBoost) {
          derivedStateOf {
            val coveredThreshold = iconCentre / (if (trackHeightPx > 0) trackHeightPx.toFloat() else fullTrackHeight)
            when {
              fillFraction.value <= coveredThreshold -> IconBackdrop.Track
              isBoost && overflowFraction.value > 1f - coveredThreshold -> IconBackdrop.Overflow
              else -> IconBackdrop.Fill
            }
          }
        }
        val iconTint = animateColorAsState(
          targetValue = when (iconBackdrop) {
            IconBackdrop.Track -> MaterialTheme.colorScheme.onSecondaryContainer
            IconBackdrop.Overflow -> MaterialTheme.colorScheme.onError
            IconBackdrop.Fill -> MaterialTheme.colorScheme.onPrimary
          },
          animationSpec = motionScheme.fastEffectsSpec(),
          label = "vslidericontint",
        )
        val crossColor = MaterialTheme.colorScheme.error
        val iconFadeSpec = motionScheme.fastEffectsSpec<Float>()
        AnimatedContent(
          targetState = icon,
          transitionSpec = { fadeIn(iconFadeSpec) togetherWith fadeOut(iconFadeSpec) },
          label = "iconanim",
        ) { currentIcon ->
          Icon(
            painter = rememberVectorPainter(currentIcon),
            contentDescription = null,
            // Read while drawing, so the colour change doesn't recompose the icon.
            tint = { iconTint.value },
            modifier = Modifier
              .padding(bottom = SliderIconBottomPadding)
              .size(SliderIconSize)
              .drawWithContent {
                drawContent()
                if (isZero) {
                  drawLine(
                    color = crossColor,
                    start = Offset(size.width * 0.05f, size.height * 0.05f),
                    end = Offset(size.width * 0.95f, size.height * 0.95f),
                    strokeWidth = SliderCrossStroke.toPx(),
                    cap = StrokeCap.Round,
                  )
                }
              },
          )
        }
      }
    }
  }
}

@Composable
fun PlayerLevelBar(
  value: Int,
  range: ClosedRange<Int>,
  modifier: Modifier = Modifier,
  icon: ImageVector? = null,
  label: String? = null,
  overflowValue: Int? = null,
  overflowRange: ClosedRange<Int>? = null,
  isBoost: Boolean = false,
  isZero: Boolean = false,
) {
  PlayerLevelBar(
    value = value.toFloat(),
    range = range.start.toFloat()..range.endInclusive.toFloat(),
    modifier = modifier,
    icon = icon,
    label = label,
    overflowValue = overflowValue?.toFloat(),
    overflowRange = overflowRange?.let { it.start.toFloat()..it.endInclusive.toFloat() },
    isBoost = isBoost,
    isZero = isZero,
  )
}

@Composable
fun BrightnessSlider(
  brightness: Float,
  range: ClosedFloatingPointRange<Float>,
  modifier: Modifier = Modifier,
) {
  val coercedBrightness = brightness.coerceIn(range)
  val percentage = percentage(coercedBrightness, range)

  PlayerLevelBar(
    value = coercedBrightness,
    range = range,
    modifier = modifier,
    contentDescription = stringResource(R.string.cd_brightness_level),
    label = "${(percentage * 100).toInt()}%",
    icon = when (percentage) {
      in 0f..0.3f -> ImageVector.vectorResource(R.drawable.ic_sym_brightness_low_fill)
      in 0.3f..0.6f -> ImageVector.vectorResource(R.drawable.ic_sym_brightness_medium_fill)
      in 0.6f..1f -> ImageVector.vectorResource(R.drawable.ic_sym_brightness_high_fill)
      else -> ImageVector.vectorResource(R.drawable.ic_sym_brightness_medium_fill)
    },
    isZero = percentage == 0f,
  )
}

@Composable
fun VolumeSlider(
  volume: Int,
  mpvVolume: Int,
  range: ClosedRange<Int>,
  boostRange: ClosedRange<Int>?,
  modifier: Modifier = Modifier,
  displayAsPercentage: Boolean = false,
) {
  val percentageValue = (percentage(volume, range) * 100).roundToInt()
  val boostVolume = (mpvVolume - 100).coerceAtLeast(0)
  // The gesture drives the device volume, so "zero" follows it rather than mpv's own
  // volume (which normally stays at 100 while the device volume is swiped down).
  val isDeviceMuted = volume <= range.start

  val label = getVolumeSliderText(volume, mpvVolume, boostVolume, percentageValue, displayAsPercentage)

  PlayerLevelBar(
    value = if (displayAsPercentage) percentageValue.toFloat() else volume.toFloat(),
    range = if (displayAsPercentage) 0f..100f else range.start.toFloat()..range.endInclusive.toFloat(),
    modifier = modifier,
    contentDescription = stringResource(R.string.cd_volume_level),
    label = label,
    icon = when {
      // Plain speaker (no built-in slash) so only the red cross line marks zero.
      isDeviceMuted -> ImageVector.vectorResource(R.drawable.ic_sym_volume_mute_fill)
      mpvVolume == 0 -> ImageVector.vectorResource(R.drawable.ic_sym_volume_off_fill)
      // Tiers follow the device volume level, i.e. what the slider fill shows.
      percentageValue <= 30 -> ImageVector.vectorResource(R.drawable.ic_sym_volume_mute_fill)
      percentageValue <= 60 -> ImageVector.vectorResource(R.drawable.ic_sym_volume_down_fill)
      else -> ImageVector.vectorResource(R.drawable.ic_sym_volume_up_fill)
    },
    overflowValue = if (mpvVolume > 100) boostVolume.toFloat() else null,
    overflowRange = boostRange?.let { it.start.toFloat()..it.endInclusive.toFloat() },
    isBoost = mpvVolume > 100,
    isZero = isDeviceMuted,
  )
}

val getVolumeSliderText: @Composable (Int, Int, Int, Int, Boolean) -> String =
  { volume, mpvVolume, boostVolume, percentage, displayAsPercentage ->
    when {
      mpvVolume > 100 -> {
        if (displayAsPercentage) "${percentage + boostVolume}%" else "$volume +$boostVolume"
      }
      else -> {
        if (displayAsPercentage) "$percentage%" else "$volume"
      }
    }
  }
