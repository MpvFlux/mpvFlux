package app.marlboroadvance.mpvex.ui.browser.dialogs

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.presentation.components.SheetContent
import app.marlboroadvance.mpvex.presentation.components.SheetTitleBar
import app.marlboroadvance.mpvex.presentation.components.sheetContainerColor
import app.marlboroadvance.mpvex.presentation.components.sheetTextFieldColors

private val INVALID_NAME_CHARS = charArrayOf('/', '\\', ':', '*', '?', '"', '<', '>', '|').toSet()

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RenameSheet(
  isOpen: Boolean,
  onDismiss: () -> Unit,
  onConfirm: (String) -> Unit,
  currentName: String,
  @StringRes titleRes: Int,
  extension: String? = null,
  /** What is renamed, shown next to its current name. */
  @DrawableRes icon: Int = R.drawable.ic_sym_movie_fill,
  /** Full file names (with extension) already in the target folder; used for inline duplicate detection. */
  existingNames: Set<String> = emptySet(),
) {
  if (!isOpen) return

  val focusManager = LocalFocusManager.current
  val keyboardController = LocalSoftwareKeyboardController.current
  val density = LocalDensity.current
  val ime = WindowInsets.ime

  // Set once a button closes the sheet, so an open keyboard no longer vetoes the hide.
  var closing by remember { mutableStateOf(false) }
  val sheetState = rememberBottomSheetState(
    initialValue = SheetValue.Hidden,
    enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    confirmValueChange = { targetValue ->
      if (targetValue == SheetValue.Hidden && !closing) {
        val isKeyboardVisible = ime.getBottom(density) > 0
        if (isKeyboardVisible) {
          focusManager.clearFocus()
          keyboardController?.hide()
          false // Veto the dismiss gesture
        } else {
          true // Allow dismiss
        }
      } else {
        true
      }
    }
  )
  
  val close = rememberSheetCloser(sheetState)
  fun closeThen(action: () -> Unit) {
    closing = true
    keyboardController?.hide()
    close(action)
  }

  // Pre-select the whole stem (extension is held separately) so typing replaces it.
  var field by rememberSaveable(currentName, stateSaver = TextFieldValue.Saver) {
    mutableStateOf(TextFieldValue(currentName, TextRange(0, currentName.length)))
  }
  val baseName = field.text
  val emptyNameError = stringResource(R.string.rename_error_empty)
  val invalidCharsError = stringResource(R.string.rename_error_invalid_chars_full)
  val existsError = stringResource(R.string.rename_error_exists)
  val focusRequester = remember { FocusRequester() }

  // Inline validation, re-derived on every keystroke.
  val errorMessage: String? by remember(currentName, extension, existingNames) {
    derivedStateOf {
      val name = field.text
      when {
        name.isBlank() -> emptyNameError
        name.any { it in INVALID_NAME_CHARS } -> invalidCharsError
        name != currentName &&
          existingNames.any { it.equals(name + (extension ?: ""), ignoreCase = true) } -> existsError
        else -> null
      }
    }
  }
  val isValid = errorMessage == null
  // Don't nag about an untouched/blank field; only show once the user has edited it.
  val showError = errorMessage != null && field.text != currentName

  LaunchedEffect(currentName) { focusRequester.requestFocus() }

  fun validateAndConfirm() {
    if (isValid) {
      val newName = baseName + (extension ?: "")
      closeThen {
        onConfirm(newName)
        onDismiss()
      }
    }
  }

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
  ) {
    SheetContent {
      SheetTitleBar(
        title = stringResource(titleRes),
        subtitle = currentName + extension.orEmpty(),
        subtitleIcon = icon,
        subtitleMaxLines = 2,
      )

      TextField(
        value = field,
        onValueChange = { field = it },
        modifier = Modifier
          .fillMaxWidth()
          .focusRequester(focusRequester),
        label = { Text(stringResource(R.string.new_name)) },
        singleLine = false,
        maxLines = 5,
        isError = showError,
        supportingText = if (showError) {
          { Text(errorMessage.orEmpty()) }
        } else null,
        // The extension stays as it is, so it is shown but can't be edited.
        suffix = extension?.let { { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) } },
        trailingIcon = if (field.text.isNotEmpty()) {
          {
            IconButton(onClick = { field = TextFieldValue("") }, shapes = IconButtonDefaults.shapes()) {
              Icon(ImageVector.vectorResource(R.drawable.ic_sym_close), contentDescription = stringResource(R.string.clear_text))
            }
          }
        } else null,
        colors = sheetTextFieldColors(),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { validateAndConfirm() }),
        shape = MaterialTheme.shapes.large,
      )

      SheetActionRow(
        confirmLabel = stringResource(R.string.rename),
        confirmEnabled = isValid,
        onCancel = { closeThen(onDismiss) },
        onConfirm = { validateAndConfirm() },
      )
    }
  }
}
