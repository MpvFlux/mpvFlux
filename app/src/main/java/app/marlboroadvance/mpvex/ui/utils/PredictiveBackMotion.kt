package app.marlboroadvance.mpvex.ui.utils

import android.os.Build
import android.view.RoundedCorner
import android.view.View
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateSetOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavEntryDecorator
import androidx.navigation3.scene.Scene
import androidx.navigation3.scene.SceneDecoratorStrategy
import androidx.navigation3.scene.SceneInfo
import androidx.navigation3.scene.SceneState
import androidx.navigation3.scene.rememberNavigationEventState
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.NavigationEvent
import androidx.navigationevent.NavigationEventHandler
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.NavigationEventState
import androidx.navigationevent.compose.rememberNavigationEventDispatcherOwner
import app.marlboroadvance.mpvex.presentation.Screen
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sign
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Gesture progress to visible progress: quick at first, then slower (Android's own back curve). */
private val GESTURE_EASING = CubicBezierEasing(0.1f, 0.1f, 0f, 1f)
private const val MIN_SCALE = 0.85f
private val EDGE_GAP = 8.dp

/** Length of the ending after a completed gesture. */
internal const val BACK_COMMIT_MS = 250
private val COMMIT_DROP = 115.dp
private const val COMMIT_DROP_POWER = 3.4f
private const val COMMIT_FADE_START_MS = 25f
private const val COMMIT_FADE_END_MS = 125f

/** A cancelled gesture takes this long to return from full progress, and less from earlier. */
private const val FULL_CANCEL_MS = 1000

private const val SCRIM_ALPHA_LIGHT = 0.2f
private const val SCRIM_ALPHA_DARK = 0.8f
private const val SCRIM_FADE_MS = 233f

/**
 * Back gesture animation between screens, modelled on Android's back-to-home animation: the
 * current screen shrinks and follows the finger over the still, dimmed previous screen. Completing
 * the gesture drops and fades it; cancelling it returns the screen to full size.
 *
 * The position comes from here and not from NavDisplay's transition, because that one only knows
 * the progress of the gesture. NavDisplay is told that a gesture is in progress ([navDisplayInput])
 * from the first touch until the cancel animation is over, always at progress 0. So it keeps both
 * screens on display without recomposing as the finger moves, and after a completed gesture it
 * plays all of [NavMotionSpecs.gesturePop], which keeps the leaving screen for [BACK_COMMIT_MS].
 *
 * The moving values are only read while drawing ([predictiveBackLayer]).
 */
@Stable
class PredictiveBackMotion internal constructor(
  private val scope: CoroutineScope,
  private val view: View,
) {
  /** Where the leaving screen is. Keeps its last position after the gesture completes. */
  private class Pose(val leavingKey: Any, val revealedKey: Any, val cornerRadius: Float) {
    /** Gesture progress from 0 to 1, before easing. */
    var progress by mutableFloatStateOf(0f)

    /** Sideways direction: 1 is right, -1 is left. In between only while a new gesture takes over. */
    var side by mutableFloatStateOf(0f)

    /** How far the screen follows the finger up (-1) or down (1), as a part of the free space. */
    var vertical by mutableFloatStateOf(0f)
  }

  /** The ending of a completed gesture. */
  private class Ending(val pose: Pose) {
    val elapsedMs = Animatable(0f)
    var isOver = false
    var isScreenGone = false
  }

  /** The gesture that is being made or cancelled. */
  private var pose by mutableStateOf<Pose?>(null)

  /** More than one when the next gesture completes before the last ending is over. */
  private val endings = mutableStateListOf<Ending>()

  /**
   * The screens and scenes on display. NavDisplay needs a few frames to show the previous screen, so
   * the leaving one stays put until then, or it would uncover an empty window.
   */
  private val shownKeys = mutableStateSetOf<Any>()

  private var cancelJob: Job? = null

  // The current touch, and the position that it started from.
  private var isTouching = false
  private var startTouchY = 0f
  private var startProgress = 0f
  private var startSide = 0f
  private var startVertical = 0f

  private var sceneState: SceneState<Screen>? = null
  private var popScreen: () -> Unit = {}

  internal val navDisplayInput = DirectNavigationEventInput()

  /** Receives the real back events. */
  internal val backHandler =
    object : NavigationEventHandler<NavigationEventInfo>(NavigationEventInfo.None, isBackEnabled = false) {
      override fun onBackStarted(event: NavigationEvent) = onTouch(event)

      override fun onBackProgressed(event: NavigationEvent) = onTouch(event)

      override fun onBackCancelled() = onCancelled()

      override fun onBackCompleted() = onCompleted()
    }

  /** True if [scene] is leaving because of a completed back gesture, not a button. */
  internal fun isLeavingByGesture(scene: Scene<*>): Boolean = endings.any { it.pose.leavingKey == scene.key }

  internal fun onScenesChanged(state: SceneState<Screen>, pop: () -> Unit) {
    sceneState = state
    popScreen = pop
    backHandler.isBackEnabled = state.currentScene.previousEntries.isNotEmpty()

    val currentKey = state.currentScene.key
    endings.removeAll { it.pose.leavingKey == currentKey }
    // The screen was closed or covered by the app itself during a gesture.
    val moving = pose ?: return
    when (currentKey) {
      moving.leavingKey -> Unit
      moving.revealedKey -> startEnding(moving)
      else -> {
        cancelJob?.cancel()
        pose = null
        navDisplayInput.backCancelled()
      }
    }
  }

  internal fun onScreenShown(key: Any) {
    shownKeys += key
  }

  internal fun onScreenRemoved(key: Any) {
    shownKeys -= key
    endings.removeAll {
      if (it.pose.leavingKey == key) it.isScreenGone = true
      it.isScreenGone && it.isOver
    }
  }

  private fun onTouch(event: NavigationEvent) {
    if (!isTouching) startTouch(event)
    val moving = pose
    if (!isTouching || moving == null) return

    // A new gesture continues from where the screen is, so that taking over doesn't make it jump.
    val eased = GESTURE_EASING.transform(event.progress.coerceIn(0f, 1f))
    moving.progress = startProgress + (1f - startProgress) * event.progress.coerceIn(0f, 1f)
    moving.side = startSide + (sideOf(event) - startSide) * eased

    val halfHeight = view.height / 2f
    if (halfHeight > 0f) {
      val dragY = event.touchY - startTouchY
      val ratio = min(halfHeight, abs(dragY)) / halfHeight
      val follow = (1f - (1f - ratio) * (1f - ratio)) * sign(dragY)
      moving.vertical = (startVertical * (1f - eased) + follow).coerceIn(-1f, 1f)
    }
  }

  private fun startTouch(event: NavigationEvent) {
    // The back button can also send a start event, but without a touch position.
    val isSwipe =
      event.swipeEdge != NavigationEvent.EDGE_NONE &&
        event.touchX.isFinite() &&
        event.touchY.isFinite() &&
        (event.touchX != 0f || event.touchY != 0f)
    if (!isSwipe) return

    val current = sceneState?.currentScene ?: return
    val previous = sceneState?.previousScenes?.lastOrNull() ?: return
    // Same key: one scene with panes, which animates itself. Already leaving: the next screen has
    // not been composed yet, so the gesture joins on a later event.
    if (current.key == previous.key || isLeavingByGesture(current)) return

    cancelJob?.cancel()
    isTouching = true
    startTouchY = event.touchY
    val moving = pose
    if (moving == null) {
      pose = Pose(current.key, previous.key, view.displayCornerRadius())
      startProgress = 0f
      startSide = sideOf(event)
      startVertical = 0f
      navDisplayInput.backStarted(NavigationEvent(swipeEdge = event.swipeEdge))
    } else {
      startProgress = moving.progress
      startSide = moving.side
      startVertical = moving.vertical
    }
  }

  private fun onCancelled() {
    if (!isTouching) return
    isTouching = false
    val moving = pose ?: return
    cancelJob = scope.launch {
      animate(
        initialValue = moving.progress,
        targetValue = 0f,
        animationSpec = tween((moving.progress * FULL_CANCEL_MS).toInt()),
      ) { value, _ -> moving.progress = value }
      pose = null
      navDisplayInput.backCancelled()
    }
  }

  private fun onCompleted() {
    val wasTouching = isTouching
    isTouching = false
    val moving = pose
    if (moving != null) {
      // Also for the back button during the cancel animation, which then ends from there.
      startEnding(moving)
    } else if (wasTouching) {
      // The app closed or covered this screen during the gesture, so there is nothing left to close.
      return
    }
    popScreen()
  }

  private fun startEnding(moving: Pose) {
    cancelJob?.cancel()
    val ending = Ending(moving)
    endings += ending
    pose = null
    navDisplayInput.backCompleted()
    scope.launch {
      snapshotFlow { moving.revealedKey in shownKeys }.first { it }
      ending.elapsedMs.animateTo(BACK_COMMIT_MS.toFloat(), tween(BACK_COMMIT_MS, easing = LinearEasing))
      ending.isOver = true
      // Until the screen is gone it stays here, or it would show again for a moment.
      if (ending.isScreenGone) endings -= ending
    }
  }

  private fun sideOf(event: NavigationEvent): Float = if (event.swipeEdge == NavigationEvent.EDGE_RIGHT) -1f else 1f

  /** Places the screen or scene [key]. Does nothing unless it is leaving. */
  internal fun GraphicsLayerScope.applyPose(key: Any) {
    val ending = endings.firstOrNull { it.pose.leavingKey == key }
    val pose = ending?.pose ?: pose?.takeIf { it.leavingKey == key } ?: return
    if (pose.revealedKey !in shownKeys) return

    val eased = GESTURE_EASING.transform(pose.progress)
    val scale = 1f - (1f - MIN_SCALE) * eased
    val gap = EDGE_GAP.toPx()
    scaleX = scale
    scaleY = scale
    translationX = pose.side * eased * max(0f, size.width * (1f - MIN_SCALE) / 2f - gap)
    translationY = pose.vertical * max(0f, size.height * (1f - scale) / 2f - gap)
    shape = RoundedCornerShape(pose.cornerRadius * eased / scale)
    clip = true
    compositingStrategy = CompositingStrategy.Offscreen

    if (ending != null) {
      val elapsedMs = ending.elapsedMs.value
      translationY += COMMIT_DROP.toPx() * (1f - (1f - elapsedMs / BACK_COMMIT_MS).pow(COMMIT_DROP_POWER))
      alpha = 1f - ((elapsedMs - COMMIT_FADE_START_MS) / (COMMIT_FADE_END_MS - COMMIT_FADE_START_MS)).coerceIn(0f, 1f)
    }
  }

  /** How strong the scrim over [key] is, from 0 to 1. */
  internal fun scrimFraction(key: Any): Float {
    if (pose?.revealedKey == key) return 1f
    val ending = endings.lastOrNull { it.pose.revealedKey == key } ?: return 0f
    return 1f - EaseInOut.transform((ending.elapsedMs.value / SCRIM_FADE_MS).coerceIn(0f, 1f))
  }
}

@Composable
fun rememberPredictiveBackMotion(): PredictiveBackMotion {
  val scope = rememberCoroutineScope()
  val view = LocalView.current
  return remember(scope, view) { PredictiveBackMotion(scope, view) }
}

/**
 * Handles back for the screens in [sceneState]. Pass the result to NavDisplay. Call this before
 * NavDisplay, so that back handlers inside the screens (selection, search) come first.
 *
 * @param pop closes one back stack entry.
 */
@Composable
fun rememberPredictiveBackState(
  motion: PredictiveBackMotion,
  sceneState: SceneState<Screen>,
  pop: () -> Unit,
): NavigationEventState<SceneInfo<Screen>> {
  SideEffect {
    motion.onScenesChanged(sceneState) {
      repeat(sceneState.entries.size - sceneState.currentScene.previousEntries.size) { pop() }
    }
  }

  val dispatcher = checkNotNull(LocalNavigationEventDispatcherOwner.current).navigationEventDispatcher
  DisposableEffect(dispatcher, motion) {
    dispatcher.addHandler(motion.backHandler)
    onDispose { motion.backHandler.remove() }
  }

  // NavDisplay reads the gesture from a NavigationEventState, which only a dispatcher can change.
  // This one is separate from the system's and only gets what PredictiveBackMotion sends.
  val navDisplayState = rememberNavigationEventState(sceneState)
  val navDisplayDispatcher = rememberNavigationEventDispatcherOwner(parent = null)
  CompositionLocalProvider(LocalNavigationEventDispatcherOwner provides navDisplayDispatcher) {
    NavigationBackHandler(state = navDisplayState, onBackCompleted = {})
  }
  DisposableEffect(navDisplayDispatcher, motion) {
    navDisplayDispatcher.navigationEventDispatcher.addInput(motion.navDisplayInput)
    onDispose { navDisplayDispatcher.navigationEventDispatcher.removeInput(motion.navDisplayInput) }
  }
  return navDisplayState
}

/** Lets [motion] move each screen that fills the window. */
@Composable
fun rememberPredictiveBackEntryDecorator(motion: PredictiveBackMotion): NavEntryDecorator<Screen> =
  remember(motion) {
    // A screen that is alone in its scene has the scene's key. The key of a pane never matches.
    NavEntryDecorator { entry -> PredictiveBackScreen(motion, entry.contentKey) { entry.Content() } }
  }

/** Lets [motion] move the two-pane settings as one, instead of each pane by itself. */
@Composable
fun rememberPredictiveBackSceneDecorator(motion: PredictiveBackMotion): SceneDecoratorStrategy<Screen> =
  remember(motion) {
    SceneDecoratorStrategy { scene ->
      if (scene.entries.singleOrNull()?.contentKey == scene.key) scene else PredictiveBackPaneScene(scene, motion)
    }
  }

private class PredictiveBackPaneScene(
  private val scene: Scene<Screen>,
  private val motion: PredictiveBackMotion,
) : Scene<Screen> by scene {
  override val content: @Composable () -> Unit = {
    PredictiveBackScreen(motion, scene.key) {
      // An empty pane has no background of its own, and the previous screen would show through it.
      Box(Modifier.background(MaterialTheme.colorScheme.surface), propagateMinConstraints = true) { scene.content() }
    }
  }

  override fun equals(other: Any?): Boolean = other is PredictiveBackPaneScene && scene == other.scene

  override fun hashCode(): Int = scene.hashCode()
}

@Composable
private fun PredictiveBackScreen(motion: PredictiveBackMotion, key: Any, content: @Composable () -> Unit) {
  val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
  DisposableEffect(motion, key) {
    motion.onScreenShown(key)
    onDispose { motion.onScreenRemoved(key) }
  }
  Box(
    modifier = Modifier.predictiveBackLayer(motion, key, if (isDark) SCRIM_ALPHA_DARK else SCRIM_ALPHA_LIGHT),
    propagateMinConstraints = true,
  ) {
    content()
  }
}

private fun Modifier.predictiveBackLayer(motion: PredictiveBackMotion, key: Any, scrimAlpha: Float): Modifier =
  graphicsLayer { with(motion) { applyPose(key) } }
    .drawWithContent {
      drawContent()
      val scrim = motion.scrimFraction(key)
      if (scrim > 0f) drawRect(Color.Black, alpha = scrimAlpha * scrim)
    }

/** The corner radius of the display in pixels, or 0 if it is square, unknown or not at the window's corners. */
private fun View.displayCornerRadius(): Float =
  if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) largestRoundedCorner() else 0f

@RequiresApi(Build.VERSION_CODES.S)
private fun View.largestRoundedCorner(): Float {
  val insets = rootWindowInsets ?: return 0f
  return intArrayOf(
    RoundedCorner.POSITION_TOP_LEFT,
    RoundedCorner.POSITION_TOP_RIGHT,
    RoundedCorner.POSITION_BOTTOM_RIGHT,
    RoundedCorner.POSITION_BOTTOM_LEFT,
  ).maxOf { insets.getRoundedCorner(it)?.radius ?: 0 }.toFloat()
}
