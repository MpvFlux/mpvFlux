@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package app.marlboroadvance.mpvex.ui.player.controls.components.sheets

import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.SelectableDropdownMenuItem
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.repository.wyzie.WyzieSubtitle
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
  /** Section header. [verifiedOnly] is the "Show Verified Only" filter. */
  data class Header(val verifiedCount: Int, val totalCount: Int, val verifiedOnly: Boolean) : OnlineSubtitleItem()
  object Divider : OnlineSubtitleItem()
  data object NoResults : OnlineSubtitleItem()
}

@Composable
fun OnlineSubtitleSearchSheet(
  onDownloadOnline: (WyzieSubtitle) -> Unit,
  isSearching: Boolean = false,
  isDownloading: Boolean = false,
  searchResults: ImmutableList<WyzieSubtitle> = emptyList<WyzieSubtitle>().toImmutableList(),
  isOnlineSectionExpanded: Boolean = true,
  onToggleOnlineSection: () -> Unit = {},
  modifier: Modifier = Modifier,
  mediaTitle: String = "",
  // Autocomplete & Series Selection
  mediaSearchResults: ImmutableList<app.marlboroadvance.mpvex.repository.wyzie.WyzieTmdbResult> = emptyList<app.marlboroadvance.mpvex.repository.wyzie.WyzieTmdbResult>().toImmutableList(),
  isSearchingMedia: Boolean = false,
  onSearchMedia: (String) -> Unit = {},
  onSelectMedia: (app.marlboroadvance.mpvex.repository.wyzie.WyzieTmdbResult) -> Unit = {},
  selectedTvShow: app.marlboroadvance.mpvex.repository.wyzie.WyzieTvShowDetails? = null,
  isFetchingTvDetails: Boolean = false,
  selectedSeason: app.marlboroadvance.mpvex.repository.wyzie.WyzieSeason? = null,
  onSelectSeason: (app.marlboroadvance.mpvex.repository.wyzie.WyzieSeason) -> Unit = {},
  seasonEpisodes: ImmutableList<app.marlboroadvance.mpvex.repository.wyzie.WyzieEpisode> = emptyList<app.marlboroadvance.mpvex.repository.wyzie.WyzieEpisode>().toImmutableList(),
  isFetchingEpisodes: Boolean = false,
  selectedEpisode: app.marlboroadvance.mpvex.repository.wyzie.WyzieEpisode? = null,
  onSelectEpisode: (app.marlboroadvance.mpvex.repository.wyzie.WyzieEpisode) -> Unit = {},
  onClearMediaSelection: () -> Unit = {},
) {
  var showVerifiedOnly by remember { mutableStateOf(false) }

  val items = remember(searchResults, isSearching, isOnlineSectionExpanded, showVerifiedOnly) {
    val list = mutableListOf<OnlineSubtitleItem>()
    
    val filteredResults = if (showVerifiedOnly) {
        searchResults.filter { it.isHashMatch }
    } else {
        searchResults
    }

    // Online Search Results section
    if (filteredResults.isNotEmpty() || isSearching) {
        val hashMatches = filteredResults.count { it.isHashMatch }
        list.add(OnlineSubtitleItem.Header(hashMatches, filteredResults.size, showVerifiedOnly))
        
        if (isOnlineSectionExpanded) {
            list.addAll(
              filteredResults.mapIndexed { i, result ->
                OnlineSubtitleItem.OnlineTrack(result, rowPosition(i, filteredResults.size))
              },
            )
        }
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
      
      Column(
        modifier = Modifier.padding(top = MaterialTheme.spacing.medium)
      ) {
        // Detected info chip
        if (detectedInfo.isNotBlank() && mediaInfo.title.isNotBlank()) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = MaterialTheme.spacing.medium)
              .padding(bottom = MaterialTheme.spacing.extraSmall),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Icon(
              ImageVector.vectorResource(R.drawable.ic_sym_auto_fix_high_fill),
              contentDescription = null,
              modifier = Modifier.size(OnlineSheetDimens.InlineIconSize),
              tint = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.width(MaterialTheme.spacing.extraSmall))
            Text(
              text = detectedInfo,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              modifier = Modifier.basicMarquee()
            )
          }
        }
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = MaterialTheme.spacing.medium, vertical = MaterialTheme.spacing.smaller),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
        ) {
          TextField(
            value = searchQuery,
            onValueChange = { 
              searchQuery = it
            },
            modifier = Modifier.weight(1f),
            placeholder = { Text(stringResource(R.string.pref_subtitles_search_online)) },
            leadingIcon = {
              IconButton(onClick = { 
                searchQuery = mediaInfo.title
              }, shapes = IconButtonDefaults.shapes()) {
                Icon(ImageVector.vectorResource(R.drawable.ic_sym_auto_fix_high_fill), stringResource(R.string.cd_use_video_title), tint = MaterialTheme.colorScheme.primary)
              }
            },
            trailingIcon = {
              Row(verticalAlignment = Alignment.CenterVertically) {
                if (searchQuery.isNotEmpty()) {
                  IconButton(onClick = { 
                    searchQuery = ""
                    onClearMediaSelection()
                  }, shapes = IconButtonDefaults.shapes()) {
                    Icon(ImageVector.vectorResource(R.drawable.ic_sym_close), stringResource(R.string.cd_clear_search))
                  }
                }
                if (isSearching || isDownloading || isSearchingMedia) {
                  LoadingIndicator(modifier = Modifier.size(MaterialTheme.spacing.large))
                  Spacer(Modifier.width(MaterialTheme.spacing.smaller))
                }

                // Verified Only Toggle
                val hasHashMatches = remember(searchResults) { searchResults.any { it.isHashMatch } }
                if (hasHashMatches || showVerifiedOnly) {
                    IconToggleButton(
                      checked = showVerifiedOnly,
                      onCheckedChange = { showVerifiedOnly = it },
                      shapes = IconButtonDefaults.toggleableShapes(),
                    ) {
                      Icon(
                          if (showVerifiedOnly) ImageVector.vectorResource(R.drawable.ic_sym_verified_fill) else ImageVector.vectorResource(R.drawable.ic_sym_filter_list_fill),
                          contentDescription = stringResource(R.string.show_verified_only),
                          tint = if (showVerifiedOnly) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                      )
                    }
                }

                IconButton(onClick = {
                  if (searchQuery.isNotBlank()) {
                    hasSearched = true
                    onSearchMedia(searchQuery)
                  }
                  keyboardController?.hide()
                }, shapes = IconButtonDefaults.shapes()) {
                  Icon(ImageVector.vectorResource(R.drawable.ic_sym_search_fill), stringResource(R.string.settings_search_title), tint = MaterialTheme.colorScheme.primary)
                }
              }
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = {
              if (searchQuery.isNotBlank()) {
                hasSearched = true
                onSearchMedia(searchQuery)
              }
              keyboardController?.hide()
            }),
            shape = CircleShape,
            colors = TextFieldDefaults.colors(
              focusedContainerColor = sheetTonalContainerColor(),
              unfocusedContainerColor = sheetTonalContainerColor(),
              focusedIndicatorColor = Color.Transparent,
              unfocusedIndicatorColor = Color.Transparent,
              disabledIndicatorColor = Color.Transparent,
            )
          )
          SheetCloseButton()
        }

        // Autocomplete Results
        if (mediaSearchResults.isNotEmpty()) {
          Surface(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = MaterialTheme.spacing.medium)
              .heightIn(max = OnlineSheetDimens.ResultsMaxHeight),
            shape = MaterialTheme.shapes.large,
            color = sheetTonalContainerColor()
          ) {
            androidx.compose.foundation.lazy.LazyColumn {
              items(mediaSearchResults.size, key = { mediaSearchResults[it].id }, contentType = { "result" }) { index ->
                val result = mediaSearchResults[index]
                TmdbResultRow(
                  result = result,
                  onClick = { 
                    searchQuery = result.title
                    hasSearched = true
                    onSelectMedia(result)
                    keyboardController?.hide()
                  }
                )
                if (index < mediaSearchResults.size - 1) {
                  HorizontalDivider(modifier = Modifier.padding(horizontal = MaterialTheme.spacing.medium))
                }
              }
            }
          }
        }

        // Series / Season / Episode Selection UI
        if (selectedTvShow != null) {
          SeriesDetailsSection(
            tvShow = selectedTvShow,
            isFetchingSeasons = isFetchingTvDetails,
            selectedSeason = selectedSeason,
            onSelectSeason = onSelectSeason,
            isFetchingEpisodes = isFetchingEpisodes,
            episodes = seasonEpisodes,
            selectedEpisode = selectedEpisode,
            onSelectEpisode = onSelectEpisode,
            onClose = onClearMediaSelection
          )
        }
      }
      if (isSearching) {
        LinearWavyProgressIndicator(
          modifier = Modifier.fillMaxWidth().padding(horizontal = MaterialTheme.spacing.medium),
          color = MaterialTheme.colorScheme.primary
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
            val headerText = when {
                item.verifiedOnly -> stringResource(R.string.subtitle_verified_matches, item.verifiedCount)
                item.verifiedCount > 0 -> stringResource(R.string.subtitle_verified_matches_and_others, item.verifiedCount)
                else -> stringResource(R.string.subtitle_online_results, item.totalCount)
            }
            val sectionState = stringResource(if (isOnlineSectionExpanded) R.string.cd_expanded else R.string.cd_collapsed)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        role = Role.Button,
                        onClickLabel = stringResource(if (isOnlineSectionExpanded) R.string.cd_collapse else R.string.cd_expand),
                        onClick = onToggleOnlineSection,
                    )
                    .semantics { stateDescription = sectionState }
                    .heightIn(min = SheetDimens.MinTouchTarget)
                    .padding(horizontal = MaterialTheme.spacing.medium, vertical = MaterialTheme.spacing.extraSmall),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = headerText,
                    style = MaterialTheme.typography.labelLargeEmphasized,
                    color = MaterialTheme.colorScheme.primary,
                )
                Icon(
                    imageVector = if (isOnlineSectionExpanded) ImageVector.vectorResource(R.drawable.ic_sym_expand_less_fill) else ImageVector.vectorResource(R.drawable.ic_sym_expand_more),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(IconSize.small)
                )
            }
        }
        OnlineSubtitleItem.NoResults -> {
            SheetEmptyState(
              icon = ImageVector.vectorResource(R.drawable.ic_sym_search_off_fill),
              title = stringResource(R.string.no_results_found),
              message = stringResource(R.string.no_results_found_message),
            )
        }
        OnlineSubtitleItem.Divider -> {
            HorizontalDivider(
              modifier = Modifier.padding(horizontal = MaterialTheme.spacing.medium, vertical = MaterialTheme.spacing.small),
              color = MaterialTheme.colorScheme.outlineVariant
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
    // A hash match sits on secondaryContainer, so everything on it uses that container's content color.
    val onMatch = MaterialTheme.colorScheme.onSecondaryContainer
    val titleColor = if (subtitle.isHashMatch) onMatch else MaterialTheme.colorScheme.onSurface
    val accentColor = if (subtitle.isHashMatch) onMatch else MaterialTheme.colorScheme.primary
    val detailColor = if (subtitle.isHashMatch) onMatch else MaterialTheme.colorScheme.onSurfaceVariant
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    Surface(
        onClick = onDownload,
        modifier = modifier.fillMaxWidth(),
        interactionSource = interactionSource,
        shape = groupedRowShape(position, isSelected = false, isPressed = isPressed),
        color = if (subtitle.isHashMatch) 
            MaterialTheme.colorScheme.secondaryContainer 
        else 
            sheetTonalContainerColor()
    ) {
        Row(
            modifier = Modifier.padding(MaterialTheme.spacing.small),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (subtitle.isHashMatch) {
                        Icon(
                            imageVector = ImageVector.vectorResource(R.drawable.ic_sym_verified_fill),
                            contentDescription = stringResource(R.string.verified_sync),
                            tint = accentColor,
                            modifier = Modifier.size(MaterialTheme.spacing.medium)
                        )
                        Spacer(Modifier.width(MaterialTheme.spacing.smaller))
                    }
                    Text(
                        text = subtitle.displayName,
                        style = MaterialTheme.typography.bodyMediumEmphasized,
                        color = titleColor,
                        maxLines = 1,
                        modifier = Modifier.basicMarquee()
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(text = subtitle.displayLanguage, style = MaterialTheme.typography.bodySmall, color = accentColor)
                    subtitle.source?.let { Text(text = " • $it", style = MaterialTheme.typography.bodySmall, color = detailColor) }
                    subtitle.format?.let { Text(text = " • ${it.uppercase()}", style = MaterialTheme.typography.bodySmall, color = detailColor) }
                    if (subtitle.isHashMatch) {
                        Text(
                            text = " • ${stringResource(R.string.subtitle_perfect_sync)}",
                            style = MaterialTheme.typography.labelSmallEmphasized,
                            color = accentColor,
                        )
                    }
                }
            }
            IconButton(onClick = onDownload, shapes = IconButtonDefaults.shapes()) {
                Icon(imageVector = ImageVector.vectorResource(R.drawable.ic_sym_download), contentDescription = stringResource(R.string.download), tint = accentColor)
            }
        }
    }
}

