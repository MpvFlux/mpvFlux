package app.marlboroadvance.mpvex.ui.preferences

import app.marlboroadvance.mpvex.ui.theme.spacing
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.preferences.DecoderPreferences
import app.marlboroadvance.mpvex.preferences.preference.collectAsState
import app.marlboroadvance.mpvex.presentation.Screen
import app.marlboroadvance.mpvex.ui.player.Debanding
import app.marlboroadvance.mpvex.ui.player.MPVProfile
import app.marlboroadvance.mpvex.ui.utils.rememberNavigator
import app.marlboroadvance.mpvex.ui.utils.readableContentWidth
import kotlinx.serialization.Serializable
import app.marlboroadvance.mpvex.ui.preferences.components.PreferenceChoice
import app.marlboroadvance.mpvex.ui.preferences.components.ListPreference
import me.zhanghai.compose.preference.ProvidePreferenceLocals
import app.marlboroadvance.mpvex.ui.preferences.components.SwitchPreference
import org.koin.compose.koinInject

@Serializable
data object DecoderPreferencesScreen : Screen {
  @OptIn(ExperimentalMaterial3Api::class)
  @Composable
  override fun Content() {
    val preferences = koinInject<DecoderPreferences>()
    val navigator = rememberNavigator()
    val context = LocalContext.current
    val isVulkanSupported = remember { VulkanUtils.isVulkanSupported(context) }
    var showGpuNextWarning by rememberSaveable { mutableStateOf(false) }

    PreferenceScreenScaffold(
      title = { Text(text = stringResource(R.string.pref_decoder)) },
      onBack = navigator::goBack,
    ) { padding ->
      ProvidePreferenceLocals {
        LazyColumn(
          modifier = Modifier.fillMaxSize().readableContentWidth(),
          contentPadding = preferenceListContentPadding(padding)
        ) {
          item(contentType = "section") {
            PreferenceSection(title = stringResource(R.string.pref_decoder_section_decoding)) {

              PreferenceCard {
                val profile by preferences.profile.collectAsState()
                val currentProfile = MPVProfile.fromValue(profile)
                ListPreference(
                  value = currentProfile,
                  onValueChange = { preferences.profile.set(it.value) },
                  values = MPVProfile.entries,
                  title = {
                    Text(
                      text = stringResource(R.string.pref_decoder_profile_title),
                    )
                  },
                  summary = {
                    Text(
                      text = "${currentProfile.displayName} · ${stringResource(profileSummaryRes(currentProfile))}",
                    )
                  },
                )

                val tryHWDecoding by preferences.tryHWDecoding.collectAsState()
                SwitchPreference(
                  value = tryHWDecoding,
                  onValueChange = {
                    preferences.tryHWDecoding.set(it)
                  },
                  title = {
                    Text(
                      text = stringResource(R.string.pref_decoder_try_hw_dec_title),
                    )
                  },
                  summary = {
                    Text(
                      text = stringResource(if (tryHWDecoding) R.string.pref_decoder_hw_summary_on else R.string.pref_decoder_hw_summary_off),
                    )
                  },
                )
              }
            }
          }

          item(contentType = "section") {
            PreferenceSection(title = stringResource(R.string.pref_decoder_section_rendering)) {

              PreferenceCard {
                val gpuNext by preferences.gpuNext.collectAsState()
                val useVulkan by preferences.useVulkan.collectAsState()
                SwitchPreference(
                  value = gpuNext,
                  onValueChange = { enabled ->
                    if (enabled && !gpuNext && !useVulkan) {
                      showGpuNextWarning = true
                    } else {
                      preferences.gpuNext.set(enabled)
                    }
                  },
                  title = {
                    Text(
                      text = stringResource(R.string.pref_decoder_gpu_next_title),
                    )
                  },
                  summary = {
                    Text(
                      text = stringResource(R.string.pref_decoder_gpu_next_summary),
                    )
                  },
                )

                SwitchPreference(
                  value = useVulkan,
                  onValueChange = { enabled ->
                    preferences.useVulkan.set(enabled)
                  },
                  enabled = isVulkanSupported,
                  title = {
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
                    ) {
                      Text(text = stringResource(R.string.pref_decoder_vulkan_title))
                      ExperimentalBadge()
                    }
                  },
                  summary = {
                    Text(
                      text = stringResource(
                        if (isVulkanSupported) R.string.pref_decoder_vulkan_summary
                        else R.string.pref_decoder_vulkan_not_supported
                      ),
                    )
                  },
                )

                val debanding by preferences.debanding.collectAsState()
                PreferenceChoice(
                  options = Debanding.entries.toList(),
                  selected = debanding,
                  onSelect = { preferences.debanding.set(it) },
                  label = { stringResource(it.titleRes) },
                  title = { Text(text = stringResource(R.string.pref_decoder_debanding_title)) },
                  footer = {
                    Text(
                      text = stringResource(debandingSummaryRes(debanding)),
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  },
                )

                val useYUV420p by preferences.useYUV420P.collectAsState()
                SwitchPreference(
                  value = useYUV420p,
                  onValueChange = {
                    preferences.useYUV420P.set(it)
                  },
                  title = {
                    Text(
                      text = stringResource(R.string.pref_decoder_yuv420p_title),
                    )
                  },
                  summary = {
                    Text(
                      text = stringResource(R.string.pref_decoder_yuv420p_summary),
                    )
                  },
                )
              }
            }
          }

          // Which formats this phone decodes in hardware: opens its own screen.
          item(contentType = "section") {
            PreferenceSection(title = stringResource(R.string.codec_support_section)) {
              PreferenceCard {
                app.marlboroadvance.mpvex.ui.preferences.components.DeviceCodecSupportRow(
                  onClick = { navigator.navigate(DeviceCodecSupportScreen) },
                )
              }
            }
          }
        }
      }

      // Kept outside the preference cards: a dialog inside PreferenceCard would be
      // counted as an extra (empty) segment and change the card's corner shapes.
      if (showGpuNextWarning) {
        AlertDialog(
          onDismissRequest = { showGpuNextWarning = false },
          title = { Text(stringResource(R.string.pref_decoder_gpu_next_enable_title)) },
          text = {
            Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller)) {
              Text(stringResource(R.string.pref_decoder_gpu_next_warning), style = MaterialTheme.typography.bodyMedium)
              Text(stringResource(R.string.pref_decoder_gpu_next_purple_screen_fix), style = MaterialTheme.typography.bodyMedium)
            }
          },
          confirmButton = {
            TextButton(onClick = {
              preferences.gpuNext.set(true)
              showGpuNextWarning = false
            }, shapes = ButtonDefaults.shapes()) {
              Text(stringResource(R.string.pref_decoder_gpu_next_enable_anyway))
            }
          },
          dismissButton = {
            TextButton(onClick = { showGpuNextWarning = false }, shapes = ButtonDefaults.shapes()) {
              Text(stringResource(R.string.generic_cancel))
            }
          },
          shape = MaterialTheme.shapes.extraLarge
        )
      }
    }
  }
}

