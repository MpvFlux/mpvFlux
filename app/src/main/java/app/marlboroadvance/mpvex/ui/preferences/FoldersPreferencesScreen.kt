package app.marlboroadvance.mpvex.ui.preferences

import androidx.compose.ui.res.vectorResource
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import android.app.Application
import android.os.storage.StorageManager
import app.marlboroadvance.mpvex.presentation.components.sheetContainerColor
import app.marlboroadvance.mpvex.ui.browser.components.rememberActionFeedbackState
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.ui.browser.dialogs.SheetActionRow
import app.marlboroadvance.mpvex.ui.browser.dialogs.rememberSheetCloser
import app.marlboroadvance.mpvex.domain.media.model.VideoFolder
import app.marlboroadvance.mpvex.preferences.FoldersPreferences
import app.marlboroadvance.mpvex.preferences.preference.collectAsState
import app.marlboroadvance.mpvex.presentation.Screen
import app.marlboroadvance.mpvex.ui.browser.components.BrowserTopBar
import app.marlboroadvance.mpvex.ui.browser.selection.SelectionState
import app.marlboroadvance.mpvex.ui.browser.states.EmptyState
import app.marlboroadvance.mpvex.ui.preferences.components.SwitchPreference
import app.marlboroadvance.mpvex.ui.utils.rememberNavigator
import app.marlboroadvance.mpvex.ui.theme.ComponentSize
import app.marlboroadvance.mpvex.ui.theme.IconSize
import app.marlboroadvance.mpvex.ui.theme.spacing
import app.marlboroadvance.mpvex.ui.utils.readableContentWidth
import app.marlboroadvance.mpvex.utils.media.MediaLibraryEvents
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import me.zhanghai.compose.preference.ProvidePreferenceLocals
import org.koin.compose.koinInject
import app.marlboroadvance.mpvex.ui.browser.cards.SelectableListRow

