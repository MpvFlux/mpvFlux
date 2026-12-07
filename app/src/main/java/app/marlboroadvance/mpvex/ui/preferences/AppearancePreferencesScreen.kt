package app.marlboroadvance.mpvex.ui.preferences

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.SliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.preferences.AppearancePreferences
import app.marlboroadvance.mpvex.preferences.BrowserPreferences
import app.marlboroadvance.mpvex.preferences.GesturePreferences
import app.marlboroadvance.mpvex.preferences.ThumbnailPosition
import app.marlboroadvance.mpvex.preferences.preference.collectAsState
import app.marlboroadvance.mpvex.presentation.Screen
import app.marlboroadvance.mpvex.ui.preferences.components.ListPreference
import app.marlboroadvance.mpvex.ui.preferences.components.PreferenceChoice
import app.marlboroadvance.mpvex.ui.preferences.components.SwitchPreference
import app.marlboroadvance.mpvex.ui.preferences.components.ThemePicker
import app.marlboroadvance.mpvex.ui.theme.Alpha
import app.marlboroadvance.mpvex.ui.theme.spacing
import app.marlboroadvance.mpvex.ui.theme.DarkMode
import app.marlboroadvance.mpvex.ui.utils.LocalBackStack
import app.marlboroadvance.mpvex.ui.utils.readableContentWidth
import app.marlboroadvance.mpvex.utils.permission.rememberStorageAccess
import app.marlboroadvance.mpvex.utils.permission.rememberStorageAccessRequest
import kotlinx.serialization.Serializable
import me.zhanghai.compose.preference.ProvidePreferenceLocals
import org.koin.compose.koinInject
import kotlin.math.roundToInt

@Serializable
object AppearancePreferencesScreen : Screen {
    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val preferences = koinInject<AppearancePreferences>()
        val browserPreferences = koinInject<BrowserPreferences>()
        val gesturePreferences = koinInject<GesturePreferences>()
        val backstack = LocalBackStack.current
        val systemDarkTheme = isSystemInDarkTheme()

        val darkMode by preferences.darkMode.collectAsState()
        val appTheme by preferences.appTheme.collectAsState()

