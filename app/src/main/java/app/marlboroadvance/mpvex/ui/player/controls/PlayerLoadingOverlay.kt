package app.marlboroadvance.mpvex.ui.player.controls

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.ui.theme.spacing
import kotlinx.coroutines.delay

enum class PlayerOpenState { Idle, Opening, Failed }

/** Wait before showing the spinner, so fast local files never flash it. */
private const val SHOW_DELAY_MS = 400L

/**
 * Covers the player while a file or stream is opening, and shows an error card with
 * Retry / Close when it fails. Swallows touches so the controls underneath stay inert.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PlayerLoadingOverlay(
  state: PlayerOpenState,
  onRetry: () -> Unit,
  onClose: () -> Unit,
  modifier: Modifier = Modifier,
  isStream: Boolean = false,
) {
  var visible by remember { mutableStateOf(false) }
  LaunchedEffect(state, isStream) {
    when (state) {
      PlayerOpenState.Idle -> visible = false
      PlayerOpenState.Failed -> visible = true
      // Local files never show the opening spinner; only network streams do.
      PlayerOpenState.Opening -> if (isStream) {
        delay(SHOW_DELAY_MS)
        visible = true
      }
    }
  }

  AnimatedVisibility(
    visible = visible && state != PlayerOpenState.Idle,
    enter = fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()),
    exit = fadeOut(MaterialTheme.motionScheme.defaultEffectsSpec()),
    modifier = modifier,
  ) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(Color.Black)
        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
        .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
      IconButton(onClick = onClose, modifier = Modifier.align(Alignment.TopStart)) {
        Icon(
          Icons.AutoMirrored.Filled.ArrowBack,
          contentDescription = stringResource(R.string.player_open_close),
          tint = Color.White,
        )
      }
      // transitionSpec isn't composable, so read the motion spec out here.
      val fadeSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
      AnimatedContent(
        targetState = state == PlayerOpenState.Failed,
        transitionSpec = { fadeIn(fadeSpec) togetherWith fadeOut(fadeSpec) },
        modifier = Modifier.align(Alignment.Center),
        label = "player_open_state",
      ) { failed ->
        if (failed) {
          OpenFailedCard(onRetry = onRetry, onClose = onClose)
        } else {
          OpeningContent()
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun OpeningContent() {
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium),
    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
  ) {
    LoadingIndicator(
      modifier = Modifier.size(MaterialTheme.spacing.largest),
      color = Color.White,
    )
    Text(
      text = stringResource(R.string.player_opening),
      style = MaterialTheme.typography.labelLarge,
      color = Color.White,
    )
  }
}

@Composable
private fun OpenFailedCard(
  onRetry: () -> Unit,
  onClose: () -> Unit,
) {
  Surface(
    shape = MaterialTheme.shapes.extraLarge,
    color = MaterialTheme.colorScheme.errorContainer,
    contentColor = MaterialTheme.colorScheme.onErrorContainer,
    modifier = Modifier
      .padding(MaterialTheme.spacing.large)
      .widthIn(max = MaterialTheme.spacing.largest * 6),
  ) {
    Column(
      modifier = Modifier.padding(MaterialTheme.spacing.large),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
    ) {
      Icon(Icons.Outlined.ErrorOutline, contentDescription = null)
      Text(
        text = stringResource(R.string.player_open_failed_title),
        style = MaterialTheme.typography.titleLarge,
        textAlign = TextAlign.Center,
      )
      Text(
        text = stringResource(R.string.player_open_failed_message),
        style = MaterialTheme.typography.bodyMedium,
        textAlign = TextAlign.Center,
      )
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller, Alignment.End),
      ) {
        TextButton(onClick = onClose) { Text(stringResource(R.string.player_open_close)) }
        Button(
          onClick = onRetry,
          colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.error,
            contentColor = MaterialTheme.colorScheme.onError,
          ),
        ) { Text(stringResource(R.string.player_open_retry)) }
      }
    }
  }
}
