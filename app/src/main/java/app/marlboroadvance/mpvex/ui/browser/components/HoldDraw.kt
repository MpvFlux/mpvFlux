package app.marlboroadvance.mpvex.ui.browser.components

import android.os.SystemClock
import android.view.View
import android.view.ViewTreeObserver
import kotlinx.coroutines.Job

// Safety limit only: a stalled SD card or USB drive must not freeze the screen.
private const val MAX_HOLD_MS = 500L

/**
 * Holds back drawing until [ready] completes, so the first frame already shows the checked list.
 * The previous picture stays on screen meanwhile. [onReleased] runs after that first frame.
 */
fun View.holdDrawUntil(
  ready: Job,
  onReleased: () -> Unit = {},
) {
  val deadline = SystemClock.uptimeMillis() + MAX_HOLD_MS
  // One more frame after [ready], so Compose has applied the new list.
  var settleFrames = 1
  viewTreeObserver.addOnPreDrawListener(
    object : ViewTreeObserver.OnPreDrawListener {
      override fun onPreDraw(): Boolean {
        if (SystemClock.uptimeMillis() < deadline && (!ready.isCompleted || settleFrames-- > 0)) {
          invalidate()
          return false
        }
        viewTreeObserver.removeOnPreDrawListener(this)
        post(onReleased)
        return true
      }
    },
  )
  invalidate()
}
