package app.marlboroadvance.mpvex.ui.preferences

import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.graphics.vector.ImageVector
import app.marlboroadvance.mpvex.ui.theme.spacing
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.material3.adaptive.layout.calculatePaneScaffoldDirective
import androidx.compose.material3.adaptive.navigation3.ListDetailSceneStrategy
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.marlboroadvance.mpvex.ui.utils.AppNavigator
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.presentation.Screen

/**
 * Settings screens that open as the detail pane next to the settings list on wide windows.
 * Editors (config, control layout) are left out so they keep the full window.
 */
private val SettingsDetailScreens: Set<Screen> = setOf(
    AppearancePreferencesScreen,
    LibraryPreferencesScreen,
    PlayerControlsPreferencesScreen,
    PlayerPreferencesScreen,
    GesturePreferencesScreen,
    DecoderPreferencesScreen,
    DeviceCodecSupportScreen,
    AudioPreferencesScreen,
    SubtitlesPreferencesScreen,
    FoldersPreferencesScreen,
    StorageScreen,
    AdvancedPreferencesScreen,
    UpdatesScreen,
    AboutScreen,
)

/**
 * Nav3 entry metadata for the two-pane settings layout: the settings home is the list pane,
 * the screens in [SettingsDetailScreens] are detail panes, anything else gets no metadata and
 * stays single-pane.
 *
 * Only applied when the window shows two panes ([twoPane]). On a single-pane window the list and
 * detail would share one scaffold scene, whose own back handler swaps panes instantly; without
 * metadata they are normal screens and get NavDisplay's predictive-back transition instead.
 */
@OptIn(ExperimentalMaterial3AdaptiveApi::class)
fun settingsPaneMetadata(route: Screen, twoPane: Boolean): Map<String, Any> = when {
    !twoPane -> emptyMap()
    route == PreferencesScreen -> ListPaneMetadata
    route in SettingsDetailScreens -> DetailPaneMetadata
    else -> emptyMap()
}

// Built once so a rebuilt NavEntry gets an equal metadata map. A fresh map per call makes the
// entry (and its scene) unequal after a pop, which restarts the predictive-back transition.
@OptIn(ExperimentalMaterial3AdaptiveApi::class)
private val ListPaneMetadata: Map<String, Any> by lazy {
    ListDetailSceneStrategy.listPane(detailPlaceholder = { SettingsDetailPlaceholder() })
}

@OptIn(ExperimentalMaterial3AdaptiveApi::class)
private val DetailPaneMetadata: Map<String, Any> by lazy { ListDetailSceneStrategy.detailPane() }

/**
 * In the two-pane layout each pane touches only one side of the window. The insets of the other
 * side are marked as used, so a pane's top bar and list don't leave a gap for a camera cutout or
 * navigation bar that is on the far side of its neighbour.
 */
@Composable
fun Modifier.settingsPaneInsets(route: Screen, twoPane: Boolean): Modifier {
    val innerSide = when {
        !twoPane -> return this
        route == PreferencesScreen -> WindowInsetsSides.End
        route in SettingsDetailScreens -> WindowInsetsSides.Start
        else -> return this
    }
    return consumeWindowInsets(WindowInsets.safeDrawing.only(innerSide))
}

/**
 * Opens a settings screen from the settings list. If a detail screen is already showing (the
 * two-pane layout), it is replaced instead of stacked, so back does not step through every
 * screen the user has tapped. On a phone the list is on top, so this is a plain push.
 */
fun AppNavigator.openSetting(screen: Screen) {
    navigate(screen, replaceTop = { it in SettingsDetailScreens })
}

/**
 * The settings screen open in the detail pane, so the list can highlight its row. Null on a
 * single-pane window, where the list is never visible next to a detail screen.
 */
@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
fun rememberOpenDetailScreen(backStack: List<Screen>, listScreens: Set<Screen>): Screen? {
  val directive = calculatePaneScaffoldDirective(currentWindowAdaptiveInfoV2())
  if (directive.maxHorizontalPartitions <= 1) return null
  // Last match, so a screen stacked on top of a category (codec support) keeps its parent lit.
  return backStack.lastOrNull { it in listScreens }
}

@Composable
private fun SettingsDetailPlaceholder() {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small, Alignment.CenterVertically),
    ) {
        Icon(
            imageVector = ImageVector.vectorResource(R.drawable.ic_sym_settings_fill),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = stringResource(R.string.settings_detail_placeholder),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
