package app.marlboroadvance.mpvex.ui.browser.cards

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.marlboroadvance.mpvex.ui.theme.spacing

/** Smallest height of a tag, and of the status text beside it; larger fonts make both taller. */
internal val MetaTagMinHeight = 20.dp
private val MetaTagShape = RoundedCornerShape(6.dp)
private val MetaTagIconSize = 12.dp
private const val TagTintAlpha = 0.12f

/**
 * Small quiet tag for a file fact such as "1080p" or "ASS". [isWarning] draws it in the error
 * colours, [isHighlighted] filled with the primary colour.
 */
@Composable
fun MetaTag(
  text: String,
  modifier: Modifier = Modifier,
  isSelected: Boolean = false,
  isWarning: Boolean = false,
  isHighlighted: Boolean = false,
  @DrawableRes icon: Int? = null,
) {
  val colors = MaterialTheme.colorScheme
  Surface(
    modifier = modifier,
    shape = MetaTagShape,
    color = when {
      isWarning -> colors.errorContainer
      isHighlighted -> colors.primary
      // Tinted from the text colour, so the tag shows on every row colour, AMOLED black included.
      isSelected -> colors.onSecondaryContainer.copy(alpha = TagTintAlpha)
      else -> colors.onSurface.copy(alpha = TagTintAlpha)
    },
    contentColor = when {
      isWarning -> colors.onErrorContainer
      isHighlighted -> colors.onPrimary
      isSelected -> colors.onSecondaryContainer
      else -> colors.onSurfaceVariant
    },
  ) {
    Row(
      modifier = Modifier
        .heightIn(min = MetaTagMinHeight)
        .padding(horizontal = TagHorizontalPadding, vertical = MaterialTheme.spacing.extraSmall / 2),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall),
    ) {
      if (icon != null) {
        Icon(ImageVector.vectorResource(icon), contentDescription = null, modifier = Modifier.size(MetaTagIconSize))
      }
      Text(text = text, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
  }
}

private val TagHorizontalPadding = 6.dp
