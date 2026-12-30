package app.marlboroadvance.mpvex.ui.preferences

import `is`.xyz.mpv.Utils
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import app.marlboroadvance.mpvex.BuildConfig
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.presentation.Screen
import app.marlboroadvance.mpvex.presentation.crash.CrashActivity.Companion.collectDeviceInfo
import app.marlboroadvance.mpvex.ui.browser.cards.MetaTag
import app.marlboroadvance.mpvex.ui.browser.components.rememberActionFeedbackState
import app.marlboroadvance.mpvex.ui.theme.IconSize
import app.marlboroadvance.mpvex.ui.theme.spacing
import app.marlboroadvance.mpvex.ui.utils.readableContentWidth
import app.marlboroadvance.mpvex.ui.utils.rememberNavigator
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable
data object AboutScreen : Screen {

  private const val GITHUB_URL = "https://github.com/MpvFlux/mpvFlux"
  private const val DISCUSSIONS_URL = "$GITHUB_URL/discussions"
  private const val UPSTREAM_NAME = "marlboro-advance/mpvEx"
  private const val UPSTREAM_URL = "https://github.com/$UPSTREAM_NAME"
  private const val LATEST_RELEASE_URL = "$GITHUB_URL/releases/latest"
  private const val FEATURE_REQUEST_URL = "$GITHUB_URL/issues/new?template=feature_request.md"


  /** New bug report with the template and the app version already in the title. */
  private fun bugReportUrl(): String {
    val version = BuildConfig.VERSION_NAME.substringBefore('-')
    return "$GITHUB_URL/issues/new?template=bug_report.md&title=" + Uri.encode("[v$version] ")
  }

  /** Opens a link in the browser. Returns false (instead of crashing) if no browser exists. */
  private fun openLink(context: Context, url: String): Boolean =
    try {
      context.startActivity(
        Intent(Intent.ACTION_VIEW, url.toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
      )
      true
    } catch (_: ActivityNotFoundException) {
      false
    }

  @OptIn(ExperimentalMaterial3Api::class)
  @Composable
  override fun Content() {
    val navigator = rememberNavigator()
    val clipboard = LocalClipboard.current
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val feedback = rememberActionFeedbackState()

    val noBrowserMessage = stringResource(R.string.about_no_browser)
    val debugCopiedMessage = stringResource(R.string.about_debug_info_copied)

    val showMessage: (String) -> Unit = { message -> feedback.show(message) }
    val open: (String) -> Unit = { url ->
      if (!openLink(context, url)) feedback.show(noBrowserMessage, isError = true)
    }
    val copyText: (String, suspend () -> String, String) -> Unit = { label, text, message ->
      scope.launch {
        clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(label, text())))
        showMessage(message)
      }
    }

    val onCopy: (String, String) -> Unit = { label, value ->
      copyText(label, { value }, resources.getString(R.string.about_metric_copied, label))
    }

    PreferenceScreenScaffold(
      title = { Text(text = stringResource(R.string.pref_about_title)) },
      onBack = navigator::goBack,
    ) { padding ->
      LazyColumn(
        modifier = Modifier.fillMaxSize().readableContentWidth(),
        contentPadding = preferenceListContentPadding(padding),
      ) {
        item(contentType = "app") { AppCard() }

        item(contentType = "section") {
          PreferenceSection(title = stringResource(R.string.about_community)) {
            PreferenceCard {
              PreferenceItem(
                title = stringResource(R.string.about_report_bug),
                icon = R.drawable.ic_sym_bug_report_fill,
                trailing = PreferenceTrailing.Browser,
                onClick = {
                  // Copy debug info first so it can be pasted into the report.
                  scope.launch {
                    clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("Debug Info", collectDeviceInfo())))
                    showMessage(debugCopiedMessage)
                    open(bugReportUrl())
                  }
                },
              )
              PreferenceItem(
                title = stringResource(R.string.about_request_feature),
                icon = R.drawable.ic_sym_lightbulb_fill,
                trailing = PreferenceTrailing.Browser,
                onClick = { open(FEATURE_REQUEST_URL) },
              )
              PreferenceItem(
                title = stringResource(R.string.about_discussions),
                icon = R.drawable.ic_sym_forum_fill,
                trailing = PreferenceTrailing.Browser,
                onClick = { open(DISCUSSIONS_URL) },
              )
            }
          }
        }

