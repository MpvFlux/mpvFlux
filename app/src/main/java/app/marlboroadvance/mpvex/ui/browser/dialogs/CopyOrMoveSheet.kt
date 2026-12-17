package app.marlboroadvance.mpvex.ui.browser.dialogs

import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.graphics.vector.ImageVector
import app.marlboroadvance.mpvex.presentation.components.sheetContainerColor
import app.marlboroadvance.mpvex.ui.theme.spacing
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.marlboroadvance.mpvex.R

/**
 * Asks whether the selection should be copied or moved before the destination is picked.
 * This replaces the two look-alike Copy / Move buttons the old floating bar had.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CopyOrMoveSheet(
  isOpen: Boolean,
  itemCount: Int,
  onDismiss: () -> Unit,
  onCopy: () -> Unit,
  onMove: () -> Unit,
) {
  if (!isOpen) return
  val sheetState = rememberBottomSheetState(
    initialValue = SheetValue.Hidden,
    enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
  )
  val close = rememberSheetCloser(sheetState)
  ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = sheetContainerColor()) {
    Column(modifier = Modifier.navigationBarsPadding().padding(bottom = MaterialTheme.spacing.medium)) {
      Text(
        text = pluralStringResource(R.plurals.selection_send_to_folder_title, itemCount, itemCount),
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(horizontal = MaterialTheme.spacing.large, vertical = MaterialTheme.spacing.smaller),
      )
      Column(
        modifier = Modifier.padding(horizontal = MaterialTheme.spacing.medium),
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
      ) {
        val colors = ListItemDefaults.segmentedColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest)
        SegmentedListItem(
          onClick = {
            close {
              onDismiss()
              onCopy()
            }
          },
          shapes = ListItemDefaults.segmentedShapes(index = 0, count = 2),
          colors = colors,
          leadingContent = { Icon(ImageVector.vectorResource(R.drawable.ic_sym_content_copy_fill), contentDescription = null) },
          supportingContent = { Text(stringResource(R.string.selection_copy_summary)) },
        ) {
          Text(stringResource(R.string.copy_to))
        }
        SegmentedListItem(
          onClick = {
            close {
              onDismiss()
              onMove()
            }
          },
          shapes = ListItemDefaults.segmentedShapes(index = 1, count = 2),
          colors = colors,
          leadingContent = { Icon(ImageVector.vectorResource(R.drawable.ic_sym_drive_file_move_fill), contentDescription = null) },
          supportingContent = { Text(stringResource(R.string.selection_move_summary)) },
        ) {
          Text(stringResource(R.string.move_to))
        }
      }
    }
  }
}
