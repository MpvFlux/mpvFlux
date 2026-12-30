package app.marlboroadvance.mpvex.ui.browser.dialogs

import android.content.Context
import android.os.Environment
import android.os.storage.StorageVolume
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.presentation.components.SheetBackButton
import app.marlboroadvance.mpvex.presentation.components.SheetBadge
import app.marlboroadvance.mpvex.presentation.components.SheetChip
import app.marlboroadvance.mpvex.presentation.components.SheetMessage
import app.marlboroadvance.mpvex.presentation.components.SheetRow
import app.marlboroadvance.mpvex.presentation.components.SheetRowAction
import app.marlboroadvance.mpvex.presentation.components.SheetRowChevron
import app.marlboroadvance.mpvex.presentation.components.SheetSmallButton
import app.marlboroadvance.mpvex.presentation.components.SheetTitleBar
import app.marlboroadvance.mpvex.presentation.components.sheetContainerColor
import app.marlboroadvance.mpvex.presentation.components.sheetRowSpacing
import app.marlboroadvance.mpvex.ui.browser.states.DelayedLoadingIndicator
import app.marlboroadvance.mpvex.ui.theme.ComponentSize
import app.marlboroadvance.mpvex.ui.theme.spacing
import app.marlboroadvance.mpvex.utils.storage.StorageVolumeUtils
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FolderPickerSheet(
  modifier: Modifier = Modifier,
  isOpen: Boolean,
  currentPath: String = Environment.getExternalStorageDirectory().absolutePath,
  titlePrefix: String = stringResource(R.string.move_to),
  confirmLabel: String = stringResource(R.string.move_here),
  onDismiss: () -> Unit,
  onFolderSelected: (String) -> Unit,
) {
  if (!isOpen) return

  val context = LocalContext.current
  val sheetState = rememberBottomSheetState(
    initialValue = SheetValue.Hidden,
    enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
  )
  val close = rememberSheetCloser(sheetState)
  
  // Get all available storage volumes
  val storageVolumes = remember(isOpen) {
    StorageVolumeUtils.getAllStorageVolumes(context)
  }
  
  var selectedPath by remember(isOpen, storageVolumes) {
    val initialPath = if (storageVolumes.size == 1) {
      StorageVolumeUtils.getVolumePath(storageVolumes.first())
    } else {
      null 
    }
    mutableStateOf(initialPath)
  }
  var showCreateFolderDialog by rememberSaveable { mutableStateOf(false) }

  val showStorageRoot = selectedPath == null
  val currentDir = remember(selectedPath) { selectedPath?.let { File(it) } }
  
  // Listed off the main thread; null until ready. key() starts fresh for each folder, so the
  // previous folder's entries never show under the new name.
  val folders by key(selectedPath) {
    produceState<List<File>?>(initialValue = null) {
      value = withContext(Dispatchers.IO) {
        currentDir?.listFiles { file -> file.isDirectory && !file.name.startsWith(".") }
          ?.sortedBy { it.name.lowercase() }
          ?: emptyList()
      }
    }
  }

  val isSameAsSource = remember(selectedPath, currentPath) {
    selectedPath != null && selectedPath == currentPath
  }

  if (showCreateFolderDialog && selectedPath != null) {
    CreateFolderDialog(
      parentPath = selectedPath!!,
      onDismiss = { showCreateFolderDialog = false },
      onFolderCreated = { newFolderPath ->
        selectedPath = newFolderPath
        showCreateFolderDialog = false
      },
    )
  }

  ModalBottomSheet(
    containerColor = sheetContainerColor(),
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    dragHandle = { BottomSheetDefaults.DragHandle() },
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = MaterialTheme.spacing.medium)
        .padding(bottom = MaterialTheme.spacing.larger),
    ) {
      PickerHeader(
        title = titlePrefix,
        selectedPath = selectedPath,
        volumes = storageVolumes,
        onNavigate = { selectedPath = it },
        action = {
          SheetSmallButton(
            text = stringResource(R.string.new_folder),
            icon = R.drawable.ic_sym_create_new_folder_fill,
            enabled = selectedPath != null,
            onClick = { showCreateFolderDialog = true },
          )
        },
      )

      // Folder/Volume list
      val loadedFolders = folders
      LazyColumn(
        modifier = Modifier
          .fillMaxWidth()
          .weight(1f, fill = false)
          .height(ComponentSize.sheetListHeight)
          .clip(MaterialTheme.shapes.large),
        verticalArrangement = sheetRowSpacing,
      ) {
        if (showStorageRoot) {
          itemsIndexed(storageVolumes, key = { _, it -> StorageVolumeUtils.getVolumePath(it) ?: it.hashCode() }, contentType = { _, _ -> "volume" }) { index, volume ->
            val volumePath = StorageVolumeUtils.getVolumePath(volume)
            if (volumePath != null) {
              StorageVolumeItem(
                context = context,
                volume = volume,
                volumePath = volumePath,
                onClick = { selectedPath = volumePath },
                index = index,
                count = storageVolumes.size,
              )
            }
          }
        } else if (loadedFolders == null) {
          item(key = "loading", contentType = "loading") { DelayedLoadingIndicator(Modifier.fillParentMaxSize()) }
        } else {
          itemsIndexed(loadedFolders, key = { _, it -> it.absolutePath }, contentType = { _, _ -> "folder" }) { index, folder ->
            PickerFolderItem(
              name = folder.name,
              onClick = { selectedPath = folder.absolutePath },
              index = index,
              count = loadedFolders.size,
            )
          }
          if (loadedFolders.isEmpty()) {
            item(contentType = "message") {
              SheetMessage(stringResource(R.string.no_subfolders))
            }
          }
        }
      }

      if (isSameAsSource) {
        Text(
          text = stringResource(R.string.cannot_select_same_folder),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.error,
          modifier = Modifier.padding(top = MaterialTheme.spacing.small),
        )
      }
      SheetActionRow(
        confirmLabel = confirmLabel,
        confirmEnabled = selectedPath != null && !isSameAsSource,
        onCancel = { close(onDismiss) },
        onConfirm = { selectedPath?.let { path -> close { onFolderSelected(path) } } },
      )
    }
  }
}