        item(contentType = "section") {
          PreferenceSection(title = stringResource(R.string.about_project)) {
            PreferenceCard {
              PreferenceItem(
                title = stringResource(R.string.about_whats_new),
                icon = R.drawable.ic_sym_new_releases_fill,
                trailing = PreferenceTrailing.Browser,
                onClick = { open(LATEST_RELEASE_URL) },
              )
              PreferenceItem(
                title = stringResource(R.string.about_star_github),
                icon = R.drawable.ic_sym_star,
                trailing = PreferenceTrailing.Browser,
                onClick = { open(GITHUB_URL) },
              )
              PreferenceItem(
                title = stringResource(R.string.about_source_code),
                icon = R.drawable.ic_sym_code_fill,
                trailing = PreferenceTrailing.Browser,
                onClick = { open(GITHUB_URL) },
              )
              PreferenceItem(
                title = stringResource(R.string.about_forked_from_title),
                summary = UPSTREAM_NAME,
                icon = R.drawable.ic_sym_share_fill,
                trailing = PreferenceTrailing.Browser,
                onClick = { open(UPSTREAM_URL) },
              )
            }
          }
        }

        item(contentType = "section") {
          PreferenceSection(title = stringResource(R.string.about_this_phone)) {
            PreferenceCard {
              VersionRow(R.drawable.ic_sym_android_fill, stringResource(R.string.about_metric_android), "${Build.VERSION.RELEASE} · API ${Build.VERSION.SDK_INT}", onCopy)
              VersionRow(R.drawable.ic_sym_phone_android_fill, stringResource(R.string.about_metric_device), Build.MODEL, onCopy)
              VersionRow(R.drawable.ic_sym_memory_fill, stringResource(R.string.about_metric_hardware), Build.HARDWARE, onCopy)
              VersionRow(R.drawable.ic_sym_developer_board_fill, "ABI", Build.SUPPORTED_ABIS.firstOrNull() ?: "Unknown", onCopy)
            }
          }
        }

        item(contentType = "section") {
          PreferenceSection(title = stringResource(R.string.about_built_with)) {
            PreferenceCard {
              VersionRow(R.drawable.ic_sym_code_fill, "mpv", Utils.VERSIONS.mpv, onCopy)
              VersionRow(R.drawable.ic_sym_movie_fill, "FFmpeg", Utils.VERSIONS.ffmpeg, onCopy)
              VersionRow(R.drawable.ic_sym_settings_fill, "libplacebo", Utils.VERSIONS.libPlacebo, onCopy)
            }
          }
        }

        item(contentType = "action") {
          FilledTonalButton(
            onClick = { copyText("Debug Info", { collectDeviceInfo() }, debugCopiedMessage) },
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = MaterialTheme.spacing.small, vertical = MaterialTheme.spacing.medium),
            shapes = ButtonDefaults.shapes(),
          ) {
            Icon(
              imageVector = ImageVector.vectorResource(R.drawable.ic_sym_content_copy_fill),
              contentDescription = null,
              modifier = Modifier.size(ButtonDefaults.IconSize),
            )
            Spacer(modifier = Modifier.width(ButtonDefaults.IconSpacing))
            Text(text = stringResource(R.string.about_copy_debug_info))
          }
        }
      }
    }
  }

  @OptIn(ExperimentalMaterial3ExpressiveApi::class)
  @Composable
  private fun AppCard() {
    PreferenceCard {
      Column(
        modifier = Modifier.padding(MaterialTheme.spacing.medium),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium),
        ) {
          Image(
            painter = painterResource(id = R.drawable.ic_about_logo),
            contentDescription = stringResource(R.string.about_app_icon),
            modifier = Modifier.size(LogoSize),
          )
          Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall)) {
            Text(text = "mpvFlux", style = MaterialTheme.typography.headlineSmallEmphasized)
            Row(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall)) {
              MetaTag(text = "v${BuildConfig.VERSION_NAME.substringBefore('-')}")
              MetaTag(
                text = stringResource(if (BuildConfig.DEBUG) R.string.about_channel_debug else R.string.about_channel_stable),
              )
            }
          }
        }
        Text(
          text = stringResource(R.string.about_description),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }

  /** A version or phone detail. Tapping copies it. */
  @Composable
  private fun VersionRow(@DrawableRes icon: Int, label: String, value: String, onCopy: (String, String) -> Unit) {
    val copyLabel = stringResource(R.string.copy)
    PreferenceItem(
      title = label,
      icon = icon,
      onClick = { onCopy(label, value) },
      trailingContent = {
        Text(
          text = value,
          style = MaterialTheme.typography.bodyMedium,
          textAlign = TextAlign.End,
          modifier = Modifier.widthIn(max = MaxValueWidth),
        )
      },
      // Names the tap for screen readers ("double tap to Copy").
      modifier = Modifier.semantics { onClick(label = copyLabel, action = null) },
    )
  }

  private val LogoSize = 72.dp

  /** Room for long version names without squeezing the label. */
  private val MaxValueWidth = 200.dp
}
