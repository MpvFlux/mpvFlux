@file:Suppress("ktlint:standard:no-wildcard-imports")

package app.marlboroadvance.mpvex.ui.player.controls.components.panels

import `is`.xyz.mpv.MPVLib
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.preferences.AudioPreferences
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.StateFlow
import org.koin.compose.koinInject

@Composable
fun AudioDelayPanel(
  audioDelay: StateFlow<Float>,
  modifier: Modifier = Modifier,
  onBack: (() -> Unit)? = null,
) {
  val preferences = koinInject<AudioPreferences>()

  OverlayPanelContent(
    modifier = modifier,
    title = stringResource(R.string.player_sheets_audio_delay_card_title),
    onBack = onBack,
  ) {
    val delayFloat by audioDelay.collectAsState()

    DelayContent(
      delay = delayFloat,
      onDelayChange = { MPVLib.setPropertyDouble("audio-delay", it.toDouble()) },
      onApply = { preferences.defaultAudioDelay.set((delayFloat * 1000).roundToInt()) },
      onReset = { MPVLib.setPropertyDouble("audio-delay", 0.0) },
      delayType = DelayType.Audio,
    )
  }
}
