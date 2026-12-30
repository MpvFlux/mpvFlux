package app.marlboroadvance.mpvex.ui.preferences

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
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
import app.marlboroadvance.mpvex.ui.utils.readableContentWidth
import app.marlboroadvance.mpvex.ui.utils.rememberNavigator
import app.marlboroadvance.mpvex.utils.permission.rememberStorageAccess
import app.marlboroadvance.mpvex.utils.permission.rememberStorageAccessRequest
import kotlinx.serialization.Serializable
import org.koin.compose.koinInject

/** What the library shows and how it behaves: tabs, video list, watch status and thumbnails. */
@Serializable
data object LibraryPreferencesScreen : Screen {
  @Composable
  override fun Content() {
    val navigator = rememberNavigator()
    val preferences = koinInject<AppearancePreferences>()
    val browserPreferences = koinInject<BrowserPreferences>()
    val gesturePreferences = koinInject<GesturePreferences>()

    PreferenceScreenScaffold(
      title = { Text(text = stringResource(R.string.pref_library_title)) },
      onBack = navigator::goBack,
    ) { padding ->
      LazyColumn(
        modifier = Modifier.fillMaxSize().readableContentWidth(),
        contentPadding = preferenceListContentPadding(padding),
      ) {
        item(contentType = "section") {
          PreferenceSection(title = stringResource(R.string.pref_library_section_tabs)) {
            PreferenceCard {
              val showAudioTab by browserPreferences.showAudioTab.collectAsState()
              SwitchPreference(
                title = stringResource(R.string.pref_audio_show_tab_title),
                value = showAudioTab,
                onValueChange = { browserPreferences.showAudioTab.set(it) },
                icon = R.drawable.ic_sym_library_music_fill,
                summary = stringResource(R.string.pref_audio_show_tab_summary),
              )

              val showNetworkTab by preferences.showNetworkTab.collectAsState()
              val hasStorageAccess by rememberStorageAccess()
              val requestStorageAccess = rememberStorageAccessRequest()
              // Without storage access Network is the main screen, so it can't be hidden.
              SwitchPreference(
                title = stringResource(R.string.pref_appearance_network_tab_title),
                value = showNetworkTab || !hasStorageAccess,
                onValueChange = { preferences.showNetworkTab.set(it) },
                icon = R.drawable.ic_sym_language,
                summary = stringResource(
                  if (hasStorageAccess) {
                    R.string.pref_appearance_network_tab_summary
                  } else {
                    R.string.pref_appearance_network_tab_locked_summary
                  },
                ),
                enabled = hasStorageAccess,
              )
              if (!hasStorageAccess) {
                PreferenceItem(
                  title = stringResource(R.string.pref_appearance_storage_access_title),
                  summary = stringResource(R.string.pref_appearance_storage_access_summary),
                  icon = R.drawable.ic_sym_folder_open_fill,
                  onClick = requestStorageAccess,
                  trailing = PreferenceTrailing.Page,
                )
              }
            }
          }
        }

        item(contentType = "section") {
          PreferenceSection(title = stringResource(R.string.pref_appearance_section_video_list)) {
            PreferenceCard {
              val autoScrollToLastPlayed by browserPreferences.autoScrollToLastPlayed.collectAsState()
              SwitchPreference(
                title = stringResource(R.string.pref_appearance_auto_scroll_title),
                value = autoScrollToLastPlayed,
                onValueChange = { browserPreferences.autoScrollToLastPlayed.set(it) },
                icon = R.drawable.ic_sym_history,
                summary = stringResource(R.string.pref_appearance_auto_scroll_summary),
              )

              val tapThumbnailToSelect by gesturePreferences.tapThumbnailToSelect.collectAsState()
              SwitchPreference(
                title = stringResource(R.string.pref_gesture_tap_thumbnail_to_select_title),
                value = tapThumbnailToSelect,
                onValueChange = { gesturePreferences.tapThumbnailToSelect.set(it) },
                icon = R.drawable.ic_sym_check_circle_fill,
                summary = stringResource(R.string.pref_gesture_tap_thumbnail_to_select_summary),
              )
            }
          }
        }

        item(contentType = "section") {
          PreferenceSection(title = stringResource(R.string.pref_appearance_section_watch_status)) {
            PreferenceCard {
              val showUnplayedOldVideoLabel by preferences.showUnplayedOldVideoLabel.collectAsState()
              SwitchPreference(
                title = stringResource(R.string.pref_appearance_show_unplayed_old_video_label_title),
                value = showUnplayedOldVideoLabel,
                onValueChange = { preferences.showUnplayedOldVideoLabel.set(it) },
                icon = R.drawable.ic_sym_new_releases_fill,
                summary = stringResource(R.string.pref_appearance_show_unplayed_old_video_label_summary),
              )

              val unplayedOldVideoDays by preferences.unplayedOldVideoDays.collectAsState()
              PreferenceSlider(
                title = stringResource(R.string.pref_appearance_unplayed_old_video_days_title),
                value = unplayedOldVideoDays,
                onValueChangeFinished = { preferences.unplayedOldVideoDays.set(it) },
                min = 1,
                max = 30,
                step = 1,
                valueLabel = { pluralStringResource(R.plurals.value_days, it, it) },
                icon = R.drawable.ic_sym_calendar_today_fill,
                enabled = showUnplayedOldVideoLabel,
              )

              val watchedThreshold by browserPreferences.watchedThreshold.collectAsState()
              PreferenceSlider(
                title = stringResource(R.string.pref_appearance_watched_threshold_title),
                value = watchedThreshold,
                onValueChangeFinished = { browserPreferences.watchedThreshold.set(it) },
                min = 50,
                max = 100,
                step = 5,
                valueLabel = { stringResource(R.string.value_percent, it) },
                icon = R.drawable.ic_sym_done_all,
              )
            }
          }
        }

        item(contentType = "section") {
          PreferenceSection(title = stringResource(R.string.pref_appearance_section_thumbnails)) {
            PreferenceCard {
              val thumbnailPosition by preferences.thumbnailPosition.collectAsState()
              ListPreference(
                title = stringResource(R.string.pref_appearance_thumbnail_position_title),
                value = thumbnailPosition,
                onValueChange = { preferences.thumbnailPosition.set(it) },
                values = ThumbnailPosition.entries,
                label = { stringResource(it.titleRes) },
                icon = R.drawable.ic_sym_image_fill,
              )

              val showNetworkThumbnails by preferences.showNetworkThumbnails.collectAsState()
              SwitchPreference(
                title = stringResource(R.string.pref_appearance_show_network_thumbnails_title),
                value = showNetworkThumbnails,
                onValueChange = { preferences.showNetworkThumbnails.set(it) },
                icon = R.drawable.ic_sym_link_fill,
                summary = stringResource(R.string.pref_appearance_show_network_thumbnails_summary),
              )
            }
          }
        }
      }
    }
  }
}
