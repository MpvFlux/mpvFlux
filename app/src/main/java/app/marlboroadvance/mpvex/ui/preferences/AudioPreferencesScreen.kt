package app.marlboroadvance.mpvex.ui.preferences

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.preferences.AudioChannels
import app.marlboroadvance.mpvex.preferences.AudioPreferences
import app.marlboroadvance.mpvex.preferences.BrowserPreferences
import app.marlboroadvance.mpvex.preferences.preference.collectAsState
import app.marlboroadvance.mpvex.presentation.Screen
import app.marlboroadvance.mpvex.ui.browser.sheets.rememberAudioFolderPicker
import app.marlboroadvance.mpvex.ui.preferences.components.LanguagePickerPreference
import app.marlboroadvance.mpvex.ui.preferences.components.ListPreference
import app.marlboroadvance.mpvex.ui.preferences.components.PreferenceSlider
import app.marlboroadvance.mpvex.ui.preferences.components.SaveFolderPreference
import app.marlboroadvance.mpvex.ui.preferences.components.SwitchPreference
import app.marlboroadvance.mpvex.ui.utils.readableContentWidth
import app.marlboroadvance.mpvex.ui.utils.rememberNavigator
import app.marlboroadvance.mpvex.utils.storage.AudioFolderStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import org.koin.compose.koinInject

@Serializable
data object AudioPreferencesScreen : Screen {
  @Composable
  override fun Content() {
    val navigator = rememberNavigator()
    val context = LocalContext.current
    val preferences = koinInject<AudioPreferences>()
    val browserPreferences = koinInject<BrowserPreferences>()

    PreferenceScreenScaffold(
      title = { Text(text = stringResource(R.string.pref_audio)) },
      onBack = navigator::goBack,
    ) { padding ->
      LazyColumn(
        modifier = Modifier.fillMaxSize().readableContentWidth(),
        contentPadding = preferenceListContentPadding(padding),
      ) {
        item(contentType = "section") {
          PreferenceSection(title = stringResource(R.string.pref_section_playback)) {
            PreferenceCard {
              val preferredLanguages by preferences.preferredLanguages.collectAsState()
              LanguagePickerPreference(
                title = stringResource(R.string.pref_preferred_language),
                value = preferredLanguages,
                onValueChange = { preferences.preferredLanguages.set(it) },
              )

              val audioChannel by preferences.audioChannels.collectAsState()
              ListPreference(
                title = stringResource(R.string.pref_audio_channels),
                value = audioChannel,
                onValueChange = { preferences.audioChannels.set(it) },
                values = AudioChannels.entries,
                label = { stringResource(it.title) },
                icon = R.drawable.ic_sym_volume_up_fill,
              )

              val backgroundPlayback by preferences.automaticBackgroundPlayback.collectAsState()
              SwitchPreference(
                title = stringResource(R.string.background_playback_title),
                value = backgroundPlayback,
                onValueChange = { preferences.automaticBackgroundPlayback.set(it) },
                icon = R.drawable.ic_sym_headphones,
                summary = stringResource(
                  if (backgroundPlayback) R.string.pref_audio_background_summary_on else R.string.pref_audio_background_summary_off,
                ),
              )
            }
          }
        }

        item(contentType = "section") {
          PreferenceSection(title = stringResource(R.string.pref_audio_section_sound)) {
            PreferenceCard {
              val volumeBoostCap by preferences.volumeBoostCap.collectAsState()
              PreferenceSlider(
                title = stringResource(R.string.pref_audio_volume_boost_cap),
                value = volumeBoostCap,
                onValueChangeFinished = { preferences.volumeBoostCap.set(it) },
                min = 0,
                max = 200,
                step = 5,
                valueLabel = {
                  if (it == 0) stringResource(R.string.lang_off) else stringResource(R.string.value_percent, 100 + it)
                },
                icon = R.drawable.ic_sym_volume_up_fill,
              )

              val volumeNormalization by preferences.volumeNormalization.collectAsState()
              SwitchPreference(
                title = stringResource(R.string.pref_audio_volume_normalization_title),
                value = volumeNormalization,
                onValueChange = { preferences.volumeNormalization.set(it) },
                icon = R.drawable.ic_sym_align_vertical_center_fill,
                summary = stringResource(R.string.pref_audio_volume_normalization_summary),
              )

              val audioPitchCorrection by preferences.audioPitchCorrection.collectAsState()
              SwitchPreference(
                title = stringResource(R.string.pref_audio_voices_natural_title),
                value = audioPitchCorrection,
                onValueChange = { preferences.audioPitchCorrection.set(it) },
                icon = R.drawable.ic_sym_speed,
                summary = stringResource(R.string.pref_audio_voices_natural_summary),
              )
            }
          }
        }

        item(contentType = "section") {
          PreferenceSection(title = stringResource(R.string.pref_audio_section_extracted)) {
            PreferenceCard {
              val audioTreeValue by browserPreferences.audioOutputTreeUri.collectAsState()
              var audioFolderName by remember { mutableStateOf<String?>(null) }
              // Choosing the same folder again restores access without changing the saved value.
              var folderPicks by remember { mutableIntStateOf(0) }
              LaunchedEffect(audioTreeValue, folderPicks) {
                val treeUri = AudioFolderStore.parse(audioTreeValue)
                audioFolderName = withContext(Dispatchers.IO) {
                  if (AudioFolderStore.hasAccess(context, treeUri)) {
                    AudioFolderStore.displayName(context, treeUri!!)
                  } else {
                    null
                  }
                }
              }
              SaveFolderPreference(
                folder = audioFolderName,
                noFolder = stringResource(R.string.extract_audio_no_folder),
                onPick = rememberAudioFolderPicker(onPicked = { folderPicks++ }),
              )
            }
          }
        }
      }
    }
  }
}
