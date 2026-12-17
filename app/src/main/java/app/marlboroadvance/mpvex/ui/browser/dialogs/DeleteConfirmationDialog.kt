package app.marlboroadvance.mpvex.ui.browser.dialogs

import androidx.compose.material3.Surface
import app.marlboroadvance.mpvex.presentation.components.sheetContainerColor
import app.marlboroadvance.mpvex.ui.theme.ComponentSize
import app.marlboroadvance.mpvex.ui.theme.spacing
import androidx.annotation.PluralsRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.marlboroadvance.mpvex.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeleteConfirmationDialog(
  isOpen: Boolean,
  onDismiss: () -> Unit,
  onConfirm: () -> Unit,
  @PluralsRes titleRes: Int,
  itemCount: Int,
  itemNames: List<String> = emptyList(),
) {
  if (!isOpen) return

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
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = MaterialTheme.spacing.large)
        .padding(bottom = MaterialTheme.spacing.larger),
      verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium),
    ) {
      // Title. The confirm action now lives in a labelled button row at the bottom
      // (a corner icon read as "close" and made permanent delete easy to mis-tap).
      Text(
        text = pluralStringResource(titleRes, itemCount, itemCount),
        style = MaterialTheme.typography.titleLarge,
      )

      // Warning Card
      Card(
        colors =
          CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
          ),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text = pluralStringResource(R.plurals.delete_dialog_warning, itemCount),
          style = MaterialTheme.typography.bodyLargeEmphasized,
          color = MaterialTheme.colorScheme.onErrorContainer,
          modifier = Modifier.padding(MaterialTheme.spacing.medium),
        )
      }

      // Item List (if any)
      if (itemNames.isNotEmpty()) {
        // A surface, not a card: the list scrolls inside it.
        Surface(
          color = MaterialTheme.colorScheme.surfaceContainerHighest,
          contentColor = MaterialTheme.colorScheme.onSurface,
          shape = MaterialTheme.shapes.large,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(MaterialTheme.spacing.medium),
          ) {
            val scrollState = rememberScrollState()

            Column(
              modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = ComponentSize.previewHeight)
                .verticalScroll(scrollState),
              verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
            ) {
              itemNames.forEachIndexed { index, name ->
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.Start,
                ) {
                  Text(
                    text = "${index + 1}. ",
                    style = MaterialTheme.typography.bodyLarge,
                  )
                  Text(
                    text = name,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f),
                  )
                }
              }
            }
          }
        }
      }

      SheetActionRow(
        confirmLabel = stringResource(R.string.delete),
        destructive = true,
        onCancel = { close(onDismiss) },
        onConfirm = {
          close {
            onConfirm()
            onDismiss()
          }
        },
      )
    }
  }
}
