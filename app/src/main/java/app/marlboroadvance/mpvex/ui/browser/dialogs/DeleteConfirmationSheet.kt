package app.marlboroadvance.mpvex.ui.browser.dialogs

import androidx.annotation.DrawableRes
import androidx.annotation.PluralsRes
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.presentation.components.SheetBadge
import app.marlboroadvance.mpvex.presentation.components.SheetContent
import app.marlboroadvance.mpvex.presentation.components.SheetRow
import app.marlboroadvance.mpvex.presentation.components.SheetTitleBar
import app.marlboroadvance.mpvex.presentation.components.sheetContainerColor
import app.marlboroadvance.mpvex.presentation.components.sheetRowSpacing
import app.marlboroadvance.mpvex.ui.theme.ComponentSize

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeleteConfirmationSheet(
  isOpen: Boolean,
  onDismiss: () -> Unit,
  onConfirm: () -> Unit,
  @PluralsRes titleRes: Int,
  itemCount: Int,
  itemNames: List<String> = emptyList(),
  @DrawableRes itemIcon: Int = R.drawable.ic_sym_movie_fill,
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
    SheetContent {
      SheetTitleBar(
        title = pluralStringResource(titleRes, itemCount, itemCount),
        subtitle = stringResource(R.string.delete_cannot_undo),
        subtitleMaxLines = 2,
        leading = { SheetDeleteBadge() },
      )

      if (itemNames.isNotEmpty()) {
        LazyColumn(
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = ComponentSize.sheetListHeight)
            .clip(MaterialTheme.shapes.large),
          verticalArrangement = sheetRowSpacing,
        ) {
          itemsIndexed(itemNames, contentType = { _, _ -> "item" }) { index, name ->
            SheetRow(
              title = name,
              titleStyle = MaterialTheme.typography.bodyLarge,
              titleMaxLines = 3,
              index = index,
              count = itemNames.size,
              leading = { Icon(ImageVector.vectorResource(itemIcon), contentDescription = null) },
            )
          }
        }
      }

      // The confirm action is a labelled button: a corner icon read as "close" and made a
      // permanent delete easy to mis-tap.
      SheetActionRow(
        confirmLabel = stringResource(R.string.delete),
        destructive = true,
        confirmIcon = R.drawable.ic_sym_delete_fill,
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

/** Red header badge of a sheet that deletes files. */
@Composable
internal fun SheetDeleteBadge() {
  SheetBadge(
    icon = R.drawable.ic_sym_delete_fill,
    containerColor = MaterialTheme.colorScheme.errorContainer,
    contentColor = MaterialTheme.colorScheme.onErrorContainer,
    size = ComponentSize.containerLarge,
  )
}
