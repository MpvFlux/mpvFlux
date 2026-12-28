@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package app.marlboroadvance.mpvex.ui.player.controls.components

import app.marlboroadvance.mpvex.ui.player.controls.rememberReduceMotion
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import app.marlboroadvance.mpvex.ui.theme.ComponentSize
import app.marlboroadvance.mpvex.ui.theme.spacing
import dev.vivvvek.seeker.Segment
import `is`.xyz.mpv.Utils
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.FilledTonalButton
import app.marlboroadvance.mpvex.ui.player.controls.glassButtonColors
import app.marlboroadvance.mpvex.ui.player.controls.playerPillShapes

@Composable
fun CurrentChapter(
  chapter: Segment,
  hideBackground: Boolean,
  modifier: Modifier = Modifier,
  height: Dp = ComponentSize.containerLarge,
  maxWidth: Dp = ComponentSize.chapterChipMaxWidth,
  onClick: () -> Unit = {},
) {
  val reduceMotion = rememberReduceMotion()

  // Same height and glass as the neighbouring player buttons.
  FilledTonalButton(
    onClick = onClick,
    modifier =
      modifier
        .height(height)
        .widthIn(max = maxWidth),
    shapes = playerPillShapes(),
    colors = glassButtonColors(hideBackground),
    elevation = null,
    contentPadding = PaddingValues(horizontal = MaterialTheme.spacing.medium),
  ) {
    AnimatedContent(
      targetState = chapter,
      transitionSpec = {
        if (targetState.start > initialState.start) {
          (slideInVertically { height -> height } + fadeIn())
            .togetherWith(slideOutVertically { height -> -height } + fadeOut())
        } else {
          (slideInVertically { height -> -height } + fadeIn())
            .togetherWith(slideOutVertically { height -> height } + fadeOut())
        }.using(
          SizeTransform(clip = false),
        )
      },
      label = "Chapter",
    ) { currentChapter ->
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall),
      ) {
        Text(
          text = Utils.prettyTime(currentChapter.start.toInt()),
                    style = MaterialTheme.typography.bodyMedium,
          maxLines = 1,
          overflow = TextOverflow.Clip,
          color = if (hideBackground) LocalContentColor.current else MaterialTheme.colorScheme.primary,
        )
        currentChapter.name.let {
          Text(
            text = Typography.bullet.toString(),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Clip,
          )
          Text(
            text = it,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = if (reduceMotion) Modifier else Modifier.basicMarquee(),
          )
        }
      }
    }
  }
}
