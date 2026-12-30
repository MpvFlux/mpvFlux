package app.marlboroadvance.mpvex.ui.browser

import androidx.compose.foundation.BorderStroke
import androidx.compose.runtime.computedStateOf
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.consumeWindowInsets
import app.marlboroadvance.mpvex.ui.theme.LocalAmoledMode
import app.marlboroadvance.mpvex.ui.theme.Stroke
import app.marlboroadvance.mpvex.ui.theme.orBlackInAmoled
import app.marlboroadvance.mpvex.ui.theme.spacing
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import app.marlboroadvance.mpvex.ui.browser.components.actionFeedbackClearance
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.ShortNavigationBarItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.WideNavigationRail
import androidx.compose.material3.WideNavigationRailDefaults
import androidx.compose.material3.WideNavigationRailItem
import androidx.compose.material3.WideNavigationRailItemDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.marlboroadvance.mpvex.R
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.rememberUpdatedState
import app.marlboroadvance.mpvex.preferences.AppearancePreferences
import app.marlboroadvance.mpvex.preferences.BrowserPreferences
import app.marlboroadvance.mpvex.ui.browser.network.NetworkScreen
import app.marlboroadvance.mpvex.ui.browser.states.PermissionDeniedState
import app.marlboroadvance.mpvex.utils.permission.StorageMode
import app.marlboroadvance.mpvex.utils.permission.rememberStorageAccessRequest
import app.marlboroadvance.mpvex.utils.permission.rememberStorageMode
import app.marlboroadvance.mpvex.preferences.preference.collectAsState
import app.marlboroadvance.mpvex.presentation.Screen
import app.marlboroadvance.mpvex.ui.browser.audio.ExtractedAudioScreen
import app.marlboroadvance.mpvex.ui.browser.folderlist.FolderListScreen
import app.marlboroadvance.mpvex.ui.browser.playlist.PlaylistScreen
import app.marlboroadvance.mpvex.ui.browser.recentlyplayed.RecentlyPlayedScreen
import app.marlboroadvance.mpvex.ui.utils.WindowWidthClass
import app.marlboroadvance.mpvex.ui.utils.currentWindowWidthClass
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import org.koin.compose.koinInject

