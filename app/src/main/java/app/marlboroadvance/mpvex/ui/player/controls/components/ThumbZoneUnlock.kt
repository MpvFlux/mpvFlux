package app.marlboroadvance.mpvex.ui.player.controls.components

import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.text.BasicText
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.ui.player.controls.GlassWeight
import app.marlboroadvance.mpvex.ui.player.controls.LocalPlayerButtonsClickEvent
import app.marlboroadvance.mpvex.ui.player.controls.playerChromeContentColor
import app.marlboroadvance.mpvex.ui.player.controls.playerControlsEnterAnimationSpec
import app.marlboroadvance.mpvex.ui.player.controls.playerControlsExitAnimationSpec
import app.marlboroadvance.mpvex.ui.player.controls.playerGlass
import app.marlboroadvance.mpvex.ui.theme.IconSize
import app.marlboroadvance.mpvex.ui.theme.LocalPlayerControlShape
import app.marlboroadvance.mpvex.ui.theme.spacing
import kotlinx.coroutines.delay

/** Hold time needed to unlock. */
private const val HOLD_TO_UNLOCK_MS = 800

/** Time the success state (open-lock icon) is shown before the locked UI is dismissed. */
private const val SUCCESS_SETTLE_MS = 220L

private const val PRESSED_SCALE = 0.96f
private const val NANOS_PER_MS = 1_000_000f

/**
 * Hold-to-unlock pill for the locked player, shown within thumb reach at the bottom of the
 * screen (see PlayerControls). It uses the same Strong player glass as Prev/Next
 * (PlayerChromeStyle) and obeys [hideBackground] like every other control: with it on, only
 * the glyph and label are drawn. It auto-hides with the other controls; pressing it restarts
 * the auto-hide timer so it never disappears during a hold.
 *
 * Pressing scales the pill to 96% with a light haptic tick and fills it from the left,
 * linearly, over 800 ms (with [hideBackground] on, a thin bar fills instead). Releasing early
 * rewinds the fill; a quick tap does nothing. On completion a strong haptic fires, the pill
 * fills with primaryContainer while the icon switches to the open lock, and [onUnlock] is
 * called once the short success state has been seen, so the parent's fade-out doesn't cut it
 * off. Accessibility services unlock with their normal click action.
 */
