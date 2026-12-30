@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package app.marlboroadvance.mpvex.ui.player.controls.components.sheets

import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.SelectableDropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.presentation.components.SheetChip
import app.marlboroadvance.mpvex.presentation.components.SheetRow
import app.marlboroadvance.mpvex.presentation.components.SheetRowAction
import app.marlboroadvance.mpvex.presentation.components.SheetSectionLabel
import app.marlboroadvance.mpvex.presentation.components.sheetConnectedShapes
import app.marlboroadvance.mpvex.presentation.components.sheetRowSpacing
import app.marlboroadvance.mpvex.presentation.components.sheetTextFieldColors
import app.marlboroadvance.mpvex.presentation.components.sheetTonalColors
import app.marlboroadvance.mpvex.repository.wyzie.WyzieEpisode
import app.marlboroadvance.mpvex.repository.wyzie.WyzieSeason
import app.marlboroadvance.mpvex.repository.wyzie.WyzieSubtitle
import app.marlboroadvance.mpvex.repository.wyzie.WyzieTmdbResult
import app.marlboroadvance.mpvex.repository.wyzie.WyzieTvShowDetails
import app.marlboroadvance.mpvex.ui.theme.ComponentSize
import app.marlboroadvance.mpvex.ui.theme.IconSize
import app.marlboroadvance.mpvex.ui.theme.spacing
import app.marlboroadvance.mpvex.utils.media.MediaInfoParser
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.delay

sealed class OnlineSubtitleItem {
  data class OnlineTrack(val subtitle: WyzieSubtitle, val position: RowPosition) : OnlineSubtitleItem()
  /** Section header; [canFilter] adds the "Verified" filter. */
  data class Header(val count: Int, val canFilter: Boolean) : OnlineSubtitleItem()
  data object NoResults : OnlineSubtitleItem()
}

