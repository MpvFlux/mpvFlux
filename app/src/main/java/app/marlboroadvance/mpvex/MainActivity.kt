package app.marlboroadvance.mpvex

import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideIn
import androidx.compose.animation.slideOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.material3.adaptive.layout.calculatePaneScaffoldDirective
import androidx.compose.material3.adaptive.navigation3.rememberListDetailSceneStrategy
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import androidx.navigation3.ui.NavDisplay
import androidx.navigationevent.NavigationEvent
import app.marlboroadvance.mpvex.preferences.AppearancePreferences
import app.marlboroadvance.mpvex.preferences.preference.collectAsState
import app.marlboroadvance.mpvex.presentation.Screen
import app.marlboroadvance.mpvex.ui.preferences.settingsPaneMetadata
import app.marlboroadvance.mpvex.ui.browser.MainScreen
import app.marlboroadvance.mpvex.ui.theme.DarkMode
import app.marlboroadvance.mpvex.ui.theme.MpvexTheme
import app.marlboroadvance.mpvex.ui.utils.LocalBackStack
import app.marlboroadvance.mpvex.utils.permission.PermissionUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.withContext
import org.koin.android.ext.android.inject

// Added correct import for Navigation3 Scene
import androidx.navigation3.scene.Scene

/** M3 shared-axis X: total length of a push/pop transition. */
private const val NAV_TRANSITION_DURATION_MS = 300

/** Fade-through split: the outgoing screen fades out first, then the incoming fades in. */
private const val NAV_FADE_OUT_MS = 90
private const val NAV_FADE_IN_MS = NAV_TRANSITION_DURATION_MS - NAV_FADE_OUT_MS

/** Shared-axis slide distance: a short nudge, not a full-width push. */
private val NAV_SLIDE_DISTANCE = 30.dp

/** M3 emphasized-decelerate easing (0.05, 0.7, 0.1, 1). */
private val EmphasizedDecelerateEasing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)

/** Minimum gap between handled back presses (matches the navigation transition). */
private const val BACK_DEBOUNCE_MS = NAV_TRANSITION_DURATION_MS.toLong()

/** Length of the predictive-back pop timeline that gesture progress seeks through. */
private const val PREDICTIVE_BACK_DURATION_MS = 300

/** Share of that timeline used by the held gesture; the rest is the slide-off after release. */
private const val PREDICTIVE_BACK_HOLD_FRACTION = 0.85f

/** Outgoing screen size at the end of the held gesture. */
private const val PREDICTIVE_BACK_SCALE = 0.9f

/** How far (fraction of window width) the outgoing screen drifts toward the swipe direction. */
private const val PREDICTIVE_BACK_DRIFT_FRACTION = 0.1f

/** Parallax (fraction of window width) of the screen underneath as it settles into place. */
private const val PREDICTIVE_BACK_PARALLAX_FRACTION = 0.05f

/** Corner radius of the outgoing screen while it shrinks into a card. */
private val PREDICTIVE_BACK_CORNER = 28.dp

private val PREDICTIVE_BACK_HOLD_MS =
  (PREDICTIVE_BACK_DURATION_MS * PREDICTIVE_BACK_HOLD_FRACTION).toInt()

/**
 * Guarded "go back": pops one screen, never the root; at root moves the app to the background.
 * Use this instead of calling removeLastOrNull() on the back stack.
 */
val LocalSafeBack = compositionLocalOf<() -> Unit> { {} }

/**
 * Main entry point for the application
 */
class MainActivity : ComponentActivity() {
  private val appearancePreferences by inject<AppearancePreferences>()
  private val thumbnailRepository by inject<app.marlboroadvance.mpvex.domain.thumbnail.ThumbnailRepository>()
  private val updateManager by inject<app.marlboroadvance.mpvex.update.UpdateManager>()

  // Create a coroutine scope tied to the activity lifecycle
  private val activityScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

  // Register the ActivityResultLauncher at class level
  private val mediaAccessLauncher = registerForActivityResult(
    ActivityResultContracts.StartIntentSenderForResult()
  ) { result ->
    PermissionUtils.handleMediaAccessResult(result.resultCode)
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    
    PermissionUtils.setMediaAccessLauncher(mediaAccessLauncher)

    // Storage-wide media scan (rate-limited to once every 12 h). Started here rather than in
    // App.onCreate so that opening a video straight from another app doesn't scan storage.
    (application as? App)?.runLaunchMediaScanIfDue()

    setContent {
      // Set up theme and edge-to-edge display
      val dark by appearancePreferences.darkMode.collectAsState()
      val systemInDarkTheme = isSystemInDarkTheme()
      
      // MEMOIZED: Stabilize isDarkMode calculation
      val isDarkMode = remember(dark, systemInDarkTheme) {
        dark == DarkMode.Dark || (dark == DarkMode.System && systemInDarkTheme)
      }

      // LAUNCHED EFFECT: Only trigger edge-to-edge update when theme changes.
      // This stops SurfaceFlinger spam caused by redundant window transactions.
      LaunchedEffect(isDarkMode) {
        enableEdgeToEdge(
          statusBarStyle = SystemBarStyle.auto(
            lightScrim = Color.White.toArgb(),
            darkScrim = Color.Transparent.toArgb(),
          ) { isDarkMode },
          navigationBarStyle = SystemBarStyle.auto(
            lightScrim = Color.White.toArgb(),
            darkScrim = Color.Transparent.toArgb(),
          ) { isDarkMode }
        )
      }

      MpvexTheme {
        Surface {
          Navigator()
        }
      }
    }
  }

