package app.marlboroadvance.mpvex.ui.browser.dialogs

import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.Info
import app.marlboroadvance.mpvex.presentation.components.sheetContainerColor
import app.marlboroadvance.mpvex.ui.theme.ComponentSize
import app.marlboroadvance.mpvex.ui.theme.spacing
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.WavyProgressIndicatorDefaults
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import app.marlboroadvance.mpvex.R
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

  val operationName = when (operationType) {
    is CopyPasteOps.OperationType.Copy -> stringResource(R.string.copy_op_copying_files)
    is CopyPasteOps.OperationType.Move -> stringResource(R.string.copy_op_moving_files)
  }

  ModalBottomSheet(
    containerColor = sheetContainerColor(),
    onDismissRequest = { if (isOperationComplete) onDismiss() },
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
      verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.large),
    ) {
      // Header Section
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = operationName,
            style = MaterialTheme.typography.titleLarge,
          )
          if (!isOperationComplete) {
            Text(
              text = stringResource(R.string.copy_op_file_progress, progress.currentFileIndex, progress.totalFiles),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        // Cancel while running; the labelled Done / Close button below takes over afterwards.
        if (!isOperationComplete) {
          IconButton(
            onClick = onCancel,
            modifier = Modifier.size(ComponentSize.containerLarge),
            shapes = IconButtonDefaults.shapes(),
          ) {
            Icon(
              imageVector = Icons.Rounded.Close,
              contentDescription = stringResource(R.string.generic_cancel),
              tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }
      }

      // Progress Content
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium),
      ) {
        when {
          progress.error != null -> {
            StatusCard(
              message = progress.error,
              containerColor = MaterialTheme.colorScheme.errorContainer,
              contentColor = MaterialTheme.colorScheme.onErrorContainer,
              icon = Icons.Rounded.Error
            )
          }
          progress.isCancelled -> {
            StatusCard(
              message = stringResource(R.string.copy_op_cancelled),
              containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
              contentColor = MaterialTheme.colorScheme.onSurface,
              icon = Icons.Rounded.Info
            )
          }
          progress.isComplete -> {
            StatusCard(
              message = stringResource(R.string.copy_op_completed),
              containerColor = MaterialTheme.colorScheme.primaryContainer,
              contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
              icon = Icons.Rounded.CheckCircle
            )
          }
          else -> {
            // Active operation: fixed-size LoadingIndicator + current file name
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
            ) {
              LoadingIndicator(
                modifier = Modifier.size(ComponentSize.container),
                color = MaterialTheme.colorScheme.primary,
              )
              Text(
                text = progress.currentFile,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
              )
            }

            // Overall Progress Section - Refactored for Draw-phase updates
            ProgressSection(
              label = stringResource(R.string.copy_op_overall_progress),
              progressProvider = { progress.overallProgress },
              detailsProvider = { "${CopyPasteOps.formatBytes(progress.bytesProcessed)} / ${CopyPasteOps.formatBytes(progress.totalBytes)}" }
            )
          }
        }

        if (isOperationComplete) {
          Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)) {
            SummaryRow(
              label = stringResource(R.string.copy_op_total_files),
              value = progress.totalFiles.toString(),
            )
            SummaryRow(
              label = stringResource(R.string.copy_op_total_size),
              value = CopyPasteOps.formatBytes(progress.totalBytes),
            )
          }
        }

        if (isOperationComplete) {
          Button(
            onClick = { close(onDismiss) },
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = ComponentSize.containerLarge),
            shapes = ButtonDefaults.shapes(),
          ) {
            val isSuccess = progress.isComplete && progress.error == null && !progress.isCancelled
            Text(stringResource(if (isSuccess) R.string.done else R.string.close))
          }
        }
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

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun StatusCard(
  message: String,
  containerColor: Color,
  contentColor: Color,
  icon: ImageVector? = null
) {
  Card(
    colors = CardDefaults.cardColors(containerColor = containerColor),
    shape = MaterialTheme.shapes.medium,
  ) {
    Row(
      modifier = Modifier.padding(MaterialTheme.spacing.large),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)
    ) {
      if (icon != null) {
        Icon(icon, null, tint = contentColor)
      }
      Text(
        text = message,
        style = MaterialTheme.typography.bodyLargeEmphasized,
        color = contentColor,
      )
    }
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ProgressSection(
  label: String,
  progressProvider: () -> Float,
  detailsProvider: () -> String
) {
  Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.Bottom
    ) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller)) {
        Text(
          text = label,
          style = MaterialTheme.typography.labelLargeEmphasized,
          color = MaterialTheme.colorScheme.primary,
        )
        // Wrapped in remember derived state to avoid frequent label recompositions
        val percentageText by remember(progressProvider) { derivedStateOf { "${(progressProvider() * 100).toInt().coerceIn(0, 100)}%" } }
        Text(
          text = percentageText,
          style = MaterialTheme.typography.labelMediumEmphasized,
          color = MaterialTheme.colorScheme.primary,
        )
      }
      val detailsText by remember(detailsProvider) { derivedStateOf { detailsProvider() } }
      Text(
        text = detailsText,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )
    }
    
    LinearWavyProgressIndicator(
      modifier = Modifier.fillMaxWidth(),
      color = MaterialTheme.colorScheme.primary,
      trackColor = MaterialTheme.colorScheme.surfaceVariant,
      stroke = WavyProgressIndicatorDefaults.linearIndicatorStroke,
      trackStroke = WavyProgressIndicatorDefaults.linearTrackStroke,
      amplitude = { 0.5f },
      progress = progressProvider,
    )
  }
}

@Composable
private fun SummaryRow(
  label: String,
  value: String,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodyLarge,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
      text = value,
      style = MaterialTheme.typography.bodyLargeEmphasized,
    )
  }
}
