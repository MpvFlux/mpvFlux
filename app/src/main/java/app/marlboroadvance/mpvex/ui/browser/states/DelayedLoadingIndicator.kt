package app.marlboroadvance.mpvex.ui.browser.states

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

private const val SpinnerDelayMillis = 350L
private val SpinnerSize = 64.dp

/** Centered spinner that only appears when loading lasts long enough to matter, so quick loads don't flash. */
@Composable
fun DelayedLoadingIndicator(modifier: Modifier = Modifier) {
  var visible by remember { mutableStateOf(false) }
  LaunchedEffect(Unit) {
    delay(SpinnerDelayMillis)
    visible = true
  }

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
    if (visible) {
      LoadingIndicator(modifier = Modifier.size(SpinnerSize), color = MaterialTheme.colorScheme.primary)
    }
  }
}
