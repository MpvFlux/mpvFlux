package app.marlboroadvance.mpvex.ui.browser.network

import androidx.compose.ui.res.vectorResource
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.foundation.lazy.itemsIndexed
import android.content.ClipData
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.viewmodel.compose.viewModel
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.database.entities.SavedStreamEntity
import app.marlboroadvance.mpvex.preferences.BrowserPreferences
import app.marlboroadvance.mpvex.preferences.preference.collectAsState
import app.marlboroadvance.mpvex.presentation.Screen
import app.marlboroadvance.mpvex.ui.browser.LocalNavigationBarHeight
import app.marlboroadvance.mpvex.ui.browser.ScrollToTopOnReselect
import app.marlboroadvance.mpvex.ui.browser.components.BrowserTopBar
import app.marlboroadvance.mpvex.ui.browser.components.rememberActionFeedbackState
import app.marlboroadvance.mpvex.ui.browser.states.EmptyState
import app.marlboroadvance.mpvex.ui.preferences.PreferencesScreen
import app.marlboroadvance.mpvex.ui.theme.spacing
import app.marlboroadvance.mpvex.ui.utils.LocalBackStack
import app.marlboroadvance.mpvex.ui.utils.readableContentWidth
import app.marlboroadvance.mpvex.utils.media.MediaUtils
import app.marlboroadvance.mpvex.utils.permission.StorageMode
import app.marlboroadvance.mpvex.utils.permission.rememberStorageAccessRequest
import app.marlboroadvance.mpvex.utils.permission.rememberStorageMode
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import org.koin.compose.koinInject