/** What each mpv profile trades off, shown after its name. */
private fun profileSummaryRes(profile: MPVProfile): Int = when (profile) {
  MPVProfile.Fast -> R.string.pref_decoder_profile_fast
  MPVProfile.Default -> R.string.pref_decoder_profile_default
  MPVProfile.HighQuality -> R.string.pref_decoder_profile_high_quality
  MPVProfile.GpuHQ -> R.string.pref_decoder_profile_gpu_hq
  MPVProfile.LowLatency -> R.string.pref_decoder_profile_low_latency
  MPVProfile.SwFast -> R.string.pref_decoder_profile_sw_fast
}

private fun debandingSummaryRes(debanding: Debanding): Int = when (debanding) {
  Debanding.None -> R.string.pref_decoder_deband_summary_none
  Debanding.CPU -> R.string.pref_decoder_deband_summary_cpu
  Debanding.GPU -> R.string.pref_decoder_deband_summary_gpu
}

/** Small tertiary pill shown next to the title of experimental options. */
@Composable
private fun ExperimentalBadge() {
  Surface(
    shape = CircleShape,
    color = MaterialTheme.colorScheme.tertiaryContainer,
    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
  ) {
    Text(
      text = stringResource(R.string.pref_experimental_badge),
      style = MaterialTheme.typography.labelSmall,
      modifier = Modifier.padding(horizontal = MaterialTheme.spacing.smaller, vertical = MaterialTheme.spacing.extraSmall),
    )
  }
}

object VulkanUtils {
  private const val TAG = "VulkanUtils"

  fun isVulkanSupported(context: Context): Boolean {
    try {
      if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        Log.d(TAG, "Vulkan not supported: Android version ${Build.VERSION.SDK_INT} < 33 (Tiramisu)")
        return false
      }

      val packageManager = context.packageManager
      return packageManager.hasSystemFeature(PackageManager.FEATURE_VULKAN_HARDWARE_VERSION)
    } catch (e: Exception) {
      Log.e(TAG, "Error checking Vulkan support", e)
      return false
    }
  }
}