@Composable
fun TmdbResultRow(
    result: app.marlboroadvance.mpvex.repository.wyzie.WyzieTmdbResult,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(MaterialTheme.spacing.medium),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(
                text = result.title,
                style = MaterialTheme.typography.bodyLargeEmphasized
            )
            Spacer(modifier = Modifier.height(MaterialTheme.spacing.extraSmall))
            Text(
                text = "${result.mediaType.uppercase()} ${result.releaseYear ?: ""}".trim(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun SeriesDetailsSection(
    tvShow: app.marlboroadvance.mpvex.repository.wyzie.WyzieTvShowDetails,
    isFetchingSeasons: Boolean,
    selectedSeason: app.marlboroadvance.mpvex.repository.wyzie.WyzieSeason?,
    onSelectSeason: (app.marlboroadvance.mpvex.repository.wyzie.WyzieSeason) -> Unit,
    isFetchingEpisodes: Boolean,
    episodes: ImmutableList<app.marlboroadvance.mpvex.repository.wyzie.WyzieEpisode>,
    selectedEpisode: app.marlboroadvance.mpvex.repository.wyzie.WyzieEpisode?,
    onSelectEpisode: (app.marlboroadvance.mpvex.repository.wyzie.WyzieEpisode) -> Unit,
    onClose: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = MaterialTheme.spacing.medium)
            .padding(bottom = MaterialTheme.spacing.small),
        colors = CardDefaults.cardColors(containerColor = sheetTonalContainerColor())
    ) {
        Column(modifier = Modifier.padding(MaterialTheme.spacing.small)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller)
            ) {
                Text(
                    text = tvShow.name,
                    style = MaterialTheme.typography.titleSmallEmphasized,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                // Season Dropdown
                val seasonDropdownExpanded = remember { mutableStateOf(false) }
                Box {
                  FilledTonalButton(
                      onClick = { seasonDropdownExpanded.value = true },
                      contentPadding = PaddingValues(horizontal = MaterialTheme.spacing.small, vertical = 0.dp),
                      modifier = Modifier.height(OnlineSheetDimens.FilterButtonHeight),
                      shapes = ButtonDefaults.shapes(shape = MaterialTheme.shapes.small)
                  ) {
                      Text(
                          text = selectedSeason?.let { stringResource(R.string.season_number_short, it.season_number) } ?: stringResource(R.string.season),
                          style = MaterialTheme.typography.labelLargeEmphasized,
                          maxLines = 1
                      )
                      Icon(ImageVector.vectorResource(R.drawable.ic_sym_arrow_drop_down_fill), contentDescription = null, modifier = Modifier.size(IconSize.small))
                  }
                  DropdownMenu(
                      expanded = seasonDropdownExpanded.value,
                      onDismissRequest = { seasonDropdownExpanded.value = false },
                      modifier = Modifier.heightIn(max = OnlineSheetDimens.MenuMaxHeight),
                      shape = MaterialTheme.shapes.medium,
                      containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                  ) {
                      tvShow.seasons.forEachIndexed { index, season ->
                          SelectableDropdownMenuItem(
                              selected = selectedSeason?.season_number == season.season_number,
                              shapes = MenuDefaults.itemShape(index, tvShow.seasons.size),
                              selectedLeadingIcon = { Icon(ImageVector.vectorResource(R.drawable.ic_sym_check_fill), contentDescription = null) },
                              text = {
                                Text(
                                  stringResource(R.string.season_number, season.season_number),
                                  style = MaterialTheme.typography.bodyLarge
                                ) 
                              },
                              onClick = {
                                  onSelectSeason(season)
                                  seasonDropdownExpanded.value = false
                              }
                          )
                      }
                  }
                }

                // Episode Dropdown
                val episodeDropdownExpanded = remember { mutableStateOf(false) }
                Box {
                  FilledTonalButton(
                      onClick = { episodeDropdownExpanded.value = true },
                      enabled = selectedSeason != null && !isFetchingEpisodes,
                      contentPadding = PaddingValues(horizontal = MaterialTheme.spacing.small, vertical = 0.dp),
                      modifier = Modifier.height(OnlineSheetDimens.FilterButtonHeight),
                      shapes = ButtonDefaults.shapes(shape = MaterialTheme.shapes.small)
                  ) {
                      if (isFetchingEpisodes) {
                          LoadingIndicator(
                            modifier = Modifier.size(IconSize.small),
                            color = MaterialTheme.colorScheme.primary
                          )
                          Spacer(Modifier.width(MaterialTheme.spacing.smaller))
                      }
                      Text(
                          text = selectedEpisode?.let { stringResource(R.string.episode_number_short, it.episode_number) } ?: stringResource(R.string.episode_short),
                          style = MaterialTheme.typography.labelLargeEmphasized,
                          maxLines = 1
                      )
                      Icon(ImageVector.vectorResource(R.drawable.ic_sym_arrow_drop_down_fill), contentDescription = null, modifier = Modifier.size(IconSize.small))
                  }
                  DropdownMenu(
                      expanded = episodeDropdownExpanded.value,
                      onDismissRequest = { episodeDropdownExpanded.value = false },
                      modifier = Modifier.heightIn(max = OnlineSheetDimens.MenuMaxHeight).widthIn(min = ComponentSize.menuMinWidth),
                      shape = MaterialTheme.shapes.medium,
                      containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                  ) {
                      episodes.forEachIndexed { index, episode ->
                          SelectableDropdownMenuItem(
                              selected = selectedEpisode?.episode_number == episode.episode_number,
                              shapes = MenuDefaults.itemShape(index, episodes.size),
                              selectedLeadingIcon = { Icon(ImageVector.vectorResource(R.drawable.ic_sym_check_fill), contentDescription = null) },
                              text = {
                                Column(modifier = Modifier.padding(vertical = MaterialTheme.spacing.extraSmall)) {
                                  Text(
                                    stringResource(R.string.episode_number, episode.episode_number),
                                    style = MaterialTheme.typography.bodyLargeEmphasized
                                  )
                                  episode.name?.let { 
                                    Text(
                                      it, 
                                      style = MaterialTheme.typography.bodySmall,
                                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                                      maxLines = 1,
                                      modifier = Modifier.basicMarquee()
                                    ) 
                                  }
                                }
                              },
                              onClick = {
                                  onSelectEpisode(episode)
                                  episodeDropdownExpanded.value = false
                              }
                          )
                      }
                  }
                }

                IconButton(
                    onClick = onClose,
                    modifier = Modifier.size(SheetDimens.MinTouchTarget),
                    shapes = IconButtonDefaults.shapes(),
                ) {
                    Icon(ImageVector.vectorResource(R.drawable.ic_sym_close), stringResource(R.string.close), modifier = Modifier.size(MaterialTheme.spacing.medium))
                }
            }
        }
    }
}

private const val NO_RESULTS_DELAY_MS = 600L

private object OnlineSheetDimens {
  val InlineIconSize = 14.dp
  val ResultsMaxHeight = 200.dp
  val FilterButtonHeight = SheetDimens.MinTouchTarget
  val MenuMaxHeight = 300.dp
}
