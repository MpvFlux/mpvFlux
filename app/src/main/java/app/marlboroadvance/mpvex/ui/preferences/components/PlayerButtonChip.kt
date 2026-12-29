package app.marlboroadvance.mpvex.ui.preferences.components

import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.ColumnScope
import app.marlboroadvance.mpvex.ui.theme.spacing
import app.marlboroadvance.mpvex.ui.theme.Alpha
import app.marlboroadvance.mpvex.ui.theme.ComponentSize
import app.marlboroadvance.mpvex.ui.theme.IconSize
import app.marlboroadvance.mpvex.ui.theme.Stroke
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.draw.rotate
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.preferences.PlayerButton
import app.marlboroadvance.mpvex.preferences.icon
import app.marlboroadvance.mpvex.preferences.getPlayerButtonLabel

/**
 * A simple "Quick Settings" style chip for a player button.
 * Renders text or icons based on the button type.
 */
/**
 * Tile for one player button in Settings → Player layout. Uses the same icon as the player
 * ([PlayerButton.icon]). [badgeIcon] sits on the bottom-right corner (add / remove);
 * [elevation] lifts the tile while it is dragged.
 */
@Composable
fun PlayerButtonChip(
  button: PlayerButton,
  enabled: Boolean,
  onClick: (() -> Unit)? = null,
  badgeIcon: ImageVector? = null,
  badgeColor: Color? = null,
  // Shadow while the tile is dragged. A lambda, so the animation is read while drawing.
  elevation: () -> Dp = { 0.dp },
  compact: Boolean = false,
) {
  val label = getPlayerButtonLabel(button) // Kept for accessibility
  val tileShape = MaterialTheme.shapes.large
  // Compact chips are used in the layout overview, where no badge is shown.
  val outerPadding = if (compact) 0.dp else MaterialTheme.spacing.smaller
  val minSize = if (compact) ComponentSize.containerLarge else ComponentSize.containerHero
  val horizontalPadding = if (compact) MaterialTheme.spacing.smaller else MaterialTheme.spacing.small
  val iconSize = if (compact) IconSize.small else IconSize.medium
  val textStyle = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge

  Box(
    // Room around the tile so the corner badge is never cut off.
    modifier = Modifier.padding(outerPadding),
  ) {
    // A brighter tile plus a thin outline keeps the edges visible on dark and black themes.
    val border = BorderStroke(
      Stroke.thin,
      MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (enabled) 1f else Alpha.disabledOutline),
    )
    val cardModifier = Modifier.graphicsLayer {
      shadowElevation = elevation().toPx()
      this.shape = tileShape
    }
    val container =
      if (enabled) {
        MaterialTheme.colorScheme.surfaceContainerHighest
      } else {
        MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = Alpha.disabled)
      }
    val content =
      if (enabled) {
        MaterialTheme.colorScheme.onSurface
      } else {
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = Alpha.disabled)
      }
    val colors = CardDefaults.cardColors(
      containerColor = container,
      contentColor = content,
      disabledContainerColor = container,
      disabledContentColor = content,
    )
    val face: @Composable ColumnScope.() -> Unit = {
      Box(
        modifier =
          Modifier
            .defaultMinSize(minWidth = minSize, minHeight = minSize)
            .padding(horizontal = horizontalPadding, vertical = MaterialTheme.spacing.smaller),
        contentAlignment = Alignment.Center,
      ) {
        when (button) {
          PlayerButton.VIDEO_TITLE -> {
            Text(
              text = stringResource(R.string.player_button_video_title),
              style = textStyle,
              textAlign = TextAlign.Center,
            )
          }
          PlayerButton.CURRENT_CHAPTER -> {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.Center,
            ) {
              Icon(
                imageVector = button.icon,
                contentDescription = label,
                modifier = Modifier.size(iconSize),
              )
              Text(
                text = stringResource(R.string.player_button_chapter_preview),
                style = textStyle,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(start = MaterialTheme.spacing.smaller),
              )
            }
          }
          else -> {
            // Default: Icon only
            Icon(
              imageVector = button.icon,
              contentDescription = label,
              modifier = Modifier.size(iconSize).then(
                if (button == PlayerButton.VERTICAL_FLIP) Modifier.rotate(90f) else Modifier
              ),
            )
          }
        }
      }
    }

    // Without a click action the tile is only a picture of the button: it is not a control, so a
    // screen reader reads it as part of the row around it.
    if (onClick == null) {
      Card(modifier = cardModifier, shape = tileShape, border = border, colors = colors, content = face)
    } else {
      Card(
        onClick = onClick,
        modifier = cardModifier,
        enabled = enabled,
        shape = tileShape,
        border = border,
        colors = colors,
        content = face,
      )
    }

    // Badge on the tile's bottom-right corner, with a ring in the card colour behind it.
    if (badgeIcon != null && badgeColor != null) {
      Icon(
        imageVector = badgeIcon,
        contentDescription = null, // Decorative
        tint = badgeColor,
        modifier =
          Modifier
            .align(Alignment.BottomEnd)
            .offset(x = MaterialTheme.spacing.extraSmall, y = MaterialTheme.spacing.extraSmall)
            .size(IconSize.medium)
            .background(MaterialTheme.colorScheme.surfaceContainerLow, CircleShape)
            .padding(Stroke.thin),
      )
    }
  }
}
