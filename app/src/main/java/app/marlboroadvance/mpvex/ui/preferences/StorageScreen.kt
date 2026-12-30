package app.marlboroadvance.mpvex.ui.preferences

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.semantics
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.domain.thumbnail.ThumbnailRepository
import app.marlboroadvance.mpvex.preferences.AdvancedPreferences
import app.marlboroadvance.mpvex.presentation.Screen
import app.marlboroadvance.mpvex.presentation.components.ConfirmDialog
import app.marlboroadvance.mpvex.presentation.components.SheetSmallButton
import app.marlboroadvance.mpvex.ui.browser.components.rememberActionFeedbackState
import app.marlboroadvance.mpvex.ui.theme.ComponentSize
import app.marlboroadvance.mpvex.ui.theme.IconSize
import app.marlboroadvance.mpvex.ui.theme.LocalBadgeShape
import app.marlboroadvance.mpvex.ui.theme.spacing
import app.marlboroadvance.mpvex.ui.utils.readableContentWidth
import app.marlboroadvance.mpvex.ui.utils.rememberNavigator
import app.marlboroadvance.mpvex.utils.storage.CacheSizeUtils
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import org.koin.compose.koinInject

@Serializable
data object StorageScreen : Screen {
  @OptIn(ExperimentalMaterial3Api::class)
  @Composable
  override fun Content() {
    val navigator = rememberNavigator()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val thumbnailRepository = koinInject<ThumbnailRepository>()
    val advancedPreferences = koinInject<AdvancedPreferences>()

    val fontsDir = remember { CacheUsage.fontsDir(context) }
    val configFile = remember { CacheUsage.configFile(context) }

    // null = still computing -> rows render a placeholder dash.
    var usage by remember { mutableStateOf<CacheUsage?>(null) }
    val maxThumbnailBytes = remember { thumbnailRepository.getMaxDiskCacheBytes() }

    fun refresh() {
      scope.launch {
        usage = withContext(Dispatchers.IO) { CacheUsage.measure(context, thumbnailRepository) }
      }
    }

    LaunchedEffect(Unit) { refresh() }

    var confirmClearThumbnails by rememberSaveable { mutableStateOf(false) }
    var confirmClearFonts by rememberSaveable { mutableStateOf(false) }
    var confirmClearConfig by rememberSaveable { mutableStateOf(false) }
    var confirmClearTemp by rememberSaveable { mutableStateOf(false) }
    var confirmClearAll by rememberSaveable { mutableStateOf(false) }

    // Captured up here because the toasts fire from Dispatchers.IO, where stringResource is unavailable.
    val thumbnailsClearedMsg = stringResource(R.string.pref_storage_clear_thumbnails_done)
    val fontsClearedMsg = stringResource(R.string.pref_storage_clear_fonts_done)
    val configClearedMsg = stringResource(R.string.pref_storage_clear_config_done)
    val tempClearedMsg = stringResource(R.string.pref_storage_clear_temp_done)
    val allClearedMsg = stringResource(R.string.pref_storage_clear_all_done)

    val feedback = rememberActionFeedbackState()
    fun toast(message: String) = feedback.show(message)

    PreferenceScreenScaffold(
      title = { Text(text = stringResource(R.string.pref_storage_title)) },
      onBack = navigator::goBack,
    ) { padding ->
      LazyColumn(
        modifier = Modifier.fillMaxSize().readableContentWidth(),
        contentPadding = preferenceListContentPadding(padding),
      ) {
        item(contentType = "card") {
          PreferenceCard {
            CacheTotal(usage)
            CacheRow(
              part = CachePart.Thumbnails,
              title = stringResource(R.string.pref_storage_thumbnails_title),
              icon = R.drawable.ic_sym_image_fill,
              usage = usage,
              maxBytes = maxThumbnailBytes,
              note = stringResource(R.string.pref_storage_thumbnails_caption),
              onClear = { confirmClearThumbnails = true },
            )
            CacheRow(
              part = CachePart.Fonts,
              title = stringResource(R.string.pref_storage_fonts_title),
              icon = R.drawable.ic_sym_font_download_fill,
              usage = usage,
              note = stringResource(R.string.pref_storage_fonts_summary),
              onClear = { confirmClearFonts = true },
            )
            CacheRow(
              part = CachePart.Config,
              title = stringResource(R.string.pref_storage_config_title),
              icon = R.drawable.ic_sym_settings_fill,
              usage = usage,
              note = stringResource(R.string.pref_storage_config_summary),
              onClear = { confirmClearConfig = true },
            )
            CacheRow(
              part = CachePart.Temporary,
              title = stringResource(R.string.pref_storage_temp_title),
              icon = R.drawable.ic_sym_delete_sweep_fill,
              usage = usage,
              note = stringResource(R.string.pref_storage_temp_summary),
              onClear = { confirmClearTemp = true },
            )
          }
        }
        item(contentType = "action") {
          Button(
            onClick = { confirmClearAll = true },
            shapes = ButtonDefaults.shapes(),
            colors = ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.errorContainer,
              contentColor = MaterialTheme.colorScheme.onErrorContainer,
            ),
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = MaterialTheme.spacing.small, vertical = MaterialTheme.spacing.medium),
          ) {
            Icon(
              imageVector = ImageVector.vectorResource(R.drawable.ic_sym_delete_fill),
              contentDescription = null,
              modifier = Modifier.size(ButtonDefaults.IconSize),
            )
            Spacer(Modifier.width(ButtonDefaults.IconSpacing))
            Text(stringResource(R.string.pref_storage_clear_all))
          }
        }
      }
    }

    if (confirmClearThumbnails) {
      ConfirmDialog(
        title = stringResource(R.string.pref_storage_clear_thumbnails_confirm_title),
        subtitle = stringResource(R.string.pref_storage_clear_thumbnails_confirm_subtitle),
        confirmLabel = stringResource(R.string.pref_storage_clear),
        onConfirm = {
          confirmClearThumbnails = false
          scope.launch(Dispatchers.IO) {
            val _ = runCatching { thumbnailRepository.clearThumbnailCache() }
            withContext(Dispatchers.Main) { toast(thumbnailsClearedMsg) }
            refresh()
          }
        },
        onCancel = { confirmClearThumbnails = false },
      )
    }

    if (confirmClearFonts) {
      ConfirmDialog(
        title = stringResource(R.string.pref_storage_clear_fonts_confirm_title),
        subtitle = stringResource(R.string.pref_storage_clear_fonts_confirm_subtitle),
        confirmLabel = stringResource(R.string.pref_storage_clear),
        onConfirm = {
          confirmClearFonts = false
          scope.launch(Dispatchers.IO) {
            clearFonts(fontsDir)
            withContext(Dispatchers.Main) { toast(fontsClearedMsg) }
            refresh()
          }
        },
        onCancel = { confirmClearFonts = false },
      )
    }

    if (confirmClearConfig) {
      ConfirmDialog(
        title = stringResource(R.string.pref_storage_clear_config_confirm_title),
        subtitle = stringResource(R.string.pref_storage_clear_config_confirm_subtitle),
        confirmLabel = stringResource(R.string.pref_storage_clear),
        onConfirm = {
          confirmClearConfig = false
          scope.launch(Dispatchers.IO) {
            val _ = runCatching {
              configFile.delete()
              advancedPreferences.mpvConf.delete()
            }
            withContext(Dispatchers.Main) { toast(configClearedMsg) }
            refresh()
          }
        },
        onCancel = { confirmClearConfig = false },
      )
    }

    if (confirmClearTemp) {
      ConfirmDialog(
        title = stringResource(R.string.pref_storage_clear_temp_confirm_title),
        subtitle = stringResource(R.string.pref_storage_clear_temp_confirm_subtitle),
        confirmLabel = stringResource(R.string.pref_storage_clear),
        onConfirm = {
          confirmClearTemp = false
          scope.launch(Dispatchers.IO) {
            val _ = runCatching { context.cacheDir.listFiles()?.forEach { it.deleteRecursively() } }
            withContext(Dispatchers.Main) { toast(tempClearedMsg) }
            refresh()
          }
        },
        onCancel = { confirmClearTemp = false },
      )
    }

    if (confirmClearAll) {
      ConfirmDialog(
        title = stringResource(R.string.pref_storage_clear_all_confirm_title),
        subtitle = stringResource(R.string.pref_storage_clear_all_confirm_subtitle),
        confirmLabel = stringResource(R.string.pref_storage_clear_all),
        onConfirm = {
          confirmClearAll = false
          scope.launch(Dispatchers.IO) {
            val _ = runCatching { thumbnailRepository.clearThumbnailCache() }
            clearFonts(fontsDir)
            val _ = runCatching {
              configFile.delete()
              advancedPreferences.mpvConf.delete()
            }
            val _ = runCatching { context.cacheDir.listFiles()?.forEach { it.deleteRecursively() } }
            withContext(Dispatchers.Main) { toast(allClearedMsg) }
            refresh()
          }
        },
        onCancel = { confirmClearAll = false },
      )
    }
  }

  /** Deletes cached font files, mirroring the legacy Advanced screen behavior (ttf/otf only). */
  private fun clearFonts(fontsDir: File) {
    val _ = runCatching {
      if (fontsDir.exists()) {
        fontsDir.listFiles()?.forEach { f ->
          if (f.isFile && f.name.lowercase().matches(".*\\.[ot]tf$".toRegex())) f.delete()
        }
      }
    }
  }
}

