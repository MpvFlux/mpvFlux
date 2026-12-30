package app.marlboroadvance.mpvex.ui.preferences

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.preferences.PlayerPreferences
import app.marlboroadvance.mpvex.preferences.preference.collectAsState
import app.marlboroadvance.mpvex.presentation.Screen
import app.marlboroadvance.mpvex.ui.player.PlayerOrientation
import app.marlboroadvance.mpvex.ui.preferences.components.ListPreference
import app.marlboroadvance.mpvex.ui.preferences.components.PreferenceSlider
import app.marlboroadvance.mpvex.ui.preferences.components.SwitchPreference
import app.marlboroadvance.mpvex.ui.utils.readableContentWidth
import app.marlboroadvance.mpvex.ui.utils.rememberNavigator
import kotlinx.serialization.Serializable
import org.koin.compose.koinInject

@Serializable
data object PlayerPreferencesScreen : Screen {
  @Composable
  override fun Content() {
    val navigator = rememberNavigator()
    val preferences = koinInject<PlayerPreferences>()

    PreferenceScreenScaffold(
      title = { Text(text = stringResource(R.string.pref_player)) },
      onBack = navigator::goBack,
    ) { padding ->
      LazyColumn(
        modifier = Modifier.fillMaxSize().readableContentWidth(),
        contentPadding = preferenceListContentPadding(padding),
      ) {
        item(contentType = "section") {
          PreferenceSection(title = stringResource(R.string.pref_player_section_screen)) {
            PreferenceCard {
              val orientation by preferences.orientation.collectAsState()
              ListPreference(
                title = stringResource(R.string.pref_player_orientation),
                value = orientation,
                onValueChange = { preferences.orientation.set(it) },
                values = PlayerOrientation.entries,
                label = { stringResource(it.titleRes) },
                icon = R.drawable.ic_sym_screen_rotation,
              )

              val rememberBrightness by preferences.rememberBrightness.collectAsState()
              SwitchPreference(
                title = stringResource(R.string.pref_player_remember_brightness),
                value = rememberBrightness,
                onValueChange = { preferences.rememberBrightness.set(it) },
                icon = R.drawable.ic_sym_brightness_medium_fill,
                summary = stringResource(
                  if (rememberBrightness) R.string.pref_player_remember_brightness_summary_on else R.string.pref_player_remember_brightness_summary_off,
                ),
              )

              val keepScreenOn by preferences.keepScreenOnWhenPaused.collectAsState()
              SwitchPreference(
                title = stringResource(R.string.pref_player_keep_screen_on_paused_title),
                value = keepScreenOn,
                onValueChange = { preferences.keepScreenOnWhenPaused.set(it) },
                icon = R.drawable.ic_sym_phone_android_fill,
                summary = stringResource(
                  if (keepScreenOn) R.string.pref_player_keep_screen_on_paused_summary_on else R.string.pref_player_keep_screen_on_paused_summary_off,
                ),
              )

              val reduceMotion by preferences.reduceMotion.collectAsState()
              SwitchPreference(
                title = stringResource(R.string.pref_player_display_reduce_player_animation),
                value = reduceMotion,
                onValueChange = { preferences.reduceMotion.set(it) },
                icon = R.drawable.ic_sym_auto_awesome_fill,
                summary = stringResource(R.string.pref_player_reduce_animation_summary),
              )
            }
          }
        }

        item(contentType = "section") {
          PreferenceSection(title = stringResource(R.string.pref_player_section_start_end)) {
            PreferenceCard {
              val savePosition by preferences.savePositionOnQuit.collectAsState()
              SwitchPreference(
                title = stringResource(R.string.pref_player_save_position_on_quit),
                value = savePosition,
                onValueChange = { preferences.savePositionOnQuit.set(it) },
                icon = R.drawable.ic_sym_history,
                summary = stringResource(
                  if (savePosition) R.string.pref_player_save_position_summary_on else R.string.pref_player_save_position_summary_off,
                ),
              )

              val autoplayNext by preferences.autoplayNextVideo.collectAsState()
              SwitchPreference(
                title = stringResource(R.string.pref_autoplay_next_video_title),
                value = autoplayNext,
                onValueChange = { preferences.autoplayNextVideo.set(it) },
                icon = R.drawable.ic_sym_skip_next_fill,
                summary = stringResource(
                  if (autoplayNext) R.string.pref_autoplay_next_video_summary else R.string.pref_autoplay_next_video_summary_off,
                ),
              )

              val closeAfterEnd by preferences.closeAfterReachingEndOfVideo.collectAsState()
              SwitchPreference(
                title = stringResource(R.string.pref_player_close_after_eof),
                value = closeAfterEnd,
                onValueChange = { preferences.closeAfterReachingEndOfVideo.set(it) },
                icon = R.drawable.ic_sym_close,
                summary = stringResource(
                  if (closeAfterEnd) R.string.pref_player_close_after_eof_summary_on else R.string.pref_player_close_after_eof_summary_off,
                ),
              )

              val playlistMode by preferences.playlistMode.collectAsState()
              SwitchPreference(
                title = stringResource(R.string.pref_autoplay_title),
                value = playlistMode,
                onValueChange = { preferences.playlistMode.set(it) },
                icon = R.drawable.ic_sym_playlist_play,
                summary = stringResource(
                  if (playlistMode) R.string.pref_autoplay_summary else R.string.pref_autoplay_summary_off,
                ),
              )
            }
          }
        }

        item(contentType = "section") {
          PreferenceSection(title = stringResource(R.string.pref_player_seeking_title)) {
            PreferenceCard {
              val showDoubleTapOvals by preferences.showDoubleTapOvals.collectAsState()
              SwitchPreference(
                title = stringResource(R.string.show_splash_ovals_on_double_tap_to_seek),
                value = showDoubleTapOvals,
                onValueChange = { preferences.showDoubleTapOvals.set(it) },
                icon = R.drawable.ic_sym_gesture_fill,
                summary = stringResource(R.string.pref_player_double_tap_ovals_summary),
              )

              val showSeekTime by preferences.showSeekTimeWhileSeeking.collectAsState()
              SwitchPreference(
                title = stringResource(R.string.show_time_on_double_tap_to_seek),
                value = showSeekTime,
                onValueChange = { preferences.showSeekTimeWhileSeeking.set(it) },
                icon = R.drawable.ic_sym_timer_fill,
                summary = stringResource(R.string.pref_player_seek_time_summary),
              )

              val preciseSeeking by preferences.usePreciseSeeking.collectAsState()
              SwitchPreference(
                title = stringResource(R.string.pref_player_use_precise_seeking),
                value = preciseSeeking,
                onValueChange = { preferences.usePreciseSeeking.set(it) },
                icon = R.drawable.ic_sym_align_vertical_center_fill,
                summary = stringResource(
                  if (preciseSeeking) R.string.pref_player_precise_seeking_summary_on else R.string.pref_player_precise_seeking_summary_off,
                ),
              )

              val customSkipDuration by preferences.customSkipDuration.collectAsState()
              PreferenceSlider(
                title = stringResource(R.string.pref_player_custom_skip_duration_title),
                value = customSkipDuration,
                onValueChangeFinished = { preferences.customSkipDuration.set(it) },
                min = 5,
                max = 180,
                step = 1,
                valueLabel = { stringResource(R.string.value_seconds, it) },
                icon = R.drawable.ic_sym_fast_forward,
              )
            }
          }
        }

        item(contentType = "section") {
          PreferenceSection(title = stringResource(R.string.pref_section_pip)) {
            PreferenceCard {
              val autoPip by preferences.autoPiPOnNavigation.collectAsState()
              SwitchPreference(
                title = stringResource(R.string.pref_auto_pip_title),
                value = autoPip,
                onValueChange = { preferences.autoPiPOnNavigation.set(it) },
                icon = R.drawable.ic_sym_picture_in_picture_alt,
                summary = stringResource(R.string.pref_auto_pip_summary),
              )
            }
          }
        }
      }
    }
  }
}
