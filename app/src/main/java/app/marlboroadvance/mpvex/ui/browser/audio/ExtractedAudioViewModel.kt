package app.marlboroadvance.mpvex.ui.browser.audio

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import app.marlboroadvance.mpvex.preferences.BrowserPreferences
import app.marlboroadvance.mpvex.utils.media.AudioExtractionManager
import app.marlboroadvance.mpvex.utils.storage.AudioFolderStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ExtractedAudioViewModel(
  application: Application,
  private val preferences: BrowserPreferences,
) : AndroidViewModel(application) {

  data class UiState(
    val isLoading: Boolean = true,
    /** False until the folder has been read once; later refreshes keep the current screen up. */
    val hasLoaded: Boolean = false,
    /** null when no folder is chosen. */
    val folderUri: Uri? = null,
    val folderName: String? = null,
    /** False when a folder is set but the app lost access to it. */
    val hasAccess: Boolean = false,
    val files: List<AudioFolderStore.AudioFile> = emptyList(),
    /** True when the folder is reachable but its files couldn't be listed. */
    val loadFailed: Boolean = false,
  )

  private val _state = MutableStateFlow(UiState())
  val state: StateFlow<UiState> = _state.asStateFlow()

  /** Result of a rename or delete, for the screen to confirm with a snackbar. */
  enum class Event { Renamed, RenameFailed, Deleted, DeleteFailed }

  private val _events = MutableSharedFlow<Event>(extraBufferCapacity = 1)
  val events: SharedFlow<Event> = _events.asSharedFlow()

  private var loadJob: Job? = null

  init {
    viewModelScope.launch {
      preferences.audioOutputTreeUri.changes().distinctUntilChanged().collect { refresh() }
    }
    viewModelScope.launch {
      AudioExtractionManager.finished.collect { refresh() }
    }
  }

  fun refresh() {
    loadJob?.cancel()
    loadJob = viewModelScope.launch {
      val context = getApplication<Application>()
      val treeUri = AudioFolderStore.parse(preferences.audioOutputTreeUri.get())
      val previous = _state.value
      _state.value = previous.copy(
        isLoading = true,
        folderUri = treeUri,
        hasLoaded = previous.hasLoaded && previous.folderUri == treeUri,
      )
      val newState = withContext(Dispatchers.IO) {
        if (treeUri == null) return@withContext UiState(isLoading = false)
        val access = AudioFolderStore.hasAccess(context, treeUri)
        val listing = if (access) runCatching { AudioFolderStore.list(context, treeUri) } else null
        UiState(
          isLoading = false,
          folderUri = treeUri,
          folderName = AudioFolderStore.displayName(context, treeUri),
          hasAccess = access,
          files = listing?.getOrNull().orEmpty(),
          loadFailed = listing?.isFailure == true,
        )
      }
      _state.value = newState.copy(hasLoaded = true)
    }
  }

  fun delete(file: AudioFolderStore.AudioFile) {
    viewModelScope.launch {
      val deleted = withContext(Dispatchers.IO) { AudioFolderStore.delete(getApplication(), file.uri) }
      _events.tryEmit(if (deleted) Event.Deleted else Event.DeleteFailed)
      refresh()
    }
  }

  fun rename(file: AudioFolderStore.AudioFile, newName: String) {
    if (newName.isBlank() || newName == file.name) return
    viewModelScope.launch {
      val renamed = withContext(Dispatchers.IO) {
        AudioFolderStore.rename(getApplication(), file.uri, AudioFolderStore.sanitize(newName))
      }
      _events.tryEmit(if (renamed != null) Event.Renamed else Event.RenameFailed)
      refresh()
    }
  }

  companion object {
    fun factory(application: Application, preferences: BrowserPreferences) =
      object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
          ExtractedAudioViewModel(application, preferences) as T
      }
  }
}
