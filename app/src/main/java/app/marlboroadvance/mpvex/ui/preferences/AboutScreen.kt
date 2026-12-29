package app.marlboroadvance.mpvex.ui.preferences

import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.onClick
import app.marlboroadvance.mpvex.ui.browser.components.rememberActionFeedbackState
import androidx.compose.material3.SegmentedListItem
import app.marlboroadvance.mpvex.ui.theme.settingsAccentColors
import app.marlboroadvance.mpvex.ui.theme.SettingsAccent
import app.marlboroadvance.mpvex.ui.theme.LocalBadgeShape
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.marlboroadvance.mpvex.ui.theme.Alpha
import app.marlboroadvance.mpvex.ui.theme.ComponentSize
import app.marlboroadvance.mpvex.ui.theme.IconSize
import app.marlboroadvance.mpvex.ui.theme.spacing
import androidx.core.net.toUri
import app.marlboroadvance.mpvex.BuildConfig
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.presentation.Screen
import app.marlboroadvance.mpvex.presentation.crash.CrashActivity.Companion.collectDeviceInfo
import app.marlboroadvance.mpvex.ui.utils.rememberNavigator
import `is`.xyz.mpv.Utils
import app.marlboroadvance.mpvex.ui.utils.readableContentWidth
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable
data object AboutScreen : Screen {

  private const val GITHUB_URL = "https://github.com/MpvFlux/mpvFlux"
  private const val DISCUSSIONS_URL = "$GITHUB_URL/discussions"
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

  private data class LinkItem(
    val icon: ImageVector,
    val label: String,
    val onClick: () -> Unit,
  )

  private data class MetricItem(
    val icon: ImageVector,
    val label: String,
    val value: String,
  )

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

    val links = listOf(
      LinkItem(ImageVector.vectorResource(R.drawable.ic_sym_bug_report_fill), stringResource(R.string.about_report_bug)) {
        // Copy debug info first so it can be pasted into the report.
        scope.launch {
          clipboard.setClipEntry(
            ClipEntry(ClipData.newPlainText("Debug Info", collectDeviceInfo())),
          )
          showMessage(debugCopiedMessage)
          open(bugReportUrl())
        }
      },
      LinkItem(ImageVector.vectorResource(R.drawable.ic_sym_lightbulb_fill), stringResource(R.string.about_request_feature)) {
        open(FEATURE_REQUEST_URL)
      },
      LinkItem(ImageVector.vectorResource(R.drawable.ic_sym_forum_fill), stringResource(R.string.about_discussions)) {
        open(DISCUSSIONS_URL)
      },
      LinkItem(ImageVector.vectorResource(R.drawable.ic_sym_new_releases_fill), stringResource(R.string.about_whats_new)) {
        open(LATEST_RELEASE_URL)
      },
      LinkItem(ImageVector.vectorResource(R.drawable.ic_sym_star), stringResource(R.string.about_star_github)) {
        open(GITHUB_URL)
      },
      LinkItem(ImageVector.vectorResource(R.drawable.ic_sym_code_fill), stringResource(R.string.about_source_code)) {
        open(GITHUB_URL)
      },
    )

    val metrics = listOf(
      MetricItem(
        ImageVector.vectorResource(R.drawable.ic_sym_android_fill),
        stringResource(R.string.about_metric_android),
        "${Build.VERSION.RELEASE} · API ${Build.VERSION.SDK_INT}",
      ),
      MetricItem(
        ImageVector.vectorResource(R.drawable.ic_sym_phone_android_fill),
        stringResource(R.string.about_metric_device),
        Build.MODEL,
      ),
      MetricItem(
        ImageVector.vectorResource(R.drawable.ic_sym_memory_fill),
        stringResource(R.string.about_metric_hardware),
        Build.HARDWARE,
      ),
      MetricItem(
        ImageVector.vectorResource(R.drawable.ic_sym_developer_board_fill),
        "ABI",
        Build.SUPPORTED_ABIS.firstOrNull() ?: "Unknown",
      ),
      MetricItem(ImageVector.vectorResource(R.drawable.ic_sym_code_fill), "MPV", Utils.VERSIONS.mpv),
      MetricItem(ImageVector.vectorResource(R.drawable.ic_sym_movie_fill), "FFmpeg", Utils.VERSIONS.ffmpeg),
    )
    val libPlacebo = MetricItem(ImageVector.vectorResource(R.drawable.ic_sym_settings_fill), "libplacebo", Utils.VERSIONS.libPlacebo)

    val onCopyMetric: (MetricItem) -> Unit = { metric ->
      copyText(
        metric.label,
        { metric.value },
        resources.getString(R.string.about_metric_copied, metric.label),
      )
    }

