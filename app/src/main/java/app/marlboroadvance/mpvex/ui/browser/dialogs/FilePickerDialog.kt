package app.marlboroadvance.mpvex.ui.browser.dialogs

import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.shape.CircleShape
import app.marlboroadvance.mpvex.ui.theme.IconSize
import app.marlboroadvance.mpvex.ui.theme.ComponentSize
import app.marlboroadvance.mpvex.ui.theme.spacing
import android.content.res.Configuration
import android.os.Environment
import androidx.compose.foundation.MarqueeAnimationMode
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.ui.browser.states.DelayedLoadingIndicator
import app.marlboroadvance.mpvex.utils.storage.StorageVolumeUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import androidx.compose.material3.ListItemDefaults
import androidx.compose.foundation.lazy.itemsIndexed

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FilePickerDialog(
  modifier: Modifier = Modifier,
  isOpen: Boolean,
  currentPath: String = Environment.getExternalStorageDirectory().absolutePath,
  onDismiss: () -> Unit,
  onFileSelected: (String) -> Unit,
  onPathChanged: ((String?) -> Unit)? = null,
  onSystemPickerRequest: () -> Unit,
  matchToName: String? = null,
  allowedExtensions: List<String> = listOf(
    // Common & modern
    "srt", "vtt", "ass", "ssa",

    // DVD / Blu-ray
    "sub", "idx", "sup",

    // Streaming / XML / Professional
    "xml", "ttml", "dfxp", "itt", "ebu", "imsc", "usf",

    // Online platforms
    "sbv", "srv1", "srv2", "srv3", "json",

    // Legacy & niche
    "sami", "smi", "mpl", "pjs", "stl", "rt", "psb", "cap",

    // Broadcast captions
    "scc", "vttx",

    // Karaoke / lyrics
    "lrc", "krc",

    // Fallback / raw text
    "txt"
  )

) {
  if (!isOpen) return

  val context = LocalContext.current
  
  // Get all available storage volumes
  val storageVolumes = remember(isOpen) {
    StorageVolumeUtils.getAllStorageVolumes(context)
  }
  
  // If there's only one storage volume, start there directly
  // Otherwise, start at storage root view to show all volumes
  // Respect currentPath if it's valid and exists
  var selectedPath by remember(isOpen, currentPath, storageVolumes) {
    val initialPath = if (currentPath.isNotEmpty() && File(currentPath).exists()) {
      currentPath
    } else if (storageVolumes.size == 1) {
      StorageVolumeUtils.getVolumePath(storageVolumes.first())
    } else {
      null // Show storage root with all volumes
    }
    mutableStateOf(initialPath)
  }

  // Notify parent when path changes for state persistence
  SideEffect(selectedPath) {
    onPathChanged?.invoke(selectedPath)
  }

  // Determine what to show based on selectedPath
  val showStorageRoot = selectedPath == null
  
  val currentDir = remember(selectedPath) { 
    selectedPath?.let { File(it) }
  }
  
  // Folders and allowed files, listed off the main thread; null until ready. key() starts fresh
  // for each folder, so the previous folder's entries never show under the new name.
  val entries by key(selectedPath, matchToName) {
    produceState<Pair<List<File>, List<File>>?>(initialValue = null) {
      value = withContext(Dispatchers.IO) {
        val allFiles = currentDir?.listFiles { file -> !file.name.startsWith(".") } ?: emptyArray()
      
        // Use NaturalOrderComparator for better sorting (e.g., Ep 2 < Ep 10)
        val dirs = allFiles.filter { it.isDirectory }.sortedWith { f1, f2 -> 
            app.marlboroadvance.mpvex.utils.sort.SortUtils.NaturalOrderComparator.DEFAULT.compare(f1.name, f2.name)
        }
      
        val filteredFiles = allFiles.filter { file -> 
            !file.isDirectory && allowedExtensions.any { ext -> file.name.endsWith(ext, ignoreCase = true) } 
        }

        // Final sorted files: matches first (alphabetical), then others (alphabetical)
        val finalSortedFiles = filteredFiles.sortedWith { f1, f2 ->
            val m1 = matchToName != null && f1.name.contains(matchToName, ignoreCase = true)
            val m2 = matchToName != null && f2.name.contains(matchToName, ignoreCase = true)
          
            if (m1 && !m2) {
                -1
            } else if (!m1 && m2) {
                1
            } else {
                app.marlboroadvance.mpvex.utils.sort.SortUtils.NaturalOrderComparator.DEFAULT.compare(f1.name, f2.name)
            }
        }
      
        Pair(dirs, finalSortedFiles)
      }
    }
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

  val configuration = LocalConfiguration.current
  val isPortrait = configuration.orientation == Configuration.ORIENTATION_PORTRAIT

  androidx.compose.ui.window.Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
      Surface(
          modifier = modifier.fillMaxWidth(if (isPortrait) 0.9f else 0.50f),
          shape = MaterialTheme.shapes.extraLarge,
          color = MaterialTheme.colorScheme.surfaceContainerHigh,
      ) {
          Column(
              modifier = Modifier.padding(MaterialTheme.spacing.large),
              verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium)
          ) {
              // Title Section - orientation-aware layout
              if (isPortrait) {
                // Portrait: title/path stacked on top, nav buttons centered below
                Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller)) {
                  Column(modifier = Modifier.fillMaxWidth()) {
                      Text(
                        text = stringResource(R.string.select_subtitle),
                        style = MaterialTheme.typography.titleLarge,
                      )
                      Text(
                        text = displayName,
                        style = MaterialTheme.typography.bodyMediumEmphasized,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                          .padding(top = MaterialTheme.spacing.extraSmall)
                          .basicMarquee(),
                      )
                  }
                  Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small, Alignment.CenterHorizontally),
                  ) {
                    NavigationButtons(
                      selectedPath = selectedPath,
                      onBack = { selectedPath = currentDir?.parent },
                      onHome = { selectedPath = Environment.getExternalStorageDirectory().absolutePath },
                      onSystemPicker = onSystemPickerRequest,
                      buttonSize = ComponentSize.containerLarge,
                      iconSize = IconSize.large,
                    )
                  }
                }
              } else {
                // Landscape: title/path left, nav buttons right (same row)
                Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller)) {
                  Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalAlignment = Alignment.CenterVertically
                  ) {
                      Column(modifier = Modifier.weight(1f)) {
                          Text(
                            text = stringResource(R.string.select_subtitle),
                            style = MaterialTheme.typography.titleLarge,
                          )
                          Text(
                            text = displayName,
                            style = MaterialTheme.typography.bodyMediumEmphasized,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                              .padding(top = MaterialTheme.spacing.extraSmall)
                              .basicMarquee(),
                          )
                      }
                      Row(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller)) {
                        NavigationButtons(
                          selectedPath = selectedPath,
                          onBack = { selectedPath = currentDir?.parent },
                          onHome = { selectedPath = Environment.getExternalStorageDirectory().absolutePath },
                          onSystemPicker = onSystemPickerRequest,
                          buttonSize = ComponentSize.container,
                          iconSize = IconSize.medium,
                        )
                      }
                  }
                }
              }

              // Content Section
              Column(
                // Takes only the space left over, so Cancel stays on screen in landscape.
                modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium),
              ) {
                // Folder/Volume/File list
                val loadedEntries = entries
                LazyColumn(
                  modifier =
                    Modifier
                      .fillMaxWidth()
                      .height(ComponentSize.sheetListHeightTall),
                  verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
                ) {
                  if (showStorageRoot) {
                    // Show storage volumes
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
                    if (storageVolumes.isEmpty()) {
                      item {
                         Text(stringResource(R.string.no_storage_devices_found), modifier = Modifier.padding(MaterialTheme.spacing.medium))
                      }
                    }
                  } else if (loadedEntries == null) {
                    item(key = "loading", contentType = "loading") { DelayedLoadingIndicator(Modifier.fillParentMaxSize()) }
                  } else {
                    val (folders, files) = loadedEntries
                    // Show folders
                    // Folders and files form one connected group.
                    val entryCount = folders.size + files.size
                    itemsIndexed(folders, key = { _, it -> it.absolutePath }, contentType = { _, _ -> "entry" }) { index, folder ->
                      PickerEntryItem(
                        name = folder.name,
                        index = index,
                        count = entryCount,
                        onClick = { selectedPath = folder.absolutePath },
                        maxLines = 1,
                        nameModifier = Modifier.pickerMarquee(),
                      )
                    }
                    // Show files
                    itemsIndexed(files, key = { _, it -> it.absolutePath }, contentType = { _, _ -> "entry" }) { index, file ->
                        PickerEntryItem(
                            name = file.name,
                            index = folders.size + index,
                            count = entryCount,
                            onClick = { onFileSelected(file.absolutePath) },
                            icon = ImageVector.vectorResource(R.drawable.ic_sym_draft_fill),
                            iconTint = MaterialTheme.colorScheme.secondary,
                            style = MaterialTheme.typography.bodyLarge,
                            maxLines = 1,
                            nameModifier = Modifier.pickerMarquee(),
                        )
                    }
                    if (folders.isEmpty() && files.isEmpty()) {
                      item {
                         Text(stringResource(R.string.no_folders_or_supported_files), modifier = Modifier.padding(MaterialTheme.spacing.medium))
                      }
                    }
                  }
                }
              }

              // Footer Section (Analyze padding here)
              Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.End
              ) {
                  TextButton(
                    onClick = onDismiss,
                    shapes = ButtonDefaults.shapes(),
                    // Reduced padding for the button itself if needed, or rely on Row padding
                  ) {
                    Text(stringResource(R.string.generic_cancel))
                  }
              }
          }
      }
  }
}

