package app.marlboroadvance.mpvex.ui.player.controls.components

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleStartEffect
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.ui.player.controls.playerChromeContentColor
import app.marlboroadvance.mpvex.ui.player.controls.playerGlass
import app.marlboroadvance.mpvex.ui.theme.spacing
import java.util.Date

private data class BatteryStatus(val percent: Int, val isCharging: Boolean)

/**
 * Time and battery level, for when the player hides the system status bar.
 * It only listens for updates while it is on screen.
 */
@Composable
fun ClockBatteryOverlay(
  hideBackground: Boolean,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  var time by remember { mutableStateOf(currentTime(context)) }
  var battery by remember { mutableStateOf<BatteryStatus?>(null) }

  LifecycleStartEffect(context) {
    val receiver = object : BroadcastReceiver() {
      override fun onReceive(receiverContext: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BATTERY_CHANGED) {
          battery = intent.toBatteryStatus()
        } else {
          time = currentTime(context)
        }
      }
    }
    val filter = IntentFilter().apply {
      addAction(Intent.ACTION_BATTERY_CHANGED)
      addAction(Intent.ACTION_TIME_TICK)
      addAction(Intent.ACTION_TIME_CHANGED)
      addAction(Intent.ACTION_TIMEZONE_CHANGED)
    }
    time = currentTime(context)
    // The battery broadcast is sticky, so registering returns the current level right away.
    ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
      ?.let { battery = it.toBatteryStatus() }

    onStopOrDispose { context.unregisterReceiver(receiver) }
  }

  val contentColor = playerChromeContentColor(hideBackground)
  Row(
    modifier = modifier
      .playerGlass(MaterialTheme.shapes.extraLarge, hideBackground)
      .padding(horizontal = MaterialTheme.spacing.small, vertical = MaterialTheme.spacing.extraSmall),
    horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(text = time, style = MaterialTheme.typography.labelLarge, color = contentColor)
    battery?.let { status ->
      Icon(
        imageVector = ImageVector.vectorResource(
          if (status.isCharging) {
            R.drawable.ic_sym_battery_charging_full_fill
          } else {
            R.drawable.ic_sym_battery_full_fill
          },
        ),
        contentDescription = stringResource(
          if (status.isCharging) R.string.player_battery_charging else R.string.player_battery,
        ),
        tint = contentColor,
        modifier = Modifier
          .padding(start = MaterialTheme.spacing.extraSmall)
          .size(MaterialTheme.spacing.medium),
      )
      Text(
        text = stringResource(R.string.value_percent, status.percent),
        style = MaterialTheme.typography.labelLarge,
        color = contentColor,
      )
    }
  }
}

private fun currentTime(context: Context): String = DateFormat.getTimeFormat(context).format(Date())

private fun Intent.toBatteryStatus(): BatteryStatus? {
  val level = getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
  val scale = getIntExtra(BatteryManager.EXTRA_SCALE, -1)
  if (level < 0 || scale <= 0) return null
  val status = getIntExtra(BatteryManager.EXTRA_STATUS, -1)
  return BatteryStatus(
    percent = level * 100 / scale,
    isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING,
  )
}