@Serializable
data object FoldersPreferencesScreen : Screen {
  @OptIn(ExperimentalMaterial3Api::class)
  @Composable
  override fun Content() {
    val preferences = koinInject<FoldersPreferences>()
    val navigator = rememberNavigator()
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    val blacklistedFolders by preferences.blacklistedFolders.collectAsState()
    val showHiddenMedia by preferences.showHiddenMedia.collectAsState()
    var availableFolders by remember { mutableStateOf<List<VideoFolder>>(emptyList()) }
    var showAddSheet by rememberSaveable { mutableStateOf(false) }
    // No half-open stop: Cancel and Add sit at the bottom and must show right away.
    val sheetState = rememberBottomSheetState(
      initialValue = SheetValue.Hidden,
      enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    
    var isLoading by remember { mutableStateOf(false) }
    var selectionState by remember { mutableStateOf(SelectionState<String>()) }
    var showClearAllDialog by rememberSaveable { mutableStateOf(false) }

    val blacklistedFoldersList = remember(blacklistedFolders) { blacklistedFolders.toList() }

    val feedback = rememberActionFeedbackState()
    // Hidden folders are a plain preference set, so every change here can be undone by
    // putting the previous set back. One message per change, whether it covers 1 or many.
    fun updateHidden(newSet: Set<String>, plural: Int, count: Int) {
      val previous = preferences.blacklistedFolders.get()
      preferences.blacklistedFolders.set(newSet)
      feedback.show(
        message = context.resources.getQuantityString(plural, count, count),
        onUndo = { preferences.blacklistedFolders.set(previous) },
      )
    }

    PreferenceScreenScaffold(
      topBar = { scrollBehavior ->
        BrowserTopBar(
            title = stringResource(R.string.pref_folders_title),
            isInSelectionMode = selectionState.isInSelectionMode,
            selectedCount = selectionState.selectedCount,
            totalCount = blacklistedFoldersList.size,
            onCancelSelection = { selectionState = selectionState.clear() },
            onBackClick = navigator::goBack,
            onDeleteClick = {
              val removed = selectionState.selectedIds.toSet()
              updateHidden(blacklistedFolders - removed, R.plurals.selection_folders_unhidden, removed.size)
              selectionState = selectionState.clear()
            },
            onSelectAll = { selectionState = selectionState.selectAll(blacklistedFoldersList) },
            onDeselectAll = { selectionState = selectionState.clear() },
            useRemoveIcon = true,
            largeTitle = true,
            scrollBehavior = scrollBehavior,
            additionalActions = {
                if (!selectionState.isInSelectionMode && blacklistedFolders.isNotEmpty()) {
                    IconButton(onClick = { showClearAllDialog = true }, shapes = IconButtonDefaults.shapes()) {
                        Icon(
                            ImageVector.vectorResource(R.drawable.ic_sym_history),
                            contentDescription = stringResource(R.string.pref_folders_clear_all),
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        )
      },
    ) { padding ->
      Column(
        modifier = Modifier
          .fillMaxSize()
          .padding(padding),
      ) {
        if (!selectionState.isInSelectionMode) {
          ProvidePreferenceLocals {
            PreferenceCard {
              SwitchPreference(
                value = showHiddenMedia,
                onValueChange = {
                  preferences.showHiddenMedia.set(it)
                  // Rescan now, so the library matches the switch.
                  MediaLibraryEvents.notifyChanged()
                },
                title = { Text(text = stringResource(R.string.pref_folders_show_hidden_title)) },
                summary = { Text(text = stringResource(R.string.pref_folders_show_hidden_summary)) },
              )
            }
          }

          Text(
            text = stringResource(R.string.pref_folders_summary),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(
              start = PreferenceHeaderStartInsetNoIcon,
              end = PreferenceHeaderStartInsetNoIcon,
              bottom = MaterialTheme.spacing.smaller,
            ),
          )
        }

        if (blacklistedFolders.isEmpty()) {
          EmptyState(
            icon = ImageVector.vectorResource(R.drawable.ic_sym_folder_off_fill),
            title = stringResource(R.string.pref_folders_empty_title),
            message = stringResource(R.string.pref_folders_empty_message),
            modifier = Modifier
              .fillMaxWidth()
              .weight(1f),
          )
        } else {
          LazyColumn(
            modifier = Modifier.weight(1f).readableContentWidth(),
          ) {
            item(contentType = "card") {
              PreferenceCard {
                blacklistedFoldersList.forEach { folderPath ->
                  BlacklistedFolderItem(
                    folderPath = folderPath,
                    isSelected = selectionState.isSelected(folderPath),
                    isInSelectionMode = selectionState.isInSelectionMode,
                    onRemove = {
                      updateHidden(blacklistedFolders - folderPath, R.plurals.selection_folders_unhidden, 1)
                    },
                    onLongClick = {
                      selectionState = selectionState.toggle(folderPath)
                    },
                    onClick = {
                      if (selectionState.isInSelectionMode) {
                        selectionState = selectionState.toggle(folderPath)
                      }
                    },
                  )
                }
              }
            }
          }
        }

        if (!selectionState.isInSelectionMode) {
          Button(
            onClick = {
              showAddSheet = true
              isLoading = true
              coroutineScope.launch(Dispatchers.IO) {
                try {
                  availableFolders = scanAllVideoFolders(context.applicationContext as Application)
                } finally {
                  isLoading = false
                }
              }
            },
            modifier = Modifier
              .fillMaxWidth()
              .padding(MaterialTheme.spacing.medium),
            shapes = ButtonDefaults.shapes(),
          ) {
            Icon(
              imageVector = ImageVector.vectorResource(R.drawable.ic_sym_folder_fill),
              contentDescription = null,
              modifier = Modifier.size(ButtonDefaults.IconSize),
            )
            Spacer(modifier = Modifier.size(ButtonDefaults.IconSpacing))
            Text(text = stringResource(R.string.pref_folders_add_folder))
          }
        }
      }
    }

    if (showAddSheet) {
      AddFolderBottomSheet(
        folders = availableFolders,
        blacklistedFolders = blacklistedFolders,
        isLoading = isLoading,
        onDismiss = {
          coroutineScope.launch { sheetState.hide() }.invokeOnCompletion {
            if (!sheetState.isVisible) showAddSheet = false
          }
        },
        onAddFolders = { folderPaths ->
          updateHidden(blacklistedFolders + folderPaths, R.plurals.selection_folders_hidden, folderPaths.size)
        },
        sheetState = sheetState,
      )
    }

    if (showClearAllDialog) {
      AlertDialog(
        onDismissRequest = { showClearAllDialog = false },
        title = { Text(stringResource(R.string.pref_folders_clear_all_confirm_title)) },
        text = { Text(stringResource(R.string.pref_folders_clear_all_confirm_message), style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
          TextButton(
            onClick = {
              updateHidden(emptySet(), R.plurals.selection_folders_unhidden, blacklistedFolders.size)
              showClearAllDialog = false
            },
            shapes = ButtonDefaults.shapes(),
          ) {
            Text(stringResource(R.string.pref_folders_unhide_all))
          }
        },
        dismissButton = {
          TextButton(onClick = { showClearAllDialog = false }, shapes = ButtonDefaults.shapes()) {
            Text(stringResource(R.string.generic_cancel))
          }
        },
        shape = MaterialTheme.shapes.extraLarge
      )
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BlacklistedFolderItem(
  folderPath: String,
  isSelected: Boolean,
  isInSelectionMode: Boolean,
  onRemove: () -> Unit,
  onLongClick: () -> Unit,
  onClick: () -> Unit,
) {
  SelectableListRow(
    isSelected = isSelected,
    inSelectionMode = isInSelectionMode,
    onClick = onClick,
    onLongClick = onLongClick,
    shapes = ListItemDefaults.segmentedShapes(index = 1, count = 3),
    supportingContent = {
      Text(
        text = rememberDisplayPath(folderPath),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    },
    leadingContent = if (isInSelectionMode) {
      {
        Checkbox(
          checked = isSelected,
          onCheckedChange = null,
          colors = if (isSelected) {
            CheckboxDefaults.colors(
              checkedColor = MaterialTheme.colorScheme.onPrimaryContainer,
              checkmarkColor = MaterialTheme.colorScheme.primaryContainer,
            )
          } else {
            CheckboxDefaults.colors()
          },
        )
      }
    } else {
      null
    },
    trailingContent = if (!isInSelectionMode) {
      {
        IconButton(onClick = onRemove, shapes = IconButtonDefaults.shapes()) {
          Icon(
            imageVector = ImageVector.vectorResource(R.drawable.ic_sym_do_not_disturb_on_fill),
            contentDescription = stringResource(R.string.delete),
            tint = MaterialTheme.colorScheme.error,
          )
        }
      }
    } else {
      null
    },
    colors = ListItemDefaults.segmentedColors(
      containerColor = Color.Transparent,
      selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
      selectedContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
      selectedLeadingContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
      selectedSupportingContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    ),
  ) {
    PreferenceTitle { Text(text = folderPath.substringAfterLast('/')) }
  }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AddFolderBottomSheet(
  folders: List<VideoFolder>,
  blacklistedFolders: Set<String>,
  isLoading: Boolean,
  onDismiss: () -> Unit,
  onAddFolders: (Set<String>) -> Unit,
  sheetState: androidx.compose.material3.SheetState,
) {
  var selectionState by remember { mutableStateOf(SelectionState<String>()) }
  // Blocks a second tap while the sheet is animating out, so the add runs once.
  var closing by remember { mutableStateOf(false) }
  val close = rememberSheetCloser(sheetState)
  val closeThen = { action: () -> Unit ->
    if (!closing) {
      closing = true
      close {
        action()
        onDismiss()
      }
    }
  }

  val availableFolders = remember(folders, blacklistedFolders) {
    folders.filter { it.path !in blacklistedFolders }
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    dragHandle = { BottomSheetDefaults.DragHandle() },
    containerColor = sheetContainerColor()
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = MaterialTheme.spacing.large, vertical = MaterialTheme.spacing.smaller)
        .navigationBarsPadding(),
    ) {
      Text(
        text = if (selectionState.isInSelectionMode) {
          stringResource(R.string.selected_items, selectionState.selectedCount, availableFolders.size)
        } else {
          stringResource(R.string.pref_folders_select_folders)
        },
        style = MaterialTheme.typography.headlineSmallEmphasized,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )

      Spacer(modifier = Modifier.height(MaterialTheme.spacing.large))

      if (isLoading) {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .weight(1f, fill = false)
            .height(ComponentSize.sheetListHeight),
          contentAlignment = Alignment.Center,
        ) {
          LoadingIndicator(modifier = Modifier.size(IconSize.hero))
        }
      } else if (availableFolders.isEmpty()) {
        EmptyState(
          icon = ImageVector.vectorResource(R.drawable.ic_sym_folder_fill),
          title = stringResource(R.string.pref_folders_no_folders),
          message = stringResource(R.string.pref_folders_no_folders_message),
          modifier = Modifier
            .fillMaxWidth()
            .weight(1f, fill = false)
            .height(ComponentSize.sheetListHeight),
        )
      } else {
        LazyColumn(
          modifier = Modifier
            .fillMaxWidth()
            .weight(1f, fill = false)
            .height(ComponentSize.sheetListHeightTall),
          verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller)
        ) {
          items(availableFolders, key = { it.path }, contentType = { "folder" }) { folder ->
            Surface(
                shape = MaterialTheme.shapes.large,
                color = if (selectionState.isSelected(folder.path)) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent
            ) {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .toggleable(
                      value = selectionState.isSelected(folder.path),
                      role = Role.Checkbox,
                      onValueChange = { selectionState = selectionState.toggle(folder.path) },
                    )
                    .padding(horizontal = MaterialTheme.spacing.small, vertical = MaterialTheme.spacing.small),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Checkbox(
                    checked = selectionState.isSelected(folder.path),
                    onCheckedChange = null,
                    colors = if (selectionState.isSelected(folder.path)) {
                      CheckboxDefaults.colors(
                        checkedColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        checkmarkColor = MaterialTheme.colorScheme.secondaryContainer,
                      )
                    } else {
                      CheckboxDefaults.colors()
                    },
                  )
                  Column(modifier = Modifier.padding(start = MaterialTheme.spacing.small)) {
                    Text(
                      text = folder.name,
                      style = MaterialTheme.typography.bodyLarge
                    )
                    Text(
                      text = rememberDisplayPath(folder.path),
                      style = MaterialTheme.typography.bodySmall,
                      color = if (selectionState.isSelected(folder.path)) {
                        MaterialTheme.colorScheme.onSecondaryContainer
                      } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                      },
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis
                    )
                  }
                }
            }
          }
        }
      }

      SheetActionRow(
        confirmLabel = stringResource(R.string.add),
        onCancel = { closeThen {} },
        onConfirm = {
          val selected = selectionState.selectedIds
          closeThen { onAddFolders(selected) }
        },
        confirmEnabled = selectionState.isInSelectionMode && !isLoading,
        modifier = Modifier.padding(top = MaterialTheme.spacing.medium),
      )
    }
  }
}

private suspend fun scanAllVideoFolders(context: Application): List<VideoFolder> {
  return app.marlboroadvance.mpvex.repository.MediaFileRepository
    .getAllVideoFoldersFast(
      context = context
    )
}

/**
 * Readable form of a folder path: internal storage and removable volumes are shown by name
 * instead of their `/storage/...` mount path. Other paths are returned unchanged.
 */
@Composable
private fun rememberDisplayPath(path: String): String {
  val context = LocalContext.current
  val internal = stringResource(R.string.card_storage_internal)
  val sdCard = stringResource(R.string.card_storage_sd_card)
  val usbDrive = stringResource(R.string.card_storage_usb_drive)
  return remember(path, internal, sdCard, usbDrive) {
    val internalMatch = Regex("^(?:/storage/emulated/\\d+|/sdcard)(/.*)?\$").find(path)
    if (internalMatch != null) return@remember internal + internalMatch.groupValues[1]

    val volumeMatch = Regex("^/storage/([^/]+)(/.*)?\$").find(path) ?: return@remember path
    val volumeId = volumeMatch.groupValues[1]
    if (volumeId == "emulated" || volumeId == "self") return@remember path
    val volume = context.getSystemService(StorageManager::class.java)
      ?.storageVolumes
      ?.firstOrNull { it.uuid.equals(volumeId, ignoreCase = true) }
      ?: return@remember path
    if (!volume.isRemovable) return@remember path
    val label = if (volume.getDescription(context).contains("usb", ignoreCase = true)) usbDrive else sdCard
    label + volumeMatch.groupValues[2]
  }
}
