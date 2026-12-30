package app.marlboroadvance.mpvex.ui.browser.dialogs

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.presentation.components.SheetContent
import app.marlboroadvance.mpvex.presentation.components.SheetTile
import app.marlboroadvance.mpvex.presentation.components.SheetTileGrid
import app.marlboroadvance.mpvex.presentation.components.SheetTitleBar
import app.marlboroadvance.mpvex.presentation.components.sheetContainerColor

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
    SheetContent {
      SheetTitleBar(title = pluralStringResource(R.plurals.selection_send_to_folder_title, itemCount, itemCount))
      SheetTileGrid(count = 2, columns = 2) { index, shape, tileModifier ->
        val copy = index == 0
        SheetTile(
          title = stringResource(if (copy) R.string.copy_to else R.string.move_to),
          supporting = stringResource(if (copy) R.string.selection_copy_summary else R.string.selection_move_summary),
          icon = if (copy) R.drawable.ic_sym_content_copy_fill else R.drawable.ic_sym_drive_file_move_fill,
          shape = shape,
          onClick = {
            close {
              onDismiss()
              if (copy) onCopy() else onMove()
            }
          },
          modifier = tileModifier,
        )
      }
    }
  }
}
