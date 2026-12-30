package app.marlboroadvance.mpvex.ui.preferences

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.preferences.DecoderPreferences
import app.marlboroadvance.mpvex.preferences.preference.collectAsState
import app.marlboroadvance.mpvex.presentation.Screen
import app.marlboroadvance.mpvex.ui.player.Debanding
import app.marlboroadvance.mpvex.ui.player.MPVProfile
import app.marlboroadvance.mpvex.ui.preferences.components.ListPreference
import app.marlboroadvance.mpvex.ui.preferences.components.PreferenceChoice
import app.marlboroadvance.mpvex.ui.preferences.components.SwitchPreference
import app.marlboroadvance.mpvex.ui.theme.spacing
import app.marlboroadvance.mpvex.ui.utils.readableContentWidth
import app.marlboroadvance.mpvex.ui.utils.rememberNavigator
import kotlinx.serialization.Serializable
import org.koin.compose.koinInject

@Serializable
data object DecoderPreferencesScreen : Screen {
  @Composable
  override fun Content() {
    val navigator = rememberNavigator()
    val preferences = koinInject<DecoderPreferences>()
    val context = LocalContext.current
    val isVulkanSupported = remember { VulkanUtils.isVulkanSupported(context) }
    var showGpuNextWarning by rememberSaveable { mutableStateOf(false) }

    PreferenceScreenScaffold(
      title = { Text(text = stringResource(R.string.pref_decoder)) },
      onBack = navigator::goBack,
    ) { padding ->
      LazyColumn(
        modifier = Modifier.fillMaxSize().readableContentWidth(),
        contentPadding = preferenceListContentPadding(padding),
      ) {
        item(contentType = "section") {
          PreferenceSection(title = stringResource(R.string.pref_decoder_section_decoding)) {
            PreferenceCard {
              val tryHWDecoding by preferences.tryHWDecoding.collectAsState()
              SwitchPreference(
                title = stringResource(R.string.pref_decoder_try_hw_dec_title),
                value = tryHWDecoding,
                onValueChange = { preferences.tryHWDecoding.set(it) },
                icon = R.drawable.ic_sym_memory_fill,
                summary = stringResource(
                  if (tryHWDecoding) R.string.pref_decoder_hw_summary_on else R.string.pref_decoder_hw_summary_off,
                ),
              )

              val profile by preferences.profile.collectAsState()
              val currentProfile = MPVProfile.fromValue(profile)
              ListPreference(
                title = stringResource(R.string.pref_decoder_profile_title),
                value = currentProfile,
                onValueChange = { preferences.profile.set(it.value) },
                values = MPVProfile.entries,
                label = { it.displayName },
                icon = R.drawable.ic_sym_tune_fill,
                summary = stringResource(profileSummaryRes(currentProfile)),
              )

              // Which formats this phone decodes in hardware: opens its own screen.
              PreferenceItem(
                title = stringResource(R.string.pref_decoder_codecs_title),
                summary = stringResource(R.string.codec_support_row_summary),
                icon = R.drawable.ic_sym_verified_user,
                onClick = { navigator.navigate(DeviceCodecSupportScreen) },
                trailing = PreferenceTrailing.Page,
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
                title = stringResource(R.string.pref_decoder_gpu_next_title),
                value = gpuNext,
                onValueChange = { enabled ->
                  if (enabled && !gpuNext && !useVulkan) {
                    showGpuNextWarning = true
                  } else {
                    preferences.gpuNext.set(enabled)
                  }
                },
                icon = R.drawable.ic_sym_auto_awesome_fill,
                summary = stringResource(R.string.pref_decoder_gpu_next_summary),
              )

              SwitchPreference(
                title = stringResource(R.string.pref_decoder_vulkan_title),
                value = useVulkan,
                onValueChange = { preferences.useVulkan.set(it) },
                icon = R.drawable.ic_sym_bolt_fill,
                summary = stringResource(
                  if (isVulkanSupported) {
                    R.string.pref_decoder_vulkan_summary
                  } else {
                    R.string.pref_decoder_vulkan_not_supported
                  },
                ),
                enabled = isVulkanSupported,
                titleBadge = { ExperimentalBadge() },
              )

              val debanding by preferences.debanding.collectAsState()
              PreferenceChoice(
                title = stringResource(R.string.pref_decoder_debanding_title),
                options = Debanding.entries,
                selected = debanding,
                onSelect = { preferences.debanding.set(it) },
                label = { stringResource(it.titleRes) },
                icon = R.drawable.ic_sym_gradient_fill,
                summary = stringResource(debandingSummaryRes(debanding)),
              )
            }
          }
        }

        item(contentType = "section") {
          PreferenceSection(title = stringResource(R.string.pref_decoder_section_fixes)) {
            PreferenceCard {
              val useYUV420p by preferences.useYUV420P.collectAsState()
              SwitchPreference(
                title = stringResource(R.string.pref_decoder_yuv420p_title),
                value = useYUV420p,
                onValueChange = { preferences.useYUV420P.set(it) },
                icon = R.drawable.ic_sym_warning_fill,
                summary = stringResource(R.string.pref_decoder_yuv420p_summary),
              )
            }
          }
        }
      }
    }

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
