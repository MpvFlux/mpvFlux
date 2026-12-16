package app.marlboroadvance.mpvex.ui.browser.components

import androidx.compose.material3.SnackbarData
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SnackbarVisuals
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.ui.theme.spacing
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

// ---------------------------------------------------------------------------------------
// Shared action feedback: one M3 Snackbar for the whole app, drawn once by ActionFeedbackProvider
// ---------------------------------------------------------------------------------------

/** Snackbar payload: the message plus the icon and error flag the host needs to draw it. */
@Immutable
private class ActionFeedbackVisuals(
  override val message: String,
  override val actionLabel: String?,
  val icon: ImageVector,
  val isError: Boolean,
) : SnackbarVisuals {
  // Undo stays until it is used or closed; errors are shown longer than confirmations.
  override val withDismissAction: Boolean = actionLabel != null
  override val duration: SnackbarDuration =
    when {
      actionLabel != null -> SnackbarDuration.Indefinite
      isError -> SnackbarDuration.Long
      else -> SnackbarDuration.Short
    }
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

  /** Undo must only be passed when the action is genuinely reversible. */
  fun show(
    message: String,
    icon: ImageVector,
    isError: Boolean = false,
    onUndo: (() -> Unit)? = null,
    onDismissed: (() -> Unit)? = null,
  ) {
    job?.cancel()
    hostState.currentSnackbarData?.dismiss()
    val visuals = ActionFeedbackVisuals(
      message = message,
      actionLabel = if (onUndo != null) undoLabel else null,
      icon = icon,
      isError = isError,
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
    content()
    ActionFeedbackHost(state)
  }
}

@Composable
fun rememberActionFeedbackState(): ActionFeedbackState =
  checkNotNull(LocalActionFeedback.current) { "ActionFeedbackProvider is missing" }

/**
 * A separate snackbar for a bottom sheet, which draws above the app-wide one. Show it with
 * [ActionFeedbackSheetHost] inside the sheet.
 */
@Composable
fun rememberSheetActionFeedbackState(): ActionFeedbackState = newActionFeedbackState()

@Composable
fun ActionFeedbackSheetHost(state: ActionFeedbackState, modifier: Modifier = Modifier) {
  SnackbarHost(
    hostState = state.hostState,
    modifier = modifier.padding(MaterialTheme.spacing.medium),
  ) { data -> ActionSnackbar(data) }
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
    val visible = coordinates.boundsInRoot()
    state.clearances[key] =
      if (visible.isEmpty) {
        0
      } else {
        (coordinates.findRootCoordinates().size.height - visible.top).roundToInt().coerceAtLeast(0)
      }
  }
}

@Composable
private fun ActionFeedbackHost(state: ActionFeedbackState) {
  val hasMessage = state.hostState.currentSnackbarData != null
  // The popup outlives the message briefly so the exit animation can play.
  var popupShown by remember { mutableStateOf(false) }
  LaunchedEffect(hasMessage) {
    if (!hasMessage) delay(EXIT_ANIMATION_MILLIS)
    popupShown = hasMessage
  }
  if (!hasMessage && !popupShown) return
  // Read outside the Popup: insets are not reliable inside a popup window.
  val navBarInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
  val navBarInsetPx = with(LocalDensity.current) { navBarInset.roundToPx() }
  // The popup is moved up rather than padded, so it never covers touches on what is below it.
  val bottomPx = maxOf(navBarInsetPx, state.clearances.values.maxOrNull() ?: 0)
  Popup(
    popupPositionProvider = remember(bottomPx) { BottomCenterOfWindow(bottomPx) },
    properties = PopupProperties(focusable = false),
  ) {
    SnackbarHost(
      hostState = state.hostState,
      modifier = Modifier.padding(
        start = MaterialTheme.spacing.medium,
        end = MaterialTheme.spacing.medium,
        bottom = MaterialTheme.spacing.medium,
      ),
    ) { data -> ActionSnackbar(data) }
  }
}

@Composable
private fun ActionSnackbar(data: SnackbarData) {
  val visuals = data.visuals as? ActionFeedbackVisuals
  val isError = visuals?.isError == true
  val container = if (isError) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer
  val content = if (isError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSecondaryContainer
  val swipeState = rememberSwipeToDismissBoxState()
  // A completed swipe in either direction dismisses; the popup closes once the data is gone.
  LaunchedEffect(swipeState.currentValue) {
    if (swipeState.currentValue != SwipeToDismissBoxValue.Settled) data.dismiss()
  }
  SwipeToDismissBox(
    state = swipeState,
    backgroundContent = { Box(Modifier) },
  ) {
    Snackbar(
      shape = MaterialTheme.shapes.extraSmall,
      containerColor = container,
      contentColor = content,
      dismissActionContentColor = content,
      action = data.visuals.actionLabel?.let { label ->
        { TextButton(onClick = { data.performAction() }, shapes = ButtonDefaults.shapes()) { Text(label) } }
      },
      dismissAction = if (data.visuals.withDismissAction) {
        {
          IconButton(onClick = { data.dismiss() }, shapes = IconButtonDefaults.shapes()) {
            Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.dismiss))
          }
        }
      } else {
        null
      },
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
      ) {
        if (visuals != null) {
          Icon(imageVector = visuals.icon, contentDescription = null)
        }
        Text(
          text = data.visuals.message,
          style = MaterialTheme.typography.bodyMedium,
          // Errors carry the cause, so they get more room before being cut off.
          maxLines = if (isError) 4 else 2,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

/** Longer than the SnackbarHost fade-out. */
private const val EXIT_ANIMATION_MILLIS = 500L

/** Pins the popup to the bottom centre of the window, [bottomPx] above its edge. */
private class BottomCenterOfWindow(private val bottomPx: Int) : PopupPositionProvider {
  override fun calculatePosition(
    anchorBounds: IntRect,
    windowSize: IntSize,
    layoutDirection: LayoutDirection,
    popupContentSize: IntSize,
  ): IntOffset = IntOffset(
    x = (windowSize.width - popupContentSize.width) / 2,
    y = windowSize.height - popupContentSize.height - bottomPx,
  )
}
