package app.marlboroadvance.mpvex.ui.preferences

import app.marlboroadvance.mpvex.ui.preferences.components.usesHardware
import app.marlboroadvance.mpvex.ui.preferences.components.CodecSummary
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectableGroup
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.style.TextAlign
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.presentation.Screen
import app.marlboroadvance.mpvex.ui.preferences.components.CodecDetailSheet
import app.marlboroadvance.mpvex.ui.preferences.components.CodecRow
import app.marlboroadvance.mpvex.ui.preferences.components.CopyCodecReportAction
import app.marlboroadvance.mpvex.ui.preferences.components.titleRes
import app.marlboroadvance.mpvex.ui.theme.IconSize
import app.marlboroadvance.mpvex.ui.theme.spacing
import app.marlboroadvance.mpvex.ui.utils.readableContentWidth
import app.marlboroadvance.mpvex.ui.utils.rememberNavigator
import app.marlboroadvance.mpvex.utils.media.CodecCatalog
import kotlinx.serialization.Serializable

private sealed interface CatalogState {
  data object Loading : CatalogState

  data object Failed : CatalogState

  data class Loaded(val codecs: List<CodecCatalog.Codec>) : CatalogState
}

/**
 * Settings → Decoder → What this phone can decode: the modern and older video codecs the
 * bundled FFmpeg can decode, and which of them use this phone's chip.
 */
@Serializable
data object DeviceCodecSupportScreen : Screen {
  @OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
  @Composable
  override fun Content() {
    val navigator = rememberNavigator()
    val context = LocalContext.current
    var attempt by remember { mutableIntStateOf(0) }
    val state by produceState<CatalogState>(CatalogState.Loading, attempt) {
      value = CatalogState.Loading
      value = CodecCatalog.load(context)?.let { CatalogState.Loaded(it) } ?: CatalogState.Failed
    }
    val codecs = (state as? CatalogState.Loaded)?.codecs

    PreferenceScreenScaffold(
      title = { Text(text = stringResource(R.string.codec_support_title)) },
      onBack = navigator::goBack,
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
  var filter by rememberSaveable { mutableStateOf(CodecFilter.All) }
  var selectedId by rememberSaveable { mutableStateOf<String?>(null) }

  val groups = remember(codecs, query, filter) {
    val needle = query.trim()
    codecs
      .filter { codec ->
        filter.matches(codec) &&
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
    item(key = "summary", contentType = "summary") { CodecSummary(codecs) }

    item(key = "search", contentType = "search") {
      SearchField(
        query = query,
        onQueryChange = { query = it },
        onSearch = { focusManager.clearFocus() },
        placeholder = stringResource(R.string.codec_support_search_hint),
      )
    }

    item(key = "filter", contentType = "filter") {
      Row(
        modifier = Modifier.padding(horizontal = MaterialTheme.spacing.small).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
      ) {
        CodecFilter.entries.forEach { option ->
          val selected = filter == option
          FilterChip(
            selected = selected,
            onClick = { filter = option },
            label = { Text(stringResource(option.title)) },
            leadingIcon = if (selected) {
              {
                Icon(
                  ImageVector.vectorResource(R.drawable.ic_sym_check_fill),
                  contentDescription = null,
                  modifier = Modifier.size(FilterChipDefaults.IconSize),
                )
              }
            } else {
              null
            },
          )
        }
      }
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
        PreferenceSectionHeader(title = stringResource(category.titleRes))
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

private enum class CodecFilter(@StringRes val title: Int) {
  All(R.string.all),
  Hardware(R.string.codec_support_hardware),
  Software(R.string.codec_support_software),
  ;

  fun matches(codec: CodecCatalog.Codec): Boolean = when (this) {
    All -> true
    Hardware -> codec.usesHardware
    Software -> !codec.usesHardware
  }
}
