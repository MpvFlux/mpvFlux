package app.marlboroadvance.mpvex.ui.browser.sheets

import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import app.marlboroadvance.mpvex.presentation.components.sheetContainerColor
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
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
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
import app.marlboroadvance.mpvex.ui.browser.dialogs.CreatePlaylistForm
import app.marlboroadvance.mpvex.ui.browser.dialogs.rememberSheetCloser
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

  val sheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden)
  val close = rememberSheetCloser(sheetState)
  var submitting by remember { mutableStateOf(false) }
  val focusManager = LocalFocusManager.current
  val keyboardController = LocalSoftwareKeyboardController.current
  val density = LocalDensity.current
  val ime = WindowInsets.ime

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
          CreatePlaylistForm(
            title = stringResource(R.string.create_playlist),
            cancelLabel = stringResource(if (startWithCreate) R.string.generic_cancel else R.string.back),
            onCancel = {
              if (startWithCreate) close(onDismiss) else currentScreen = PlaylistSheetScreen.Main
            },
            onConfirm = { name ->
              if (!submitting) {
                submitting = true
                scope.launch {
                  try {
                    repository.createPlaylist(name)
                    Toast.makeText(context, context.getString(R.string.playlist_created), Toast.LENGTH_SHORT).show()
                    close(onDismiss)
                  } catch (e: Exception) {
                    submitting = false
                    Toast.makeText(context, context.getString(R.string.playlist_create_failed, e.message ?: ""), Toast.LENGTH_LONG).show()
                  }
                }
              }
            },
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
        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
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
          imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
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

