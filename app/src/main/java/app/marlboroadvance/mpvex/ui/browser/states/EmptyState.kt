package app.marlboroadvance.mpvex.ui.browser.states

import app.marlboroadvance.mpvex.ui.theme.spacing
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Shared empty state.
 *
 * The content is vertically scrollable (and centered when it is shorter than the screen) so
 * overscroll reaches a parent pull-to-refresh. [bottomPadding] shifts the visual center up by
 * half of that amount, e.g. to clear a bottom navigation bar that overlays the content.
 */
@Composable
fun EmptyState(
  icon: ImageVector,
  title: String,
  message: String,
  modifier: Modifier = Modifier,
  bottomPadding: Dp = 0.dp,
  action: (@Composable () -> Unit)? = null,
  iconContainerColor: Color = MaterialTheme.colorScheme.primaryContainer,
  iconContentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
) {
  BoxWithConstraints(modifier = modifier.fillMaxSize()) {
    val minContentHeight = maxHeight

    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .heightIn(min = minContentHeight)
        .padding(horizontal = MaterialTheme.spacing.larger)
        .padding(bottom = bottomPadding),
      verticalArrangement = Arrangement.Center,
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      // Keeps text lines readable on tablets and in landscape.
      Column(
        modifier = Modifier.widthIn(max = 400.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Surface(
          modifier = Modifier.size(96.dp),
          shape = CircleShape,
          color = iconContainerColor,
          contentColor = iconContentColor,
        ) {
          Icon(
            imageVector = icon,
            contentDescription = null, // Decorative; the title below is read instead.
            modifier = Modifier.padding(MaterialTheme.spacing.large),
          )
        }

        Spacer(modifier = Modifier.height(MaterialTheme.spacing.large))

        // Title and message are announced as one element by TalkBack.
        Column(
          modifier = Modifier.semantics(mergeDescendants = true) {},
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Text(
            text = title,
            style = MaterialTheme.typography.headlineSmallEmphasized,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurface,
          )

          Spacer(modifier = Modifier.height(MaterialTheme.spacing.smaller))

          Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        if (action != null) {
          Spacer(modifier = Modifier.height(MaterialTheme.spacing.large))
          action()
        }
      }
    }
  }
}
