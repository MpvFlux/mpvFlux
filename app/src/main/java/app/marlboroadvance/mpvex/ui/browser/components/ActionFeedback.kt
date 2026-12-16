package app.marlboroadvance.mpvex.ui.browser.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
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
import kotlinx.coroutines.launch

// ---------------------------------------------------------------------------------------
// Shared action feedback: one M3 Snackbar for every video/folder action (mark, delete, hide...)
// ---------------------------------------------------------------------------------------

/** Snackbar payload: the message plus the icon and error flag the host needs to draw it. */
@Immutable
private class ActionFeedbackVisuals(
  override val message: String,
  override val actionLabel: String?,
  val icon: ImageVector,
  val isError: Boolean,
) : SnackbarVisuals {
  override val withDismissAction: Boolean = false
  override val duration: SnackbarDuration = SnackbarDuration.Long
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

  /** Undo must only be passed when the action is genuinely reversible. */
  fun show(
    message: String,
    icon: ImageVector,
    isError: Boolean = false,
    onUndo: (() -> Unit)? = null,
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
      if (result == SnackbarResult.ActionPerformed) onUndo?.invoke()
    }
  }

  fun dismiss() {
    job?.cancel()
    hostState.currentSnackbarData?.dismiss()
  }
}

@Composable
fun rememberActionFeedbackState(): ActionFeedbackState {
  val scope = rememberCoroutineScope()
  val undoLabel = stringResource(R.string.mark_as_undo)
  return remember(scope, undoLabel) { ActionFeedbackState(scope, undoLabel) }
}

/**
 * Draws the snackbar. Place it once per screen, outside any `if (selectionMode)` block, so the
 * message survives clearing the selection.
 */
@Composable
fun ActionFeedbackHost(state: ActionFeedbackState) {
  if (state.hostState.currentSnackbarData == null) return
  // Read outside the Popup: insets are not reliable inside a popup window.
  val navBarInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
  Popup(
    popupPositionProvider = BottomCenterOfWindow,
    properties = PopupProperties(focusable = false),
  ) {
    SnackbarHost(
      hostState = state.hostState,
      modifier = Modifier.padding(
        start = MaterialTheme.spacing.medium,
        end = MaterialTheme.spacing.medium,
        bottom = navBarInset + MaterialTheme.spacing.medium,
      ),
    ) { data ->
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
          shape = MaterialTheme.shapes.small,
          containerColor = container,
          contentColor = content,
          actionContentColor = content,
          action = data.visuals.actionLabel?.let { label ->
            { TextButton(onClick = { data.performAction() }, shapes = ButtonDefaults.shapes()) { Text(label) } }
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
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    }
  }
}

/** Pins the popup to the bottom centre of the window, wherever the host is composed. */
private object BottomCenterOfWindow : PopupPositionProvider {
  override fun calculatePosition(
    anchorBounds: IntRect,
    windowSize: IntSize,
    layoutDirection: LayoutDirection,
    popupContentSize: IntSize,
  ): IntOffset = IntOffset(
    x = (windowSize.width - popupContentSize.width) / 2,
    y = windowSize.height - popupContentSize.height,
  )
}
