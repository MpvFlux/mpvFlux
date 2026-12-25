package app.marlboroadvance.mpvex.ui.player.controls

import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import app.marlboroadvance.mpvex.preferences.PlayerPreferences
import app.marlboroadvance.mpvex.preferences.preference.collectAsState
import org.koin.compose.koinInject

/**
 * True when decorative player motion should be skipped: either "Reduce player animation" is on in
 * the app, or animations are turned off in the system settings. Every player control reads this,
 * so they all follow the same rule.
 */
@Composable
fun rememberReduceMotion(): Boolean {
  // Previews have no Koin graph.
  if (LocalInspectionMode.current) return false
  val reducedInApp by koinInject<PlayerPreferences>().reduceMotion.collectAsState()
  val context = LocalContext.current
  val animationsOffInSystem = remember(context) {
    Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
  }
  return reducedInApp || animationsOffInSystem
}
