package app.marlboroadvance.mpvex.ui.preferences

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.text.format.DateUtils
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.preferences.UpdatePreferences
import app.marlboroadvance.mpvex.preferences.preference.collectAsState
import app.marlboroadvance.mpvex.presentation.Screen
import app.marlboroadvance.mpvex.ui.preferences.components.SwitchPreference
import app.marlboroadvance.mpvex.ui.theme.ComponentSize
import app.marlboroadvance.mpvex.ui.theme.IconSize
import app.marlboroadvance.mpvex.ui.theme.LocalBadgeShape
import app.marlboroadvance.mpvex.ui.theme.spacing
import app.marlboroadvance.mpvex.ui.update.CollapsibleReleaseNotes
import app.marlboroadvance.mpvex.ui.update.updateErrorText
import app.marlboroadvance.mpvex.ui.utils.readableContentWidth
import app.marlboroadvance.mpvex.ui.utils.rememberNavigator
import app.marlboroadvance.mpvex.update.GitHubReleases
import app.marlboroadvance.mpvex.update.ReleaseInfo
import app.marlboroadvance.mpvex.update.UpdateManager
import app.marlboroadvance.mpvex.update.UpdateState
import kotlinx.serialization.Serializable
import org.koin.compose.koinInject

private const val RELEASES_URL = "https://github.com/${GitHubReleases.OWNER}/${GitHubReleases.REPO}/releases"

/**
 * Settings → Updates: whether a newer stable version exists, its release notes, a link to the
 * release page on GitHub, and the auto-check setting. Nothing is downloaded or installed here;
 * updating happens from GitHub in the browser.
 *
 * The status card changes its badge and content with the update state.
 */
@Serializable
data object UpdatesScreen : Screen {
  @OptIn(ExperimentalMaterial3Api::class)
  @Composable
  override fun Content() {
    val navigator = rememberNavigator()
    val manager = koinInject<UpdateManager>()
    val preferences = koinInject<UpdatePreferences>()
    val state by manager.state.collectAsState()
    val lastCheck by preferences.lastCheckTime.collectAsState()

    PreferenceScreenScaffold(
      title = { Text(text = stringResource(R.string.update_title)) },
      onBack = navigator::goBack,
      actions = {
        // The card's own button opens GitHub then, so checking again moves up here.
        if (state is UpdateState.Available) {
          IconButton(onClick = { manager.check() }, shapes = IconButtonDefaults.shapes()) {
            Icon(
              ImageVector.vectorResource(R.drawable.ic_sym_sync),
              contentDescription = stringResource(R.string.update_check_now),
            )
          }
        }
      },
    ) { padding ->
      LazyColumn(
        modifier = Modifier.fillMaxSize().readableContentWidth(),
        contentPadding = preferenceListContentPadding(padding),
      ) {
        item(contentType = "status_card") { StatusCard(state = state, manager = manager, lastCheck = lastCheck) }

        (state as? UpdateState.Available)?.release?.let { release ->
          item(contentType = "release_notes") {
            PreferenceSection(title = stringResource(R.string.about_whats_new)) {
              PreferenceCard {
                CollapsibleReleaseNotes(
                  markdown = release.notes.ifBlank { stringResource(R.string.update_no_notes) },
                  modifier = Modifier.fillMaxWidth().padding(MaterialTheme.spacing.medium),
                )
              }
            }
          }
        }

        item(contentType = "section") {
          PreferenceSection(title = stringResource(R.string.update_settings_header)) {
            PreferenceCard {
              val autoCheck by preferences.autoCheck.collectAsState()
              SwitchPreference(
                title = stringResource(R.string.update_auto_check),
                value = autoCheck,
                onValueChange = { preferences.autoCheck.set(it) },
                icon = R.drawable.ic_sym_sync,
                summary = stringResource(R.string.update_auto_check_summary),
              )
            }
          }
        }
      }
    }
  }
}

// ---------------------------------------------------------------------------
// Status card
// ---------------------------------------------------------------------------

private enum class StatusKind { Unsupported, UpToDate, Checking, Available, Failed }

private fun statusKindOf(state: UpdateState, supported: Boolean): StatusKind = when {
  !supported -> StatusKind.Unsupported
  state is UpdateState.Checking -> StatusKind.Checking
  state is UpdateState.Available -> StatusKind.Available
  state is UpdateState.Failed -> StatusKind.Failed
  else -> StatusKind.UpToDate
}

/** Badge color of a state, and the color of the icon on it. */
@Composable
private fun badgeColors(kind: StatusKind): Pair<Color, Color> {
  val c = MaterialTheme.colorScheme
  return when (kind) {
    StatusKind.Available -> c.primary to c.onPrimary
    StatusKind.Failed -> c.errorContainer to c.onErrorContainer
    StatusKind.UpToDate, StatusKind.Checking -> c.secondaryContainer to c.onSecondaryContainer
    StatusKind.Unsupported -> c.surfaceContainerHighest to c.onSurfaceVariant
  }
}