  override fun onStart() {
    super.onStart()
    app.marlboroadvance.mpvex.utils.media.MediaStoreWatcher.start(this)
    // Continue folder thumbnail batches paused while a video was playing.
    thumbnailRepository.resumeFolderGeneration()
    // One small request to GitHub per app launch (only if auto-check is on).
    updateManager.checkIfDue()
  }

  override fun onNewIntent(intent: android.content.Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
  }

  override fun onStop() {
    app.marlboroadvance.mpvex.utils.media.MediaStoreWatcher.stop(this)
    // Player opened or app in background: don't decode thumbnails alongside playback.
    thumbnailRepository.pauseFolderGeneration()
    super.onStop()
  }

  override fun onDestroy() {
    try {
      super.onDestroy()
    } catch (e: Exception) {
      Log.e("MainActivity", "Error during onDestroy", e)
    }
  }

  /**
   * Navigator that handles screen transitions and provides shared states
   */
  @OptIn(ExperimentalMaterial3AdaptiveApi::class)
  @Composable
  fun Navigator() {
    val backstack = rememberNavBackStack(MainScreen)

    @Suppress("UNCHECKED_CAST")
    val typedBackstack = backstack as NavBackStack<Screen>

    // RESTORE GUARD: an empty stack (NavDisplay would crash) or a stack that doesn't start
    // with MainScreen (stale/invalid restored state) is reset to the root.
    if (typedBackstack.firstOrNull() != MainScreen) {
      typedBackstack.clear()
      typedBackstack.add(MainScreen)
    }

    // SAFE BACK: never pops the root; at root the app moves to the background instead.
    // Taps closer together than the transition time are ignored so one tap pops one screen.
    val lastBackAt = remember { longArrayOf(0L) }
    val safeBack: () -> Unit = remember(typedBackstack) {
      {
        val now = SystemClock.uptimeMillis()
        if (now - lastBackAt[0] >= BACK_DEBOUNCE_MS) {
          lastBackAt[0] = now
          if (typedBackstack.size > 1) {
            typedBackstack.removeLastOrNull()
          } else {
            moveTaskToBack(true)
          }
        }
      }
    }

    // At root NavDisplay's own handler is disabled, so system back/gesture would finish the
    // activity. Screen-level selection BackHandlers are composed deeper and keep priority.
    BackHandler(enabled = typedBackstack.size <= 1) { safeBack() }

    // M3 shared-axis X. Both screens slide a short distance together (emphasized decelerate);
    // the opacity is a fade-through so the two screens are never half-visible at once.
    // direction = +1 for push (content moves left), -1 for pop (content moves right).
    val slideDistancePx = with(LocalDensity.current) { NAV_SLIDE_DISTANCE.roundToPx() }
    val sharedAxisX = remember(slideDistancePx) {
      { direction: Int ->
        val slideSpec = tween<IntOffset>(NAV_TRANSITION_DURATION_MS, easing = EmphasizedDecelerateEasing)
        (
          fadeIn(tween(NAV_FADE_IN_MS, delayMillis = NAV_FADE_OUT_MS, easing = LinearOutSlowInEasing)) +
            slideIn(slideSpec) { IntOffset(slideDistancePx * direction, 0) }
        ) togetherWith (
          fadeOut(tween(NAV_FADE_OUT_MS, easing = FastOutLinearInEasing)) +
            slideOut(slideSpec) { IntOffset(-slideDistancePx * direction, 0) }
        )
      }
    }

    // MEMOIZED: Navigation Transitions to keep UI transactions stable.
    val popTransitionSpec = remember(sharedAxisX) {
      { _: AnimatedContentTransitionScope<Scene<Screen>> -> sharedAxisX(-1) }
    }

    val transitionSpec = remember(sharedAxisX) {
      { _: AnimatedContentTransitionScope<Scene<Screen>> -> sharedAxisX(1) }
    }

    // Predictive back (Pixel style). NavDisplay seeks this timeline with gesture progress and
    // keeps the outgoing screen above the previous one, which stays underneath at full size
    // and settles in from a small parallax offset.
    // 0 → hold point (held gesture): shrink to 90% and drift toward the swipe direction, linear
    //   so the card tracks the finger. Rounded corners come from PredictiveBackCard.
    // hold point → end (after release): slide fully off screen in the same direction.
    // Cancelling runs the timeline back to 0, restoring the screen.
    val windowWidthPx = LocalWindowInfo.current.containerSize.width
    val predictivePopTransitionSpec = remember(windowWidthPx) {
      { _: AnimatedContentTransitionScope<Scene<Screen>>, swipeEdge: Int ->
        // Swipe from the left edge moves the card right; from the right edge, left.
        val direction = if (swipeEdge == NavigationEvent.EDGE_RIGHT) -1 else 1
        val driftPx = (windowWidthPx * PREDICTIVE_BACK_DRIFT_FRACTION * direction).toInt()
        // The screen underneath starts slightly offset against the swipe and settles into place.
        val parallaxPx = (windowWidthPx * PREDICTIVE_BACK_PARALLAX_FRACTION * -direction).toInt()
        slideIn(
          animationSpec = tween(PREDICTIVE_BACK_DURATION_MS, easing = LinearEasing),
        ) { IntOffset(parallaxPx, 0) } togetherWith (
          scaleOut(
            animationSpec = keyframes {
              durationMillis = PREDICTIVE_BACK_DURATION_MS
              PREDICTIVE_BACK_SCALE at PREDICTIVE_BACK_HOLD_MS
            },
            targetScale = PREDICTIVE_BACK_SCALE,
          ) + slideOut(
            animationSpec = keyframes {
              durationMillis = PREDICTIVE_BACK_DURATION_MS
              IntOffset(driftPx, 0) at PREDICTIVE_BACK_HOLD_MS using FastOutLinearInEasing
            },
          ) { size -> IntOffset(size.width * direction, 0) }
        )
      }
    }

    // Two-pane settings: on wide windows the settings list and the open screen sit side by side.
    // Phones stay single-pane. Only screens that carry pane metadata (see settingsPaneMetadata)
    // take part; everything else keeps the normal single-pane behavior.
    val windowAdaptiveInfo = currentWindowAdaptiveInfoV2()
    val paneDirective = remember(windowAdaptiveInfo) {
      calculatePaneScaffoldDirective(windowAdaptiveInfo).copy(horizontalPartitionSpacerSize = 0.dp)
    }
    val listDetailStrategy = rememberListDetailSceneStrategy<Screen>(directive = paneDirective)
    // Pane metadata only when two panes are shown; phones use normal screens (see SettingsPanes).
    val twoPane = paneDirective.maxHorizontalPartitions > 1

    // Provide LocalBackStack to all screens
    CompositionLocalProvider(
      LocalBackStack provides typedBackstack,
      LocalSafeBack provides safeBack,
    ) {
      NavDisplay(
        backStack = typedBackstack,
        onBack = { safeBack() },
        sceneStrategies = listOf(listDetailStrategy),
        entryProvider = { route ->
          NavEntry(route, metadata = settingsPaneMetadata(route, twoPane)) {
            PredictiveBackCard { route.Content() }
          }
        },
        popTransitionSpec = popTransitionSpec,
        transitionSpec = transitionSpec,
        predictivePopTransitionSpec = predictivePopTransitionSpec,
      )
      UpdatePrompt(typedBackstack)
    }
  }