@Serializable
object NetworkScreen : Screen {
  @OptIn(ExperimentalMaterial3ExpressiveApi::class)
  @Composable
  override fun Content() {
    val context = LocalContext.current
    val backstack = LocalBackStack.current
    val clipboard = LocalClipboard.current
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val viewModel: NetworkViewModel = viewModel()
    val browserPreferences = koinInject<BrowserPreferences>()
    val navBarHeight = LocalNavigationBarHeight.current
    val listState = rememberLazyListState()
    ScrollToTopOnReselect(listState)
    val feedback = rememberActionFeedbackState()

    val recentStreams by viewModel.recentStreams.collectAsState()
    val savedStreams by viewModel.savedStreams.collectAsState()
    val storageMode = rememberStorageMode()
    val hideGrantBanner by browserPreferences.hideGrantAccessBanner.collectAsState()
    val requestStorageAccess = rememberStorageAccessRequest()

    var input by rememberSaveable { mutableStateOf("") }
    var showError by rememberSaveable { mutableStateOf(false) }
    // Saving a new stream uses id 0; editing passes the existing row.
    var editorTarget by remember { mutableStateOf<SavedStreamEntity?>(null) }
    var editorOpen by remember { mutableStateOf(false) }
    var editorInitialUrl by remember { mutableStateOf("") }

    val linkCopied = stringResource(R.string.network_link_copied)
    val removedMsg = stringResource(R.string.network_removed)
    val historyCleared = stringResource(R.string.network_history_cleared)
    val streamSaved = stringResource(R.string.network_stream_saved)
    val streamDeleted = stringResource(R.string.network_stream_deleted)
    // Read in composition: feedback.show runs from callbacks, where drawables cannot be loaded.
    val bookmarkIcon = ImageVector.vectorResource(R.drawable.ic_sym_bookmark_fill)
    val contentCopyIcon = ImageVector.vectorResource(R.drawable.ic_sym_content_copy_fill)
    val deleteIcon = ImageVector.vectorResource(R.drawable.ic_sym_delete_fill)
    val deleteSweepIcon = ImageVector.vectorResource(R.drawable.ic_sym_delete_sweep_fill)

    fun play(url: String) {
      val uri = NetworkViewModel.parseStreamUrl(url)
      if (uri == null) {
        showError = true
        return
      }
      focusManager.clearFocus()
      MediaUtils.playFile(uri, context, "network_tab")
    }

    fun copy(url: String) {
      scope.launch {
        clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(url, url)))
        feedback.show(linkCopied, contentCopyIcon)
      }
    }

    fun paste() {
      scope.launch {
        val text = clipboard.getClipEntry()?.clipData
          ?.takeIf { it.itemCount > 0 }
          ?.getItemAt(0)
          ?.coerceToText(context)
          ?.toString()
          ?.trim()
          .orEmpty()
        if (text.isNotEmpty()) {
          input = text
          showError = false
        }
      }
    }

    fun openEditor(target: SavedStreamEntity?, url: String) {
      editorTarget = target
      editorInitialUrl = url
      editorOpen = true
    }

    Scaffold(
      topBar = {
        BrowserTopBar(
          title = stringResource(R.string.nav_network),
          isInSelectionMode = false,
          selectedCount = 0,
          totalCount = 0,
          onCancelSelection = {},
          onSettingsClick = { backstack.add(PreferencesScreen) },
          additionalActions = {
            if (recentStreams.isNotEmpty()) {
              IconButton(onClick = {
                val cleared = recentStreams
                viewModel.clearHistory(cleared)
                feedback.show(historyCleared, deleteSweepIcon, onUndo = { viewModel.restore(cleared) })
              }, shapes = IconButtonDefaults.shapes()) {
                Icon(ImageVector.vectorResource(R.drawable.ic_sym_delete_sweep_fill), contentDescription = stringResource(R.string.network_clear_history))
              }
            }
          },
        )
      },
    ) { padding ->
      Box(Modifier.padding(padding).fillMaxSize()) {
        Column(Modifier.fillMaxSize().readableContentWidth()) {
          AnimatedVisibility(
            visible = storageMode == StorageMode.StreamingOnly && !hideGrantBanner,
            enter = expandVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) +
              fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()),
            exit = shrinkVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) +
              fadeOut(MaterialTheme.motionScheme.defaultEffectsSpec()),
          ) {
            GrantAccessBanner(
              onGrant = requestStorageAccess,
              onDismiss = { browserPreferences.hideGrantAccessBanner.set(true) },
              modifier = Modifier.padding(
                start = MaterialTheme.spacing.medium,
                end = MaterialTheme.spacing.medium,
                top = MaterialTheme.spacing.smaller,
              ),
            )
          }

          StreamInput(
            value = input,
            showError = showError,
            onValueChange = {
              input = it
              showError = false
            },
            onPaste = ::paste,
            onClear = {
              input = ""
              showError = false
            },
            onPlay = { play(input) },
            onSave = {
              val uri = NetworkViewModel.parseStreamUrl(input)
              if (uri == null) showError = true else openEditor(null, uri.toString())
            },
            modifier = Modifier.padding(MaterialTheme.spacing.medium),
          )

          if (recentStreams.isEmpty() && savedStreams.isEmpty()) {
            EmptyState(
              icon = ImageVector.vectorResource(R.drawable.ic_sym_link_fill),
              title = stringResource(R.string.network_empty_title),
              message = stringResource(R.string.network_empty_message),
              bottomPadding = navBarHeight,
              action = {
                FilledTonalButton(onClick = ::paste, shapes = ButtonDefaults.shapes()) {
                  Icon(ImageVector.vectorResource(R.drawable.ic_sym_content_paste_fill), contentDescription = null)
                  Text(
                    stringResource(R.string.network_paste_link),
                    modifier = Modifier.padding(start = MaterialTheme.spacing.smaller),
                  )
                }
              },
            )
          } else {
            LazyColumn(
              state = listState,
              modifier = Modifier.fillMaxSize(),
              contentPadding = PaddingValues(
                start = MaterialTheme.spacing.medium,
                end = MaterialTheme.spacing.medium,
                bottom = navBarHeight + MaterialTheme.spacing.larger,
              ),
              verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
            ) {
              if (savedStreams.isNotEmpty()) {
                item(key = "saved_header", contentType = "header") {
                  SectionHeader(stringResource(R.string.network_saved_streams))
                }
                itemsIndexed(savedStreams, key = { _, it -> "saved_${it.id}" }, contentType = { _, _ -> "stream" }) { index, stream ->
                  StreamRow(
                    index = index,
                    count = savedStreams.size,
                    title = stream.name,
                    url = stream.url,
                    icon = ImageVector.vectorResource(R.drawable.ic_sym_bookmark_fill),
                    onClick = { play(stream.url) },
                    actions = listOf(
                      StreamAction(stringResource(R.string.network_edit), ImageVector.vectorResource(R.drawable.ic_sym_edit_fill)) {
                        openEditor(stream, stream.url)
                      },
                      StreamAction(stringResource(R.string.network_copy_link), ImageVector.vectorResource(R.drawable.ic_sym_content_copy_fill)) {
                        copy(stream.url)
                      },
                      StreamAction(stringResource(R.string.delete), ImageVector.vectorResource(R.drawable.ic_sym_delete_fill)) {
                        viewModel.deleteSaved(stream)
                        feedback.show(streamDeleted, deleteIcon, onUndo = { viewModel.restoreSaved(stream) })
                      },
                    ),
                    modifier = Modifier.animateItem(),
                  )
                }
              }
              if (recentStreams.isNotEmpty()) {
                item(key = "recent_header", contentType = "header") {
                  SectionHeader(stringResource(R.string.network_recent_streams))
                }
                itemsIndexed(recentStreams, key = { _, it -> "recent_${it.url}" }, contentType = { _, _ -> "stream" }) { index, item ->
                  StreamRow(
                    index = index,
                    count = recentStreams.size,
                    title = item.title,
                    url = item.url,
                    icon = ImageVector.vectorResource(R.drawable.ic_sym_history),
                    onClick = { play(item.url) },
                    actions = listOf(
                      StreamAction(stringResource(R.string.save), ImageVector.vectorResource(R.drawable.ic_sym_bookmark_add_fill)) {
                        openEditor(null, item.url)
                      },
                      StreamAction(stringResource(R.string.network_copy_link), ImageVector.vectorResource(R.drawable.ic_sym_content_copy_fill)) {
                        copy(item.url)
                      },
                      StreamAction(stringResource(R.string.network_remove), ImageVector.vectorResource(R.drawable.ic_sym_delete_fill)) {
                        viewModel.remove(item)
                        feedback.show(removedMsg, deleteIcon, onUndo = { viewModel.restore(listOf(item)) })
                      },
                    ),
                    modifier = Modifier.animateItem(),
                  )
                }
              }
            }
          }
        }
      }
    }

    if (editorOpen) {
      val target = editorTarget
      StreamEditorDialog(
        isEdit = target != null,
        initialName = target?.name
          ?: NetworkViewModel.parseStreamUrl(editorInitialUrl)?.let(NetworkViewModel::defaultStreamName).orEmpty(),
        initialUrl = editorInitialUrl,
        onDismiss = { editorOpen = false },
        onConfirm = { name, url ->
          if (target != null) viewModel.update(target, name, url) else viewModel.save(name, url)
          editorOpen = false
          feedback.show(streamSaved, bookmarkIcon)
        },
      )
    }
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun StreamInput(
  value: String,
  showError: Boolean,
  onValueChange: (String) -> Unit,
  onPaste: () -> Unit,
  onClear: () -> Unit,
  onPlay: () -> Unit,
  onSave: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(modifier, verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller)) {
    OutlinedTextField(
      value = value,
      onValueChange = onValueChange,
      modifier = Modifier.fillMaxWidth(),
      label = { Text(stringResource(R.string.network_url_label)) },
      placeholder = { Text(stringResource(R.string.network_url_hint)) },
      leadingIcon = { Icon(ImageVector.vectorResource(R.drawable.ic_sym_link_fill), contentDescription = null) },
      trailingIcon = {
        if (value.isEmpty()) {
          IconButton(onClick = onPaste, shapes = IconButtonDefaults.shapes()) {
            Icon(ImageVector.vectorResource(R.drawable.ic_sym_content_paste_fill), contentDescription = stringResource(R.string.network_paste_link))
          }
        } else {
          IconButton(onClick = onClear, shapes = IconButtonDefaults.shapes()) {
            Icon(ImageVector.vectorResource(R.drawable.ic_sym_close), contentDescription = stringResource(R.string.network_clear_input))
          }
        }
      },
      isError = showError,
      supportingText = {
        Text(
          stringResource(if (showError) R.string.network_url_invalid else R.string.network_url_supporting),
        )
      },
      singleLine = true,
      textStyle = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Ltr),
      keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
      keyboardActions = KeyboardActions(onGo = { onPlay() }),
      shape = MaterialTheme.shapes.large,
    )
    Row(
      horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Button(
        onClick = onPlay,
        enabled = value.isNotBlank(),
        modifier = Modifier
          .weight(1f)
          .heightIn(min = ButtonDefaults.MediumContainerHeight),
        shapes = ButtonDefaults.shapes(),
      ) {
        Icon(ImageVector.vectorResource(R.drawable.ic_sym_play_arrow_fill), contentDescription = null)
        Text(
          stringResource(R.string.network_play),
          modifier = Modifier.padding(start = MaterialTheme.spacing.smaller),
        )
      }
      FilledTonalIconButton(
        onClick = onSave,
        enabled = value.isNotBlank(),
        modifier = Modifier.size(ButtonDefaults.MediumContainerHeight),
        shapes = IconButtonDefaults.shapes(),
      ) {
        Icon(ImageVector.vectorResource(R.drawable.ic_sym_bookmark_add_fill), contentDescription = stringResource(R.string.network_save_stream_title))
      }
    }
  }
}