@DrawableRes
private fun statusIcon(kind: StatusKind): Int = when (kind) {
  StatusKind.Available, StatusKind.Unsupported, StatusKind.Checking -> R.drawable.ic_sym_system_update_fill
  StatusKind.UpToDate -> R.drawable.ic_sym_check_fill
  StatusKind.Failed -> R.drawable.ic_sym_error_fill
}

@Composable
private fun StatusCard(state: UpdateState, manager: UpdateManager, lastCheck: Long) {
  PreferenceCard(
    // Screen readers announce the new state when it changes.
    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
  ) {
    AnimatedContent(
      targetState = state,
      contentKey = { statusKindOf(it, manager.isSupported) },
      label = "statusBody",
    ) { current ->
      StatusBody(state = current, manager = manager, lastCheck = lastCheck)
    }
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun StatusBody(state: UpdateState, manager: UpdateManager, lastCheck: Long) {
  val context = LocalContext.current
  val kind = statusKindOf(state, manager.isSupported)

  Column(modifier = Modifier.fillMaxWidth().padding(MaterialTheme.spacing.medium)) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium),
    ) {
      if (kind == StatusKind.Checking) {
        LoadingIndicator(modifier = Modifier.size(ComponentSize.containerLarge))
      } else {
        val (container, content) = badgeColors(kind)
        Box(
          modifier = Modifier.size(ComponentSize.containerLarge).background(container, LocalBadgeShape.current),
          contentAlignment = Alignment.Center,
        ) {
          PreferenceRowIcon(statusIcon(kind), tint = content)
        }
      }

      Column(modifier = Modifier.weight(1f)) {
        when {
          !manager.isSupported -> {
            StatusTitle(stringResource(R.string.update_not_supported_title))
            StatusText(stringResource(R.string.update_not_supported_text))
          }

          state is UpdateState.Available -> {
            StatusTitle(stringResource(R.string.update_version_title, state.release.version.toString()))
            StatusText(stringResource(R.string.update_you_have_version, manager.currentVersion))
          }

          state is UpdateState.Failed -> {
            StatusTitle(stringResource(R.string.update_failed_title))
            StatusText(updateErrorText(state.error))
          }

          state is UpdateState.Checking -> {
            StatusTitle(stringResource(R.string.update_checking))
          }

          else -> {
            StatusTitle(stringResource(R.string.update_up_to_date))
            StatusText(stringResource(R.string.update_installed_version, manager.currentVersion))
          }
        }
      }
    }

    if (!manager.isSupported || state is UpdateState.Checking) return@Column

    Spacer(Modifier.height(MaterialTheme.spacing.medium))
    if (state is UpdateState.Available) {
      Button(
        onClick = { openInBrowser(context, releasePageUrl(state.release)) },
        shapes = ButtonDefaults.shapes(),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(stringResource(R.string.update_view_on_github))
        Spacer(Modifier.width(MaterialTheme.spacing.smaller))
        Icon(ImageVector.vectorResource(R.drawable.ic_sym_open_in_new), null, Modifier.size(IconSize.small))
      }
    } else {
      FilledTonalButton(
        onClick = { manager.check() },
        shapes = ButtonDefaults.shapes(),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Icon(ImageVector.vectorResource(R.drawable.ic_sym_sync), null, Modifier.size(IconSize.small))
        Spacer(Modifier.width(MaterialTheme.spacing.smaller))
        Text(stringResource(R.string.update_check_now))
      }
    }

    Text(
      text = if (lastCheck > 0) {
        stringResource(
          R.string.update_last_checked,
          DateUtils.getRelativeTimeSpanString(lastCheck, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS),
        )
      } else {
        stringResource(R.string.update_never_checked)
      },
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
      modifier = Modifier.fillMaxWidth().padding(top = MaterialTheme.spacing.small),
    )
  }
}

private fun releasePageUrl(release: ReleaseInfo): String = release.htmlUrl.ifBlank { RELEASES_URL }

/** Opens [url] in the user's browser. Only https links are opened. */
private fun openInBrowser(context: Context, url: String) {
  val uri = Uri.parse(url)
  if (uri.scheme != "https") return
  try {
    context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
  } catch (_: ActivityNotFoundException) {
  }
}

@Composable
private fun StatusTitle(text: String) {
  Text(text = text, style = MaterialTheme.typography.titleLarge)
}

@Composable
private fun StatusText(text: String) {
  Text(
    text = text,
    style = MaterialTheme.typography.bodyMedium,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
  )
}
