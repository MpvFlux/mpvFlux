package app.marlboroadvance.mpvex.ui.browser.sheets

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.preferences.PlayerPreferences
import app.marlboroadvance.mpvex.preferences.preference.collectAsState
import app.marlboroadvance.mpvex.presentation.components.sheetContainerColor
import app.marlboroadvance.mpvex.presentation.components.sheetRowColor
import app.marlboroadvance.mpvex.repository.introdb.IntroDbRepository
import app.marlboroadvance.mpvex.repository.introdb.TvShowMatch
import app.marlboroadvance.mpvex.repository.introdb.showNameForMatching
import app.marlboroadvance.mpvex.repository.introdb.showNameFromFolder
import app.marlboroadvance.mpvex.repository.introdb.showNameFromVideo
import app.marlboroadvance.mpvex.ui.theme.ComponentSize
import app.marlboroadvance.mpvex.ui.theme.IconSize
import app.marlboroadvance.mpvex.ui.theme.spacing
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import java.io.File

private const val TVMAZE_URL = "https://www.tvmaze.com"

private sealed interface SearchState {
  data object Idle : SearchState
  data object Loading : SearchState
  data object Failed : SearchState
  data class Done(val shows: List<TvShowMatch>) : SearchState
}

/**
 * [LinkShowSheet] for the folder or video at [path], saving what the user picks.
 * [onChanged] gets the message to show once the link is saved or removed.
 */
@Composable
fun LinkTargetSheet(
  path: String,
  name: String,
  isFolder: Boolean,
  onDismiss: () -> Unit,
  onChanged: (message: String) -> Unit,
) {
  val preferences = koinInject<PlayerPreferences>()
  val resources = LocalResources.current
  val linkedShows by preferences.linkedShows.collectAsState()
  val folderPath = if (isFolder) path else File(path).parent.orEmpty()

  LinkShowSheet(
    targetKey = path,
    targetName = name,
    isFolder = isFolder,
    suggestedName =
      remember(path) { if (isFolder) showNameFromFolder(path) else showNameFromVideo(name, folderPath) },
    linkedShow = linkedShows[path],
    matchedShow =
      remember(path) {
        // A link on the folder is used before a match by name.
        if (isFolder || folderPath in preferences.linkedShows.get()) {
          null
        } else {
          showNameForMatching(name, folderPath)?.let { preferences.matchedShows.get()[it.key] }
        }
      },
    onDismiss = onDismiss,
    onLink = { show ->
      preferences.linkedShows.set(linkedShows + (path to show))
      onChanged(resources.getString(R.string.link_show_current, show.name))
    },
    onUnlink = {
      preferences.linkedShows.set(linkedShows - path)
      onChanged(resources.getString(R.string.link_show_removed))
    },
  )
}

