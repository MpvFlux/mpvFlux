package app.marlboroadvance.mpvex.ui.utils

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation3.runtime.NavBackStack
import app.marlboroadvance.mpvex.presentation.Screen

/**
 * Opens and closes screens on behalf of the screen that remembers it. Use this instead of
 * changing the back stack directly.
 *
 * [navigate] and [goBack] are for taps. They only act while the calling screen is resumed, and
 * NavDisplay keeps a screen below that state during a transition, so a second tap can't open a
 * screen twice or close two screens.
 */
@Stable
class AppNavigator internal constructor(
  private val backStack: NavBackStack<Screen>,
  private val lifecycleOwner: LifecycleOwner,
) {
  private val isResumed: Boolean
    get() = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)

  /** Opens [screen], in place of the top screen when [replaceTop] returns true for that one. */
  fun navigate(screen: Screen, replaceTop: (Screen) -> Boolean = { false }) {
    val top = backStack.lastOrNull()
    if (!isResumed || top == screen) return
    if (top != null && replaceTop(top)) backStack.removeLastOrNull()
    backStack.add(screen)
  }

  /** Closes the top screen. Never closes the root. */
  fun goBack() {
    if (isResumed && backStack.size > 1) backStack.removeLastOrNull()
  }

  /**
   * Closes [screen] if it is still on top. For screens that close themselves when work finishes
   * (a save, a delete): it also works while the app is paused, e.g. behind a system dialog.
   */
  fun close(screen: Screen) {
    if (backStack.size > 1 && backStack.lastOrNull() == screen) backStack.removeLastOrNull()
  }
}

/** The [AppNavigator] for the current screen. Call it from the screen's own content. */
@Composable
fun rememberNavigator(): AppNavigator {
  val backStack = LocalBackStack.current
  val lifecycleOwner = LocalLifecycleOwner.current
  return remember(backStack, lifecycleOwner) { AppNavigator(backStack, lifecycleOwner) }
}
