package app.marlboroadvance.mpvex.ui.preferences

import app.marlboroadvance.mpvex.ui.preferences.components.PreferenceSlider
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.preferences.PlayerPreferences
import app.marlboroadvance.mpvex.preferences.preference.collectAsState
import app.marlboroadvance.mpvex.presentation.Screen
import app.marlboroadvance.mpvex.ui.player.PlayerOrientation
import app.marlboroadvance.mpvex.ui.utils.rememberNavigator
import app.marlboroadvance.mpvex.ui.utils.readableContentWidth
import kotlinx.serialization.Serializable
import app.marlboroadvance.mpvex.ui.preferences.components.ListPreference
import me.zhanghai.compose.preference.ProvidePreferenceLocals
import app.marlboroadvance.mpvex.ui.preferences.components.SwitchPreference
import org.koin.compose.koinInject

@Serializable
data object PlayerPreferencesScreen : Screen {
  @OptIn(ExperimentalMaterial3Api::class)
  @Composable
  override fun Content() {
    val navigator = rememberNavigator()
    val preferences = koinInject<PlayerPreferences>()

    val orientationNames = PlayerOrientation.entries.associateWith { stringResource(it.titleRes) }

    PreferenceScreenScaffold(
      title = { Text(text = stringResource(R.string.pref_player)) },
      onBack = navigator::goBack,
    ) { padding ->
      ProvidePreferenceLocals {
        LazyColumn(
          modifier = Modifier.fillMaxSize().readableContentWidth(),
          contentPadding = preferenceListContentPadding(padding)
        ) {
          // ---------------------------------------------------------------
          // Orientation & Display
          // ---------------------------------------------------------------
          item(contentType = "section") {
            PreferenceSection(title = stringResource(R.string.pref_section_orientation_display)) {

              PreferenceCard {
                val orientation by preferences.orientation.collectAsState()
                ListPreference(
                  value = orientation,
                  onValueChange = preferences.orientation::set,
                  values = PlayerOrientation.entries,
                  valueToText = { AnnotatedString(orientationNames[it] ?: "") },
                  title = {
                    Text(
                      text = stringResource(id = R.string.pref_player_orientation),
                    )
                  },
                  summary = {
                    Text(
                      text = orientationNames[orientation] ?: "",
                    )
                  },
                )

                val rememberBrightness by preferences.rememberBrightness.collectAsState()
                SwitchPreference(
                  value = rememberBrightness,
                  onValueChange = preferences.rememberBrightness::set,
                  title = {
                    Text(
                      text = stringResource(R.string.pref_player_remember_brightness),
                    )
                  },
                  summary = {
                    Text(
                      text = stringResource(if (rememberBrightness) R.string.pref_player_remember_brightness_summary_on else R.string.pref_player_remember_brightness_summary_off),
                    )
                  },
                )

                val keepScreenOnWhenPaused by preferences.keepScreenOnWhenPaused.collectAsState()
                SwitchPreference(
                  value = keepScreenOnWhenPaused,
                  onValueChange = preferences.keepScreenOnWhenPaused::set,
                  title = {
                    Text(
                      text = stringResource(R.string.pref_player_keep_screen_on_paused_title),
                    )
                  },
                  summary = {
                    Text(
                      text = if (keepScreenOnWhenPaused)
                        stringResource(R.string.pref_player_keep_screen_on_paused_summary_on)
                      else
                        stringResource(R.string.pref_player_keep_screen_on_paused_summary_off),
                    )
                  },
                )

                val reduceMotion by preferences.reduceMotion.collectAsState()
                SwitchPreference(
                  value = reduceMotion,
                  onValueChange = preferences.reduceMotion::set,
                  title = {
                    Text(
                      text = stringResource(R.string.pref_player_display_reduce_player_animation),
                    )
                  },
                  summary = {
                    Text(
                      text = stringResource(R.string.pref_player_reduce_animation_summary),
                    )
                  },
                )
              }
            }
          }

          // ---------------------------------------------------------------
          // Playback & Resume
          // ---------------------------------------------------------------
          item(contentType = "section") {
            PreferenceSection(title = stringResource(R.string.pref_section_playback_resume)) {

              PreferenceCard {
                val savePositionOnQuit by preferences.savePositionOnQuit.collectAsState()
                SwitchPreference(
                  value = savePositionOnQuit,
                  onValueChange = preferences.savePositionOnQuit::set,
                  title = {
                    Text(
                      text = stringResource(R.string.pref_player_save_position_on_quit),
                    )
                  },
                  summary = {
                    Text(
                      text = stringResource(if (savePositionOnQuit) R.string.pref_player_save_position_summary_on else R.string.pref_player_save_position_summary_off),
                    )
                  },
                )

                val closeAfterEndOfVideo by preferences.closeAfterReachingEndOfVideo.collectAsState()
                SwitchPreference(
                  value = closeAfterEndOfVideo,
                  onValueChange = preferences.closeAfterReachingEndOfVideo::set,
                  title = {
                    Text(
                      text = stringResource(id = R.string.pref_player_close_after_eof),
                    )
                  },
                  summary = {
                    Text(
                      text = stringResource(if (closeAfterEndOfVideo) R.string.pref_player_close_after_eof_summary_on else R.string.pref_player_close_after_eof_summary_off),
                    )
                  },
                )
              }
            }
          }

          // ---------------------------------------------------------------
          // Playlist & Autoplay
          // ---------------------------------------------------------------
          item(contentType = "section") {
            PreferenceSection(title = stringResource(R.string.pref_section_playlist_autoplay)) {

              PreferenceCard {
                val autoplayNextVideo by preferences.autoplayNextVideo.collectAsState()
                SwitchPreference(
                  value = autoplayNextVideo,
                  onValueChange = preferences.autoplayNextVideo::set,
                  title = {
                    Text(
                      text = stringResource(R.string.pref_autoplay_next_video_title),
                    )
                  },
                  summary = {
                    Text(
                      text = if (autoplayNextVideo)
                        stringResource(R.string.pref_autoplay_next_video_summary)
                      else
                        stringResource(R.string.pref_autoplay_next_video_summary_off),
                    )
                  },
                )

                val playlistMode by preferences.playlistMode.collectAsState()
                SwitchPreference(
                  value = playlistMode,
                  onValueChange = preferences.playlistMode::set,
                  title = {
                    Text(
                      text = stringResource(R.string.pref_autoplay_title),
                    )
                  },
                  summary = {
                    Text(
                      text = if (playlistMode)
                        stringResource(R.string.pref_autoplay_summary)
                      else
                        stringResource(R.string.pref_autoplay_summary_off),
                    )
                  },
                )
              }
            }
          }

          // ---------------------------------------------------------------
          // Seeking
          // ---------------------------------------------------------------
          item(contentType = "section") {
            PreferenceSection(title = stringResource(R.string.pref_player_seeking_title)) {

              PreferenceCard {
                val showDoubleTapOvals by preferences.showDoubleTapOvals.collectAsState()
                SwitchPreference(
                  value = showDoubleTapOvals,
                  onValueChange = preferences.showDoubleTapOvals::set,
                  title = {
                    Text(
                      text = stringResource(R.string.show_splash_ovals_on_double_tap_to_seek),
                    )
                  },
                  summary = {
                    Text(
                      text = stringResource(R.string.pref_player_double_tap_ovals_summary),
                    )
                  },
                )

                val showSeekTimeWhileSeeking by preferences.showSeekTimeWhileSeeking.collectAsState()
                SwitchPreference(
                  value = showSeekTimeWhileSeeking,
                  onValueChange = preferences.showSeekTimeWhileSeeking::set,
                  title = {
                    Text(
                      text = stringResource(R.string.show_time_on_double_tap_to_seek),
                    )
                  },
                  summary = {
                    Text(
                      text = stringResource(R.string.pref_player_seek_time_summary),
                    )
                  },
                )

                val usePreciseSeeking by preferences.usePreciseSeeking.collectAsState()
                SwitchPreference(
                  value = usePreciseSeeking,
                  onValueChange = preferences.usePreciseSeeking::set,
                  title = {
                    Text(
                      text = stringResource(R.string.pref_player_use_precise_seeking),
                    )
                  },
                  summary = {
                    Text(
                      text = stringResource(if (usePreciseSeeking) R.string.pref_player_precise_seeking_summary_on else R.string.pref_player_precise_seeking_summary_off),
                    )
                  },
                )

                val customSkipDuration by preferences.customSkipDuration.collectAsState()
                PreferenceSlider(
                  value = customSkipDuration,
                  onValueChangeFinished = { preferences.customSkipDuration.set(it) },
                  min = 5,
                  max = 180,
                  step = 1,
                  title = { Text(text = stringResource(R.string.pref_player_custom_skip_duration_title)) },
                  valueLabel = { value -> pluralStringResource(R.plurals.pref_player_custom_skip_summary, value, value) },
                )
              }
            }
          }

          // ---------------------------------------------------------------
          // Picture-in-Picture
          // ---------------------------------------------------------------
          item(contentType = "section") {
            PreferenceSection(title = stringResource(R.string.pref_section_pip)) {

              PreferenceCard {
                val autoPiPOnNavigation by preferences.autoPiPOnNavigation.collectAsState()
                SwitchPreference(
                  value = autoPiPOnNavigation,
                  onValueChange = preferences.autoPiPOnNavigation::set,
                  title = {
                    Text(
                      text = stringResource(R.string.pref_auto_pip_title),
                    )
                  },
                  summary = {
                    Text(
                      text = stringResource(R.string.pref_auto_pip_summary),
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
