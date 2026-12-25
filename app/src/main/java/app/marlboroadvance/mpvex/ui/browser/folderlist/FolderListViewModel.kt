package app.marlboroadvance.mpvex.ui.browser.folderlist

import android.app.Application
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import app.marlboroadvance.mpvex.domain.media.model.VideoFolder
import app.marlboroadvance.mpvex.repository.MediaFileRepository
import app.marlboroadvance.mpvex.preferences.FoldersPreferences
import app.marlboroadvance.mpvex.preferences.PlayerPreferences
import app.marlboroadvance.mpvex.ui.browser.base.BaseBrowserViewModel
import app.marlboroadvance.mpvex.utils.media.MediaLibraryEvents
import app.marlboroadvance.mpvex.utils.storage.FolderIndexRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume

class FolderListViewModel(
  application: Application,
) : BaseBrowserViewModel(application),
  KoinComponent {
  private val foldersPreferences: FoldersPreferences by inject()
  private val playerPreferences: PlayerPreferences by inject()
  private val browserPreferences: app.marlboroadvance.mpvex.preferences.BrowserPreferences by inject()

  // The persistent per-folder index (Room) is the cache: it survives restarts and is updated
  // one folder at a time.
  private val folderIndex: FolderIndexRepository by inject()

  private val _allVideoFolders = MutableStateFlow<List<VideoFolder>>(emptyList())
  private val _videoFolders = MutableStateFlow<List<VideoFolder>>(emptyList())
  val videoFolders: StateFlow<List<VideoFolder>> = _videoFolders.asStateFlow()

  private val _isLoading = MutableStateFlow(false)
  val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

  private val _loadError = MutableStateFlow(false)

  /** True when the last scan or index load threw, so the screen shows a retry state. */
  val loadError: StateFlow<Boolean> = _loadError.asStateFlow()

  private val _isScanning = MutableStateFlow(false)
  val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

  // True while a user-requested rescan (the Rescan button) is in progress, held for at least
  // MIN_RESCAN_VISIBLE_MS so a very fast scan doesn't flash the scanning screen.
  private val _isRescanning = MutableStateFlow(false)
  val isRescanning: StateFlow<Boolean> = _isRescanning.asStateFlow()

  private val _hasCompletedInitialLoad = MutableStateFlow(false)
  val hasCompletedInitialLoad: StateFlow<Boolean> = _hasCompletedInitialLoad.asStateFlow()

  // True once the saved index has been read and reflected in [videoFolders] (or is known to be
  // empty). Until then the list is simply not ready, which is not the same as "scanning".
  private val _hasCheckedIndex = MutableStateFlow(false)
  val hasCheckedIndex: StateFlow<Boolean> = _hasCheckedIndex.asStateFlow()

  private var currentScanJob: Job? = null

  // The check for deleted folders that is still running, shared so two never run at once.
  private var listCheck: Job? = null

  // Folder/file paths reported by MediaLibraryEvents since the last debounced refresh.
  private val pendingChangedPaths: MutableSet<String> = ConcurrentHashMap.newKeySet()

  // Full scans asked for, and the latest one a finished scan covered. A quick check is only used
  // when they match, so it can't replace a full scan that is still needed.
  private var fullScansRequested = 0
  private var fullScansCovered = 0

  companion object {
    private const val TAG = "FolderListViewModel"
    private const val MIN_RESCAN_VISIBLE_MS = 700L
    private const val MEDIA_SCAN_TIMEOUT_MS = 15_000L

    fun factory(application: Application) =
      object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = FolderListViewModel(application) as T
      }
  }

  init {
    observeLibraryChanges()

    val startupCheck = Job()
    listCheck = startupCheck
    viewModelScope.launch {
      // Folders deleted while the app was closed are dropped before the cache is shown.
      pruneMissingFolders()
      // Cached folders show right after; later index writes (any screen) flow in here too.
      observeIndex()
      // The first frame is held until the index has been read, so it is never an empty list.
      _hasCheckedIndex.first { it }
      startupCheck.complete()

      // Reconcile quietly in the background when there is already an index (no spinner).
      // An empty index is seeded once the storage permission callback fires.
      if (!folderIndex.isEmpty() && currentScanJob?.isActive != true) loadVideoFolders()
    }

    // Drop the old SharedPreferences folder cache; the Room index replaces it.
    viewModelScope.launch(Dispatchers.IO) {
      val _ = runCatching {
        getApplication<Application>()
          .getSharedPreferences("folder_cache", android.content.Context.MODE_PRIVATE)
          .edit()
          .remove("folders")
          .apply()
      }
    }

    combine(_allVideoFolders, foldersPreferences.blacklistedFolders.changes()) { folders, blacklist ->
      Pair(folders, blacklist)
    }
      .distinctUntilChanged()
      .onEach { (folders, blacklist) ->
        applyFiltersAndNotify(folders, blacklist)
      }
      .launchIn(viewModelScope)
  }

  private fun observeIndex() {
    folderIndex
      .observeVideoFolders()
      .onEach { folders ->
        if (folders.isNotEmpty()) {
          _allVideoFolders.value = folders
          _hasCompletedInitialLoad.value = true
        } else {
          // Index was emptied after a completed load (all videos removed).
          if (_hasCompletedInitialLoad.value) _allVideoFolders.value = emptyList()
          // Nothing indexed: the scan or empty state may show right away.
          _hasCheckedIndex.value = true
        }
      }.launchIn(viewModelScope)
  }

  // debounce(Long) is a @FlowPreview API; opt in at the narrowest scope.
  @OptIn(FlowPreview::class)
  private fun observeLibraryChanges() {
    MediaLibraryEvents.changedPaths
      .onEach { pendingChangedPaths += it }
      .launchIn(viewModelScope)

    MediaLibraryEvents.fullScanRequests
      .onEach { fullScansRequested++ }
      .launchIn(viewModelScope)

    MediaLibraryEvents.changes
      .debounce(500L)
      .onEach { onLibraryChanged() }
      .launchIn(viewModelScope)
  }

  private fun onLibraryChanged() {
    val paths = pendingChangedPaths.toList()
    pendingChangedPaths.removeAll(paths.toSet())
    if (paths.isEmpty()) {
      // Unscoped change: cheap diff of the library, only changed folders are written. When only
      // MediaStore changed, only those folders are checked on disk too.
      loadVideoFolders(onlyMediaStoreChanges = fullScansCovered == fullScansRequested)
    } else {
      // Scoped change: re-read just the affected folders.
      viewModelScope.launch {
        try {
          folderIndex.refreshAffected(paths)
        } catch (e: Exception) {
          if (e is CancellationException) throw e
          Log.e(TAG, "Error refreshing affected folders", e)
        }
      }
    }
  }

  private fun applyFiltersAndNotify(allFolders: List<VideoFolder>, blacklist: Set<String>) {
    val filtered = allFolders.filter { it.path !in blacklist && it.videoCount > 0 }
    // The StateFlow dedups equal values itself.
    _videoFolders.value = filtered
    // Only the saved index can make this non-empty, so the cached list is now on its way to
    // the screen (set after the list so the screen never sees the flag with an empty list).
    if (allFolders.isNotEmpty()) _hasCheckedIndex.value = true
  }

  override fun refresh() {
    performFullSystemScan()
  }

  /**
   * Screen started again: drop folders deleted outside the app without waiting for a scan.
   * The returned job completes as soon as the list is right.
   */
  fun onScreenStarted(): Job {
    listCheck?.takeIf { it.isActive }?.let { return it }
    val listChecked = Job()
    listCheck = listChecked
    viewModelScope.launch {
      // Something went away, so it may have been renamed or moved: look for the new one now.
      val removed = pruneMissingFolders(onListUpdated = { listChecked.complete() })
      if (removed && currentScanJob?.isActive != true) loadVideoFolders()
    }.invokeOnCompletion { listChecked.complete() }
    return listChecked
  }

  private suspend fun pruneMissingFolders(onListUpdated: () -> Unit = {}): Boolean =
    try {
      val missing = folderIndex.findMissing()
      if (missing.isNotEmpty()) {
        // Update the list directly: waiting for Room to re-emit would be a few frames late.
        _allVideoFolders.update { folders -> folders.filterNot { it.path in missing } }
        _videoFolders.update { folders -> folders.filterNot { it.path in missing } }
        onListUpdated()
        folderIndex.removeFolders(missing)
      }
      missing.isNotEmpty()
    } catch (e: Exception) {
      if (e is CancellationException) throw e
      Log.w(TAG, "Could not prune missing folders", e)
      false
    }

  /** Rescan button: a full scan that also drives [isRescanning] for the scanning screen. */
  fun rescan() {
    if (_isRescanning.value) return
    _isRescanning.value = true
    val scan = performFullSystemScan()
    viewModelScope.launch {
      try {
        delay(MIN_RESCAN_VISIBLE_MS)
        scan.join()
      } finally {
        _isRescanning.value = false
      }
    }
  }

  /** Pull-to-refresh: suspends until the scan finishes so the pull spinner tracks it. */
  suspend fun refreshAndAwait() {
    performFullSystemScan().join()
  }

  fun ensureDataLoaded() {
    if (_allVideoFolders.value.isEmpty() && !_isLoading.value && !_isScanning.value) {
      loadVideoFolders()
    }
  }

  fun onPermissionGranted() {
    // Granted on every launch too: only do the heavy scan when there is nothing indexed yet,
    // otherwise show the cache and reconcile quietly in the background.
    // The welcome screen may already have started the first scan; don't restart it.
    viewModelScope.launch {
      val isEmpty = folderIndex.isEmpty()
      // Checked after the suspending read, so two callers can't both start a scan.
      if (currentScanJob?.isActive == true) return@launch
      if (isEmpty) performFullSystemScan() else loadVideoFolders()
    }
  }

  private fun performFullSystemScan(): Job {
    currentScanJob?.cancel()
    val scanRequest = ++fullScansRequested
    val job = viewModelScope.launch {
      _loadError.value = false
      _isScanning.value = true
      try {
        withContext(Dispatchers.IO) {
          // Never wait forever for the media scanner callback.
          withTimeoutOrNull(MEDIA_SCAN_TIMEOUT_MS) { triggerMediaScanAwait() }
          folderIndex.reconcileAll()
        }
        fullScansCovered = scanRequest
        _hasCompletedInitialLoad.value = true
      } catch (e: Exception) {
        if (e is CancellationException) throw e
        Log.e(TAG, "Full system scan failed", e)
        _loadError.value = true
      } finally {
        _isScanning.value = false
        _isLoading.value = false
      }
    }
    currentScanJob = job
    return job
  }

  private suspend fun triggerMediaScanAwait() = withContext(Dispatchers.IO) {
    suspendCancellableCoroutine<Unit> { continuation ->
      try {
        val knownPaths = _allVideoFolders.value.map { it.path }.distinct()
        val pathsToScan: Array<String> = if (knownPaths.isNotEmpty()) {
          knownPaths.toTypedArray()
        } else {
          arrayOf(android.os.Environment.getExternalStorageDirectory().absolutePath)
        }

        var completedCount = 0
        android.media.MediaScannerConnection.scanFile(
          getApplication(),
          pathsToScan,
          null,
        ) { path, uri ->
          completedCount++
          if (completedCount >= pathsToScan.size && continuation.isActive) {
            continuation.resume(Unit)
          }
        }
      } catch (e: Exception) {
        if (continuation.isActive) continuation.resume(Unit)
      }
    }
  }

  suspend fun renameFolder(folder: VideoFolder, newName: String): Result<Unit> = withContext(Dispatchers.IO) {
    try {
      val oldFile = File(folder.path)
      val newFile = File(oldFile.parent, newName)
      if (newFile.exists()) return@withContext Result.failure(Exception("Exists"))

      if (oldFile.renameTo(newFile)) {
        // Move the index row so the list updates in place instead of dropping the folder.
        folderIndex.renameFolder(folder.path, newFile.absolutePath)
        playerPreferences.moveLinkedShows(folder.path, newFile.absolutePath)
        android.media.MediaScannerConnection.scanFile(getApplication(), arrayOf(oldFile.path, newFile.path), null) { _, _ -> }
        Result.success(Unit)
      } else {
        Result.failure(Exception("Failed"))
      }
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  suspend fun deleteFolders(folders: List<VideoFolder>): Pair<Int, Int> {
    val result = deleteFoldersWithProgress(folders.map { it.path })
    // Drop only the folders that are really gone; a partial failure keeps its row.
    withContext(Dispatchers.IO) {
      folders.filter { !File(it.path).exists() }.forEach { folderIndex.removeSubtree(it.path) }
    }
    return result
  }

  /**
   * All videos in [folders], folder by folder in the given order, each folder's videos in the
   * user's video sort order. Used by the selection toolbar (Play, Mark as, Add to playlist).
   */
  suspend fun videosInFolders(folders: List<VideoFolder>): List<app.marlboroadvance.mpvex.domain.media.model.Video> =
    withContext(Dispatchers.IO) {
      val sortType = browserPreferences.videoSortType.get()
      val sortOrder = browserPreferences.videoSortOrder.get()
      folders.flatMap { folder ->
        try {
          app.marlboroadvance.mpvex.utils.sort.SortUtils.sortVideos(
            MediaFileRepository.getVideosInFolder(getApplication(), folder.bucketId),
            sortType,
            sortOrder,
          )
        } catch (e: Exception) {
          if (e is CancellationException) throw e
          Log.e(TAG, "Error loading videos for ${folder.path}", e)
          emptyList()
        }
      }
    }

  /**
   * Hides [folders] from the library by adding them to the folder blacklist.
   * Returns the previous blacklist so the caller can offer Undo via [restoreBlacklist].
   */
  fun hideFolders(folders: List<VideoFolder>): Set<String> {
    val previous = foldersPreferences.blacklistedFolders.get()
    foldersPreferences.blacklistedFolders.set(previous + folders.map { it.path })
    return previous
  }

  fun restoreBlacklist(previous: Set<String>) {
    foldersPreferences.blacklistedFolders.set(previous)
  }

  /**
   * Brings the index up to date in the background. The spinner is only shown while the index is
   * empty (first launch); otherwise cached folders stay on screen and changes flow in.
   * With [onlyMediaStoreChanges] only the folders whose MediaStore rows changed are checked.
   */
  fun loadVideoFolders(forceShowScanning: Boolean = false, onlyMediaStoreChanges: Boolean = false) {
    currentScanJob?.cancel()
    if (!onlyMediaStoreChanges) fullScansRequested++
    val scanRequest = fullScansRequested
    currentScanJob = viewModelScope.launch {
      _loadError.value = false
      val indexEmpty = folderIndex.isEmpty()
      if (indexEmpty) _isLoading.value = true
      if (indexEmpty || forceShowScanning) _isScanning.value = true

      try {
        withContext(Dispatchers.IO) { folderIndex.reconcileAll(onlyMediaStoreChanges) }
        fullScansCovered = scanRequest
        _hasCompletedInitialLoad.value = true
      } catch (e: Exception) {
        if (e is CancellationException) throw e
        Log.e(TAG, "Error loading folders", e)
        _loadError.value = true
      } finally {
        _isLoading.value = false
        _isScanning.value = false
      }
    }
  }
}