/** The caches on this page. Each keeps its color in the bar and on its row. */
private enum class CachePart(val bytes: (CacheUsage) -> Long) {
  Thumbnails(CacheUsage::thumbnails),
  Fonts(CacheUsage::fonts),
  Config(CacheUsage::config),
  Temporary(CacheUsage::temporary),
  ;

  @Composable
  @ReadOnlyComposable
  fun colors(): Pair<Color, Color> {
    val scheme = MaterialTheme.colorScheme
    return when (this) {
      Thumbnails -> scheme.primary to scheme.onPrimary
      Fonts -> scheme.tertiary to scheme.onTertiary
      Config -> scheme.outline to scheme.surface
      Temporary -> scheme.secondary to scheme.onSecondary
    }
  }
}

/** Smallest share of the bar a cache is drawn with, so a tiny one can still be seen. */
private const val MinBarShare = 0.02f

/** Everything the app has cached, as one number and a bar split by cache. */
@Composable
private fun CacheTotal(usage: CacheUsage?) {
  Column(
    modifier = Modifier.padding(horizontal = MaterialTheme.spacing.medium, vertical = MaterialTheme.spacing.medium),
    verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
  ) {
    FlowRow(
      horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
      modifier = Modifier.semantics(mergeDescendants = true) { },
    ) {
      Text(
        text = usage?.let { CacheSizeUtils.formatBytes(it.total) } ?: stringResource(R.string.pref_storage_size_unknown),
        style = MaterialTheme.typography.displaySmall,
        modifier = Modifier.alignByBaseline(),
      )
      Text(
        text = stringResource(if (usage == null) R.string.pref_storage_calculating else R.string.pref_storage_total_caption),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.alignByBaseline(),
      )
    }
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .height(ComponentSize.progressTrack)
        .clip(CircleShape)
        .background(MaterialTheme.colorScheme.surfaceContainerHighest),
      horizontalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
    ) {
      if (usage != null && usage.total > 0) {
        CachePart.entries.forEach { part ->
          val bytes = part.bytes(usage)
          if (bytes > 0) {
            Box(
              Modifier
                .weight((bytes.toFloat() / usage.total).coerceAtLeast(MinBarShare))
                .fillMaxHeight()
                .background(part.colors().first),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun CacheRow(
  part: CachePart,
  title: String,
  @DrawableRes icon: Int,
  usage: CacheUsage?,
  note: String,
  onClear: () -> Unit,
  maxBytes: Long? = null,
) {
  val size = usage?.let { CacheSizeUtils.formatBytes(part.bytes(it)) } ?: stringResource(R.string.pref_storage_size_unknown)
  val sizeText = if (usage != null && maxBytes != null) {
    stringResource(R.string.pref_storage_thumbnails_used, size, CacheSizeUtils.formatBytes(maxBytes))
  } else {
    size
  }
  val (container, content) = part.colors()
  PreferenceItem(
    title = title,
    summary = sizeText + "\n" + note,
    titleStyle = MaterialTheme.typography.titleMedium,
    leading = {
      Box(
        modifier = Modifier.size(ComponentSize.container).background(container, LocalBadgeShape.current),
        contentAlignment = Alignment.Center,
      ) {
        PreferenceRowIcon(icon, tint = content)
      }
    },
    trailingContent = { SheetSmallButton(text = stringResource(R.string.pref_storage_clear), onClick = onClear) },
    onClick = onClear,
  )
}
