package app.marlboroadvance.mpvex.ui.browser.dialogs

import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.graphics.vector.ImageVector
import app.marlboroadvance.mpvex.presentation.components.sheetContainerColor
import app.marlboroadvance.mpvex.ui.theme.spacing
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.marlboroadvance.mpvex.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeleteConfirmationSheet(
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
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = MaterialTheme.spacing.large)
                .padding(bottom = MaterialTheme.spacing.larger),
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium),
        ) {
            // Header Section
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(if (deleteFiles) R.string.delete_sheet_title_files else R.string.delete_sheet_title_history),
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        text = pluralStringResource(R.plurals.delete_sheet_selected_count, selectedCount, selectedCount),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Warning: permanent file deletion gets an errorContainer card; history removal stays calm.
            if (deleteFiles) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    ),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(MaterialTheme.spacing.medium),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
                    ) {
                        Icon(
                            imageVector = ImageVector.vectorResource(R.drawable.ic_sym_warning_fill),
                            contentDescription = null,
                        )
                        Text(
                            text = stringResource(R.string.delete_sheet_warning_files),
                            style = MaterialTheme.typography.bodyLargeEmphasized,
                        )
                    }
                }
            } else {
                Text(
                    text = stringResource(R.string.delete_sheet_warning_history),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // Checkbox Row: the whole row toggles, not just the box.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .toggleable(value = deleteFiles, role = Role.Checkbox, onValueChange = { deleteFiles = it })
                    .padding(vertical = MaterialTheme.spacing.small),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(
                    checked = deleteFiles,
                    onCheckedChange = null,
                )
                Text(
                    text = stringResource(R.string.delete_sheet_also_delete_files),
                    modifier = Modifier.padding(start = MaterialTheme.spacing.small),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }

            SheetActionRow(
                confirmLabel = stringResource(if (deleteFiles) R.string.delete else R.string.remove),
                destructive = deleteFiles,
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
