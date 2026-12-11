package app.marlboroadvance.mpvex.ui.browser.states

import app.marlboroadvance.mpvex.ui.theme.spacing
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.marlboroadvance.mpvex.R

@Composable
fun LoadingState(
  title: String = stringResource(R.string.scanning_for_videos),
  message: String = stringResource(R.string.loading_search_device),
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier
      .fillMaxSize()
      .padding(horizontal = MaterialTheme.spacing.extraLarge),
    verticalArrangement = Arrangement.Center,
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    LoadingIndicator(
      modifier = Modifier.size(96.dp),
      color = MaterialTheme.colorScheme.primary,
    )

    Spacer(modifier = Modifier.height(MaterialTheme.spacing.larger))

    // Title and message are announced as one element by TalkBack.
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      modifier = Modifier.semantics(mergeDescendants = true) {},
    ) {
      Text(
        text = title,
        style = MaterialTheme.typography.headlineSmallEmphasized,
        textAlign = TextAlign.Center,
        color = MaterialTheme.colorScheme.onSurface,
      )

      Spacer(modifier = Modifier.height(MaterialTheme.spacing.small))

      Text(
        text = message,
        style = MaterialTheme.typography.bodyLarge,
        textAlign = TextAlign.Center,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}
