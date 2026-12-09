package app.marlboroadvance.mpvex.ui.browser.sheets

import app.marlboroadvance.mpvex.ui.theme.ComponentSize
import app.marlboroadvance.mpvex.ui.theme.IconSize
import app.marlboroadvance.mpvex.ui.theme.spacing
import androidx.compose.ui.res.stringResource
import app.marlboroadvance.mpvex.R
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import app.marlboroadvance.mpvex.database.repository.PlaylistRepository
import kotlinx.coroutines.launch

private enum class PlaylistSheetScreen {
  Main, Create
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistActionSheet(
  isOpen: Boolean,
  onDismiss: () -> Unit,
  repository: PlaylistRepository,
  context: android.content.Context,
  modifier: Modifier = Modifier,
  startWithCreate: Boolean = false,
) {
  // With only one option left on the main screen ("Create empty playlist"), callers like
  // the Playlists FAB open straight into the create form to save a tap.
  var currentScreen by remember(isOpen) {
    mutableStateOf(if (startWithCreate) PlaylistSheetScreen.Create else PlaylistSheetScreen.Main)
  }
  val scope = rememberCoroutineScope()

  if (!isOpen) return

  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
  val focusManager = LocalFocusManager.current
  val keyboardController = LocalSoftwareKeyboardController.current
  val density = LocalDensity.current
  val ime = WindowInsets.ime

  ModalBottomSheet(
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
    AnimatedContent(
      targetState = currentScreen,
      transitionSpec = {
        if (targetState != PlaylistSheetScreen.Main) {
          (slideInHorizontally { it } + fadeIn()) togetherWith
            (slideOutHorizontally { -it } + fadeOut())
        } else {
          (slideInHorizontally { -it } + fadeIn()) togetherWith
            (slideOutHorizontally { it } + fadeOut())
        }
      },
      label = "PlaylistSheetTransition"
    ) { screen ->
      when (screen) {
        PlaylistSheetScreen.Main -> {
          MainOptionsContent(
            onCreateClick = { currentScreen = PlaylistSheetScreen.Create }
          )
        }
        PlaylistSheetScreen.Create -> {
          CreatePlaylistContent(
            onBack = {
              if (startWithCreate) onDismiss() else currentScreen = PlaylistSheetScreen.Main
            },
            onConfirm = { name ->
              scope.launch {
                try {
                  repository.createPlaylist(name)
                  Toast.makeText(context, context.getString(R.string.playlist_created), Toast.LENGTH_SHORT).show()
                  onDismiss()
                } catch (e: Exception) {
                  Toast.makeText(context, context.getString(R.string.playlist_create_failed, e.message ?: ""), Toast.LENGTH_LONG).show()
                }
              }
            }
          )
        }
      }
    }
  }
}

@Composable
private fun MainOptionsContent(
  onCreateClick: () -> Unit,
) {
  Column(
    modifier =
    Modifier
      .fillMaxWidth()
      .padding(start = MaterialTheme.spacing.large, end = MaterialTheme.spacing.large, top = MaterialTheme.spacing.smaller, bottom = MaterialTheme.spacing.larger)
      .verticalScroll(rememberScrollState()),
    verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
  ) {
    Text(
      text = stringResource(R.string.playlist_options),
      style = MaterialTheme.typography.titleLarge,
      color = MaterialTheme.colorScheme.onSurface,
    )

    Spacer(modifier = Modifier.height(MaterialTheme.spacing.extraSmall))

    Card(
      onClick = onCreateClick,
      modifier = Modifier
        .fillMaxWidth()
        .heightIn(min = ComponentSize.containerLarge),
      shape = MaterialTheme.shapes.extraLarge,
      colors = CardDefaults.cardColors(
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
      ),
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(MaterialTheme.spacing.medium),
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Filled.PlaylistAdd,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(IconSize.medium),
        )
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = stringResource(R.string.create_empty_playlist),
            style = MaterialTheme.typography.titleMediumEmphasized,
          )
          Text(
            text = stringResource(R.string.create_empty_playlist_desc),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
  }
}

@Composable
private fun CreatePlaylistContent(
  onBack: () -> Unit,
  onConfirm: (String) -> Unit,
) {
  var playlistName by remember { mutableStateOf("") }

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = MaterialTheme.spacing.large)
      .padding(bottom = MaterialTheme.spacing.larger),
    verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(onClick = onBack) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
      }
      
      Text(
        text = stringResource(R.string.create_playlist),
        style = MaterialTheme.typography.titleLarge,
        modifier = Modifier.weight(1f)
      )

      IconButton(
        onClick = {
          if (playlistName.isNotBlank()) {
            onConfirm(playlistName.trim())
          }
        },
        enabled = playlistName.isNotBlank(),
        colors = IconButtonDefaults.filledIconButtonColors(
          containerColor = MaterialTheme.colorScheme.primaryContainer,
          contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
        modifier = Modifier.size(ComponentSize.containerHero)
      ) {
        Icon(
          imageVector = Icons.Default.Check,
          contentDescription = stringResource(R.string.create),
          modifier = Modifier.size(IconSize.extraLarge)
        )
      }
    }

    OutlinedTextField(
      value = playlistName,
      onValueChange = { playlistName = it },
      label = { Text(stringResource(R.string.playlist_name_label)) },
      singleLine = true,
      modifier = Modifier.fillMaxWidth(),
      shape = MaterialTheme.shapes.extraLarge,
    )
  }
}