@Serializable
data object MainScreen : Screen {
  @OptIn(ExperimentalMaterial3ExpressiveApi::class)
  @Composable
  override fun Content() {
    val browserPreferences = koinInject<BrowserPreferences>()
    val appearancePreferences = koinInject<AppearancePreferences>()
    // The Audio tab appears after the first extraction and can be hidden in Settings.
    val showAudioTab by browserPreferences.showAudioTab.collectAsState()
    val showNetworkTab by appearancePreferences.showNetworkTab.collectAsState()
    val storageMode = rememberStorageMode()
    val requestStorageAccess = rememberStorageAccessRequest()

    // Once the welcome screen has been shown, granting access keeps it up (as "Access granted")
    // until Continue is tapped. Users who already have access never see it.
    var welcomePending by rememberSaveable { mutableStateOf(false) }
    SideEffect(storageMode) {
      when (storageMode) {
        StorageMode.NeedsChoice -> welcomePending = true
        StorageMode.StreamingOnly -> welcomePending = false
        StorageMode.Full -> Unit
      }
    }
    val showWelcome =
      storageMode == StorageMode.NeedsChoice || (welcomePending && storageMode == StorageMode.Full)

    // The bar hides only on the welcome screen. Driven here, not by the Home tab,
    // because streaming-only mode has no Home tab.
    SideEffect(showWelcome) {
      NavigationBarState.updatePermissionState(denied = showWelcome)
    }

    val navItems = remember(storageMode, showNetworkTab, showAudioTab) {
      when (storageMode) {
        StorageMode.NeedsChoice -> listOf(MainTab.Home)
        // Network can't be hidden here, or the home screen would be empty.
        StorageMode.StreamingOnly -> listOf(MainTab.Network, MainTab.Recents)
        StorageMode.Full -> listOfNotNull(
          MainTab.Home,
          MainTab.Recents,
          MainTab.Playlists,
          if (showNetworkTab) MainTab.Network else null,
          if (showAudioTab) MainTab.Audio else null,
        )
      }
    }

    // Saved by tab, not index: the tab list changes with storage mode and settings.
    val selectedTab = rememberSaveable { mutableStateOf(MainTab.Home) }

    // The pager reads the list from snapshot state, so its page count, keys and content always
    // see the same list. Captured lambdas could pair a new page count with the old list and index
    // past its end when tabs are added (e.g. welcome screen -> streaming-only).
    val currentNavItems by rememberUpdatedState(navItems)
    val pagerState = rememberPagerState(
      initialPage = remember { navItems.indexOf(selectedTab.value).coerceAtLeast(0) },
      pageCount = { currentNavItems.size }
    )
    val scope = rememberCoroutineScope()
    // Tells a tab page to scroll to the top when its navigation item is tapped again.
    val reselected = remember { MutableSharedFlow<MainTab>(extraBufferCapacity = 1) }
    val onTabClick: (Int) -> Unit = { index ->
      if (pagerState.currentPage == index && !pagerState.isScrollInProgress) {
        currentNavItems.getOrNull(index)?.let { reselected.tryEmit(it) }
      } else {
        scope.launch { pagerState.animateScrollToPage(index) }
      }
    }

    SideEffect(pagerState.currentPage) {
      navItems.getOrNull(pagerState.currentPage)?.let { selectedTab.value = it }
    }

    // Keep the same tab selected when the list changes; fall back to the first if it's gone.
    LaunchedEffect(navItems) {
      val target = navItems.indexOf(selectedTab.value).coerceAtLeast(0)
      if (pagerState.currentPage != target) pagerState.scrollToPage(target)
    }

    // Material 3 adaptive navigation: the floating bar on phones in portrait, a navigation
    // rail on wider windows (landscape phones, tablets, foldables, split screen) so the
    // bar doesn't eat vertical space and content isn't stretched under it.
    val useRail = currentWindowWidthClass() != WindowWidthClass.Compact
    // False until the storage permission has been checked, so the bar never flashes up and
    // then disappears on the permission-denied screen.
    val showNavigation = NavigationBarState.isNavigationBarVisible

    // Standard motion for navigation chrome (no bounce); unselected colours are M3 defaults.
    val spatialSpec = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
    val effectsSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    val scaleSpec = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    val primary = MaterialTheme.colorScheme.primary
    val onPrimaryContainer = MaterialTheme.colorScheme.onPrimaryContainer
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val barItemColors = ShortNavigationBarItemDefaults.colors(
      selectedIconColor = onPrimaryContainer,
      selectedTextColorTopIconPosition = primary,
      selectedIndicatorColor = primaryContainer,
    )
    val railItemColors = WideNavigationRailItemDefaults.colors(
      selectedIconColor = onPrimaryContainer,
      selectedTextColorTopIconPosition = primary,
      selectedIndicatorColor = primaryContainer,
    )

    Scaffold(
      modifier = Modifier.fillMaxSize(),
      contentWindowInsets = WindowInsets(0, 0, 0, 0),
      bottomBar = {
        AnimatedVisibility(
          visible = !useRail && showNavigation,
          enter = fadeIn(effectsSpec) + slideInVertically(
            animationSpec = spatialSpec,
            initialOffsetY = { fullHeight -> fullHeight }
          ),
          exit = slideOutVertically(
            animationSpec = spatialSpec,
            targetOffsetY = { fullHeight -> fullHeight }
          )
        ) {
          Box(
            modifier = Modifier
              .actionFeedbackClearance()
              .fillMaxWidth()
              .windowInsetsPadding(WindowInsets.navigationBars)
              .padding(horizontal = MaterialTheme.spacing.medium, vertical = MaterialTheme.spacing.small)
          ) {
            // No fillMaxWidth here: Surface passes its minimum width down, which would make
            // ShortNavigationBar measure every item at the full bar width.
            Surface(
              shape = CircleShape,
              color = MaterialTheme.colorScheme.surfaceContainer.orBlackInAmoled(),
              // A thin outline keeps the black bar apart from the list behind it.
              border = if (LocalAmoledMode.current) BorderStroke(Stroke.thin, MaterialTheme.colorScheme.outlineVariant) else null,
            ) {
              ShortNavigationBar(
                containerColor = Color.Transparent,
                windowInsets = WindowInsets(0, 0, 0, 0)
              ) {
                navItems.forEachIndexed { index, item ->
                  val selected = pagerState.currentPage == index
                  ShortNavigationBarItem(
                    selected = selected,
                    onClick = { onTabClick(index) },
                    icon = {
                      Icon(
                        painter = painterResource(if (selected) item.selectedIcon else item.unselectedIcon),
                        contentDescription = null
                      )
                    },
                    // Short navigation bar destinations always show their label.
                    label = { Text(stringResource(item.labelRes)) },
                    colors = barItemColors
                  )
                }
              }
            }
          }
        }
      }
    ) { paddingValues ->
      // Screens pad their lists/FABs by this. With the rail there is no bottom bar, so
      // only the system navigation bar needs to be cleared.
      val bottomInset = if (useRail) {
        WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
      } else {
        paddingValues.calculateBottomPadding()
      }
      CompositionLocalProvider(
        LocalNavigationBarHeight provides bottomInset
      ) {
        Row(modifier = Modifier.fillMaxSize()) {
          AnimatedVisibility(
            visible = useRail && showNavigation,
            enter = fadeIn(effectsSpec) + slideInHorizontally(
              animationSpec = spatialSpec,
              initialOffsetX = { fullWidth -> -fullWidth }
            ),
            exit = slideOutHorizontally(
              animationSpec = spatialSpec,
              targetOffsetX = { fullWidth -> -fullWidth }
            )
          ) {
            // Always collapsed: there is no control to expand it. Destinations centred vertically.
            WideNavigationRail(
              colors = WideNavigationRailDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
              arrangement = Arrangement.Center,
            ) {
              navItems.forEachIndexed { index, item ->
                val selected = pagerState.currentPage == index
                WideNavigationRailItem(
                  selected = selected,
                  onClick = { onTabClick(index) },
                  icon = {
                    Icon(
                      painter = painterResource(if (selected) item.selectedIcon else item.unselectedIcon),
                      contentDescription = null
                    )
                  },
                  label = { Text(stringResource(item.labelRes)) },
                  railExpanded = false,
                  colors = railItemColors
                )
              }
            }
          }
          // Welcome -> app is one transition (fade + gentle scale, standard motion) instead of the
          // pager swapping its only page in place. The welcome screen is drawn here, not by the
          // Home tab, so while it fades out it keeps showing the welcome choice.
          AnimatedContent(
            targetState = showWelcome,
            modifier = Modifier
              .weight(1f)
              .fillMaxHeight()
              // The rail already keeps clear of the start edge, so the screens beside it must not
              // add that space again.
              .then(
                if (useRail && showNavigation) {
                  Modifier.consumeWindowInsets(WideNavigationRailDefaults.windowInsets.only(WindowInsetsSides.Start))
                } else {
                  Modifier
                },
              ),
            transitionSpec = {
              (fadeIn(effectsSpec) + scaleIn(scaleSpec, initialScale = 0.92f)) togetherWith
                (fadeOut(effectsSpec) + scaleOut(scaleSpec, targetScale = 1.05f))
            },
            label = "welcome_to_app",
          ) { isWelcome ->
            if (isWelcome) {
              PermissionDeniedState(
                onRequestPermission = requestStorageAccess,
                onContinueWithoutAccess = { browserPreferences.storageChoiceMade.set(true) },
                onContinue = if (storageMode == StorageMode.Full) {
                  {
                    browserPreferences.storageChoiceMade.set(true)
                    welcomePending = false
                  }
                } else {
                  null
                },
              )
            } else {
              HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                beyondViewportPageCount = 1,
                // The navigation bar is hidden while items are selected; swiping away too would leave
                // a selection that is off screen but still takes the Back press.
                userScrollEnabled = !NavigationBarState.isInSelectionMode,
                // Index fallback keeps a transient out-of-range page from crashing.
                key = { page -> currentNavItems.getOrNull(page) ?: page },
              ) { page ->
                // Neighbouring pages stay composed, so they need to know when they're off screen.
                val isCurrentTab by remember(page) { computedStateOf { pagerState.currentPage == page } }
                val tabReselects = remember(page) {
                  reselected.filter { it == currentNavItems.getOrNull(page) }.map { }
                }
                CompositionLocalProvider(
                  LocalIsCurrentTab provides isCurrentTab,
                  LocalTabReselects provides tabReselects,
                ) {
                  when (currentNavItems.getOrNull(page)) {
                    null -> Unit
                    MainTab.Home -> FolderListScreen.Content()
                    MainTab.Recents -> RecentlyPlayedScreen.Content()
                    MainTab.Playlists -> PlaylistScreen.Content()
                    MainTab.Network -> NetworkScreen.Content()
                    MainTab.Audio -> ExtractedAudioScreen.Content()
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}

val LocalNavigationBarHeight = compositionLocalOf { 0.dp }

/** False for a tab page that is composed but off screen, e.g. so it leaves Back alone. */
val LocalIsCurrentTab = compositionLocalOf { true }

/** Emits when the navigation item of the visible tab is tapped again. */
val LocalTabReselects = compositionLocalOf<Flow<Unit>> { emptyFlow() }

/** Scrolls a tab's list back to the top when its navigation item is tapped again. */
@Composable
fun ScrollToTopOnReselect(listState: LazyListState) {
  val reselects = LocalTabReselects.current
  // collectLatest: a finger on the list cancels the scroll without ending the collection.
  LaunchedEffect(reselects, listState) { reselects.collectLatest { listState.animateScrollToItem(0) } }
}

internal enum class MainTab(
  @DrawableRes val selectedIcon: Int,
  @DrawableRes val unselectedIcon: Int,
  @StringRes val labelRes: Int,
) {
  Home(R.drawable.ic_sym_home_fill, R.drawable.ic_sym_home, R.string.home),
  Recents(R.drawable.ic_sym_history, R.drawable.ic_sym_history, R.string.recents),
  Playlists(R.drawable.ic_sym_playlist_play, R.drawable.ic_sym_playlist_play, R.string.playlists),
  Network(R.drawable.ic_sym_language, R.drawable.ic_sym_language, R.string.nav_network),
  Audio(R.drawable.ic_sym_library_music_fill, R.drawable.ic_sym_library_music, R.string.nav_audio),
}
