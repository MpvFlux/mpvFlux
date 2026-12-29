package app.marlboroadvance.mpvex.ui.preferences

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.preferences.AppearancePreferences
import app.marlboroadvance.mpvex.preferences.BrowserPreferences
import app.marlboroadvance.mpvex.preferences.GesturePreferences
import app.marlboroadvance.mpvex.preferences.ThumbnailPosition
import app.marlboroadvance.mpvex.preferences.preference.collectAsState
import app.marlboroadvance.mpvex.presentation.Screen
import app.marlboroadvance.mpvex.ui.preferences.components.ListPreference
import app.marlboroadvance.mpvex.ui.preferences.components.PreferenceSlider
import app.marlboroadvance.mpvex.ui.preferences.components.SwitchPreference
import app.marlboroadvance.mpvex.ui.utils.rememberNavigator
import app.marlboroadvance.mpvex.ui.utils.readableContentWidth
import app.marlboroadvance.mpvex.utils.permission.rememberStorageAccess
import app.marlboroadvance.mpvex.utils.permission.rememberStorageAccessRequest
import kotlinx.serialization.Serializable
import me.zhanghai.compose.preference.ProvidePreferenceLocals
import org.koin.compose.koinInject

/** What the library shows and how it behaves: tabs, video list, watch status and thumbnails. */
@Serializable
data object LibraryPreferencesScreen : Screen {
    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val preferences = koinInject<AppearancePreferences>()
        val browserPreferences = koinInject<BrowserPreferences>()
        val gesturePreferences = koinInject<GesturePreferences>()
        val navigator = rememberNavigator()

        PreferenceScreenScaffold(
          title = { Text(text = stringResource(R.string.pref_library_title)) },
          onBack = navigator::goBack,
        ) { padding ->
            ProvidePreferenceLocals {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().readableContentWidth(),
                    contentPadding = preferenceListContentPadding(padding),
                ) {
                    // Home screen: which tabs show in the bottom bar.
                    item(contentType = "section") {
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
                    item(contentType = "section") {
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
                    item(contentType = "section") {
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
                              PreferenceSlider(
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
                              PreferenceSlider(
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
                    item(contentType = "section") {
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