    PreferenceScreenScaffold(
      title = { Text(text = stringResource(R.string.pref_about_title)) },
      onBack = navigator::goBack,
    ) { paddingValues ->
      val layoutDirection = LocalLayoutDirection.current
      LazyColumn(
        modifier = Modifier
          .fillMaxSize()
          .readableContentWidth(),
        contentPadding = PaddingValues(
          start = paddingValues.calculateStartPadding(layoutDirection) + MaterialTheme.spacing.medium,
          end = paddingValues.calculateEndPadding(layoutDirection) + MaterialTheme.spacing.medium,
          top = paddingValues.calculateTopPadding() + MaterialTheme.spacing.extraSmall,
          bottom = paddingValues.calculateBottomPadding() + MaterialTheme.spacing.large,
        ),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
      ) {
        item(contentType = "hero_section") { HeroSection() }

        item(contentType = "header") { SectionHeader(text = stringResource(R.string.about_core_highlights)) }
        item(contentType = "highlights_grid") { HighlightsGrid() }

        item(contentType = "header") { SectionHeader(text = stringResource(R.string.about_community)) }
        item(contentType = "links_card") { LinksCard(links = links) }

        item(contentType = "header") { SectionHeader(text = stringResource(R.string.about_system_info)) }
        item(contentType = "system_grid") { SystemGrid(metrics = metrics, onCopy = onCopyMetric) }
        item(contentType = "metric_tile") { MetricTile(metric = libPlacebo, onCopy = onCopyMetric, modifier = Modifier.fillMaxWidth()) }

        item(contentType = "spacer") {
          Spacer(modifier = Modifier.height(MaterialTheme.spacing.extraSmall))
          FilledTonalButton(
            onClick = {
              copyText("Debug Info", { collectDeviceInfo() }, debugCopiedMessage)
            },
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = ComponentSize.containerHero),
            shapes = ButtonDefaults.shapes(),
          ) {
            Icon(
              imageVector = ImageVector.vectorResource(R.drawable.ic_sym_content_copy_fill),
              contentDescription = null,
              modifier = Modifier.size(IconSize.small),
            )
            Spacer(modifier = Modifier.width(MaterialTheme.spacing.smaller))
            Text(
              text = stringResource(R.string.about_copy_debug_info),
              style = MaterialTheme.typography.titleMedium,
            )
          }
        }
        item(contentType = "message") {
          Text(
            text = stringResource(R.string.about_forked_from),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier
              .fillMaxWidth()
              .padding(top = MaterialTheme.spacing.smaller),
          )
        }
      }
    }
  }

  @Composable
  private fun HeroSection() {
    val cleanVersion = BuildConfig.VERSION_NAME.substringBefore('-')
    val channel = stringResource(
      if (BuildConfig.DEBUG) R.string.about_channel_debug else R.string.about_channel_stable,
    )
    val colors = MaterialTheme.colorScheme

    Box(
      modifier = Modifier
        .fillMaxWidth()
        .clip(MaterialTheme.shapes.extraLarge)
        .background(
          Brush.verticalGradient(
            colors = listOf(
              colors.primaryContainer,
              colors.tertiaryContainer,
            ),
          ),
        )
        .padding(horizontal = MaterialTheme.spacing.large, vertical = MaterialTheme.spacing.large),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Image(
          painter = painterResource(id = R.drawable.ic_about_logo),
          contentDescription = stringResource(R.string.about_app_icon),
          modifier = Modifier.size(ComponentSize.logo),
        )
        Spacer(modifier = Modifier.height(MaterialTheme.spacing.medium))
        Text(
          text = "mpvFlux",
          style = MaterialTheme.typography.headlineLargeEmphasized,
          color = colors.onPrimaryContainer,
        )
        Spacer(modifier = Modifier.height(MaterialTheme.spacing.small))
        Row(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller)) {
          InfoChip(
            text = "v$cleanVersion",
            containerColor = colors.primary,
            contentColor = colors.onPrimary,
          )
          InfoChip(
            text = channel,
            containerColor = colors.secondaryContainer,
            contentColor = colors.onSecondaryContainer,
          )
        }
        Spacer(modifier = Modifier.height(MaterialTheme.spacing.medium))
        Text(
          text = stringResource(R.string.about_description),
          style = MaterialTheme.typography.bodyMedium,
          color = colors.onPrimaryContainer,
          textAlign = TextAlign.Center,
        )
      }
    }
  }

  @Composable
  private fun InfoChip(
    text: String,
    containerColor: Color,
    contentColor: Color,
  ) {
    Surface(
      shape = CircleShape,
      color = containerColor,
      contentColor = contentColor,
    ) {
      Text(
        text = text,
        style = MaterialTheme.typography.labelLargeEmphasized,
        modifier = Modifier.padding(horizontal = MaterialTheme.spacing.medium, vertical = MaterialTheme.spacing.smaller),
      )
    }
  }

  @Composable
  private fun SectionHeader(text: String) {
    Text(
      text = text,
      style = MaterialTheme.typography.titleMediumEmphasized,
      color = MaterialTheme.colorScheme.primary,
      modifier = Modifier.padding(start = MaterialTheme.spacing.smaller, top = MaterialTheme.spacing.small),
    )
  }

  @Composable
  private fun HighlightsGrid() {
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
      ) {
        HighlightCard(
          modifier = Modifier.weight(1f),
          icon = ImageVector.vectorResource(R.drawable.ic_sym_bolt_fill),
          title = stringResource(R.string.about_highlight_high_performance),
          subtitle = stringResource(R.string.about_highlight_libmpv),
          containerColor = colors.primaryContainer,
          contentColor = colors.onPrimaryContainer,
        )
        HighlightCard(
          modifier = Modifier.weight(1f),
          icon = ImageVector.vectorResource(R.drawable.ic_sym_auto_awesome_fill),
          title = "libplacebo",
          subtitle = stringResource(R.string.about_highlight_libplacebo),
          containerColor = colors.secondaryContainer,
          contentColor = colors.onSecondaryContainer,
        )
      }
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
      ) {
        HighlightCard(
          modifier = Modifier.weight(1f),
          icon = ImageVector.vectorResource(R.drawable.ic_sym_movie_fill),
          title = stringResource(R.string.about_highlight_formats),
          subtitle = "MKV · MP4 · AVI · HEVC · AV1",
          containerColor = colors.tertiaryContainer,
          contentColor = colors.onTertiaryContainer,
        )
        HighlightCard(
          modifier = Modifier.weight(1f),
          icon = ImageVector.vectorResource(R.drawable.ic_sym_palette_fill),
          title = "Material You",
          subtitle = stringResource(R.string.about_highlight_material_you),
          containerColor = preferenceCardColor(),
          contentColor = colors.onSurface,
        )
      }
    }
  }

  @Composable
  private fun HighlightCard(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    title: String,
    subtitle: String,
    containerColor: Color,
    contentColor: Color,
  ) {
    Surface(
      modifier = modifier.fillMaxHeight(),
      shape = MaterialTheme.shapes.extraLarge,
      color = containerColor,
      contentColor = contentColor,
    ) {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .padding(MaterialTheme.spacing.medium),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
      ) {
        Box(
          modifier = Modifier
            .size(ComponentSize.containerLarge)
            .background(contentColor.copy(alpha = Alpha.iconContainer), LocalBadgeShape.current),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(IconSize.medium),
          )
        }
        Spacer(modifier = Modifier.weight(1f))
        Text(
          text = title,
          style = MaterialTheme.typography.titleSmallEmphasized,
        )
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = contentColor,
        )
      }
    }
  }

  @Composable
  private fun LinksCard(links: List<LinkItem>) {
    // The list already has the screen margin.
    PreferenceCard(horizontalMargin = 0.dp) {
      links.forEach { link -> LinkRow(link = link) }
    }
  }

  @Composable
  private fun LinkRow(link: LinkItem) {
    val badge = settingsAccentColors(SettingsAccent.About)
    SegmentedListItem(
      onClick = link.onClick,
      shapes = preferenceRowShapes(),
      colors = preferenceRowColors(),
      leadingContent = {
        Box(
          modifier = Modifier
            .size(ComponentSize.badge)
            .background(color = badge.container, shape = LocalBadgeShape.current),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = link.icon,
            contentDescription = null,
            tint = badge.onContainer,
            modifier = Modifier.size(IconSize.small),
          )
        }
      },
      trailingContent = {
        Icon(
          imageVector = ImageVector.vectorResource(R.drawable.ic_sym_chevron_right),
          contentDescription = null,
          modifier = Modifier.size(IconSize.medium),
        )
      },
    ) {
      Text(text = link.label, style = MaterialTheme.typography.bodyLargeEmphasized)
    }
  }

  @Composable
  private fun SystemGrid(
    metrics: List<MetricItem>,
    onCopy: (MetricItem) -> Unit,
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)) {
      metrics.chunked(2).forEach { pair ->
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
          horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
        ) {
          pair.forEach { metric ->
            MetricTile(
              metric = metric,
              onCopy = onCopy,
              modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            )
          }
          if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
        }
      }
    }
  }

  @Composable
  private fun MetricTile(
    metric: MetricItem,
    onCopy: (MetricItem) -> Unit,
    modifier: Modifier = Modifier,
  ) {
    val copyLabel = stringResource(R.string.copy)
    Surface(
      onClick = { onCopy(metric) },
      // Names the tap for screen readers ("double tap to Copy").
      modifier = modifier.semantics { onClick(label = copyLabel, action = null) },
      shape = MaterialTheme.shapes.extraLarge,
      color = preferenceCardColor(),
    ) {
      Row(
        modifier = Modifier.padding(MaterialTheme.spacing.small),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
      ) {
        val badge = settingsAccentColors(SettingsAccent.About)
        Box(
          modifier = Modifier
            .size(ComponentSize.badge)
            .background(badge.container, LocalBadgeShape.current),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = metric.icon,
            contentDescription = null,
            tint = badge.onContainer,
            modifier = Modifier.size(IconSize.small),
          )
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = metric.label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Text(
            text = metric.value,
            style = MaterialTheme.typography.bodyMediumEmphasized,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  }
}