@Composable
fun OnlineSubtitleSearchSheet(
  onDownloadOnline: (WyzieSubtitle) -> Unit,
  isSearching: Boolean = false,
  isDownloading: Boolean = false,
  searchResults: ImmutableList<WyzieSubtitle> = emptyList<WyzieSubtitle>().toImmutableList(),
  modifier: Modifier = Modifier,
  mediaTitle: String = "",
  // Autocomplete & Series Selection
  mediaSearchResults: ImmutableList<WyzieTmdbResult> = emptyList<WyzieTmdbResult>().toImmutableList(),
  isSearchingMedia: Boolean = false,
  onSearchMedia: (String) -> Unit = {},
  onSelectMedia: (WyzieTmdbResult) -> Unit = {},
  selectedTvShow: WyzieTvShowDetails? = null,
  isFetchingTvDetails: Boolean = false,
  selectedSeason: WyzieSeason? = null,
  onSelectSeason: (WyzieSeason) -> Unit = {},
  seasonEpisodes: ImmutableList<WyzieEpisode> = emptyList<WyzieEpisode>().toImmutableList(),
  isFetchingEpisodes: Boolean = false,
  selectedEpisode: WyzieEpisode? = null,
  onSelectEpisode: (WyzieEpisode) -> Unit = {},
  onClearMediaSelection: () -> Unit = {},
) {
  var showVerifiedOnly by remember { mutableStateOf(false) }

  val items = remember(searchResults, isSearching, showVerifiedOnly) {
    val list = mutableListOf<OnlineSubtitleItem>()
    
    val filteredResults = if (showVerifiedOnly) {
        searchResults.filter { it.isHashMatch }
    } else {
        searchResults
    }

    // Online Search Results section. Without matches the header stays, so the filter can be turned off.
    if (filteredResults.isNotEmpty() || isSearching || showVerifiedOnly) {
        list.add(OnlineSubtitleItem.Header(filteredResults.size, canFilter = searchResults.any { it.isHashMatch }))
        list.addAll(
          filteredResults.mapIndexed { i, result ->
            OnlineSubtitleItem.OnlineTrack(result, rowPosition(i, filteredResults.size))
          },
        )
    }

    list.toImmutableList()
  }

  // "No results" only after a search the user started, and only once nothing has been busy
  // for a moment: the media search is debounced, so it isn't busy the instant it's asked.
  var hasSearched by remember { mutableStateOf(false) }
  val nothingToShow = hasSearched && items.isEmpty() && mediaSearchResults.isEmpty() &&
    !isSearching && !isSearchingMedia && !isDownloading && !isFetchingTvDetails && !isFetchingEpisodes &&
    (selectedTvShow == null || selectedEpisode != null)
  var noResultsSettled by remember { mutableStateOf(false) }
  LaunchedEffect(nothingToShow) {
    noResultsSettled = false
    if (nothingToShow) {
      delay(NO_RESULTS_DELAY_MS)
      noResultsSettled = true
    }
  }

  GenericTracksSheet(
    tracks = if (nothingToShow && noResultsSettled) persistentListOf<OnlineSubtitleItem>(OnlineSubtitleItem.NoResults) else items,
    trackContentType = { it::class },
    header = {
      val keyboardController = LocalSoftwareKeyboardController.current
      val mediaInfo = remember(mediaTitle) { MediaInfoParser.parse(mediaTitle) }
      var searchQuery by remember { mutableStateOf(mediaInfo.title) }

      // Build the detected info string for display
      val detectedInfo = remember(mediaInfo) {
        buildString {
          append(mediaInfo.title)
          if (mediaInfo.season != null || mediaInfo.episode != null) {
            append(" • ")
            if (mediaInfo.season != null) append("S${String.format("%02d", mediaInfo.season)}")
            if (mediaInfo.episode != null) append("E${String.format("%02d", mediaInfo.episode)}")
          }
          mediaInfo.year?.let { append(" ($it)") }
        }
      }

      // We removed the LaunchedEffect that automatically triggered search here.
      // Search is now manual via the search icon or keyboard.
      
      fun search() {
        if (searchQuery.isNotBlank()) {
          hasSearched = true
          onSearchMedia(searchQuery)
        }
        keyboardController?.hide()
      }

      Column {
        SheetHeader(
          title = stringResource(R.string.search_subtitles),
          subtitle = detectedInfo.takeIf { it.isNotBlank() && mediaInfo.title.isNotBlank() },
          subtitleIcon = R.drawable.ic_sym_auto_fix_high_fill,
        )
        TextField(
          value = searchQuery,
          onValueChange = { searchQuery = it },
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = MaterialTheme.spacing.medium),
          placeholder = { Text(stringResource(R.string.pref_subtitles_search_online)) },
          // Offers the name found in the video's title once the text differs from it.
          leadingIcon = if (mediaInfo.title.isNotBlank() && searchQuery != mediaInfo.title) {
            {
              IconButton(onClick = { searchQuery = mediaInfo.title }, shapes = IconButtonDefaults.shapes()) {
                Icon(ImageVector.vectorResource(R.drawable.ic_sym_auto_fix_high_fill), stringResource(R.string.cd_use_video_title))
              }
            }
          } else {
            null
          },
          trailingIcon = {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.padding(end = MaterialTheme.spacing.extraSmall),
            ) {
              if (searchQuery.isNotEmpty()) {
                IconButton(
                  onClick = {
                    searchQuery = ""
                    onClearMediaSelection()
                  },
                  shapes = IconButtonDefaults.shapes(),
                ) {
                  Icon(ImageVector.vectorResource(R.drawable.ic_sym_close), stringResource(R.string.cd_clear_search))
                }
              }
              if (isSearching || isDownloading || isSearchingMedia) {
                LoadingIndicator(modifier = Modifier.size(ComponentSize.container))
              } else {
                FilledIconButton(onClick = { search() }, shapes = IconButtonDefaults.shapes()) {
                  Icon(ImageVector.vectorResource(R.drawable.ic_sym_search_fill), stringResource(R.string.settings_search_title))
                }
              }
            }
          },
          singleLine = true,
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
          keyboardActions = KeyboardActions(onSearch = { search() }),
          shape = MaterialTheme.shapes.large,
          colors = sheetTextFieldColors(),
        )

        // Autocomplete Results
        if (mediaSearchResults.isNotEmpty()) {
          LazyColumn(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = MaterialTheme.spacing.medium)
              .padding(top = MaterialTheme.spacing.small)
              .heightIn(max = OnlineSheetDimens.ResultsMaxHeight)
              .clip(MaterialTheme.shapes.large),
            verticalArrangement = sheetRowSpacing,
          ) {
            itemsIndexed(mediaSearchResults, key = { _, it -> it.id }, contentType = { _, _ -> "result" }) { index, result ->
              SheetRow(
                title = result.title,
                supporting = "${result.mediaType.uppercase()} ${result.releaseYear ?: ""}".trim(),
                index = index,
                count = mediaSearchResults.size,
                action = SheetRowAction.Click {
                  searchQuery = result.title
                  hasSearched = true
                  onSelectMedia(result)
                  keyboardController?.hide()
                },
              )
            }
          }
        }

        // Series / Season / Episode Selection UI
        if (selectedTvShow != null) {
          SeasonEpisodeButtons(
            tvShow = selectedTvShow,
            selectedSeason = selectedSeason,
            onSelectSeason = onSelectSeason,
            isFetchingEpisodes = isFetchingEpisodes,
            episodes = seasonEpisodes,
            selectedEpisode = selectedEpisode,
            onSelectEpisode = onSelectEpisode,
          )
        }
      }
      if (isSearching) {
        LinearWavyProgressIndicator(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = MaterialTheme.spacing.medium)
            .padding(top = MaterialTheme.spacing.medium),
        )
      }
    },
    track = { _, item ->
      when (item) {
        is OnlineSubtitleItem.OnlineTrack -> {
            WyzieSubtitleRow(
                subtitle = item.subtitle,
                onDownload = { onDownloadOnline(item.subtitle) },
                position = item.position,
            )
        }
        is OnlineSubtitleItem.Header -> {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SheetSectionLabel(
                    text = stringResource(R.string.subtitle_online_results, item.count),
                    modifier = Modifier.weight(1f),
                )
                if (item.canFilter) {
                    SheetChip(
                        label = stringResource(R.string.subtitle_verified),
                        selected = showVerifiedOnly,
                        icon = R.drawable.ic_sym_verified_fill,
                        onClick = { showVerifiedOnly = !showVerifiedOnly },
                    )
                }
            }
        }
        OnlineSubtitleItem.NoResults -> {
            SheetEmptyState(
              icon = ImageVector.vectorResource(R.drawable.ic_sym_search_off_fill),
              title = stringResource(R.string.no_results_found),
              message = stringResource(R.string.no_results_found_message),
            )
        }
      }
    },
    modifier = modifier,
  )
}

