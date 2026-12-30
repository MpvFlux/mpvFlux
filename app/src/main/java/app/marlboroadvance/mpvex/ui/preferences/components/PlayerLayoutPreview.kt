package app.marlboroadvance.mpvex.ui.preferences.components

import androidx.compose.ui.semantics.contentDescription
import app.marlboroadvance.mpvex.ui.preferences.ControlRegion
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.preferences.ControlsPosition
import app.marlboroadvance.mpvex.preferences.PlayerButton
import app.marlboroadvance.mpvex.preferences.SeekbarStyle
import app.marlboroadvance.mpvex.preferences.TimerColor
import app.marlboroadvance.mpvex.ui.player.controls.components.SeekbarStylePreview
import app.marlboroadvance.mpvex.ui.player.controls.playerTransportShape
import app.marlboroadvance.mpvex.ui.player.controls.rememberPlayerPlayShape
import app.marlboroadvance.mpvex.ui.theme.IconSize
import app.marlboroadvance.mpvex.ui.theme.LocalPlayerControlShape
import app.marlboroadvance.mpvex.ui.theme.PlayerControlShape
import androidx.compose.ui.graphics.drawscope.Stroke
import app.marlboroadvance.mpvex.ui.theme.spacing

/** Look of the player in the preview: everything but the buttons themselves. */
data class PlayerPreviewStyle(
  val seekbar: SeekbarStyle,
  val showChapters: Boolean,
  val timerColor: TimerColor,
  val controlShape: PlayerControlShape,
  val hideButtonBackground: Boolean,
  val dimming: Int,
  val controlsPosition: ControlsPosition,
  val showFileExtension: Boolean,
  val showClockBattery: Boolean,
)

/**
 * Small picture of the player with the current settings. The outlined areas are the corners whose
 * buttons can be changed; tapping one calls [onRegionClick]. The rest is only a picture.
 */
@Composable
fun PlayerLayoutPreview(
  isPortrait: Boolean,
  buttons: Map<ControlRegion, List<PlayerButton>>,
  style: PlayerPreviewStyle,
  onRegionClick: (ControlRegion) -> Unit,
  modifier: Modifier = Modifier,
) {
  val scheme = MaterialTheme.colorScheme
  // The player draws over video, so its text is white in light themes too.
  CompositionLocalProvider(LocalContentColor provides Color.White, LocalPlayerControlShape provides style.controlShape) {
    Box(
      modifier = modifier
        .fillMaxWidth()
        .height(PreviewHeight)
        .clip(MaterialTheme.shapes.largeIncreased)
        .background(Color.Black)
        .background(
          Brush.linearGradient(
            listOf(scheme.primary.copy(alpha = VideoAlpha), scheme.tertiary.copy(alpha = VideoAlpha)),
          ),
        )
        .background(Color.Black.copy(alpha = MaxDimming * style.dimming / 100f)),
    ) {
      Column(Modifier.fillMaxSize().padding(MaterialTheme.spacing.small)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
        ) {
          Icon(
            ImageVector.vectorResource(R.drawable.ic_sym_arrow_back),
            contentDescription = null,
            modifier = Modifier.size(PreviewIcon),
          )
          Text(
            text = stringResource(R.string.player_button_video_title) + if (style.showFileExtension) ".mkv" else "",
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).clearAndSetSemantics { },
          )
          if (style.showClockBattery) {
            Text(
              text = "9:41",
              style = MaterialTheme.typography.labelSmall,
              modifier = Modifier.clearAndSetSemantics { },
            )
            Icon(
              ImageVector.vectorResource(R.drawable.ic_sym_battery_full_fill),
              contentDescription = null,
              modifier = Modifier.size(PreviewIcon),
            )
          }
          if (!isPortrait) Region(ControlRegion.TOP_RIGHT, buttons, onRegionClick)
        }

        TransportButtons(style.hideButtonBackground, Modifier.align(Alignment.CenterHorizontally).weight(1f))

        val rowsAbove = !isPortrait && style.controlsPosition == ControlsPosition.Above
        if (!rowsAbove) SeekbarRow(style)
        if (isPortrait) {
          Region(ControlRegion.PORTRAIT_BOTTOM, buttons, onRegionClick, Modifier.align(Alignment.CenterHorizontally))
        } else {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Region(ControlRegion.BOTTOM_LEFT, buttons, onRegionClick)
            Spacer(Modifier.weight(1f))
            Region(ControlRegion.BOTTOM_RIGHT, buttons, onRegionClick)
          }
        }
        if (rowsAbove) SeekbarRow(style)
      }
    }
  }
}

