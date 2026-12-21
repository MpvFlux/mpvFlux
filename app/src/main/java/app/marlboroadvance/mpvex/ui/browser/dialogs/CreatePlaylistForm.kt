package app.marlboroadvance.mpvex.ui.browser.dialogs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.ui.theme.spacing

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

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .verticalScroll(rememberScrollState())
      .padding(horizontal = MaterialTheme.spacing.large)
      .padding(bottom = MaterialTheme.spacing.larger),
    verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium),
  ) {
    Text(
      text = title,
      style = MaterialTheme.typography.titleLarge,
    )

    OutlinedTextField(
      value = playlistName,
      onValueChange = { playlistName = it },
      label = { Text(stringResource(R.string.playlist_name_label)) },
      singleLine = true,
      modifier = Modifier.fillMaxWidth(),
      shape = MaterialTheme.shapes.medium,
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