        val isDarkMode = when (darkMode) {
            DarkMode.Dark -> true
            DarkMode.Light -> false
            DarkMode.System -> systemDarkTheme
        }
        PreferenceScreenScaffold(
          title = { Text(text = stringResource(R.string.pref_appearance_title)) },
          onBack = backstack::removeLastOrNull,
        ) { padding ->
            ProvidePreferenceLocals {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().readableContentWidth(),
                    contentPadding = preferenceListContentPadding(padding),
                ) {
                    // Theme: mode, palette, AMOLED.
                    item {
                      PreferenceSection(
                            title = stringResource(R.string.pref_appearance_category_theme),
                            startInset = PreferenceHeaderStartInsetNoIcon,
                        ) {
                          PreferenceCard {
                              PreferenceChoice(
                                  options = DarkMode.entries,
                                  selected = darkMode,
                                  onSelect = { preferences.darkMode.set(it) },
                                  label = { stringResource(it.titleRes) },
                              )

                              ThemePicker(
                                  currentTheme = appTheme,
                                  isDarkMode = isDarkMode,
                                  onThemeSelected = { preferences.appTheme.set(it) },
                                  modifier = Modifier.padding(vertical = MaterialTheme.spacing.smaller),
                              )

                              val amoledMode by preferences.amoledMode.collectAsState()
                              SwitchPreference(
                                  value = amoledMode,
                                  onValueChange = { preferences.amoledMode.set(it) },
                                  title = { Text(text = stringResource(R.string.pref_appearance_amoled_mode_title)) },
                                  summary = { Text(text = stringResource(R.string.pref_appearance_amoled_mode_summary)) },
                                  enabled = darkMode != DarkMode.Light,
                              )
                          }
                      }
                    }

                    // Display: how text and names are shown across the app.
                    item {
                      PreferenceSection(
                            title = stringResource(R.string.pref_appearance_section_display),
                            startInset = PreferenceHeaderStartInsetNoIcon,
                        ) {
                          PreferenceCard {
                              val useSystemFont by preferences.useSystemFont.collectAsState()
                              SwitchPreference(
                                  value = useSystemFont,
                                  onValueChange = { preferences.useSystemFont.set(it) },
                                  title = { Text(text = stringResource(R.string.pref_appearance_system_font_title)) },
                                  summary = { Text(text = stringResource(R.string.pref_appearance_system_font_summary)) },
                              )

                              val unlimitedNameLines by preferences.unlimitedNameLines.collectAsState()
                              SwitchPreference(
                                  value = unlimitedNameLines,
                                  onValueChange = { preferences.unlimitedNameLines.set(it) },
                                  title = { Text(text = stringResource(R.string.pref_appearance_unlimited_name_lines_title)) },
                                  summary = { Text(text = stringResource(R.string.pref_appearance_unlimited_name_lines_summary)) },
                              )
                          }
                      }
                    }

                    // Home screen: which tabs show in the bottom bar.
                    item {
                      PreferenceSection(
                            title = stringResource(R.string.pref_appearance_section_home_screen),
                            startInset = PreferenceHeaderStartInsetNoIcon,
                        ) {
                          PreferenceCard {
                              val showAudioTab by browserPreferences.showAudioTab.collectAsState()
                              SwitchPreference(
                                  value = showAudioTab,
                                  onValueChange = { browserPreferences.showAudioTab.set(it) },
                                  title = { Text(text = stringResource(R.string.pref_audio_show_tab_title)) },
                                  summary = { Text(text = stringResource(R.string.pref_audio_show_tab_summary)) },
                              )

                              val showNetworkTab by preferences.showNetworkTab.collectAsState()
                              val hasStorageAccess by rememberStorageAccess()
                              val requestStorageAccess = rememberStorageAccessRequest()
                              // Without storage access Network is the main screen, so it can't be hidden.
                              SwitchPreference(
                                  value = showNetworkTab || !hasStorageAccess,
                                  onValueChange = { preferences.showNetworkTab.set(it) },
                                  title = { Text(text = stringResource(R.string.pref_appearance_network_tab_title)) },
                                  summary = {
                                      Text(
                                          text = stringResource(
                                              if (hasStorageAccess) R.string.pref_appearance_network_tab_summary
                                              else R.string.pref_appearance_network_tab_locked_summary,
                                          ),
                                      )
                                  },
                                  enabled = hasStorageAccess,
                              )

                              if (!hasStorageAccess) {
                                  PreferenceItem(
                                      title = stringResource(R.string.pref_appearance_storage_access_title),
                                      summary = stringResource(R.string.pref_appearance_storage_access_summary),
                                      onClick = requestStorageAccess,
                                      showChevron = true,
                                  )
                              }
                          }
                      }
                    }

                    // Video list: behavior and tabs of the library list (audio tab merged in).
                    item {
                      PreferenceSection(
                            title = stringResource(R.string.pref_appearance_section_video_list),
                            startInset = PreferenceHeaderStartInsetNoIcon,
                        ) {
                          PreferenceCard {
                              val autoScrollToLastPlayed by browserPreferences.autoScrollToLastPlayed.collectAsState()
                              SwitchPreference(
                                  value = autoScrollToLastPlayed,
                                  onValueChange = { browserPreferences.autoScrollToLastPlayed.set(it) },
                                  title = { Text(text = stringResource(R.string.pref_appearance_auto_scroll_title)) },
                                  summary = { Text(text = stringResource(R.string.pref_appearance_auto_scroll_summary)) },
                              )

                              val tapThumbnailToSelect by gesturePreferences.tapThumbnailToSelect.collectAsState()
                              SwitchPreference(
                                  value = tapThumbnailToSelect,
                                  onValueChange = { gesturePreferences.tapThumbnailToSelect.set(it) },
                                  title = { Text(text = stringResource(R.string.pref_gesture_tap_thumbnail_to_select_title)) },
                                  summary = { Text(text = stringResource(R.string.pref_gesture_tap_thumbnail_to_select_summary)) },
                              )
                          }
                      }
                    }

                    // Watch status.
                    item {
                      PreferenceSection(
                            title = stringResource(R.string.pref_appearance_section_watch_status),
                            startInset = PreferenceHeaderStartInsetNoIcon,
                        ) {
                          PreferenceCard {
                              val showUnplayedOldVideoLabel by preferences.showUnplayedOldVideoLabel.collectAsState()
                              SwitchPreference(
                                  value = showUnplayedOldVideoLabel,
                                  onValueChange = { preferences.showUnplayedOldVideoLabel.set(it) },
                                  title = { Text(text = stringResource(R.string.pref_appearance_show_unplayed_old_video_label_title)) },
                                  summary = { Text(text = stringResource(R.string.pref_appearance_show_unplayed_old_video_label_summary)) },
                              )

                              val unplayedOldVideoDays by preferences.unplayedOldVideoDays.collectAsState()
                              PreferenceStepSlider(
                                  value = unplayedOldVideoDays,
                                  onValueChangeFinished = { preferences.unplayedOldVideoDays.set(it) },
                                  min = 1,
                                  max = 30,
                                  step = 1,
                                  title = { Text(text = stringResource(R.string.pref_appearance_unplayed_old_video_days_title)) },
                                  valueLabel = {
                                      pluralStringResource(R.plurals.pref_appearance_new_label_days_summary, it, it)
                                  },
                                  enabled = showUnplayedOldVideoLabel,
                              )

                              val watchedThreshold by browserPreferences.watchedThreshold.collectAsState()
                              PreferenceStepSlider(
                                  value = watchedThreshold,
                                  onValueChangeFinished = { browserPreferences.watchedThreshold.set(it) },
                                  min = 50,
                                  max = 100,
                                  step = 5,
                                  title = { Text(text = stringResource(R.string.pref_appearance_watched_threshold_title)) },
                                  valueLabel = {
                                      stringResource(R.string.pref_appearance_watched_threshold_summary, it)
                                  },
                              )
                          }
                      }
                    }

                    // Thumbnails.
                    item {
                      PreferenceSection(
                            title = stringResource(R.string.pref_appearance_section_thumbnails),
                            startInset = PreferenceHeaderStartInsetNoIcon,
                        ) {
                          PreferenceCard {
                              val showNetworkThumbnails by preferences.showNetworkThumbnails.collectAsState()
                              SwitchPreference(
                                  value = showNetworkThumbnails,
                                  onValueChange = { preferences.showNetworkThumbnails.set(it) },
                                  title = { Text(text = stringResource(R.string.pref_appearance_show_network_thumbnails_title)) },
                                  summary = { Text(text = stringResource(R.string.pref_appearance_show_network_thumbnails_summary)) },
                              )

                              val thumbnailPosition by preferences.thumbnailPosition.collectAsState()
                              val thumbnailPositionNames =
                                  ThumbnailPosition.entries.associateWith { stringResource(it.titleRes) }
                              ListPreference(
                                  value = thumbnailPosition,
                                  onValueChange = { preferences.thumbnailPosition.set(it) },
                                  values = ThumbnailPosition.entries,
                                  valueToText = { AnnotatedString(thumbnailPositionNames[it] ?: "") },
                                  title = { Text(text = stringResource(R.string.pref_appearance_thumbnail_position_title)) },
                                  summary = {
                                      Text(
                                          text = stringResource(
                                              R.string.pref_appearance_thumbnail_position_summary,
                                              stringResource(thumbnailPosition.titleRes),
                                          ),
                                      )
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
 * Stepped slider row on the shared preference [ListItem] geometry: title, a live value label that
 * follows the thumb while dragging, and an M3 [Slider] with tick marks for every step. The value
 * is committed only when the drag finishes.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PreferenceStepSlider(
    value: Int,
    onValueChangeFinished: (Int) -> Unit,
    min: Int,
    max: Int,
    step: Int,
    title: @Composable () -> Unit,
    valueLabel: @Composable (Int) -> String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val sliderState = remember(min, max, step) {
        SliderState(
            value = value.toFloat(),
            steps = ((max - min) / step - 1).coerceAtLeast(0),
            trackRange = min.toFloat()..max.toFloat(),
        )
    }
    var dragging by remember { mutableStateOf(false) }
    val currentOnFinished by rememberUpdatedState(onValueChangeFinished)
    LaunchedEffect(value, sliderState) {
        if (!dragging) sliderState.value = value.toFloat()
    }

    ListItem(
        headlineContent = { PreferenceTitle(title) },
        supportingContent = {
            Column {
                Text(text = valueLabel(sliderState.value.roundToInt()))
                Slider(
                    state = sliderState,
                    onValueChange = {
                        dragging = true
                        sliderState.value = it
                    },
                    onValueChangeFinished = {
                        dragging = false
                        currentOnFinished(sliderState.value.roundToInt())
                    },
                    enabled = enabled,
                )
            }
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = modifier.alpha(if (enabled) 1f else Alpha.disabled),
    )
}
