package app.marlboroadvance.mpvex.ui.browser.dialogs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.ui.theme.ComponentSize
import app.marlboroadvance.mpvex.ui.theme.spacing
import kotlinx.coroutines.launch

/**
 * Cancel / confirm buttons shared by the browser sheets. The confirm button uses the
 * errorContainer colors when the action is destructive (permanent delete), primary otherwise.
 */
@Composable
internal fun SheetActionRow(
  confirmLabel: String,
  onCancel: () -> Unit,
  onConfirm: () -> Unit,
  modifier: Modifier = Modifier,
  destructive: Boolean = false,
  confirmEnabled: Boolean = true,
  cancelLabel: String = stringResource(R.string.generic_cancel),
) {
  Row(
    modifier = modifier
      .fillMaxWidth()
      .padding(top = MaterialTheme.spacing.smaller),
    horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
  ) {
    OutlinedButton(
      onClick = onCancel,
      modifier = Modifier
        .weight(1f)
        .heightIn(min = ComponentSize.containerLarge),
      shapes = ButtonDefaults.shapes(),
    ) {
      Text(cancelLabel)
    }
    Button(
      onClick = onConfirm,
      enabled = confirmEnabled,
      modifier = Modifier
        .weight(1f)
        .heightIn(min = ComponentSize.containerLarge),
      colors = if (destructive) {
        ButtonDefaults.buttonColors(
          containerColor = MaterialTheme.colorScheme.errorContainer,
          contentColor = MaterialTheme.colorScheme.onErrorContainer,
        )
      } else {
        ButtonDefaults.buttonColors()
      },
      shapes = ButtonDefaults.shapes(),
    ) {
      Text(confirmLabel)
    }
  }
}

/**
 * For buttons that close a sheet: plays the exit animation, then runs the action. A later tap
 * replaces an earlier one that is still animating, so only one action runs.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun rememberSheetCloser(sheetState: SheetState): (action: () -> Unit) -> Unit {
  val scope = rememberCoroutineScope()
  return remember(sheetState, scope) {
    { action: () -> Unit ->
      scope.launch {
        sheetState.hide()
        action()
      }
      Unit
    }
  }
}