  /**
   * "Update available" dialog: shown when the app opens and a newer version was found.
   * "View update" opens Settings → Updates; "Later" hides it until the next launch.
   */
  @Composable
  private fun UpdatePrompt(backstack: NavBackStack<Screen>) {
    val updatesScreen = app.marlboroadvance.mpvex.ui.preferences.UpdatesScreen
    val state by updateManager.state.collectAsState()
    val release = (state as? app.marlboroadvance.mpvex.update.UpdateState.Available)?.release
    var dismissedVersion by androidx.compose.runtime.saveable.rememberSaveable {
      androidx.compose.runtime.mutableStateOf<String?>(null)
    }
    val onUpdatesScreen = backstack.lastOrNull() == updatesScreen
    // Found while on the Updates screen (e.g. "Check now"): the user already sees it there.
    LaunchedEffect(release?.version, onUpdatesScreen) {
      if (onUpdatesScreen && release != null) dismissedVersion = release.version.toString()
    }
    if (release != null && !onUpdatesScreen && dismissedVersion != release.version.toString()) {
      app.marlboroadvance.mpvex.ui.update.UpdateAvailableDialog(
        release = release,
        installedVersion = updateManager.currentVersion,
        onView = {
          dismissedVersion = release.version.toString()
          if (backstack.isNotEmpty()) backstack.add(updatesScreen)
        },
        onLater = { dismissedVersion = release.version.toString() },
      )
    }
  }
}

/**
 * Rounds the corners of a screen as it leaves, so the predictive-back preview reads as a card.
 * The radius follows the screen's NavDisplay transition (seeked by gesture progress) and is
 * read only in the graphics layer, so the screen content does not recompose per frame.
 */
@Composable
private fun PredictiveBackCard(content: @Composable () -> Unit) {
  val transition = LocalNavAnimatedContentScope.current.transition
  val corner by transition.animateDp(
    transitionSpec = { tween(PREDICTIVE_BACK_HOLD_MS, easing = LinearEasing) },
    label = "predictiveBackCorner",
  ) { state -> if (state == EnterExitState.PostExit) PREDICTIVE_BACK_CORNER else 0.dp }
  Box(
    modifier = Modifier
      .fillMaxSize()
      .graphicsLayer {
        val radius = corner.toPx()
        if (radius > 0f) {
          shape = RoundedCornerShape(radius)
          clip = true
        }
      },
  ) {
    content()
  }
}