@Composable
fun WyzieSubtitleRow(
    subtitle: WyzieSubtitle,
    onDownload: () -> Unit,
    modifier: Modifier = Modifier,
    position: RowPosition = RowPosition(),
) {
    val details = listOfNotNull(
        if (subtitle.isHashMatch) stringResource(R.string.subtitle_perfect_sync) else null,
        subtitle.displayLanguage,
        subtitle.source,
        subtitle.format?.uppercase(),
    ).joinToString(" · ")
    SheetRow(
        title = subtitle.displayName,
        titleStyle = MaterialTheme.typography.titleSmall,
        titleMaxLines = 1,
        titleModifier = Modifier.basicMarquee(),
        supporting = details,
        supportingStyle = MaterialTheme.typography.bodySmall,
        index = position.index,
        count = position.count,
        highlighted = subtitle.isHashMatch,
        modifier = modifier,
        leading = if (subtitle.isHashMatch) {
            {
                Icon(
                    imageVector = ImageVector.vectorResource(R.drawable.ic_sym_verified_fill),
                    contentDescription = stringResource(R.string.verified_sync),
                )
            }
        } else {
            null
        },
        // The row itself downloads, so the icon needs no button of its own.
        trailing = {
            Icon(
                imageVector = ImageVector.vectorResource(R.drawable.ic_sym_download),
                contentDescription = stringResource(R.string.download),
            )
        },
        action = SheetRowAction.Click(onClick = onDownload),
    )
}

