package app.marlboroadvance.mpvex.ui.browser.selection

import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.graphics.vector.ImageVector
import android.content.Context
import androidx.annotation.DrawableRes
import androidx.annotation.PluralsRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.domain.media.model.Video
import app.marlboroadvance.mpvex.ui.browser.components.ActionFeedbackState
import app.marlboroadvance.mpvex.utils.media.MediaUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Manager for handling item selection and operations in browser screens
 */
@Stable
class SelectionManager<T, ID>(
  private val items: () -> List<T>,
  private val getId: (T) -> ID,
  private val context: Context,
  private val scope: CoroutineScope,
  private val onDeleteItems: suspend (List<T>, Boolean) -> Pair<Int, Int>,
  private val onRenameItem: (suspend (T, String) -> Result<Unit>)?,
  private val onOperationComplete: () -> Unit,
  private val feedback: ActionFeedbackState,
  @PluralsRes private val deletedMessage: Int = R.plurals.delete_result_items,
) {
  var state by mutableStateOf(SelectionState<ID>())
    private set

  val isInSelectionMode: Boolean
    get() = state.isInSelectionMode

  val selectedCount: Int
    get() = state.selectedCount

  val isSingleSelection: Boolean
    get() = state.isSingleSelection

  /** Snackbar icons are loaded through the context: this class is not composable. */
  private fun icon(@DrawableRes id: Int) = ImageVector.vectorResource(context.theme, context.resources, id)

  /**
   * Toggle selection of an item
   */
  fun toggle(item: T) {
    state = state.toggle(getId(item))
  }

  /**
   * Clear all selections
   */
  fun clear() {
    state = state.clear()
  }

  /**
   * Drop selected ids whose items are no longer in the list (deleted/moved/renamed away).
   */
  fun retainAvailable() {
    val selected = state.selectedIds
    if (selected.isEmpty()) return
    val live = items().mapTo(HashSet(), getId)
    if (live.containsAll(selected)) return
    state = state.copy(selectedIds = selected.filterTo(HashSet()) { it in live })
  }

  // Guards against a second delete/rename starting while one is in flight (double tap).
  private var busy = false

  /**
   * Select all items
   */
  fun selectAll() {
    state = state.selectAll(items().map(getId))
  }

  /**
   * Check if an item is selected
   */
  fun isSelected(item: T): Boolean = state.isSelected(getId(item))

  /**
   * Get currently selected items
   */
  fun getSelectedItems(): List<T> = state.getSelected(items(), getId)

  /**
   * Delete selected items directly (using MANAGE_EXTERNAL_STORAGE permission)
   */
  fun deleteSelected(deleteFiles: Boolean = false) {
    val selected = getSelectedItems()
    if (selected.isEmpty() || busy) return
    busy = true

    scope.launch {
      runCatching {
        val (deleted, failed) = onDeleteItems(selected, deleteFiles)
        // One message per batch, e.g. "12 videos deleted" or "10 videos deleted · 2 failed".
        // Deleting is not reversible, so there is no Undo.
        val message =
          when {
            deleted > 0 && failed > 0 ->
              context.getString(
                R.string.delete_result_with_failures,
                context.resources.getQuantityString(deletedMessage, deleted, deleted),
                failed,
              )
            deleted > 0 -> context.resources.getQuantityString(deletedMessage, deleted, deleted)
            failed > 0 -> context.getString(R.string.delete_result_failed)
            else -> null
          }
        message?.let { feedback.show(it, if (deleted > 0) icon(R.drawable.ic_sym_delete_fill) else icon(R.drawable.ic_sym_error_fill), isError = deleted == 0) }
      }.onFailure {
        feedback.show(context.getString(R.string.delete_result_failed), icon(R.drawable.ic_sym_error_fill), isError = true)
      }
      clear()
      busy = false
      onOperationComplete()
    }
  }

  /**
   * Rename the selected item (only works with single selection)
   */
  fun renameSelected(newName: String) {
    if (!isSingleSelection || onRenameItem == null) return

    if (busy) return
    val item = getSelectedItems().firstOrNull() ?: return
    busy = true

    scope.launch {
      runCatching {
        val result = onRenameItem(item, newName)
        result.onSuccess {
          feedback.show(context.getString(R.string.rename_success), icon(R.drawable.ic_sym_drive_file_rename_outline_fill))
        }.onFailure {
          feedback.show(context.getString(R.string.rename_failed), icon(R.drawable.ic_sym_error_fill), isError = true)
        }
      }.onFailure {
        feedback.show(context.getString(R.string.rename_failed), icon(R.drawable.ic_sym_error_fill), isError = true)
      }
      clear()
      busy = false
      onOperationComplete()
    }
  }

  /**
   * Share selected items (only for videos)
   */
  fun shareSelected() {
    val selected = getSelectedItems()
    if (selected.isEmpty() || selected.first() !is Video) return

    @Suppress("UNCHECKED_CAST")
    val videos = selected as List<Video>
    MediaUtils.shareVideos(context, videos)
  }

  /**
   * Play selected items as a playlist (only for videos)
   */
  fun playSelected() {
    val selected = getSelectedItems()
    if (selected.isEmpty() || selected.first() !is Video) return

    @Suppress("UNCHECKED_CAST")
    val videos = selected as List<Video>

    playVideosAsQueue(context, videos)

    // Clear selection after starting playback
    clear()
  }
}

/**
 * Composable function to remember a SelectionManager
 *
 * @param items List of items to manage selection for
 * @param getId Function to extract ID from an item
 * @param onDeleteItems Callback to delete items (includes boolean to delete original files)
 * @param onRenameItem Optional callback to rename an item
 * @param onOperationComplete Callback when an operation completes (to refresh list)
 * @param feedback Shared feedback state used for delete/rename results
 * @param deletedMessage Plural for the "N deleted" message, e.g. [R.plurals.delete_result_videos]
 */
@Composable
fun <T, ID> rememberSelectionManager(
  items: List<T>,
  getId: (T) -> ID,
  onDeleteItems: suspend (List<T>, Boolean) -> Pair<Int, Int>,
  onRenameItem: (suspend (T, String) -> Result<Unit>)? = null,
  onOperationComplete: () -> Unit = {},
  feedback: ActionFeedbackState,
  @PluralsRes deletedMessage: Int = R.plurals.delete_result_items,
): SelectionManager<T, ID> {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()

  // The manager is created once: list refreshes (rename/move/delete/rescan) must not rebuild it,
  // or the selection resets and every card recomposes. Fresh inputs are read through these.
  val currentItems by rememberUpdatedState(items)
  val currentGetId by rememberUpdatedState(getId)
  val currentDelete by rememberUpdatedState(onDeleteItems)
  val currentRename by rememberUpdatedState(onRenameItem)
  val currentComplete by rememberUpdatedState(onOperationComplete)
  val hasRename = onRenameItem != null

  val manager =
    remember(hasRename, feedback, deletedMessage, context, scope) {
      val rename: (suspend (T, String) -> Result<Unit>)? =
        if (hasRename) ({ item, name -> currentRename!!.invoke(item, name) }) else null
      SelectionManager(
        items = { currentItems },
        getId = { currentGetId(it) },
        context = context,
        scope = scope,
        onDeleteItems = { list, deleteFiles -> currentDelete(list, deleteFiles) },
        onRenameItem = rename,
        onOperationComplete = { currentComplete() },
        feedback = feedback,
        deletedMessage = deletedMessage,
      )
    }

  // Drop selected ids that no longer exist, in the same pass the new list is applied.
  LaunchedEffect(items) { manager.retainAvailable() }
  return manager
}
