package app.marlboroadvance.mpvex.ui.browser.dialogs

import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.presentation.components.SheetBadge
import app.marlboroadvance.mpvex.presentation.components.SheetContent
import app.marlboroadvance.mpvex.presentation.components.SheetRow
import app.marlboroadvance.mpvex.presentation.components.SheetRowAction
import app.marlboroadvance.mpvex.presentation.components.SheetTitleBar
import app.marlboroadvance.mpvex.presentation.components.sheetContainerColor
import app.marlboroadvance.mpvex.ui.theme.ComponentSize

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeleteOptionsSheet(
    isOpen: Boolean,
    selectedCount: Int,
    onDismiss: () -> Unit,
    onConfirm: (deleteFiles: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Guard first so `deleteFiles` resets to false every time the sheet is reopened.
    if (!isOpen) return

    var deleteFiles by rememberSaveable { mutableStateOf(false) }
    val sheetState = rememberBottomSheetState(
      initialValue = SheetValue.Hidden,
      enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    val close = rememberSheetCloser(sheetState)

    ModalBottomSheet(
      containerColor = sheetContainerColor(),
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = { BottomSheetDefaults.DragHandle() },
        modifier = modifier,
    ) {
      SheetContent {
        SheetTitleBar(
          title = stringResource(if (deleteFiles) R.string.delete_sheet_title_files else R.string.delete_sheet_title_history),
          subtitle = pluralStringResource(R.plurals.delete_sheet_selected_count, selectedCount, selectedCount),
          leading = {
            if (deleteFiles) SheetDeleteBadge() else SheetBadge(R.drawable.ic_sym_history, size = ComponentSize.containerLarge)
          },
        )

        // Tapping anywhere on the row toggles it.
        SheetRow(
          title = stringResource(R.string.delete_sheet_also_delete_files),
          supporting = stringResource(if (deleteFiles) R.string.delete_sheet_files_deleted else R.string.delete_sheet_files_kept),
          supportingColor = if (deleteFiles) MaterialTheme.colorScheme.error else Color.Unspecified,
          leading = { Icon(ImageVector.vectorResource(R.drawable.ic_sym_delete_fill), contentDescription = null) },
          action = SheetRowAction.Toggle(checked = deleteFiles, onChange = { deleteFiles = it }),
        )

        SheetActionRow(
          confirmLabel = stringResource(if (deleteFiles) R.string.delete else R.string.remove),
          destructive = deleteFiles,
          confirmIcon = if (deleteFiles) R.drawable.ic_sym_delete_fill else null,
          onCancel = { close(onDismiss) },
          onConfirm = {
            close {
              onConfirm(deleteFiles)
              onDismiss()
            }
          },
        )
      }
    }
}
