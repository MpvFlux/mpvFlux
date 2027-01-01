package app.marlboroadvance.mpvex

import androidx.compose.foundation.layout.Box
import app.marlboroadvance.mpvex.ui.preferences.settingsPaneInsets
import android.content.res.Configuration
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.material3.adaptive.layout.calculatePaneScaffoldDirective
import androidx.compose.material3.adaptive.navigation3.rememberListDetailSceneStrategy
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavBackStack
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.scene.rememberSceneState
import androidx.navigation3.ui.NavDisplay
import app.marlboroadvance.mpvex.preferences.AppearancePreferences
import app.marlboroadvance.mpvex.preferences.preference.collectAsState
import app.marlboroadvance.mpvex.presentation.Screen
import app.marlboroadvance.mpvex.ui.preferences.openSetting
import app.marlboroadvance.mpvex.ui.preferences.settingsPaneMetadata
import app.marlboroadvance.mpvex.ui.browser.MainScreen
import app.marlboroadvance.mpvex.ui.browser.components.ActionFeedbackProvider
import app.marlboroadvance.mpvex.ui.theme.MpvexTheme
import app.marlboroadvance.mpvex.ui.utils.LocalBackStack
import app.marlboroadvance.mpvex.ui.utils.rememberNavMotionSpecs
import app.marlboroadvance.mpvex.ui.utils.rememberNavigator
import app.marlboroadvance.mpvex.ui.utils.rememberPredictiveBackEntryDecorator
import app.marlboroadvance.mpvex.ui.utils.rememberPredictiveBackMotion
import app.marlboroadvance.mpvex.ui.utils.rememberPredictiveBackSceneDecorator
import app.marlboroadvance.mpvex.ui.utils.rememberPredictiveBackState
import app.marlboroadvance.mpvex.utils.permission.PermissionUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.withContext
import org.koin.android.ext.android.inject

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

    // Style the system bars before the first frame, so they don't change right after launch.
    val systemIsDark =
      resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
    val savedMode = appearancePreferences.darkMode.get()
    applySystemBars(savedMode.isDark(systemIsDark))

    setContent {
      // Set up theme and edge-to-edge display
      val dark by appearancePreferences.darkMode.collectAsState()
      val systemInDarkTheme = isSystemInDarkTheme()

      // MEMOIZED: Stabilize isDarkMode calculation
      val isDarkMode = remember(dark, systemInDarkTheme) {
        dark.isDark(systemInDarkTheme)
      }

      // Re-applied only when the theme changes, to avoid redundant window transactions.
      SideEffect(isDarkMode) { applySystemBars(isDarkMode) }

      MpvexTheme {
        // The window behind the app follows the app's theme, not the phone's light/dark mode.
        val windowColor = MaterialTheme.colorScheme.surface.toArgb()
        SideEffect { window.setBackgroundDrawable(ColorDrawable(windowColor)) }

        Surface {
          ActionFeedbackProvider { Navigator() }
        }
      }
    }
  }

  private fun applySystemBars(isDark: Boolean) {
    val style = SystemBarStyle.auto(
      lightScrim = Color.White.toArgb(),
      darkScrim = Color.Transparent.toArgb(),
    ) { isDark }
    enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
    // enableEdgeToEdge turns this on; it lets Android lay a pale scrim behind the gesture handle.
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      window.isNavigationBarContrastEnforced = false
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

    // At root the back handler for screens is disabled. Before Android 12 system back would then
    // finish the activity; from 12 the system moves a launcher task to the back itself, and leaving
    // it alone keeps the predictive back-to-home animation. Selection BackHandlers on screens are
    // composed deeper and keep priority.
    BackHandler(enabled = typedBackstack.size <= 1 && Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
      moveTaskToBack(true)
    }

    // Shared-axis motion (see NavMotion.kt): a short sideways shift with a fade, reversed on pop;
    // the back gesture has its own animation (see PredictiveBackMotion.kt).
    val navMotion = rememberNavMotionSpecs()
    val backMotion = rememberPredictiveBackMotion()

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
    ) {
      // Not debounced: a completed back gesture must always pop, so the stack matches the
      // animation. The root always stays.
      val pop: () -> Unit = { if (typedBackstack.size > 1) typedBackstack.removeLastOrNull() }
      val entries = rememberDecoratedNavEntries(
        backStack = typedBackstack,
        // ViewModels belong to their back-stack entry and are cleared when it is popped.
        entryDecorators = listOf(
          rememberSaveableStateHolderNavEntryDecorator(),
          rememberViewModelStoreNavEntryDecorator(),
          rememberPredictiveBackEntryDecorator(backMotion),
        ),
        entryProvider = { route ->
          NavEntry(route, metadata = settingsPaneMetadata(route, twoPane)) {
            Box(Modifier.settingsPaneInsets(route, twoPane), propagateMinConstraints = true) { route.Content() }
          }
        },
      )
      val sceneState = rememberSceneState(
        entries = entries,
        sceneStrategies = listOf(listDetailStrategy),
        sceneDecoratorStrategies = listOf(rememberPredictiveBackSceneDecorator(backMotion)),
        onBack = pop,
      )
      NavDisplay(
        sceneState = sceneState,
        navigationEventState = rememberPredictiveBackState(backMotion, sceneState, pop),
        transitionSpec = navMotion.push,
        popTransitionSpec = {
          if (backMotion.isLeavingByGesture(initialState)) navMotion.gesturePop else navMotion.pop(this)
        },
        predictivePopTransitionSpec = { navMotion.gesturePop },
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
    val settingsScreen = app.marlboroadvance.mpvex.ui.preferences.PreferencesScreen
    val navigator = rememberNavigator()
    val state by updateManager.state.collectAsState()
    val release = (state as? app.marlboroadvance.mpvex.update.UpdateState.Available)?.release
    var dismissedVersion by androidx.compose.runtime.saveable.rememberSaveable {
      androidx.compose.runtime.mutableStateOf<String?>(null)
    }
    val onUpdatesScreen = backstack.lastOrNull() == updatesScreen
    // Found while on the Updates screen (e.g. "Check now"): the user already sees it there.
    SideEffect(release?.version, onUpdatesScreen) {
      if (onUpdatesScreen && release != null) dismissedVersion = release.version.toString()
    }
    if (release != null && !onUpdatesScreen && dismissedVersion != release.version.toString()) {
      app.marlboroadvance.mpvex.ui.update.UpdateAvailableDialog(
        release = release,
        installedVersion = updateManager.currentVersion,
        onView = {
          dismissedVersion = release.version.toString()
          // Settings goes underneath, so Back from Updates lands there.
          if (settingsScreen !in backstack) navigator.navigate(settingsScreen)
          navigator.openSetting(updatesScreen)
        },
        onLater = { dismissedVersion = release.version.toString() },
      )
    }
  }
}
