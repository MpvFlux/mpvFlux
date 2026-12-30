package app.marlboroadvance.mpvex.ui.browser.dialogs

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.presentation.components.SheetButtonPair
import app.marlboroadvance.mpvex.presentation.components.SheetPrimaryButton
import app.marlboroadvance.mpvex.presentation.components.SheetSecondaryButton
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
  @DrawableRes confirmIcon: Int? = null,
) {
  SheetButtonPair(
    modifier = modifier.padding(top = MaterialTheme.spacing.medium),
    start = { SheetSecondaryButton(text = cancelLabel, onClick = onCancel, modifier = it) },
    end = {
      SheetPrimaryButton(
        text = confirmLabel,
        onClick = onConfirm,
        modifier = it,
        enabled = confirmEnabled,
        destructive = destructive,
        icon = confirmIcon,
      )
    },
  )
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
    }
  }
}
