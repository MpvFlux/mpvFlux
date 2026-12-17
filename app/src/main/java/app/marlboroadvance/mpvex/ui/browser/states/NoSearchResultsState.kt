package app.marlboroadvance.mpvex.ui.browser.states

import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.marlboroadvance.mpvex.R

/** Shown when a search matches nothing: repeats the query and offers to clear it. */
@Composable
fun NoSearchResultsState(
  query: String,
  onClearSearch: () -> Unit,
  modifier: Modifier = Modifier,
  bottomPadding: Dp = 0.dp,
) {
  EmptyState(
    icon = ImageVector.vectorResource(R.drawable.ic_sym_search_off_fill),
    title = stringResource(R.string.no_results_for_query, query),
    message = stringResource(R.string.no_results_found_message),
    modifier = modifier.fillMaxSize(),
    bottomPadding = bottomPadding,
    action = {
      FilledTonalButton(onClick = onClearSearch, shapes = ButtonDefaults.shapes()) {
        Text(stringResource(R.string.search_clear))
      }
    },
  )
}
