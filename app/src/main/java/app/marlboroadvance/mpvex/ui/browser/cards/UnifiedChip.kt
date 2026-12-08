package app.marlboroadvance.mpvex.ui.browser.cards

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.CircleShape
import app.marlboroadvance.mpvex.ui.theme.spacing

private val ChipMinHeightCompact = 24.dp
private val ChipMinHeightMedium = 24.dp
private val ChipMinHeightLarge = 32.dp
private val ChipBorderWidth = 1.dp

/** Chip sizes. At the default font size each matches the old fixed height; larger fonts make it taller. */
enum class UnifiedChipSize { Compact, Medium, Large }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun UnifiedChip(
  text: String,
  isAccent: Boolean = false,
  isPrimary: Boolean = false,
  isOutlined: Boolean = false,
  compact: Boolean = false,
  // Filled with the theme's tertiary colour (used for the subtitles chip).
  isTertiary: Boolean = false,
  bold: Boolean = false,
  // On a selected row the row's own container is tinted, so chips re-pair onto surface/primary.
  isSelected: Boolean = false,
  // Optional explicit colours; they replace the ones picked by the flags above.
  containerOverride: Color? = null,
  contentOverride: Color? = null,
  size: UnifiedChipSize = if (compact) UnifiedChipSize.Compact else UnifiedChipSize.Large,
) {
  val colors = MaterialTheme.colorScheme
  val containerColor = containerOverride ?: when {
    isOutlined -> Color.Transparent
    // Accent stays in the text only, so the row's check tile remains the strongest signal.
    isSelected -> colors.surface
    isTertiary -> colors.tertiary
    isPrimary -> colors.primaryContainer
    isAccent -> colors.secondaryContainer
    else -> colors.surfaceContainerHighest
  }
  val labelColor = contentOverride ?: when {
    isSelected && isAccent && !isOutlined -> colors.primary
    isSelected && !isOutlined -> colors.onSurface
    isTertiary && !isOutlined -> colors.onTertiary
    isPrimary -> colors.onPrimaryContainer
    isAccent -> colors.onSecondaryContainer
    else -> colors.onSurfaceVariant
  }
  val border = if (isOutlined) {
    BorderStroke(ChipBorderWidth, colors.outlineVariant)
  } else null

  // A minimum height (instead of fixed vertical padding) keeps today's look at 1x font
  // and lets the chip grow with the text when the user picks a bigger font.
  val spacing = MaterialTheme.spacing
  val horizontalPadding = when (size) {
    UnifiedChipSize.Compact -> spacing.smaller
    UnifiedChipSize.Medium -> spacing.smaller
    UnifiedChipSize.Large -> spacing.small
  }
  val minHeight = when (size) {
    UnifiedChipSize.Compact -> ChipMinHeightCompact
    UnifiedChipSize.Medium -> ChipMinHeightMedium
    UnifiedChipSize.Large -> ChipMinHeightLarge
  }
  val textStyle = when (size) {
    UnifiedChipSize.Compact -> if (bold) MaterialTheme.typography.labelSmallEmphasized else MaterialTheme.typography.labelSmall
    UnifiedChipSize.Medium -> if (bold) MaterialTheme.typography.labelMediumEmphasized else MaterialTheme.typography.labelMedium
    UnifiedChipSize.Large -> if (bold) MaterialTheme.typography.labelLargeEmphasized else MaterialTheme.typography.labelLarge
  }

  Surface(
    color = containerColor,
    contentColor = labelColor,
    shape = CircleShape,
    border = border,
  ) {
    Box(
      modifier = Modifier
        .heightIn(min = minHeight)
        .padding(horizontal = horizontalPadding, vertical = spacing.extraSmall),
      contentAlignment = Alignment.Center,
    ) {
      Text(
        text = text,
        style = textStyle,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}
