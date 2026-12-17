package app.marlboroadvance.mpvex.ui.browser.states

import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.marlboroadvance.mpvex.R

/** Shared load-failure state: [EmptyState] layout on an error container, with a retry button. */
@Composable
fun ErrorState(
  title: String,
  message: String,
  onRetry: () -> Unit,
  modifier: Modifier = Modifier.fillMaxSize(),
  bottomPadding: Dp = 0.dp,
) {
  EmptyState(
    icon = ImageVector.vectorResource(R.drawable.ic_sym_error_fill),
    title = title,
    message = message,
    modifier = modifier,
    bottomPadding = bottomPadding,
    iconContainerColor = MaterialTheme.colorScheme.errorContainer,
    iconContentColor = MaterialTheme.colorScheme.onErrorContainer,
    action = {
      FilledTonalButton(onClick = onRetry, shapes = ButtonDefaults.shapes()) {
        Text(stringResource(R.string.action_retry))
      }
    },
  )
}
