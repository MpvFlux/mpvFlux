package app.marlboroadvance.mpvex.ui.browser

import app.marlboroadvance.mpvex.ui.theme.spacing
import android.app.Application
import androidx.compose.material3.MotionScheme
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.marlboroadvance.mpvex.ui.browser.components.actionFeedbackClearance
import app.marlboroadvance.mpvex.ui.browser.folderlist.FolderListViewModel
import app.marlboroadvance.mpvex.ui.browser.states.AccessGranted
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.lazy.LazyListState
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.WideNavigationRail
import androidx.compose.material3.WideNavigationRailDefaults
import androidx.compose.material3.WideNavigationRailItem
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import app.marlboroadvance.mpvex.R
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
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
object MainScreen : Screen {
  // Remembered by tab, not index: the tab list changes with storage mode and settings.
  private var persistentSelectedTab: MainTab = MainTab.Home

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
    LaunchedEffect(storageMode) {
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
    // True while leaving the welcome screen, so the bar fades in there instead of sliding.
    var fadeInNavigation by remember { mutableStateOf(false) }
    LaunchedEffect(showWelcome) {
      if (showWelcome) {
        fadeInNavigation = true
        NavigationBarState.updatePermissionState(denied = true)
      } else {
        // Let the welcome screen mostly leave before the bar arrives. Only after it was shown.
        if (NavigationBarState.isPermissionDenied) delay(NAVIGATION_REVEAL_DELAY_MS)
        NavigationBarState.updatePermissionState(denied = false)
        if (fadeInNavigation) {
          delay(NAVIGATION_FADE_SETTLE_MS)
          fadeInNavigation = false
        }
      }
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

    // The pager reads the list from snapshot state, so its page count, keys and content always
    // see the same list. Captured lambdas could pair a new page count with the old list and index
    // past its end when tabs are added (e.g. welcome screen -> streaming-only).
    val currentNavItems by rememberUpdatedState(navItems)
    val pagerState = rememberPagerState(
      initialPage = navItems.indexOf(persistentSelectedTab).coerceAtLeast(0),
      pageCount = { currentNavItems.size }
    )
    val scope = rememberCoroutineScope()
    // Tab changes move the whole screen, so they use the slow spring.
    val pageSpec = MaterialTheme.motionScheme.slowSpatialSpec<Float>()
    // Tells a tab page to scroll to the top when its navigation item is tapped again.
    val reselected = remember { MutableSharedFlow<MainTab>(extraBufferCapacity = 1) }
    val onTabClick: (Int) -> Unit = { index ->
      if (pagerState.currentPage == index && !pagerState.isScrollInProgress) {
        currentNavItems.getOrNull(index)?.let { reselected.tryEmit(it) }
      } else {
        scope.launch { pagerState.animateScrollToPage(index, animationSpec = pageSpec) }
      }
    }

    LaunchedEffect(pagerState.currentPage) {
      navItems.getOrNull(pagerState.currentPage)?.let { persistentSelectedTab = it }
    }

    // Keep the same tab selected when the list changes; fall back to the first if it's gone.
    LaunchedEffect(navItems) {
      val target = navItems.indexOf(persistentSelectedTab).coerceAtLeast(0)
      if (pagerState.currentPage != target) pagerState.scrollToPage(target)
    }

    // Material 3 adaptive navigation: the floating bar on phones in portrait, a navigation
    // rail on wider windows (landscape phones, tablets, foldables, split screen) so the
    // bar doesn't eat vertical space and content isn't stretched under it.
    val useRail = currentWindowWidthClass() != WindowWidthClass.Compact
    // Before that check has run, showWelcome already tells whether the bar belongs on screen, so it
    // is there from the first frame instead of sliding up at every launch.
    val showNavigation =
      if (NavigationBarState.isPermissionKnown) NavigationBarState.isNavigationBarVisible else !showWelcome

    // Standard motion for navigation chrome (no bounce); colours are the M3 defaults.
    val spatialSpec = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
    val effectsSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    // Leaving the welcome screen never bounces, whatever the app's motion setting is.
    val revealFadeSpec = remember { MotionScheme.standard().slowEffectsSpec<Float>() }
    val revealScaleSpec = remember { MotionScheme.standard().slowSpatialSpec<Float>() }
    // graphicsLayer translation isn't mirrored automatically, unlike the pager itself.
    val pageDirection = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1f else 1f

    Scaffold(
      modifier = Modifier.fillMaxSize(),
      contentWindowInsets = WindowInsets(0, 0, 0, 0),
      bottomBar = {
        AnimatedVisibility(
          visible = !useRail && showNavigation,
          enter = if (fadeInNavigation) {
            fadeIn(revealFadeSpec)
          } else {
            fadeIn(effectsSpec) + slideInVertically(
              animationSpec = spatialSpec,
              initialOffsetY = { fullHeight -> fullHeight }
            )
          },
          exit = slideOutVertically(
            animationSpec = spatialSpec,
            targetOffsetY = { fullHeight -> fullHeight }
          )
        ) {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .actionFeedbackClearance()
              .windowInsetsPadding(WindowInsets.navigationBars)
              .padding(horizontal = MaterialTheme.spacing.medium, vertical = MaterialTheme.spacing.small)
          ) {
            // No fillMaxWidth here: Surface would pass that minimum width on to
            // ShortNavigationBar, which then makes every item full width and pushes all but the
            // first off screen. The bar fills the width on its own.
            Surface(
              shape = CircleShape,
              color = MaterialTheme.colorScheme.surfaceContainer,
            ) {
              ShortNavigationBar(
                containerColor = Color.Transparent,
                windowInsets = WindowInsets(0, 0, 0, 0)
              ) {
                navItems.forEachIndexed { index, item ->
                  // targetPage, so a jump across several tabs doesn't light up each one on the way.
                  val selected = pagerState.targetPage == index
                  ShortNavigationBarItem(
                    selected = selected,
                    onClick = { onTabClick(index) },
                    icon = {
                      Icon(
                        painter = painterResource(if (selected) item.selectedIcon else item.unselectedIcon),
                        contentDescription = null
                      )
                    },
                    label = { NavigationLabel(item.labelRes, selected) }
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
      // The rail already clears the start-side system inset, so screens next to it must not.
      val railInsets = WideNavigationRailDefaults.windowInsets.only(WindowInsetsSides.Start)
      CompositionLocalProvider(
        LocalNavigationBarHeight provides bottomInset
      ) {
        Row(modifier = Modifier.fillMaxSize()) {
          AnimatedVisibility(
            visible = useRail && showNavigation,
            enter = if (fadeInNavigation) {
              fadeIn(revealFadeSpec)
            } else {
              fadeIn(effectsSpec) + slideInHorizontally(
                animationSpec = spatialSpec,
                initialOffsetX = { fullWidth -> -fullWidth }
              )
            },
            exit = slideOutHorizontally(
              animationSpec = spatialSpec,
              targetOffsetX = { fullWidth -> -fullWidth }
            )
          ) {
            // Collapsed only: with at most five destinations there is nothing to expand into.
            WideNavigationRail(
              colors = WideNavigationRailDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
              arrangement = Arrangement.Center,
            ) {
              navItems.forEachIndexed { index, item ->
                val selected = pagerState.targetPage == index
                WideNavigationRailItem(
                  selected = selected,
                  railExpanded = false,
                  onClick = { onTabClick(index) },
                  icon = {
                    Icon(
                      painter = painterResource(if (selected) item.selectedIcon else item.unselectedIcon),
                      contentDescription = null
                    )
                  },
                  label = { NavigationLabel(item.labelRes, selected) }
                )
              }
            }
          }
          // The app is built underneath the welcome screen, so leaving it only has to animate the
          // welcome layer away. The welcome screen is drawn here, not by the Home tab.
          Box(
            modifier = Modifier
              .weight(1f)
              .fillMaxHeight()
              .then(
                if (useRail && showNavigation) Modifier.consumeWindowInsets(railInsets) else Modifier
              ),
          ) {
            if (storageMode != StorageMode.NeedsChoice) {
              HorizontalPager(
                state = pagerState,
                // Hidden from TalkBack while the welcome screen covers it.
                modifier = Modifier
                  .fillMaxSize()
                  .then(if (showWelcome) Modifier.clearAndSetSemantics {} else Modifier),
                beyondViewportPageCount = 1,
                // A hidden bar (selection mode) also locks swiping, so another tab can't be left
                // without navigation.
                userScrollEnabled = showNavigation,
                // Index fallback keeps a transient out-of-range page from crashing.
                key = { page -> currentNavItems.getOrNull(page) ?: page },
              ) { page ->
                // Neighbouring pages stay composed, so they need to know when they're off screen.
                val isCurrentTab by remember(page) { derivedStateOf { pagerState.currentPage == page } }
                // Parallax: the lower page trails and dims while the next one slides over it.
                // Pager state is read only in the graphics layer, so nothing recomposes per frame.
                Box(
                  modifier = Modifier
                    .fillMaxSize()
                    .zIndex(page.toFloat())
                    .graphicsLayer {
                      val covered =
                        pagerState.currentPage - page + pagerState.currentPageOffsetFraction
                      // At rest (0 or fully covered) the page keeps its normal position.
                      val progress = if (covered > 0f && covered < 1f) covered else 0f
                      translationX = progress * size.width * PARALLAX_SHIFT * pageDirection
                      alpha = 1f - progress * PARALLAX_DIM
                    }
                ) {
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
            // Fully qualified: the surrounding Row would otherwise pick its own overload.
            androidx.compose.animation.AnimatedVisibility(
              visible = showWelcome,
              enter = fadeIn(revealFadeSpec),
              exit = fadeOut(revealFadeSpec) + scaleOut(revealScaleSpec, targetScale = 0.96f),
            ) {
              // The empty pointerInput keeps taps from reaching the app underneath.
              Box(modifier = Modifier.fillMaxSize().pointerInput(Unit) {}) {
                PermissionDeniedState(
                  onRequestPermission = requestStorageAccess,
                  onContinueWithoutAccess = { browserPreferences.storageChoiceMade.set(true) },
                  granted = if (storageMode == StorageMode.Full) {
                    rememberAccessGranted(
                      onContinue = {
                        browserPreferences.storageChoiceMade.set(true)
                        welcomePending = false
                      },
                    )
                  } else {
                    null
                  },
                )
              }
            }
          }
        }
      }
    }
  }
}

/**
 * Starts the first library scan while the welcome screen is still up, and reports its progress.
 * This is the same view model the Home tab uses, so the scan carries over after Continue.
 */
@Composable
private fun rememberAccessGranted(onContinue: () -> Unit): AccessGranted {
  val application = LocalContext.current.applicationContext as Application
  val viewModel: FolderListViewModel = viewModel(factory = FolderListViewModel.factory(application))
  LaunchedEffect(viewModel) { viewModel.onPermissionGranted() }

  val folders by viewModel.videoFolders.collectAsStateWithLifecycle()
  val isScanning by viewModel.isScanning.collectAsStateWithLifecycle()
  val hasLoaded by viewModel.hasCompletedInitialLoad.collectAsStateWithLifecycle()
  val loadError by viewModel.loadError.collectAsStateWithLifecycle()

  return AccessGranted(
    isSearching = !loadError && (isScanning || !hasLoaded),
    // Null hides the count: the scan failed, and Home shows the error with a retry.
    folderCount = if (loadError) null else folders.size,
    onContinue = onContinue,
  )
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

/** How long the welcome screen gets to leave before the navigation bar fades in. */
private const val NAVIGATION_REVEAL_DELAY_MS = 200L

/** Long enough for that fade to start; later bar changes use the normal slide again. */
private const val NAVIGATION_FADE_SETTLE_MS = 500L

/** Share of the page width the lower page lags behind during a tab change. */
private const val PARALLAX_SHIFT = 0.3f

/** How much the lower page fades while it is being covered. */
private const val PARALLAX_DIM = 0.15f

@Composable
private fun NavigationLabel(@StringRes labelRes: Int, selected: Boolean) {
  Text(
    text = stringResource(labelRes),
    style = if (selected) {
      MaterialTheme.typography.labelMediumEmphasized
    } else {
      MaterialTheme.typography.labelMedium
    },
    // Two lines, so longer translations and large text still show the whole label.
    maxLines = 2,
    textAlign = TextAlign.Center,
    overflow = TextOverflow.Ellipsis,
  )
}

internal enum class MainTab(
  @DrawableRes val selectedIcon: Int,
  @DrawableRes val unselectedIcon: Int,
  @StringRes val labelRes: Int,
) {
  Home(R.drawable.ic_sym_home_fill, R.drawable.ic_sym_home, R.string.home),
  Recents(R.drawable.ic_sym_history, R.drawable.ic_sym_history, R.string.recents),
  Playlists(R.drawable.ic_sym_playlist_play, R.drawable.ic_sym_playlist_play, R.string.nav_playlists),
  Network(R.drawable.ic_sym_language, R.drawable.ic_sym_language, R.string.nav_network),
  Audio(R.drawable.ic_sym_library_music_fill, R.drawable.ic_sym_library_music, R.string.nav_audio),
}
