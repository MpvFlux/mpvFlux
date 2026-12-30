package app.marlboroadvance.mpvex.ui.player.controls

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import app.marlboroadvance.mpvex.ui.player.Panels
import app.marlboroadvance.mpvex.ui.player.PlayerViewModel
import app.marlboroadvance.mpvex.ui.player.controls.components.panels.AudioDelayPanel
import app.marlboroadvance.mpvex.ui.player.controls.components.panels.SubtitleDelayPanel
import app.marlboroadvance.mpvex.ui.player.controls.components.panels.SubtitleSettingsPanel
import app.marlboroadvance.mpvex.ui.player.controls.components.panels.VideoSettingsPanel

/**
 * Panel content only. Presentation (anchoring, shape, scrim, motion, dismissal) is
 * owned by the shared PlayerOverlayHost that PlayerSheets mounts around this.
 */
@Composable
fun PlayerPanels(
  panelShown: Panels,
  viewModel: PlayerViewModel,
  onBack: (() -> Unit)? = null,
) {
  // Registered inside the overlay's own composition so it outranks the sheet's
  // default back handling (which would dismiss everything).
  if (onBack != null) BackHandler(onBack = onBack)

  when (panelShown) {
    Panels.None -> {}
    Panels.SubtitleSettings -> {
      SubtitleSettingsPanel(onBack = onBack)
    }
    Panels.SubtitleDelay -> {
      SubtitleDelayPanel(
        onBack = onBack,
        subDelay = viewModel.subDelay,
        subSpeed = viewModel.subSpeed,
      )
    }
    Panels.AudioDelay -> {
      AudioDelayPanel(
        onBack = onBack,
        audioDelay = viewModel.audioDelay,
      )
    }
    Panels.VideoFilters -> {
      VideoSettingsPanel(onBack = onBack)
    }
  }
}
