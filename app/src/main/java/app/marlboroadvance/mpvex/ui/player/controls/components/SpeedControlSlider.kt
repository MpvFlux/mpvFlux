@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package app.marlboroadvance.mpvex.ui.player.controls.components

import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.res.stringResource
import app.marlboroadvance.mpvex.R
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import app.marlboroadvance.mpvex.ui.player.controls.PlayerChrome
import app.marlboroadvance.mpvex.ui.theme.spacing
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.delay

// Speed presets from 0.25x to 4x — constant, never changes at runtime
private val speedControlPresets: ImmutableList<Float> =
  persistentListOf(0.25f, 0.5f, 1.0f, 1.5f, 2.0f, 2.5f, 3.0f, 4.0f)

// Preset labels never change, so format them once instead of on every recomposition
private val speedControlLabels: ImmutableList<String> =
  speedControlPresets.map { "${it.format()}x" }.toImmutableList()

/**
 * A compact speed control display that shows available speed options (0.25x to 4x)
 * with an indicator showing the current speed. Styled to match the zoom overlay.
 *
 * @param currentSpeed The current playback speed (0.25f to 4.0f)
 * @param modifier Optional modifier for the container
 */
@Composable
fun SpeedControlSlider(
  currentSpeed: Float,
  modifier: Modifier = Modifier,
) {
  val speedPresets = speedControlPresets

  // Linear search only re-runs when currentSpeed changes, not on every recomposition
  // -1 when the speed is between presets (no label highlighted)
  val matchedIndex = remember(currentSpeed) {
    speedPresets.indexOfFirst { kotlin.math.abs(it - currentSpeed) < 0.05f }
  }
  // Position of the current speed in preset steps; fractional between two presets.
  val progress = remember(currentSpeed) {
    val speed = currentSpeed.coerceIn(speedPresets.first(), speedPresets.last())
    val upper = speedPresets.indexOfFirst { it >= speed }
    if (upper <= 0) {
      0f
    } else {
      val lower = speedPresets[upper - 1]
      upper - 1 + (speed - lower) / (speedPresets[upper] - lower)
    }
  }

  val primaryColor = MaterialTheme.colorScheme.primary
  val dimColor = MaterialTheme.colorScheme.onSurfaceVariant
  val trackColor = MaterialTheme.colorScheme.outlineVariant
  // Use a Surface with less rounded corners instead of CircleShape
  Surface(
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = PlayerChrome.StandardFillAlpha),
    contentColor = MaterialTheme.colorScheme.onSurface,
    tonalElevation = 0.dp,
    shadowElevation = 0.dp,
    border = BorderStroke(
      PlayerChrome.RimWidth,
      MaterialTheme.colorScheme.outlineVariant,
    ),
    modifier = modifier.animateContentSize(),
  ) {
    Box(
      modifier = Modifier.padding(
        vertical = MaterialTheme.spacing.small,
        horizontal = MaterialTheme.spacing.medium,
      ),
      contentAlignment = Alignment.Center,
    ) {
      Column(
        // As wide as the labels need at large font sizes; the track below follows that width.
        modifier = Modifier.widthIn(min = 280.dp).width(IntrinsicSize.Max),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
      ) {
            // Speed labels - compact version
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              speedPresets.forEachIndexed { index, speed ->
                key(speed) {
                  val isCurrentSpeed = index == matchedIndex
                  Text(
                    text = speedControlLabels[index],
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = MaterialTheme.spacing.extraSmall / 2),
                    style = if (isCurrentSpeed) MaterialTheme.typography.labelMediumEmphasized else MaterialTheme.typography.labelSmall,
                    color = if (isCurrentSpeed) primaryColor else dimColor,
                  )
                }
              }
            }
            
            // Compact slider track
            Canvas(
              modifier = Modifier
                .fillMaxWidth()
                .height(3.dp),
            ) {
              val trackWidth = size.width
              val trackHeight = 3.dp.toPx()
              val centerY = size.height / 2
              val segmentWidth = trackWidth / (speedPresets.size - 1)
              
              // Background track
              drawLine(
                color = trackColor,
                start = Offset(0f, centerY),
                end = Offset(trackWidth, centerY),
                strokeWidth = trackHeight,
                cap = StrokeCap.Round,
              )
              
              // Progress track (filled portion up to current speed)
              val progressX = progress * segmentWidth
              drawLine(
                color = primaryColor,
                start = Offset(0f, centerY),
                end = Offset(progressX, centerY),
                strokeWidth = trackHeight,
                cap = StrokeCap.Round,
              )
              
              // Draw tick marks for each speed preset
              speedPresets.forEachIndexed { index, _ ->
                val tickX = index * segmentWidth
                drawCircle(
                  color = if (index <= progress + 0.01f) primaryColor else dimColor,
                  radius = 2.5.dp.toPx(),
                  center = Offset(tickX, centerY),
                )
              }
            }
        
        // Current speed display
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Center,
        ) {
          Icon(
            imageVector = ImageVector.vectorResource(R.drawable.ic_sym_fast_forward_fill),
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
          Text(
            text = stringResource(R.string.speed_playing, currentSpeed.format()),
            style = MaterialTheme.typography.bodyLargeEmphasized,
            modifier = Modifier.padding(start = MaterialTheme.spacing.extraSmall),
          )
        }
      }
    }
  }
}

/**
 * A compact speed indicator that shows just the icon and speed value.
 * Used when dynamic speed overlay is collapsed or disabled.
 *
 * @param currentSpeed The current playback speed
 * @param modifier Optional modifier for the container
 */
@Composable
fun CompactSpeedIndicator(
  currentSpeed: Float,
  modifier: Modifier = Modifier,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.Center,
    modifier = modifier
      .background(
        color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = PlayerChrome.StandardFillAlpha),
        shape = CircleShape
      )
      .border(
        BorderStroke(PlayerChrome.RimWidth, MaterialTheme.colorScheme.outlineVariant),
        shape = CircleShape
      )
      .padding(horizontal = MaterialTheme.spacing.medium, vertical = MaterialTheme.spacing.small)
  ) {
    Icon(
      imageVector = ImageVector.vectorResource(R.drawable.ic_sym_fast_forward_fill),
      contentDescription = null,
      modifier = Modifier.size(16.dp),
      tint = MaterialTheme.colorScheme.onSurface 
    )
    Text(
      text = "${currentSpeed.format()}x",
      style = MaterialTheme.typography.bodyLargeEmphasized,
      modifier = Modifier.padding(start = MaterialTheme.spacing.extraSmall),
      color = MaterialTheme.colorScheme.onSurface // Explicitly set color
    )
  }
}

/**
 * Format float speed value to display with minimal decimal places
 */
private fun Float.format(): String {
  return when {
    this % 1.0f == 0.0f -> this.toInt().toString()
    else -> String.format("%.2f", this).trimEnd('0').trimEnd('.')
  }
}
