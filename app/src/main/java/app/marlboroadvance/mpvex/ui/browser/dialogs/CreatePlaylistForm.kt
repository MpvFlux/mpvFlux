package app.marlboroadvance.mpvex.ui.browser.dialogs

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.input.ImeAction
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.presentation.components.SheetContent
import app.marlboroadvance.mpvex.presentation.components.SheetTitleBar
import app.marlboroadvance.mpvex.presentation.components.sheetTextFieldColors

/** The name form for a new playlist, shown inside the sheet that asked for it. */
@Composable
internal fun CreatePlaylistForm(
  title: String,
  cancelLabel: String,
  onCancel: () -> Unit,
  onConfirm: (String) -> Unit,
) {
  var playlistName by rememberSaveable { mutableStateOf("") }
  val submit = {
    if (playlistName.isNotBlank()) onConfirm(playlistName.trim())
  }

  SheetContent {
    SheetTitleBar(title = title)

    TextField(
      value = playlistName,
      onValueChange = { playlistName = it },
      label = { Text(stringResource(R.string.playlist_name_label)) },
      leadingIcon = { Icon(ImageVector.vectorResource(R.drawable.ic_sym_playlist_add_fill), contentDescription = null) },
      singleLine = true,
      modifier = Modifier.fillMaxWidth(),
      shape = MaterialTheme.shapes.large,
      colors = sheetTextFieldColors(),
      keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
      keyboardActions = KeyboardActions(onDone = { submit() }),
    )

    SheetActionRow(
      confirmLabel = stringResource(R.string.create),
      cancelLabel = cancelLabel,
      confirmEnabled = playlistName.isNotBlank(),
      onCancel = onCancel,
      onConfirm = submit,
    )
  }
}