/**
 * Header shared by the folder and file pickers: back, title and an action, then the path as
 * chips. A chip opens that folder; the first one always leads to the internal storage.
 */
@Composable
internal fun PickerHeader(
  title: String,
  selectedPath: String?,
  volumes: List<StorageVolume>,
  onNavigate: (String?) -> Unit,
  action: @Composable RowScope.() -> Unit,
) {
  val context = LocalContext.current
  val volumePaths = remember(volumes) { volumes.mapNotNull { StorageVolumeUtils.getVolumePath(it) } }
  val isVolumeRoot = selectedPath in volumePaths
  // Above a storage volume comes the list of volumes, if there is more than one.
  val canGoBack = selectedPath != null && !(isVolumeRoot && volumes.size == 1)

  SheetTitleBar(
    title = title,
    subtitle = if (selectedPath == null) stringResource(R.string.select_storage_location) else null,
    leading = if (canGoBack) {
      { SheetBackButton(onClick = { onNavigate(if (isVolumeRoot) null else File(selectedPath).parent) }) }
    } else {
      null
    },
    trailing = action,
  )

  val homePath = remember { Environment.getExternalStorageDirectory().absolutePath }
  val crumbs = remember(selectedPath, volumes) {
    val root = volumePaths.firstOrNull { selectedPath == it || selectedPath?.startsWith("$it/") == true }
    val folders = generateSequence(selectedPath?.let(::File)) { it.parentFile }
      .map { it.absolutePath }
      .takeWhile { it != root && it != "/" }
      .toList()
      .asReversed()
      .map { it to File(it).name }
    val volume = volumes
      .firstOrNull { root != null && root != homePath && StorageVolumeUtils.getVolumePath(it) == root }
      ?.let { root!! to it.getDescription(context) }
    listOfNotNull(volume) + folders
  }
  val listState = rememberLazyListState()
  LaunchedEffect(crumbs) { listState.scrollToItem(crumbs.size) }
  LazyRow(
    state = listState,
    horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
    modifier = Modifier.padding(bottom = MaterialTheme.spacing.small),
  ) {
    item(key = homePath, contentType = "crumb") {
      SheetChip(
        label = stringResource(R.string.card_storage_internal),
        selected = selectedPath == homePath,
        icon = R.drawable.ic_sym_home_fill,
        onClick = { onNavigate(homePath) },
      )
    }
    items(crumbs, key = { it.first }, contentType = { "crumb" }) { (path, name) ->
      SheetChip(
        label = name,
        selected = path == selectedPath,
        icon = R.drawable.ic_sym_folder_fill,
        onClick = { onNavigate(path) },
      )
    }
  }
}

