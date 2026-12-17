package app.marlboroadvance.mpvex.ui.browser.sheets

import app.marlboroadvance.mpvex.presentation.components.sheetContainerColor
import androidx.compose.ui.res.stringResource
import app.marlboroadvance.mpvex.R
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import app.marlboroadvance.mpvex.database.repository.PlaylistRepository
import app.marlboroadvance.mpvex.ui.browser.components.ActionFeedbackSheetHost
import app.marlboroadvance.mpvex.ui.browser.components.rememberActionFeedbackState
import app.marlboroadvance.mpvex.ui.browser.components.rememberSheetActionFeedbackState
import app.marlboroadvance.mpvex.ui.browser.dialogs.CreatePlaylistForm
import app.marlboroadvance.mpvex.ui.browser.dialogs.rememberSheetCloser
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistActionSheet(
  isOpen: Boolean,
  onDismiss: () -> Unit,
  repository: PlaylistRepository,
  context: android.content.Context,
  modifier: Modifier = Modifier,
) {
  val scope = rememberCoroutineScope()

  if (!isOpen) return

  // No half-open stop: the form must not open half off screen.
  val sheetState = rememberBottomSheetState(
    initialValue = SheetValue.Hidden,
    enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
  )
  val close = rememberSheetCloser(sheetState)
  var submitting by remember { mutableStateOf(false) }
  val focusManager = LocalFocusManager.current
  val keyboardController = LocalSoftwareKeyboardController.current
  val density = LocalDensity.current
  val ime = WindowInsets.ime
  val feedback = rememberActionFeedbackState()
  // The sheet draws above the app snackbar, so a failure is shown inside the sheet.
  val sheetFeedback = rememberSheetActionFeedbackState()
  val createdIcon = ImageVector.vectorResource(R.drawable.ic_sym_playlist_add_fill)
  val errorIcon = ImageVector.vectorResource(R.drawable.ic_sym_error_fill)

  ModalBottomSheet(
    containerColor = sheetContainerColor(),
    onDismissRequest = {
      val isKeyboardVisible = ime.getBottom(density) > 0
      if (isKeyboardVisible) {
        focusManager.clearFocus()
        keyboardController?.hide()
      } else {
        onDismiss()
      }
    },
    sheetState = sheetState,
    dragHandle = { BottomSheetDefaults.DragHandle() },
    modifier = modifier,
  ) {
    CreatePlaylistForm(
      title = stringResource(R.string.create_playlist),
      cancelLabel = stringResource(R.string.generic_cancel),
      onCancel = { close(onDismiss) },
      onConfirm = { name ->
        if (!submitting) {
          submitting = true
          scope.launch {
            try {
              repository.createPlaylist(name)
              close {
                onDismiss()
                feedback.show(context.getString(R.string.playlist_created), createdIcon)
              }
            } catch (e: Exception) {
              submitting = false
              sheetFeedback.show(
                message = context.getString(R.string.playlist_create_failed, e.message ?: ""),
                icon = errorIcon,
                isError = true,
              )
            }
          }
        }
      },
    )
    ActionFeedbackSheetHost(sheetFeedback)
  }
}
