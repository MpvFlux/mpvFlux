package app.marlboroadvance.mpvex.ui.browser.dialogs

import android.os.Environment
import androidx.compose.foundation.MarqueeAnimationMode
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.presentation.components.SheetBadge
import app.marlboroadvance.mpvex.presentation.components.SheetMessage
import app.marlboroadvance.mpvex.presentation.components.SheetRow
import app.marlboroadvance.mpvex.presentation.components.SheetRowAction
import app.marlboroadvance.mpvex.presentation.components.SheetSecondaryButton
import app.marlboroadvance.mpvex.presentation.components.SheetSmallButton
import app.marlboroadvance.mpvex.presentation.components.sheetContainerColor
import app.marlboroadvance.mpvex.presentation.components.sheetRowSpacing
import app.marlboroadvance.mpvex.ui.browser.states.DelayedLoadingIndicator
import app.marlboroadvance.mpvex.ui.theme.ComponentSize
import app.marlboroadvance.mpvex.ui.theme.spacing
import app.marlboroadvance.mpvex.utils.storage.StorageVolumeUtils
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Subtitle file picker, shown as a bottom sheet like [FolderPickerSheet]. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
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

  val sheetState = rememberBottomSheetState(
    initialValue = SheetValue.Hidden,
    enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
  )
  val close = rememberSheetCloser(sheetState)

  ModalBottomSheet(
    containerColor = sheetContainerColor(),
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    dragHandle = { BottomSheetDefaults.DragHandle() },
  ) {
    Column(
      modifier = modifier
        .fillMaxWidth()
        .padding(horizontal = MaterialTheme.spacing.medium)
        .padding(bottom = MaterialTheme.spacing.larger),
    ) {
      PickerHeader(
        title = stringResource(R.string.select_subtitle),
        selectedPath = selectedPath,
        volumes = storageVolumes,
        onNavigate = { selectedPath = it },
        action = {
          SheetSmallButton(
            text = stringResource(R.string.system_picker),
            icon = R.drawable.ic_sym_drive_folder_upload_fill,
            onClick = { close(onSystemPickerRequest) },
          )
        },
      )

      // Folder/Volume/File list
      val loadedEntries = entries
      LazyColumn(
        modifier =
          Modifier
            .fillMaxWidth()
            // Takes only the space left over, so Cancel stays on screen in landscape.
            .weight(1f, fill = false)
            .height(ComponentSize.sheetListHeightTall)
            .clip(MaterialTheme.shapes.large),
        verticalArrangement = sheetRowSpacing,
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
            item(contentType = "message") {
               SheetMessage(stringResource(R.string.no_storage_devices_found))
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
            PickerFolderItem(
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
            SheetRow(
              title = file.name,
              titleStyle = MaterialTheme.typography.bodyLarge,
              titleMaxLines = 1,
              titleModifier = Modifier.pickerMarquee(),
              index = folders.size + index,
              count = entryCount,
              leading = {
                SheetBadge(
                  icon = R.drawable.ic_sym_subtitles_fill,
                  containerColor = MaterialTheme.colorScheme.primaryContainer,
                  contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                )
              },
              action = SheetRowAction.Click { close { onFileSelected(file.absolutePath) } },
            )
          }
          if (folders.isEmpty() && files.isEmpty()) {
            item(contentType = "message") {
               SheetMessage(stringResource(R.string.no_folders_or_supported_files))
            }
          }
        }
      }

      SheetSecondaryButton(
        text = stringResource(R.string.generic_cancel),
        onClick = { close(onDismiss) },
        modifier = Modifier
          .fillMaxWidth()
          .padding(top = MaterialTheme.spacing.medium),
      )
    }
  }
}

/** Scrolls long names in the picker rows. */
private fun Modifier.pickerMarquee(): Modifier =
  basicMarquee(animationMode = MarqueeAnimationMode.Immediately, repeatDelayMillis = 2000)