/** Scrolls long names in the picker rows. */
private fun Modifier.pickerMarquee(): Modifier =
  basicMarquee(animationMode = MarqueeAnimationMode.Immediately, repeatDelayMillis = 2000)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun NavigationButtons(
  selectedPath: String?,
  onBack: () -> Unit,
  onHome: () -> Unit,
  onSystemPicker: () -> Unit,
  buttonSize: Dp,
  iconSize: Dp,
) {
  if (selectedPath != null) {
    FilledTonalIconButton(
      onClick = onBack,
      modifier = Modifier.size(buttonSize),
      colors = IconButtonDefaults.filledTonalIconButtonColors(
        containerColor = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
      ),
      shapes = IconButtonDefaults.shapes(),
    ) {
      Icon(ImageVector.vectorResource(R.drawable.ic_sym_arrow_back), stringResource(R.string.back), modifier = Modifier.size(iconSize))
    }
  }

  FilledTonalIconButton(
    onClick = onHome,
    modifier = Modifier.size(buttonSize),
    colors = IconButtonDefaults.filledTonalIconButtonColors(
      containerColor = MaterialTheme.colorScheme.secondaryContainer,
      contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    ),
    shapes = IconButtonDefaults.shapes(),
  ) {
    Icon(ImageVector.vectorResource(R.drawable.ic_sym_home_fill), stringResource(R.string.home), modifier = Modifier.size(iconSize))
  }

  FilledTonalIconButton(
    onClick = onSystemPicker,
    modifier = Modifier.size(buttonSize),
    colors = IconButtonDefaults.filledTonalIconButtonColors(
      containerColor = MaterialTheme.colorScheme.tertiaryContainer,
      contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
    ),
    shapes = IconButtonDefaults.shapes(),
  ) {
    Icon(ImageVector.vectorResource(R.drawable.ic_sym_drive_folder_upload_fill), stringResource(R.string.system_picker), modifier = Modifier.size(iconSize))
  }
}