@Composable
fun ThumbZoneUnlock(
  onUnlock: () -> Unit,
  hideBackground: Boolean,
  modifier: Modifier = Modifier,
) {
  val haptic = LocalHapticFeedback.current
  // Restarts the player's auto-hide timer, so the pill can't fade out mid-hold.
  val resetAutoHide = LocalPlayerButtonsClickEvent.current
  val currentOnUnlock by rememberUpdatedState(onUnlock)
  val label = stringResource(R.string.player_hold_to_unlock)

  var isPressed by remember { mutableStateOf(false) }
  var isUnlocked by remember { mutableStateOf(false) }
  val progress = remember { Animatable(0f) }

  val successFillAlpha by animateFloatAsState(
    targetValue = if (isUnlocked) 1f else 0f,
    animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
    label = "UnlockSuccessFill",
  )
  val fillColor = MaterialTheme.colorScheme.primaryContainer
  val barColor = MaterialTheme.colorScheme.primary
  // Read while drawing by the icon and the label, so the change doesn't recompose the pill.
  val contentColor = animateColorAsState(
    targetValue = if (isUnlocked) {
      MaterialTheme.colorScheme.onPrimaryContainer
    } else {
      playerChromeContentColor(hideBackground)
    },
    animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
    label = "UnlockContentColor",
  )
  val barHeight = MaterialTheme.spacing.extraSmall
  val barInset = MaterialTheme.spacing.large

  // Hold timer. Cancelled (and so never unlocks) as soon as isPressed goes false. Progress is
  // stepped from the frame clock, not animated, so the system "remove animations" setting
  // can't shorten the hold.
  LaunchedEffect(isPressed) {
    if (isUnlocked) return@LaunchedEffect
    if (isPressed) {
      haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
      // Continues from whatever is left if a new press starts while still rewinding.
      val start = progress.value
      val startNanos = withFrameNanos { it }
      while (progress.value < 1f) {
        val elapsedMs = (withFrameNanos { it } - startNanos) / NANOS_PER_MS
        progress.snapTo((start + elapsedMs / HOLD_TO_UNLOCK_MS).coerceAtMost(1f))
      }
      isUnlocked = true
    } else {
      progress.animateTo(0f)
    }
  }

  // Success: show the open lock briefly, then hand off to the parent, which fades this
  // pill out and restores the controls. isUnlocked guards against repeat callbacks.
  LaunchedEffect(isUnlocked) {
    if (!isUnlocked) return@LaunchedEffect
    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    delay(SUCCESS_SETTLE_MS)
    currentOnUnlock()
    // Normally the parent removes this composable after its exit fade. If the player is
    // re-locked before that finishes, the same instance is reused, so return to the
    // initial locked state once the fade is over.
    delay(PARENT_EXIT_MS)
    isUnlocked = false
    isPressed = false
    progress.snapTo(0f)
  }

  val pillScale by animateFloatAsState(
    targetValue = if (isPressed && !isUnlocked) PRESSED_SCALE else 1f,
    animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
    label = "UnlockPillScale",
  )

  Row(
    modifier = modifier
      .graphicsLayer {
        scaleX = pillScale
        scaleY = pillScale
      }
      .heightIn(min = MaterialTheme.spacing.largest)
      // Same Strong glass (fill + rim) as Prev/Next. playerGlass clips to the shape
      // itself; with hideBackground on it only clips, so nothing is drawn.
      .playerGlass(LocalPlayerControlShape.current.shape, hideBackground, GlassWeight.Strong)
      .drawBehind {
        if (successFillAlpha > 0f) {
          drawRect(color = fillColor, alpha = successFillAlpha.coerceIn(0f, 1f))
        }
        val p = progress.value
        if (p <= 0f || isUnlocked) return@drawBehind
        if (hideBackground) {
          // No pill to fill, so the progress is a bar under the label.
          val inset = barInset.toPx()
          val height = barHeight.toPx()
          drawRoundRect(
            color = barColor,
            topLeft = Offset(inset, size.height - height),
            size = Size((size.width - inset * 2) * p, height),
            cornerRadius = CornerRadius(height / 2),
          )
        } else {
          drawRect(color = fillColor, size = Size(size.width * p, size.height))
        }
      }
      .pointerInput(isUnlocked) {
        if (isUnlocked) return@pointerInput
        detectTapGestures(
          onPress = {
            resetAutoHide()
            isPressed = true
            // tryAwaitRelease returns false (instead of throwing) when the gesture is
            // cancelled; either way the hold ends here.
            try {
              tryAwaitRelease()
            } finally {
              isPressed = false
            }
          },
        )
      }
      .semantics(mergeDescendants = true) {
        role = Role.Button
        onClick(label = label) {
          resetAutoHide()
          isUnlocked = true
          true
        }
      }
      .padding(horizontal = MaterialTheme.spacing.large, vertical = MaterialTheme.spacing.smaller),
    horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    AnimatedContent(
      targetState = isUnlocked,
      transitionSpec = {
        (
          fadeIn(playerControlsEnterAnimationSpec()) +
            scaleIn(initialScale = 0.85f, animationSpec = playerControlsEnterAnimationSpec())
          ).togetherWith(fadeOut(playerControlsExitAnimationSpec()))
      },
      label = "UnlockIconTransition",
    ) { unlocked ->
      Box(contentAlignment = Alignment.Center) {
        Icon(
          painter = painterResource(
            if (unlocked) R.drawable.ic_sym_lock_open_fill else R.drawable.ic_sym_lock,
          ),
          contentDescription = null,
          tint = { contentColor.value },
          modifier = Modifier.size(IconSize.medium),
        )
      }
    }
    BasicText(
      text = label,
      style = MaterialTheme.typography.titleMediumEmphasized,
      color = { contentColor.value },
      maxLines = 2,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

/** Slightly longer than playerControlsExitAnimationSpec(), the parent's fade-out. */
private const val PARENT_EXIT_MS = 450L
