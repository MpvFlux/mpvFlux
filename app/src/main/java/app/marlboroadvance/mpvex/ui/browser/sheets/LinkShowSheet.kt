package app.marlboroadvance.mpvex.ui.browser.sheets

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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.preferences.PlayerPreferences
import app.marlboroadvance.mpvex.preferences.preference.collectAsState
import app.marlboroadvance.mpvex.presentation.components.sheetContainerColor
import app.marlboroadvance.mpvex.repository.introdb.IntroDbRepository
import app.marlboroadvance.mpvex.repository.introdb.TvShowMatch
import app.marlboroadvance.mpvex.repository.introdb.showNameForMatching
import app.marlboroadvance.mpvex.repository.introdb.showNameFromFolder
import app.marlboroadvance.mpvex.repository.introdb.showNameFromVideo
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
 * Nothing is sent until the user presses Search.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LinkShowSheet(
  targetKey: String,
  targetName: String,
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
        Column(
          modifier = Modifier.fillMaxWidth(),
          verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
        ) {
          Text(
            text = stringResource(R.string.link_show_title),
            style = MaterialTheme.typography.titleLarge,
          )
          Text(
            text = targetName,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          if (linkedShow != null) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
            ) {
              Text(
                text = stringResource(R.string.link_show_current, linkedShow.name),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
              )
              TextButton(onClick = onUnlink, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(R.string.link_show_remove))
              }
            }
          }
          if (linkedShow == null && matchedShow != null) {
            Text(
              text = stringResource(R.string.link_show_matched, matchedShow.name),
              style = MaterialTheme.typography.bodyMedium,
            )
          }
          OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.link_show_name_label)) },
            singleLine = true,
            trailingIcon = {
              IconButton(
                onClick = ::search,
                enabled = query.isNotBlank(),
                shapes = IconButtonDefaults.shapes(),
              ) {
                Icon(
                  imageVector = ImageVector.vectorResource(R.drawable.ic_sym_search_fill),
                  contentDescription = stringResource(R.string.link_show_search),
                )
              }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { search() }),
            shape = MaterialTheme.shapes.medium,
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
            itemsIndexed(
              items = current.shows,
              key = { _, show -> show.imdbId },
              contentType = { _, _ -> "show" },
            ) { index, show ->
              SegmentedListItem(
                onClick = { onLink(show) },
                shapes = ListItemDefaults.segmentedShapes(index = index, count = current.shows.size),
                colors = ListItemDefaults.segmentedColors(
                  containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                ),
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(top = if (index == 0) MaterialTheme.spacing.medium else ListItemDefaults.SegmentedGap),
                supportingContent = show.year?.let { year -> { Text(year) } },
              ) {
                Text(text = show.name, style = MaterialTheme.typography.titleMedium)
              }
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
            modifier = Modifier.padding(top = MaterialTheme.spacing.smaller),
          ) {
            Text(stringResource(R.string.link_show_credit))
          }
        }
      }
    }
  }
}
