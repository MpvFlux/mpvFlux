package app.marlboroadvance.mpvex.ui.browser.dialogs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.window.DialogProperties
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.presentation.components.SheetBadge
import app.marlboroadvance.mpvex.presentation.components.SheetCard
import app.marlboroadvance.mpvex.presentation.components.SheetContent
import app.marlboroadvance.mpvex.presentation.components.SheetPrimaryBadge
import app.marlboroadvance.mpvex.presentation.components.SheetPrimaryButton
import app.marlboroadvance.mpvex.presentation.components.SheetProgressCard
import app.marlboroadvance.mpvex.presentation.components.SheetSecondaryButton
import app.marlboroadvance.mpvex.presentation.components.SheetTitleBar
import app.marlboroadvance.mpvex.presentation.components.sheetContainerColor
import app.marlboroadvance.mpvex.ui.theme.ComponentSize
import app.marlboroadvance.mpvex.ui.theme.spacing
import app.marlboroadvance.mpvex.utils.media.CopyPasteOps

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FileOperationProgressDialog(
  isOpen: Boolean,
  operationType: CopyPasteOps.OperationType,
  progress: CopyPasteOps.FileOperationProgress,
  onCancel: () -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  if (!isOpen) return

  val isOperationComplete = progress.isComplete || progress.isCancelled || progress.error != null

  val latestComplete by rememberUpdatedState(isOperationComplete)
  val sheetState = rememberBottomSheetState(
    initialValue = SheetValue.Hidden,
    enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    // While the operation runs the sheet can open, but can't be dismissed.
    confirmValueChange = { it != SheetValue.Hidden || latestComplete },
  )
  val close = rememberSheetCloser(sheetState)

  val isCopy = operationType is CopyPasteOps.OperationType.Copy
  val operationName = stringResource(if (isCopy) R.string.copy_op_copying_files else R.string.copy_op_moving_files)

  ModalBottomSheet(
    containerColor = sheetContainerColor(),
    onDismissRequest = { if (isOperationComplete) onDismiss() },
    sheetState = sheetState,
    dragHandle = { BottomSheetDefaults.DragHandle() },
    modifier = modifier,
  ) {
    SheetContent {
      if (!isOperationComplete) {
        SheetTitleBar(
          title = operationName,
          subtitle = stringResource(R.string.copy_op_file_progress, progress.currentFileIndex, progress.totalFiles),
          subtitleIcon = if (isCopy) R.drawable.ic_sym_content_copy_fill else R.drawable.ic_sym_drive_file_move_fill,
        )
        SheetProgressCard(
          title = progress.currentFile,
          detail = "${CopyPasteOps.formatBytes(progress.bytesProcessed)} / ${CopyPasteOps.formatBytes(progress.totalBytes)}",
          progress = progress.overallProgress,
        )
        SheetSecondaryButton(
          text = stringResource(R.string.generic_cancel),
          onClick = onCancel,
          modifier = Modifier
            .fillMaxWidth()
            .padding(top = MaterialTheme.spacing.medium),
        )
      } else {
        val isSuccess = progress.isComplete && progress.error == null && !progress.isCancelled
        SheetTitleBar(
          title = when {
            progress.error != null -> operationName
            progress.isCancelled -> stringResource(R.string.copy_op_cancelled)
            else -> stringResource(if (isCopy) R.string.copy_op_files_copied else R.string.copy_op_files_moved)
          },
          subtitle = pluralStringResource(
            R.plurals.copy_op_summary,
            progress.totalFiles,
            progress.totalFiles,
            CopyPasteOps.formatBytes(progress.totalBytes),
          ),
          leading = {
            when {
              progress.error != null -> SheetBadge(
                icon = R.drawable.ic_sym_error_fill,
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                size = ComponentSize.containerLarge,
              )
              progress.isCancelled -> SheetBadge(R.drawable.ic_sym_info_fill, size = ComponentSize.containerLarge)
              else -> SheetPrimaryBadge(R.drawable.ic_sym_check_fill, size = ComponentSize.containerLarge)
            }
          },
        )
        if (progress.error != null) {
          SheetCard(modifier = Modifier.padding(bottom = MaterialTheme.spacing.medium)) {
            Text(text = progress.error, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.error)
          }
        }
        SheetPrimaryButton(
          text = stringResource(if (isSuccess) R.string.done else R.string.close),
          onClick = { close(onDismiss) },
          modifier = Modifier.fillMaxWidth(),
        )
      }
    }
  }
}

/** Blocking wait popup: it closes only when the caller sets [isOpen] to false. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LoadingDialog(
  isOpen: Boolean,
  message: String = "Loading...",
) {
  if (!isOpen) return

  BasicAlertDialog(
    onDismissRequest = {},
    properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
  ) {
    Surface(
      shape = MaterialTheme.shapes.extraLarge,
      color = AlertDialogDefaults.containerColor,
      tonalElevation = AlertDialogDefaults.TonalElevation,
    ) {
      Column(
        modifier = Modifier.padding(MaterialTheme.spacing.large),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium),
      ) {
        LoadingIndicator(
          modifier = Modifier.size(ComponentSize.containerHero),
          color = MaterialTheme.colorScheme.primary,
        )
        Text(
          text = message,
          style = MaterialTheme.typography.bodyLargeEmphasized,
          textAlign = TextAlign.Center,
        )
      }
    }
  }
}