@Composable
private fun SectionHeader(text: String) {
  Text(
    text = text,
    style = MaterialTheme.typography.labelLarge,
    color = MaterialTheme.colorScheme.primary,
    modifier = Modifier.padding(top = MaterialTheme.spacing.medium, bottom = MaterialTheme.spacing.small),
  )
}

private class StreamAction(
  val label: String,
  val icon: ImageVector,
  val onClick: () -> Unit,
)

@Composable
private fun StreamRow(
  index: Int,
  count: Int,
  title: String,
  url: String,
  icon: ImageVector,
  onClick: () -> Unit,
  actions: List<StreamAction>,
  modifier: Modifier = Modifier,
) {
  var menuOpen by remember { mutableStateOf(false) }
  SegmentedListItem(
    onClick = onClick,
    shapes = ListItemDefaults.segmentedShapes(index = index, count = count),
    colors = ListItemDefaults.segmentedColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    modifier = modifier.fillMaxWidth(),
    leadingContent = { Icon(icon, contentDescription = null) },
    supportingContent = {
      Text(
        text = url,
        style = MaterialTheme.typography.bodySmall.copy(textDirection = TextDirection.Ltr),
        maxLines = 1,
        overflow = TextOverflow.MiddleEllipsis,
      )
    },
    trailingContent = {
      Box {
        IconButton(onClick = { menuOpen = true }, shapes = IconButtonDefaults.shapes()) {
          Icon(ImageVector.vectorResource(R.drawable.ic_sym_more_vert), contentDescription = stringResource(R.string.network_more_options))
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
          actions.forEach { action ->
            DropdownMenuItem(
              text = { Text(action.label) },
              leadingIcon = { Icon(action.icon, contentDescription = null) },
              onClick = {
                menuOpen = false
                action.onClick()
              },
            )
          }
        }
      }
    },
  ) {
    Text(
      text = title,
      style = MaterialTheme.typography.titleMedium,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
private fun StreamEditorDialog(
  isEdit: Boolean,
  initialName: String,
  initialUrl: String,
  onDismiss: () -> Unit,
  onConfirm: (name: String, url: String) -> Unit,
) {
  var name by rememberSaveable { mutableStateOf(initialName) }
  var url by rememberSaveable { mutableStateOf(initialUrl) }
  val parsed = NetworkViewModel.parseStreamUrl(url)
  val urlError = url.isNotBlank() && parsed == null

  AlertDialog(
    onDismissRequest = onDismiss,
    shape = MaterialTheme.shapes.extraLarge,
    title = {
      Text(stringResource(if (isEdit) R.string.network_edit_stream_title else R.string.network_save_stream_title))
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller)) {
        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text(stringResource(R.string.network_stream_name)) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = url,
          onValueChange = { url = it },
          label = { Text(stringResource(R.string.network_url_label)) },
          isError = urlError,
          supportingText = if (urlError) {
            { Text(stringResource(R.string.network_url_invalid)) }
          } else {
            null
          },
          singleLine = true,
          textStyle = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Ltr),
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      TextButton(
        enabled = parsed != null,
        onClick = {
          parsed?.let { uri ->
            onConfirm(name.trim().ifEmpty { NetworkViewModel.defaultStreamName(uri) }, uri.toString())
          }
        },
        shapes = ButtonDefaults.shapes(),
      ) { Text(stringResource(R.string.save)) }
    },
    dismissButton = {
      TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) { Text(stringResource(R.string.cancel)) }
    },
  )
}
