package app.marlboroadvance.mpvex.ui.browser.dialogs

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.SdCard
import androidx.compose.material.icons.rounded.Usb
import app.marlboroadvance.mpvex.presentation.components.sheetContainerColor
import app.marlboroadvance.mpvex.ui.theme.IconSize
import app.marlboroadvance.mpvex.ui.theme.ComponentSize
import app.marlboroadvance.mpvex.ui.theme.spacing
import app.marlboroadvance.mpvex.R
import androidx.compose.ui.res.stringResource
import android.content.Context
import android.os.Environment
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.marlboroadvance.mpvex.utils.storage.StorageVolumeUtils
import java.io.File

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FolderPickerDialog(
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
  var showCreateFolderDialog by remember { mutableStateOf(false) }

  val showStorageRoot = selectedPath == null
  val currentDir = remember(selectedPath) { selectedPath?.let { File(it) } }
  
  val folders = remember(selectedPath) {
    if (showStorageRoot) {
      emptyList<File>()
    } else {
      currentDir?.listFiles { file -> file.isDirectory && !file.name.startsWith(".") }
        ?.sortedBy { it.name.lowercase() }
        ?: emptyList()
    }
  }

  val isSameAsSource = remember(selectedPath, currentPath) {
    selectedPath != null && selectedPath == currentPath
  }

  val selectStorageLabel = stringResource(R.string.select_storage_location)
  val displayName = remember(selectedPath, storageVolumes, selectStorageLabel) {
    val volume = storageVolumes.find { StorageVolumeUtils.getVolumePath(it) == selectedPath }
    if (volume != null) {
      volume.getDescription(context)
    } else {
      selectedPath?.let { File(it).name } ?: selectStorageLabel
    }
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
    @Suppress("DEPRECATION")
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = MaterialTheme.spacing.large)
        .padding(bottom = MaterialTheme.spacing.larger),
      verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.large),
    ) {
      // Header
      Column(modifier = Modifier.fillMaxWidth()) {
        Text(
          text = stringResource(R.string.folder_picker_title_format, titlePrefix),
          style = MaterialTheme.typography.titleMediumEmphasized,
          color = MaterialTheme.colorScheme.primary,
        )
        Text(
          text = displayName,
          style = MaterialTheme.typography.titleLarge,
          maxLines = 1,
          modifier = Modifier.basicMarquee()
        )
      }

      // Modern Navigation Icon Bar
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
      ) {
        if (selectedPath != null) {
          FilledTonalIconButton(
            onClick = { selectedPath = currentDir?.parent },
            modifier = Modifier.size(ComponentSize.containerLarge),
            colors = IconButtonDefaults.filledTonalIconButtonColors(
              containerColor = MaterialTheme.colorScheme.secondaryContainer,
            ),
            shapes = IconButtonDefaults.shapes(),
          ) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back))
          }
        }

        FilledTonalIconButton(
          onClick = { selectedPath = Environment.getExternalStorageDirectory().absolutePath },
          modifier = Modifier.size(ComponentSize.containerLarge),
          colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
          ),
          shapes = IconButtonDefaults.shapes(),
        ) {
          Icon(Icons.Rounded.Home, stringResource(R.string.home))
        }

        FilledTonalIconButton(
          onClick = { showCreateFolderDialog = true },
          enabled = selectedPath != null,
          modifier = Modifier.size(ComponentSize.containerLarge),
          colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
          ),
          shapes = IconButtonDefaults.shapes(),
        ) {
          Icon(Icons.Rounded.CreateNewFolder, stringResource(R.string.new_folder))
        }
      }

      // Folder/Volume list
      LazyColumn(
        modifier = Modifier
          .fillMaxWidth()
          .weight(1f, fill = false)
          .height(ComponentSize.sheetListHeight),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall),
      ) {
        if (showStorageRoot) {
          items(storageVolumes, key = { StorageVolumeUtils.getVolumePath(it) ?: it.hashCode() }) { volume ->
            val volumePath = StorageVolumeUtils.getVolumePath(volume)
            if (volumePath != null) {
              StorageVolumeItem(
                context = context,
                volume = volume,
                volumePath = volumePath,
                onClick = { selectedPath = volumePath },
              )
            }
          }
        } else {
          items(folders, key = { it.absolutePath }) { folder ->
            PickerEntryItem(
              name = folder.name,
              onClick = { selectedPath = folder.absolutePath },
            )
          }
          if (folders.isEmpty()) {
            item {
              Text(
                text = stringResource(R.string.no_subfolders),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(MaterialTheme.spacing.medium),
              )
            }
          }
        }
      }

      Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller)) {
        if (isSameAsSource) {
          Text(
            text = stringResource(R.string.cannot_select_same_folder),
            style = MaterialTheme.typography.bodyMediumEmphasized,
            color = MaterialTheme.colorScheme.error,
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
}

/** Storage volume row shared by the folder and file pickers. */
@Composable
internal fun StorageVolumeItem(
  context: Context,
  volume: android.os.storage.StorageVolume,
  volumePath: String,
  onClick: () -> Unit,
) {
  val description = volume.getDescription(context)
  val isPrimary = volume.isPrimary
  val isRemovable = volume.isRemovable

  val icon = when {
    isPrimary -> Icons.Rounded.Home
    isRemovable && volumePath.contains("usb", ignoreCase = true) -> Icons.Rounded.Usb
    isRemovable -> Icons.Rounded.SdCard
    else -> Icons.Rounded.Folder
  }

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clickable(onClick = onClick)
      .heightIn(min = ComponentSize.containerLarge)
      .padding(vertical = MaterialTheme.spacing.small),
    horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = MaterialTheme.colorScheme.primary,
      modifier = Modifier.size(IconSize.extraLarge),
    )
    Column {
      Text(
        text = description,
        style = MaterialTheme.typography.bodyLargeEmphasized,
      )
      Text(
        text = volumePath,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

/** Folder or file row shared by the folder and file pickers; at least 48dp tall. */
@Composable
internal fun PickerEntryItem(
  name: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  icon: ImageVector = Icons.Rounded.Folder,
  iconTint: Color = MaterialTheme.colorScheme.primary,
  fontWeight: FontWeight = FontWeight.Medium,
  maxLines: Int = Int.MAX_VALUE,
  nameModifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier
      .fillMaxWidth()
      .clickable(onClick = onClick)
      .heightIn(min = ComponentSize.containerLarge)
      .padding(vertical = MaterialTheme.spacing.smaller),
    horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = iconTint,
      modifier = Modifier.size(IconSize.large),
    )
    Text(
      text = name,
      style = MaterialTheme.typography.bodyLarge,
      fontWeight = fontWeight,
      maxLines = maxLines,
      overflow = TextOverflow.Ellipsis,
      modifier = nameModifier,
    )
  }
}

@Composable
private fun CreateFolderDialog(
  parentPath: String,
  onDismiss: () -> Unit,
  onFolderCreated: (String) -> Unit,
) {
  var folderName by remember { mutableStateOf("") }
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
