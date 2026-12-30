package app.marlboroadvance.mpvex.ui.player.controls.components.sheets

import androidx.compose.ui.semantics.contentDescription
import `is`.xyz.mpv.MPVLib
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.preferences.PlayerPreferences
import app.marlboroadvance.mpvex.preferences.preference.collectAsState
import app.marlboroadvance.mpvex.presentation.components.SheetBadge
import app.marlboroadvance.mpvex.presentation.components.SheetButtonPair
import app.marlboroadvance.mpvex.presentation.components.SheetPrimaryButton
import app.marlboroadvance.mpvex.presentation.components.SheetRow
import app.marlboroadvance.mpvex.presentation.components.SheetRowAction
import app.marlboroadvance.mpvex.presentation.components.SheetSecondaryButton
import app.marlboroadvance.mpvex.presentation.components.SheetStepperCard
import app.marlboroadvance.mpvex.ui.theme.spacing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject

private const val MIN_ZOOM = -1f
private const val MAX_ZOOM = 3f
private const val ZOOM_STEP = 0.01f

@Composable
fun VideoZoomSheet(
  videoZoom: Float,
  onSetVideoZoom: (Float) -> Unit,
  onResetVideoPan: () -> Unit,
  onDismissRequest: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val playerPreferences = koinInject<PlayerPreferences>()
  val defaultZoom by playerPreferences.defaultVideoZoom.collectAsState()
  val panAndZoomEnabled by playerPreferences.panAndZoomEnabled.collectAsState()
  var zoom by remember { mutableFloatStateOf(videoZoom) }

  val currentOnSetVideoZoom by rememberUpdatedState(onSetVideoZoom)

  // Sync local zoom with the actual MPV property on open. The ViewModel only tracks
  // values set by the app — pan & zoom gestures can change video-zoom independently.
  // The blocking MPV read is dispatched to IO to keep the main thread clear.
  LaunchedEffect(Unit) {
    val mpvZoom = withContext(Dispatchers.IO) {
      MPVLib.getPropertyDouble("video-zoom")?.toFloat()
    } ?: videoZoom
    zoom = mpvZoom
  }

  PlayerOptionsSheet(
    title = stringResource(R.string.player_sheets_zoom_slider_label),
    onDismissRequest = onDismissRequest,
    dimBackground = false,
    modifier = modifier,
  ) {
    ZoomVideoSheet(
      zoom = zoom,
      defaultZoom = defaultZoom,
      panAndZoomEnabled = panAndZoomEnabled,
      onZoomChange = { newZoom ->
        zoom = newZoom
        currentOnSetVideoZoom(newZoom)
      },
      onSetAsDefault = {
        playerPreferences.defaultVideoZoom.set(zoom)
      },
      onReset = {
        zoom = 0f
        currentOnSetVideoZoom(0f)
        playerPreferences.defaultVideoZoom.set(0f)
        onResetVideoPan()
      },
      onPanAndZoomToggle = { enabled ->
        playerPreferences.panAndZoomEnabled.set(enabled)
        if (!enabled) {
          onResetVideoPan()
        }
      },
    )
  }
}

@Composable
private fun ZoomVideoSheet(
  zoom: Float,
  defaultZoom: Float,
  panAndZoomEnabled: Boolean,
  onZoomChange: (Float) -> Unit,
  onSetAsDefault: () -> Unit,
  onReset: () -> Unit,
  onPanAndZoomToggle: (Boolean) -> Unit,
) {
  val label = stringResource(R.string.player_sheets_zoom_slider_label)
  val sliderState = remember { SliderState(value = zoom, trackRange = MIN_ZOOM..MAX_ZOOM) }
  sliderState.value = zoom.coerceIn(MIN_ZOOM, MAX_ZOOM)

  SheetStepperCard(
    value = "%.2fx".format(zoom),
    decreaseLabel = stringResource(R.string.decrease_zoom),
    increaseLabel = stringResource(R.string.increase_zoom),
    onDecrease = { onZoomChange((zoom - ZOOM_STEP).coerceAtLeast(MIN_ZOOM)) },
    onIncrease = { onZoomChange((zoom + ZOOM_STEP).coerceAtMost(MAX_ZOOM)) },
  ) {
    Slider(
      state = sliderState,
      onValueChange = onZoomChange,
      modifier = Modifier.semantics { contentDescription = label },
    )
  }

  SheetRow(
    title = stringResource(R.string.pan_and_zoom),
    titleStyle = MaterialTheme.typography.bodyLarge,
    modifier = Modifier.padding(top = MaterialTheme.spacing.small),
    leading = { SheetBadge(R.drawable.ic_sym_open_in_full) },
    action = SheetRowAction.Toggle(panAndZoomEnabled, onPanAndZoomToggle),
  )

  SheetButtonPair(
    modifier = Modifier.padding(top = MaterialTheme.spacing.medium),
    start = {
      SheetSecondaryButton(
        text = stringResource(R.string.generic_reset),
        icon = R.drawable.ic_sym_restart_alt_fill,
        onClick = onReset,
        enabled = zoom != 0f,
        modifier = it,
      )
    },
    end = {
      SheetPrimaryButton(
        text = stringResource(R.string.set_as_default),
        onClick = onSetAsDefault,
        enabled = zoom != defaultZoom,
        modifier = it,
      )
    },
  )
}
