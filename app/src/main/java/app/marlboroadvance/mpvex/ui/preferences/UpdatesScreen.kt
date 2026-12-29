package app.marlboroadvance.mpvex.ui.preferences

import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.calculateEndPadding
import app.marlboroadvance.mpvex.ui.theme.settingsAccentColors
import app.marlboroadvance.mpvex.ui.theme.SettingsAccent
import app.marlboroadvance.mpvex.ui.theme.LocalBadgeShape
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.text.format.DateUtils
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.marlboroadvance.mpvex.ui.theme.ComponentSize
import app.marlboroadvance.mpvex.ui.theme.IconSize
import app.marlboroadvance.mpvex.ui.theme.spacing
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.preferences.UpdatePreferences
import app.marlboroadvance.mpvex.preferences.preference.collectAsState
import app.marlboroadvance.mpvex.presentation.Screen
import app.marlboroadvance.mpvex.ui.preferences.components.SwitchPreference
import app.marlboroadvance.mpvex.ui.update.CollapsibleReleaseNotes
import app.marlboroadvance.mpvex.ui.update.updateErrorText
import app.marlboroadvance.mpvex.ui.utils.rememberNavigator
import app.marlboroadvance.mpvex.ui.utils.readableContentWidth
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
 * The status card changes color, badge shape and content with the update state.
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
    ) { padding ->
      val layoutDirection = LocalLayoutDirection.current
      Box(modifier = Modifier.fillMaxSize().padding(top = padding.calculateTopPadding())) {
        LazyColumn(
          modifier = Modifier.fillMaxSize().readableContentWidth(),
          contentPadding = PaddingValues(
            start = padding.calculateStartPadding(layoutDirection),
            end = padding.calculateEndPadding(layoutDirection),
            bottom = padding.calculateBottomPadding() + MaterialTheme.spacing.large,
          ),
        ) {
          item(contentType = "status_card") { StatusCard(state = state, manager = manager, lastCheck = lastCheck) }

          (state as? UpdateState.Available)?.release?.let { release ->
            item(contentType = "release_notes_card") { ReleaseNotesCard(release = release) }
          }

          item(contentType = "section") {
            PreferenceSection(title = stringResource(R.string.update_settings_header)) {
              val autoCheck by preferences.autoCheck.collectAsState()
              PreferenceCard {
                SwitchRow(
                  icon = R.drawable.ic_sym_sync,
                  title = stringResource(R.string.update_auto_check),
                  summary = stringResource(R.string.update_auto_check_summary),
                  checked = autoCheck,
                  onCheckedChange = { preferences.autoCheck.set(it) },
                )
              }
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

private data class StatusColors(
  val container: Color,
  val content: Color,
  val badge: Color,
  val onBadge: Color,
)

/** One color role per state, so the state reads before any text does. */
@Composable
private fun statusColors(kind: StatusKind): StatusColors {
  val c = MaterialTheme.colorScheme
  return when (kind) {
    StatusKind.Available -> StatusColors(c.primaryContainer, c.onPrimaryContainer, c.primary, c.onPrimary)
    StatusKind.Failed -> StatusColors(c.errorContainer, c.onErrorContainer, c.error, c.onError)
    StatusKind.UpToDate -> StatusColors(c.tertiaryContainer, c.onTertiaryContainer, c.tertiary, c.onTertiary)
    StatusKind.Checking -> StatusColors(c.surfaceContainerHigh, c.onSurface, c.secondaryContainer, c.onSecondaryContainer)
    StatusKind.Unsupported -> StatusColors(c.surfaceContainerLow, c.onSurface, c.surfaceContainerHighest, c.onSurfaceVariant)
  }
}

@DrawableRes
private fun statusIcon(kind: StatusKind): Int = when (kind) {
  StatusKind.Available, StatusKind.Unsupported, StatusKind.Checking -> R.drawable.ic_sym_system_update
  StatusKind.UpToDate -> R.drawable.ic_sym_check_circle_fill
  StatusKind.Failed -> R.drawable.ic_sym_error
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun statusShape(kind: StatusKind): Shape {
  val polygon = when (kind) {
    StatusKind.Available -> MaterialShapes.SoftBurst
    StatusKind.UpToDate -> MaterialShapes.Cookie9Sided
    StatusKind.Failed -> MaterialShapes.Pentagon
    StatusKind.Checking, StatusKind.Unsupported -> MaterialShapes.Cookie6Sided
  }
  // toShape() is itself @Composable (it remembers the shape), so it must not be called inside remember { }.
  return polygon.toShape()
}

@Composable
private fun StatusCard(state: UpdateState, manager: UpdateManager, lastCheck: Long) {
  val kind = statusKindOf(state, manager.isSupported)
  val target = statusColors(kind)
  val containerColor by animateColorAsState(target.container, label = "statusContainer")
  val contentColor by animateColorAsState(target.content, label = "statusContent")
  val badgeColor by animateColorAsState(target.badge, label = "statusBadge")
  val onBadgeColor by animateColorAsState(target.onBadge, label = "statusOnBadge")

  Surface(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = MaterialTheme.spacing.medium, vertical = MaterialTheme.spacing.smaller)
      // Screen readers announce the new state when it changes.
      .semantics { liveRegion = LiveRegionMode.Polite },
    shape = MaterialTheme.shapes.extraLarge,
    color = containerColor,
    contentColor = contentColor,
  ) {
    AnimatedContent(
      targetState = state,
      contentKey = { statusKindOf(it, manager.isSupported) },
      label = "statusBody",
    ) { current ->
      StatusBody(
        state = current,
        manager = manager,
        lastCheck = lastCheck,
        badgeColor = badgeColor,
        onBadgeColor = onBadgeColor,
      )
    }
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
private fun StatusBody(
  state: UpdateState,
  manager: UpdateManager,
  lastCheck: Long,
  badgeColor: Color,
  onBadgeColor: Color,
) {
  val context = LocalContext.current
  val kind = statusKindOf(state, manager.isSupported)
  val actionColors = ButtonDefaults.buttonColors(containerColor = badgeColor, contentColor = onBadgeColor)

  Column(
    modifier = Modifier.fillMaxWidth().padding(MaterialTheme.spacing.large),
    verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium),
  ) {
    // Badge (or spinner) next to the title and supporting text, left-aligned.
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium),
    ) {
      if (kind == StatusKind.Checking) {
        Box(modifier = Modifier.size(ComponentSize.containerHero), contentAlignment = Alignment.Center) {
          LoadingIndicator(modifier = Modifier.size(IconSize.hero))
        }
      } else {
        TonalBadge(
          icon = statusIcon(kind),
          containerColor = badgeColor,
          contentColor = onBadgeColor,
          shape = statusShape(kind),
          size = ComponentSize.containerHero,
          iconSize = IconSize.large,
        )
      }

      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall),
      ) {
        when {
          !manager.isSupported -> {
            StatusTitle(stringResource(R.string.update_not_supported_title))
            StatusText(stringResource(R.string.update_not_supported_text))
          }

          state is UpdateState.Available -> {
            StatusTitle(stringResource(R.string.update_available_title, state.release.version.toString()))
            StatusText(stringResource(R.string.update_you_have, manager.currentVersion))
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

    // Actions. "Check now" lives only here; the settings section no longer repeats it.
    when {
      !manager.isSupported || state is UpdateState.Checking -> Unit

      state is UpdateState.Available -> {
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
          verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall),
        ) {
          Button(
            onClick = { openInBrowser(context, releasePageUrl(state.release)) },
            colors = actionColors,
            shapes = ButtonDefaults.shapes(),
          ) {
            Text(stringResource(R.string.update_view_on_github))
            Spacer(Modifier.width(MaterialTheme.spacing.smaller))
            Icon(ImageVector.vectorResource(R.drawable.ic_sym_open_in_new), null, Modifier.size(IconSize.small))
          }
          TextButton(onClick = { manager.check() }, shapes = ButtonDefaults.shapes()) {
            Text(stringResource(R.string.update_check_now))
          }
        }
      }

      else -> {
        Button(onClick = { manager.check() }, colors = actionColors, shapes = ButtonDefaults.shapes()) {
          Icon(ImageVector.vectorResource(R.drawable.ic_sym_sync), null, Modifier.size(IconSize.small))
          Spacer(Modifier.width(MaterialTheme.spacing.smaller))
          Text(stringResource(R.string.update_check_now))
        }
      }
    }

    // Last checked, folded into the card.
    if (manager.isSupported && state !is UpdateState.Checking) {
      val lastCheckedText = if (lastCheck > 0) {
        stringResource(
          R.string.update_last_checked,
          DateUtils.getRelativeTimeSpanString(lastCheck, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS),
        )
      } else {
        stringResource(R.string.update_never_checked)
      }
      Text(
        text = lastCheckedText,
        style = MaterialTheme.typography.labelMedium,
        color = LocalContentColor.current,
      )
    }
  }
}

/** "What's new in X": a tonal card with a badge + title header above the collapsible notes. */
@Composable
private fun ReleaseNotesCard(release: ReleaseInfo) {
  Surface(
    modifier = Modifier.fillMaxWidth().padding(horizontal = MaterialTheme.spacing.medium, vertical = MaterialTheme.spacing.smaller),
    shape = MaterialTheme.shapes.extraLarge,
    color = preferenceCardColor(),
    contentColor = MaterialTheme.colorScheme.onSurface,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(MaterialTheme.spacing.large),
      verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium),
      ) {
        val badge = settingsAccentColors(SettingsAccent.Updates)
        TonalBadge(
          icon = ImageVector.vectorResource(R.drawable.ic_sym_auto_awesome_fill),
          containerColor = badge.container,
          contentColor = badge.onContainer,
          shape = LocalBadgeShape.current,
          size = ComponentSize.badge,
          iconSize = IconSize.small,
        )
        Text(
          text = stringResource(R.string.update_whats_new_in, release.version.toString()),
          style = MaterialTheme.typography.titleMediumEmphasized,
          modifier = Modifier.weight(1f),
        )
      }
      CollapsibleReleaseNotes(
        markdown = release.notes.ifBlank { stringResource(R.string.update_no_notes) },
        modifier = Modifier.fillMaxWidth(),
      )
    }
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
private fun TonalBadge(
  @DrawableRes icon: Int,
  containerColor: Color,
  contentColor: Color,
  shape: Shape,
  size: Dp,
  iconSize: Dp,
) {
  TonalBadge(
    icon = ImageVector.vectorResource(icon),
    containerColor = containerColor,
    contentColor = contentColor,
    shape = shape,
    size = size,
    iconSize = iconSize,
  )
}

@Composable
private fun TonalBadge(
  icon: ImageVector,
  containerColor: Color,
  contentColor: Color,
  shape: Shape,
  size: Dp,
  iconSize: Dp,
) {
  Box(
    modifier = Modifier.size(size).background(containerColor, shape),
    contentAlignment = Alignment.Center,
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      modifier = Modifier.size(iconSize),
      tint = contentColor,
    )
  }
}

@Composable
private fun StatusTitle(text: String) {
  Text(text = text, style = MaterialTheme.typography.titleLargeEmphasized)
}

@Composable
private fun StatusText(text: String) {
  Text(
    text = text,
    style = MaterialTheme.typography.bodyMedium,
    color = LocalContentColor.current,
  )
}

// ---------------------------------------------------------------------------
// Rows
// ---------------------------------------------------------------------------

@Composable
private fun SwitchRow(
  @DrawableRes icon: Int,
  title: String,
  summary: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
) {
  SwitchPreference(
    value = checked,
    onValueChange = onCheckedChange,
    title = { Text(title) },
    summary = { Text(summary) },
    icon = { PreferenceIcon(imageVector = ImageVector.vectorResource(icon), accent = SettingsAccent.Updates) },
  )
}
