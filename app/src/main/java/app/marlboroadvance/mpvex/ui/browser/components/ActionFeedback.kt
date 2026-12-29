package app.marlboroadvance.mpvex.ui.browser.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SnackbarVisuals
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.ui.theme.spacing
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

// ---------------------------------------------------------------------------------------
// Shared action feedback: one stock M3 Snackbar for the whole app. [ActionFeedbackHost] is the
// only place a Snackbar is drawn, both for the app-wide host and the bottom-sheet host.
// ---------------------------------------------------------------------------------------

/** Plain M3 visuals: message, optional Undo, and a duration chosen by the caller. */
@Immutable
private class ActionFeedbackVisuals(
  override val message: String,
  override val actionLabel: String?,
  override val duration: SnackbarDuration,
) : SnackbarVisuals {
  // Undo stays until it is used or closed.
  override val withDismissAction: Boolean = actionLabel != null
}

/**
 * Holds the message currently shown. A new [show] replaces the previous one, so a batch action
 * produces exactly one snackbar and messages never queue or stack.
 */
@Stable
class ActionFeedbackState internal constructor(
  private val scope: CoroutineScope,
  private val undoLabel: String,
) {
  internal val hostState = SnackbarHostState()
  private var job: Job? = null

  /** Heights in px, from the bottom of the window, of the bars and buttons to stay above. */
  internal val clearances = mutableStateMapOf<Any, Int>()

  /** For Undo work that must finish even if the screen that offered it is gone. */
  fun launch(block: suspend CoroutineScope.() -> Unit) {
    scope.launch(block = block)
  }

  /**
   * Undo must only be passed when the action is genuinely reversible. Errors are shown longer
   * than confirmations because they carry the cause.
   */
  fun show(
    message: String,
    isError: Boolean = false,
    onUndo: (() -> Unit)? = null,
    onDismissed: (() -> Unit)? = null,
  ) {
    job?.cancel()
    hostState.currentSnackbarData?.dismiss()
    val visuals = ActionFeedbackVisuals(
      message = message,
      actionLabel = if (onUndo != null) undoLabel else null,
      duration = when {
        onUndo != null -> SnackbarDuration.Indefinite
        isError -> SnackbarDuration.Long
        else -> SnackbarDuration.Short
      },
    )
    job = scope.launch {
      val result = hostState.showSnackbar(visuals)
      if (result == SnackbarResult.ActionPerformed) onUndo?.invoke() else onDismissed?.invoke()
    }
  }

  fun dismiss() {
    job?.cancel()
    hostState.currentSnackbarData?.dismiss()
  }
}

private val LocalActionFeedback = staticCompositionLocalOf<ActionFeedbackState?> { null }

/** Owns the app's snackbar and draws it. Wrap the navigation root in this once. */
@Composable
fun ActionFeedbackProvider(content: @Composable () -> Unit) {
  val state = newActionFeedbackState()
  CompositionLocalProvider(LocalActionFeedback provides state) {
    Box(Modifier.fillMaxSize()) {
      content()
      ActionFeedbackHost(
        state = state,
        modifier = Modifier.align(Alignment.BottomCenter),
        avoidClearances = true,
      )
    }
  }
}

@Composable
fun rememberActionFeedbackState(): ActionFeedbackState =
  checkNotNull(LocalActionFeedback.current) { "ActionFeedbackProvider is missing" }

/**
 * A separate state for a bottom sheet, which draws above the app-wide host. Show it with
 * [ActionFeedbackSheetHost] inside the sheet.
 */
@Composable
fun rememberSheetActionFeedbackState(): ActionFeedbackState = newActionFeedbackState()

@Composable
fun ActionFeedbackSheetHost(state: ActionFeedbackState, modifier: Modifier = Modifier) {
  ActionFeedbackHost(state = state, modifier = modifier, avoidClearances = false)
}

@Composable
private fun newActionFeedbackState(): ActionFeedbackState {
  val scope = rememberCoroutineScope()
  val undoLabel = stringResource(R.string.mark_as_undo)
  return remember(scope, undoLabel) { ActionFeedbackState(scope, undoLabel) }
}

/** Put on a bottom bar or button so the snackbar sits above it while it is on screen. */
@Composable
fun Modifier.actionFeedbackClearance(): Modifier {
  val state = LocalActionFeedback.current ?: return this
  val key = remember { Any() }
  DisposableEffect(state, key) { onDispose { state.clearances.remove(key) } }
  return onGloballyPositioned { coordinates ->
    // Empty when scrolled off screen, e.g. on a neighbouring pager page.
    // Clipped bounds are needed here (onLayoutRectChanged only has unclipped ones): beside the
    // navigation rail, part of a neighbouring page would otherwise count as on screen.
    val visible = coordinates.boundsInRoot()
    val clearance =
      if (visible.isEmpty) {
        0
      } else {
        (coordinates.findRootCoordinates().size.height - visible.top).roundToInt().coerceAtLeast(0)
      }
    // Called for every position change; only a new height matters to the snackbar.
    if (state.clearances[key] != clearance) state.clearances[key] = clearance
  }
}

/**
 * Keeps the snackbar above the bars and buttons in [ActionFeedbackState.clearances]. Those are
 * measured in layout, so they are read in layout too, without recomposing the host.
 */
private class SnackbarPadding(
  private val state: ActionFeedbackState,
  private val margin: Dp,
  private val density: Density,
  private val navBar: PaddingValues,
) : PaddingValues {
  override fun calculateLeftPadding(layoutDirection: LayoutDirection): Dp = margin
  override fun calculateTopPadding(): Dp = 0.dp
  override fun calculateRightPadding(layoutDirection: LayoutDirection): Dp = margin
  override fun calculateBottomPadding(): Dp {
    val clearance = with(density) { (state.clearances.values.maxOrNull() ?: 0).toDp() }
    return margin + max(navBar.calculateBottomPadding(), clearance)
  }
}

/** The single place a stock M3 [Snackbar] is drawn. */
@Composable
private fun ActionFeedbackHost(
  state: ActionFeedbackState,
  modifier: Modifier,
  avoidClearances: Boolean,
) {
  val margin = MaterialTheme.spacing.medium
  val density = LocalDensity.current
  val navBar = WindowInsets.navigationBars.asPaddingValues()
  val padding = remember(state, avoidClearances, margin, density, navBar) {
    if (avoidClearances) SnackbarPadding(state, margin, density, navBar)
    else PaddingValues(start = margin, end = margin, bottom = margin)
  }
  SnackbarHost(
    hostState = state.hostState,
    modifier = modifier.padding(padding),
  ) { data -> Snackbar(snackbarData = data) }
}