/** The season and episode of the picked series, as two connected buttons with a menu each. */
@Composable
private fun SeasonEpisodeButtons(
    tvShow: WyzieTvShowDetails,
    selectedSeason: WyzieSeason?,
    onSelectSeason: (WyzieSeason) -> Unit,
    isFetchingEpisodes: Boolean,
    episodes: ImmutableList<WyzieEpisode>,
    selectedEpisode: WyzieEpisode?,
    onSelectEpisode: (WyzieEpisode) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = MaterialTheme.spacing.medium)
            .padding(top = MaterialTheme.spacing.small),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        MenuButton(
            label = selectedSeason?.let { stringResource(R.string.season_number, it.season_number) }
                ?: stringResource(R.string.season),
            index = 0,
            options = tvShow.seasons,
            isSelected = { it.season_number == selectedSeason?.season_number },
            onSelect = onSelectSeason,
        ) { season ->
            Text(stringResource(R.string.season_number, season.season_number), style = MaterialTheme.typography.bodyLarge)
        }
        MenuButton(
            label = selectedEpisode?.let { stringResource(R.string.episode_number_full, it.episode_number) }
                ?: stringResource(R.string.episode),
            index = 1,
            options = episodes,
            isSelected = { it.episode_number == selectedEpisode?.episode_number },
            onSelect = onSelectEpisode,
            enabled = selectedSeason != null && !isFetchingEpisodes,
            isLoading = isFetchingEpisodes,
        ) { episode ->
            Column(modifier = Modifier.padding(vertical = MaterialTheme.spacing.extraSmall)) {
                Text(stringResource(R.string.episode_number_full, episode.episode_number), style = MaterialTheme.typography.bodyLarge)
                episode.name?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        modifier = Modifier.basicMarquee(),
                    )
                }
            }
        }
    }
}

/** One of two connected buttons; opens a menu with [options]. */
@Composable
private fun <T> RowScope.MenuButton(
    label: String,
    index: Int,
    options: List<T>,
    isSelected: (T) -> Boolean,
    onSelect: (T) -> Unit,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    optionText: @Composable (T) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = Modifier.weight(1f)) {
        val shapes = sheetConnectedShapes(index, count = 2)
        FilledTonalButton(
            onClick = { expanded = true },
            enabled = enabled,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = ComponentSize.containerLarge),
            shapes = ButtonDefaults.shapes(shape = shapes.shape, pressedShape = shapes.pressedShape),
            colors = sheetTonalColors(),
            contentPadding = PaddingValues(horizontal = MaterialTheme.spacing.small),
        ) {
            if (isLoading) {
                LoadingIndicator(modifier = Modifier.size(IconSize.small))
                Spacer(Modifier.width(MaterialTheme.spacing.smaller))
            }
            Text(text = label, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
            Icon(
                ImageVector.vectorResource(R.drawable.ic_sym_arrow_drop_down_fill),
                contentDescription = null,
                modifier = Modifier.size(IconSize.small),
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier
                .heightIn(max = OnlineSheetDimens.MenuMaxHeight)
                .widthIn(min = ComponentSize.menuMinWidth),
            shape = MaterialTheme.shapes.large,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            options.forEachIndexed { optionIndex, option ->
                SelectableDropdownMenuItem(
                    selected = isSelected(option),
                    shapes = MenuDefaults.itemShape(optionIndex, options.size),
                    selectedLeadingIcon = { Icon(ImageVector.vectorResource(R.drawable.ic_sym_check_fill), contentDescription = null) },
                    text = { optionText(option) },
                    onClick = {
                        onSelect(option)
                        expanded = false
                    },
                )
            }
        }
    }
}

private const val NO_RESULTS_DELAY_MS = 600L

private object OnlineSheetDimens {
  val ResultsMaxHeight = 200.dp
  val MenuMaxHeight = 300.dp
}
