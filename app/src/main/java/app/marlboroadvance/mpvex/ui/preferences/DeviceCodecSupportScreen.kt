package app.marlboroadvance.mpvex.ui.preferences

import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.presentation.Screen
import app.marlboroadvance.mpvex.ui.preferences.components.CodecDetailSheet
import app.marlboroadvance.mpvex.ui.preferences.components.CodecRow
import app.marlboroadvance.mpvex.ui.preferences.components.CodecSummaryCard
import app.marlboroadvance.mpvex.ui.preferences.components.CopyCodecReportAction
import app.marlboroadvance.mpvex.ui.preferences.components.titleRes
import app.marlboroadvance.mpvex.ui.theme.IconSize
import app.marlboroadvance.mpvex.ui.theme.spacing
import app.marlboroadvance.mpvex.ui.utils.LocalBackStack
import app.marlboroadvance.mpvex.ui.utils.readableContentWidth
import app.marlboroadvance.mpvex.utils.media.CodecCatalog
import kotlinx.serialization.Serializable

private sealed interface CatalogState {
  data object Loading : CatalogState

  data object Failed : CatalogState

  data class Loaded(val codecs: List<CodecCatalog.Codec>) : CatalogState
}

/**
 * Settings → Decoder → Device codec support: the modern and older video codecs the
 * bundled FFmpeg can decode, and which of them use this phone's chip.
 */
@Serializable
object DeviceCodecSupportScreen : Screen {
  @OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
  @Composable
  override fun Content() {
    val backstack = LocalBackStack.current
    val context = LocalContext.current
    var attempt by remember { mutableIntStateOf(0) }
    val state by produceState<CatalogState>(CatalogState.Loading, attempt) {
      value = CatalogState.Loading
      value = CodecCatalog.load(context)?.let { CatalogState.Loaded(it) } ?: CatalogState.Failed
    }
    val codecs = (state as? CatalogState.Loaded)?.codecs

    PreferenceScreenScaffold(
      title = { Text(text = stringResource(R.string.codec_support_title)) },
      onBack = backstack::removeLastOrNull,
      actions = {
        if (codecs != null) CopyCodecReportAction(codecs)
      },
    ) { padding ->
      when {
        codecs != null -> CodecList(codecs, Modifier.fillMaxSize().readableContentWidth(), preferenceListContentPadding(padding))
        else -> Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
          if (state == CatalogState.Failed) {
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium),
              modifier = Modifier.padding(MaterialTheme.spacing.medium),
            ) {
              Text(
                text = stringResource(R.string.codec_support_error),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.error,
              )
              FilledTonalButton(onClick = { attempt++ }, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(R.string.codec_support_retry))
              }
            }
          } else {
            LoadingIndicator(modifier = Modifier.size(IconSize.hero))
          }
        }
      }
    }
  }
}

@Composable
private fun CodecList(
  codecs: List<CodecCatalog.Codec>,
  modifier: Modifier,
  contentPadding: PaddingValues,
) {
  val focusManager = LocalFocusManager.current
  var query by rememberSaveable { mutableStateOf("") }
  var hardwareOnly by rememberSaveable { mutableStateOf(false) }
  var selectedId by rememberSaveable { mutableStateOf<String?>(null) }

  val groups = remember(codecs, query, hardwareOnly) {
    val needle = query.trim()
    codecs
      .filter { codec ->
        (!hardwareOnly || codec.usesHardware) &&
          (
            needle.isEmpty() ||
              codec.name.contains(needle, ignoreCase = true) ||
              codec.id.contains(needle, ignoreCase = true) ||
              codec.decoders.any { it.driver.contains(needle, ignoreCase = true) }
          )
      }
      // The catalog is already sorted by category, so the groups keep that order.
      .groupBy { it.category }
      .toList()
  }

  LazyColumn(modifier = modifier, contentPadding = contentPadding) {
    item(key = "summary", contentType = "summary") { CodecSummaryCard(codecs) }

    item(key = "search", contentType = "search") {
      SearchField(
        query = query,
        onQueryChange = { query = it },
        onSearch = { focusManager.clearFocus() },
        placeholder = stringResource(R.string.codec_support_search_hint),
      )
    }

    item(key = "filter", contentType = "filter") {
      FilterChip(
        selected = hardwareOnly,
        onClick = { hardwareOnly = !hardwareOnly },
        label = { Text(stringResource(R.string.codec_support_hardware_only)) },
        leadingIcon = if (hardwareOnly) {
          { Icon(ImageVector.vectorResource(R.drawable.ic_sym_check_fill), contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize)) }
        } else {
          null
        },
        modifier = Modifier.padding(horizontal = MaterialTheme.spacing.medium),
      )
    }

    if (groups.isEmpty()) {
      item(key = "empty", contentType = "empty") {
        Text(
          text = stringResource(R.string.codec_support_no_results),
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.fillMaxWidth().padding(MaterialTheme.spacing.larger),
          textAlign = TextAlign.Center,
        )
      }
    }

    groups.forEach { (category, inCategory) ->
      item(key = "header_${category.name}", contentType = "header") {
        PreferenceSectionHeader(
          title = stringResource(category.titleRes),
          startInset = PreferenceHeaderStartInsetNoIcon,
        )
      }
      itemsIndexed(inCategory, key = { _, codec -> codec.id }, contentType = { _, _ -> "codec" }) { index, codec ->
        CodecRow(codec, index, inCategory.size, onClick = { selectedId = codec.id })
      }
    }
  }

  codecs.firstOrNull { it.id == selectedId }?.let { codec ->
    CodecDetailSheet(codec, onDismiss = { selectedId = null })
  }
}

private val CodecCatalog.Codec.usesHardware: Boolean
  get() = status == CodecCatalog.Status.Hardware || status == CodecCatalog.Status.HardwareSomeProfiles