@Composable
private fun TransportButtons(hideBackground: Boolean, modifier: Modifier = Modifier) {
  val playShape = rememberPlayerPlayShape(isPlaying = false, size = PreviewPlay)
  Row(
    modifier = modifier,
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium),
  ) {
    TransportButton(R.drawable.ic_sym_skip_previous_fill, hideBackground)
    Box(
      modifier = Modifier
        .size(PreviewPlay)
        .graphicsLayer {
          shape = playShape()
          clip = true
        }
        .background(if (hideBackground) Color.Transparent else MaterialTheme.colorScheme.primary),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        ImageVector.vectorResource(R.drawable.ic_sym_play_arrow_fill),
        contentDescription = null,
        tint = if (hideBackground) LocalContentColor.current else MaterialTheme.colorScheme.onPrimary,
        modifier = Modifier.size(IconSize.large),
      )
    }
    TransportButton(R.drawable.ic_sym_skip_next_fill, hideBackground)
  }
}

@Composable
private fun TransportButton(@DrawableRes icon: Int, hideBackground: Boolean) {
  Box(
    modifier = Modifier
      .size(PreviewTransport)
      .clip(playerTransportShape())
      .background(if (hideBackground) Color.Transparent else Color.Black.copy(alpha = 0.5f)),
    contentAlignment = Alignment.Center,
  ) {
    Icon(ImageVector.vectorResource(icon), contentDescription = null, modifier = Modifier.size(IconSize.small))
  }
}

@Composable
private fun SeekbarRow(style: PlayerPreviewStyle) {
  val timer = if (style.timerColor == TimerColor.Primary) MaterialTheme.colorScheme.primary else LocalContentColor.current
  Row(
    modifier = Modifier.clearAndSetSemantics { },
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
  ) {
    Text(text = "1:06", style = MaterialTheme.typography.labelMedium, color = timer)
    SeekbarStylePreview(style = style.seekbar, showChapters = style.showChapters, modifier = Modifier.weight(1f))
    Text(text = "24:10", style = MaterialTheme.typography.labelMedium, color = timer)
  }
}

/** One changeable corner: its buttons in a dashed outline, or a plus when it has none. */
@Composable
private fun Region(
  region: ControlRegion,
  buttons: Map<ControlRegion, List<PlayerButton>>,
  onClick: (ControlRegion) -> Unit,
  modifier: Modifier = Modifier,
) {
  val outline = MaterialTheme.colorScheme.primary
  val shown = buttons[region].orEmpty()
  // Both bottom corners share one row, so a long list is cut to fit.
  val limit = when (region) {
    ControlRegion.BOTTOM_LEFT, ControlRegion.BOTTOM_RIGHT -> {
      val other = if (region == ControlRegion.BOTTOM_LEFT) ControlRegion.BOTTOM_RIGHT else ControlRegion.BOTTOM_LEFT
      (MaxRowIcons - buttons[other].orEmpty().size).coerceAtLeast(MaxRowIcons / 2)
    }
    ControlRegion.TOP_RIGHT -> MaxTopIcons
    ControlRegion.PORTRAIT_BOTTOM -> MaxRowIcons
  }
  val name = stringResource(region.editTitle)
  Row(
    modifier = modifier
      .padding(vertical = MaterialTheme.spacing.extraSmall)
      .clip(MaterialTheme.shapes.medium)
      .clickable(role = Role.Button) { onClick(region) }
      .semantics { contentDescription = name }
      .background(Color.Black.copy(alpha = 0.3f))
      .drawBehind {
        val stroke = RegionStroke.toPx()
        drawRoundRect(
          color = outline,
          topLeft = Offset(stroke / 2, stroke / 2),
          size = Size(size.width - stroke, size.height - stroke),
          cornerRadius = CornerRadius(12.dp.toPx() - stroke / 2),
          style = Stroke(
            width = stroke,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())),
          ),
        )
      }
      .padding(horizontal = MaterialTheme.spacing.smaller, vertical = 7.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller - 1.dp),
  ) {
    if (shown.isEmpty()) {
      Icon(
        ImageVector.vectorResource(R.drawable.ic_sym_add_fill),
        contentDescription = null,
        tint = outline,
        modifier = Modifier.size(PreviewIcon),
      )
    }
    shown.take(limit).forEach { PlayerButtonIcon(it, size = PreviewIcon) }
    if (shown.size > limit) {
      Text(text = "+${shown.size - limit}", style = MaterialTheme.typography.labelSmall)
    }
  }
}

private val PreviewHeight = 212.dp
private val PreviewIcon = 16.dp
private val PreviewPlay = 44.dp
private val PreviewTransport = 32.dp
private val RegionStroke = 1.5.dp

/** Icons that fit in the bottom row of the narrowest phone, both corners together. */
private const val MaxRowIcons = 11
private const val MaxTopIcons = 6

/** Strength of the made-up video picture behind the controls. */
private const val VideoAlpha = 0.8f
private const val MaxDimming = 0.6f