/**
 * Lets the user pick the TV show a folder or a single video holds, for online skip times.
 * [targetKey] is its path, [suggestedName] what the search box starts with.
 * [matchedShow] is the show the app found by itself, used while there is no link.
 * Whichever of the two is in use is also ticked in the results.
 * Nothing is sent until the user presses Search.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LinkShowSheet(
  targetKey: String,
  targetName: String,
  isFolder: Boolean,
  suggestedName: String,
  linkedShow: TvShowMatch?,
  matchedShow: TvShowMatch?,
  onDismiss: () -> Unit,
  onLink: (TvShowMatch) -> Unit,
  onUnlink: () -> Unit,
) {
  val repository = koinInject<IntroDbRepository>()
  val scope = rememberCoroutineScope()
  val keyboard = LocalSoftwareKeyboardController.current
  val uriHandler = LocalUriHandler.current
  val sheetState = rememberBottomSheetState(
    initialValue = SheetValue.Hidden,
    enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
  )

  var query by rememberSaveable(targetKey) { mutableStateOf(suggestedName) }
  var state by remember(targetKey) { mutableStateOf<SearchState>(SearchState.Idle) }
  var searchJob by remember { mutableStateOf<Job?>(null) }

  val currentImdbId = (linkedShow ?: matchedShow)?.imdbId

  fun search() {
    if (query.isBlank()) return
    keyboard?.hide()
    searchJob?.cancel()
    state = SearchState.Loading
    searchJob = scope.launch {
      state = repository.searchShows(query).fold(
        onSuccess = { shows -> SearchState.Done(shows.distinctBy { it.imdbId }) },
        onFailure = { SearchState.Failed },
      )
    }
  }

  ModalBottomSheet(
    containerColor = sheetContainerColor(),
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    dragHandle = { BottomSheetDefaults.DragHandle() },
  ) {
    LazyColumn(
      modifier = Modifier.fillMaxWidth(),
      contentPadding = PaddingValues(
        start = MaterialTheme.spacing.medium,
        end = MaterialTheme.spacing.medium,
        bottom = MaterialTheme.spacing.larger,
      ),
    ) {
      item(contentType = "header") {
        Column(modifier = Modifier.fillMaxWidth()) {
          Text(
            text = stringResource(R.string.link_show_title),
            style = MaterialTheme.typography.titleLarge,
          )
          TargetName(
            name = targetName,
            isFolder = isFolder,
            modifier = Modifier.padding(top = MaterialTheme.spacing.extraSmall),
          )
          val cardModifier = Modifier.padding(top = MaterialTheme.spacing.medium)
          if (linkedShow != null) {
            CurrentShowCard(
              label = stringResource(R.string.link_show_linked),
              show = linkedShow,
              icon = ImageVector.vectorResource(R.drawable.ic_sym_link_fill),
              containerColor = MaterialTheme.colorScheme.primaryContainer,
              contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
              modifier = cardModifier,
              onRemove = onUnlink,
            )
          } else if (matchedShow != null) {
            CurrentShowCard(
              label = stringResource(R.string.link_show_matched),
              show = matchedShow,
              icon = ImageVector.vectorResource(R.drawable.ic_sym_check_fill),
              containerColor = MaterialTheme.colorScheme.secondaryContainer,
              contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
              modifier = cardModifier,
            )
          }
          ShowNameField(
            query = query,
            onQueryChange = { query = it },
            onSearch = ::search,
            modifier = Modifier.padding(top = MaterialTheme.spacing.small),
          )
        }
      }

      when (val current = state) {
        SearchState.Idle -> Unit
        SearchState.Loading -> item(contentType = "loading") {
          Box(
            modifier = Modifier.fillMaxWidth().padding(vertical = MaterialTheme.spacing.larger),
            contentAlignment = Alignment.Center,
          ) {
            LoadingIndicator()
          }
        }
        SearchState.Failed -> item(contentType = "error") {
          Surface(
            modifier = Modifier.fillMaxWidth().padding(top = MaterialTheme.spacing.medium),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
          ) {
            Column(
              modifier = Modifier.padding(MaterialTheme.spacing.medium),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
            ) {
              Text(
                text = stringResource(R.string.link_show_error),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
              )
              FilledTonalButton(onClick = ::search, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(R.string.link_show_retry))
              }
            }
          }
        }
        is SearchState.Done ->
          if (current.shows.isEmpty()) {
            item(contentType = "empty") {
              Column(
                modifier = Modifier.fillMaxWidth().padding(vertical = MaterialTheme.spacing.larger),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
              ) {
                Icon(
                  imageVector = ImageVector.vectorResource(R.drawable.ic_sym_search_off_fill),
                  contentDescription = null,
                  modifier = Modifier.size(IconSize.medium),
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                  text = stringResource(R.string.link_show_empty_title),
                  style = MaterialTheme.typography.titleMedium,
                )
                Text(
                  text = stringResource(R.string.link_show_empty_hint),
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          } else {
            item(contentType = "results") {
              Text(
                text = stringResource(R.string.link_show_results),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                  .padding(top = MaterialTheme.spacing.medium, bottom = MaterialTheme.spacing.smaller)
                  .semantics { heading() },
              )
            }
            itemsIndexed(
              items = current.shows,
              key = { _, show -> show.imdbId },
              contentType = { _, _ -> "show" },
            ) { index, show ->
              ShowRow(
                show = show,
                isCurrent = show.imdbId == currentImdbId,
                index = index,
                count = current.shows.size,
                onClick = { onLink(show) },
              )
            }
          }
      }

      // TVmaze's licence (CC BY-SA) asks for credit with a link back.
      item(contentType = "credit") {
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
          TextButton(
            onClick = {
              try {
                uriHandler.openUri(TVMAZE_URL)
              } catch (_: IllegalArgumentException) {
                // No app can open links; the credit text is still shown.
              }
            },
            shapes = ButtonDefaults.shapes(),
            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant),
            modifier = Modifier.padding(top = MaterialTheme.spacing.smaller),
          ) {
            Text(
              text = stringResource(R.string.link_show_credit),
              style = MaterialTheme.typography.bodySmall,
            )
            Icon(
              imageVector = ImageVector.vectorResource(R.drawable.ic_sym_open_in_new),
              contentDescription = null,
              modifier = Modifier
                .padding(start = MaterialTheme.spacing.extraSmall)
                .size(MaterialTheme.spacing.medium),
            )
          }
        }
      }
    }
  }
}

/** The file or folder being linked, with an icon that says which of the two it is. */
@Composable
private fun TargetName(name: String, isFolder: Boolean, modifier: Modifier = Modifier) {
  Row(
    modifier = modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
  ) {
    Icon(
      imageVector = ImageVector.vectorResource(
        if (isFolder) R.drawable.ic_sym_folder_fill else R.drawable.ic_sym_movie_fill,
      ),
      contentDescription = null,
      modifier = Modifier.size(IconSize.small),
      tint = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
      text = name,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

/** The [show] in use now. There is a remove button only when [onRemove] is given. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CurrentShowCard(
  label: String,
  show: TvShowMatch,
  icon: ImageVector,
  containerColor: Color,
  contentColor: Color,
  modifier: Modifier = Modifier,
  onRemove: (() -> Unit)? = null,
) {
  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.large,
    color = containerColor,
    contentColor = contentColor,
  ) {
    Row(
      modifier = Modifier.padding(
        start = MaterialTheme.spacing.medium,
        top = MaterialTheme.spacing.small,
        end = if (onRemove != null) MaterialTheme.spacing.extraSmall else MaterialTheme.spacing.medium,
        bottom = MaterialTheme.spacing.small,
      ),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier = Modifier
          .size(ComponentSize.container)
          .background(MaterialTheme.colorScheme.primary, CircleShape),
        contentAlignment = Alignment.Center,
      ) {
        Icon(imageVector = icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary)
      }
      Column(
        modifier = Modifier
          .weight(1f)
          .padding(start = MaterialTheme.spacing.medium)
          .semantics(mergeDescendants = true) {},
      ) {
        Text(text = label, style = MaterialTheme.typography.labelMedium)
        Text(text = show.name, style = MaterialTheme.typography.titleMedium)
        show.year?.let { year -> Text(text = year, style = MaterialTheme.typography.bodyMedium) }
      }
      if (onRemove != null) {
        TextButton(
          onClick = onRemove,
          shapes = ButtonDefaults.shapes(),
          colors = ButtonDefaults.textButtonColors(contentColor = contentColor),
        ) {
          Text(stringResource(R.string.link_show_remove))
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ShowNameField(
  query: String,
  onQueryChange: (String) -> Unit,
  onSearch: () -> Unit,
  modifier: Modifier = Modifier,
) {
  TextField(
    value = query,
    onValueChange = onQueryChange,
    modifier = modifier.fillMaxWidth(),
    label = { Text(stringResource(R.string.link_show_name_label)) },
    singleLine = true,
    trailingIcon = {
      FilledIconButton(
        onClick = onSearch,
        enabled = query.isNotBlank(),
        shapes = IconButtonDefaults.shapes(),
        modifier = Modifier.padding(end = MaterialTheme.spacing.extraSmall),
      ) {
        Icon(
          imageVector = ImageVector.vectorResource(R.drawable.ic_sym_search_fill),
          contentDescription = stringResource(R.string.link_show_search),
        )
      }
    },
    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
    keyboardActions = KeyboardActions(onSearch = { onSearch() }),
    shape = MaterialTheme.shapes.large,
    colors = TextFieldDefaults.colors(
      focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
      unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
      focusedIndicatorColor = Color.Transparent,
      unfocusedIndicatorColor = Color.Transparent,
    ),
  )
}

/** One search result. The show already in use is highlighted and ticked. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ShowRow(
  show: TvShowMatch,
  isCurrent: Boolean,
  index: Int,
  count: Int,
  onClick: () -> Unit,
) {
  val colorScheme = MaterialTheme.colorScheme
  SegmentedListItem(
    onClick = onClick,
    shapes = ListItemDefaults.segmentedShapes(index = index, count = count),
    colors = if (isCurrent) {
      ListItemDefaults.segmentedColors(
        containerColor = colorScheme.secondaryContainer,
        contentColor = colorScheme.onSecondaryContainer,
        supportingContentColor = colorScheme.onSecondaryContainer,
        trailingContentColor = colorScheme.onSecondaryContainer,
      )
    } else {
      ListItemDefaults.segmentedColors(containerColor = sheetRowColor())
    },
    modifier = Modifier
      .fillMaxWidth()
      .padding(top = if (index == 0) 0.dp else ListItemDefaults.SegmentedGap)
      .semantics { if (isCurrent) selected = true },
    trailingContent = if (isCurrent) {
      {
        Icon(
          imageVector = ImageVector.vectorResource(R.drawable.ic_sym_check_circle_fill),
          contentDescription = null,
        )
      }
    } else {
      null
    },
    supportingContent = show.year?.let { year -> { Text(year) } },
  ) {
    Text(text = show.name, style = MaterialTheme.typography.titleMedium)
  }
}