/** Storage volume row shared by the folder and file pickers. */
@Composable
internal fun StorageVolumeItem(
  context: Context,
  volume: StorageVolume,
  volumePath: String,
  onClick: () -> Unit,
  index: Int,
  count: Int,
) {
  val description = volume.getDescription(context)
  val isPrimary = volume.isPrimary
  val isRemovable = volume.isRemovable

  val icon = when {
    isPrimary -> R.drawable.ic_sym_home_fill
    isRemovable && volumePath.contains("usb", ignoreCase = true) -> R.drawable.ic_sym_usb_fill
    isRemovable -> R.drawable.ic_sym_sd_card_fill
    else -> R.drawable.ic_sym_folder_fill
  }

  SheetRow(
    title = description,
    supporting = volumePath,
    index = index,
    count = count,
    leading = { SheetBadge(icon) },
    trailing = { SheetRowChevron() },
    action = SheetRowAction.Click(onClick = onClick),
  )
}

/** Folder row shared by the folder and file pickers. */
@Composable
internal fun PickerFolderItem(
  name: String,
  onClick: () -> Unit,
  index: Int,
  count: Int,
  modifier: Modifier = Modifier,
  nameModifier: Modifier = Modifier,
  maxLines: Int = 2,
) {
  SheetRow(
    title = name,
    titleModifier = nameModifier,
    titleMaxLines = maxLines,
    index = index,
    count = count,
    modifier = modifier,
    leading = { SheetBadge(R.drawable.ic_sym_folder_fill) },
    trailing = { SheetRowChevron() },
    action = SheetRowAction.Click(onClick = onClick),
  )
}

@Composable
private fun CreateFolderDialog(
  parentPath: String,
  onDismiss: () -> Unit,
  onFolderCreated: (String) -> Unit,
) {
  var folderName by rememberSaveable { mutableStateOf("") }
  var error by remember { mutableStateOf<String?>(null) }
  val folderExistsError = stringResource(R.string.folder_error_exists)
  val folderCreateError = stringResource(R.string.folder_error_create_failed)

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.dialog_create_folder_title)) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)) {
        OutlinedTextField(
          value = folderName,
          onValueChange = {
            folderName = it
            error = null
          },
          label = { Text(stringResource(R.string.dialog_folder_name)) },
          singleLine = true,
          isError = error != null,
          modifier = Modifier.fillMaxWidth(),
          shape = MaterialTheme.shapes.medium,
        )
        if (error != null) {
          Text(
            text = error!!,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
          )
        }
      }
    },
    confirmButton = {
      TextButton(
        onClick = {
          if (folderName.isBlank()) return@TextButton
          val newFolder = File(parentPath, folderName)
          if (newFolder.exists()) {
            error = folderExistsError
            return@TextButton
          }
          if (newFolder.mkdirs()) onFolderCreated(newFolder.absolutePath)
          else error = folderCreateError
        },
        shapes = ButtonDefaults.shapes(),
      ) {
        Text(stringResource(R.string.create))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) { Text(stringResource(R.string.cancel)) }
    },
    shape = MaterialTheme.shapes.extraLarge,
  )
}
