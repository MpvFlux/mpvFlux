package app.marlboroadvance.mpvex.ui.browser.playlist

import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.CoroutineScope
import android.app.Application
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import app.marlboroadvance.mpvex.database.entities.PlaylistEntity
import app.marlboroadvance.mpvex.database.entities.PlaylistItemEntity
import app.marlboroadvance.mpvex.database.repository.PlaylistRepository
import app.marlboroadvance.mpvex.domain.media.model.Video
import app.marlboroadvance.mpvex.repository.MediaFileRepository
import app.marlboroadvance.mpvex.ui.browser.base.BaseBrowserViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.io.File

data class PlaylistVideoItem(
  val playlistItem: PlaylistItemEntity,
  val video: Video,
)

class PlaylistDetailViewModel(
  application: Application,
  private val playlistId: Int,
) : BaseBrowserViewModel(application),
  KoinComponent {
  private val playlistRepository: PlaylistRepository by inject()
  // Using MediaFileRepository singleton directly

  private val _playlist = MutableStateFlow<PlaylistEntity?>(null)
  val playlist: StateFlow<PlaylistEntity?> = _playlist.asStateFlow()

  private val _videoItems = MutableStateFlow<List<PlaylistVideoItem>>(emptyList())
  val videoItems: StateFlow<List<PlaylistVideoItem>> = _videoItems.asStateFlow()

  // Start as loading to avoid briefly showing "No videos in playlist" before the first DB emission arrives,
  // especially noticeable for very large playlists.
  private val _isLoading = MutableStateFlow(true)
  val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

  // Videos by path from the last media library query; null marks a path that wasn't found.
  @Volatile
  private var loadedVideos: Map<String, Video?> = emptyMap()

  // Counts the moves made on screen (main thread only) and the last one written to the database.
  @Volatile
  private var orderVersion = 0

  @Volatile
  private var savedOrderVersion = 0
  private val orderSaveMutex = Mutex()

  companion object {
    private const val TAG = "PlaylistDetailViewModel"
    private val orderSaveScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun factory(
      application: Application,
      playlistId: Int,
    ) = object : ViewModelProvider.Factory {
      @Suppress("UNCHECKED_CAST")
      override fun <T : ViewModel> create(modelClass: Class<T>): T =
        PlaylistDetailViewModel(application, playlistId) as T
    }
  }

  init {
    // Observe playlist info
    viewModelScope.launch(Dispatchers.IO) {
      playlistRepository.observePlaylistById(playlistId).distinctUntilChanged().collectLatest { playlist ->
        _playlist.value = playlist
      }
    }

    // Observe playlist items and load video metadata
    viewModelScope.launch(Dispatchers.IO) {
      playlistRepository.observePlaylistItems(playlistId).distinctUntilChanged().collectLatest { items ->
        try {
          showItems(if (items.isEmpty()) emptyList() else loadVideoItems(items, reuseLoaded = true))
        } finally {
          _isLoading.value = false
        }
      }
    }
  }

  /** Shows [items], keeping the order on screen while it holds moves that are not in the database yet. */
  private fun showItems(items: List<PlaylistVideoItem>) {
    _videoItems.update { current ->
      if (orderVersion == savedOrderVersion) {
        items
      } else {
        val shownIndex = HashMap<Int, Int>(current.size)
        current.forEachIndexed { index, item -> shownIndex[item.playlistItem.id] = index }
        items.sortedBy { shownIndex[it.playlistItem.id] ?: Int.MAX_VALUE }
      }
    }
  }

  /**
   * Pairs playlist items with their videos. With [reuseLoaded], videos found earlier are used again
   * when no new path was added, so a new order or play history doesn't query the media library.
   */
  private suspend fun loadVideoItems(
    items: List<PlaylistItemEntity>,
    reuseLoaded: Boolean,
  ): List<PlaylistVideoItem> {
    val playlist = _playlist.value
    if (playlist?.isM3uPlaylist == true) {
      // For M3U playlists, create Video objects directly from URLs
      return items.mapNotNull { item ->
        try {
          PlaylistVideoItem(item, streamVideo(item, playlist.name))
        } catch (e: Exception) {
          Log.w(TAG, "Failed to create video item for URL: ${item.filePath}", e)
          null
        }
      }
    }

    var videosByPath = loadedVideos
    if (!reuseLoaded || items.any { it.filePath !in videosByPath }) {
      // Get all videos from the items' parent folders (uses cache)
      val bucketIds = items.mapTo(mutableSetOf()) { File(it.filePath).parent ?: "" }
      val found = MediaFileRepository.getVideosForBuckets(getApplication(), bucketIds).associateBy { it.path }
      videosByPath = items.associate { it.filePath to found[it.filePath] }
      loadedVideos = videosByPath
    }

    // Match videos by path, maintaining playlist order
    return items.mapNotNull { item ->
      val video = videosByPath[item.filePath]
      if (video == null) Log.w(TAG, "Video not found for path: ${item.filePath}")
      video?.let { PlaylistVideoItem(item, it) }
    }
  }

  private fun streamVideo(item: PlaylistItemEntity, playlistName: String) =
    Video(
      id = item.id.toLong(),
      title = item.fileName,
      displayName = item.fileName,
      path = item.filePath,
      uri = android.net.Uri.parse(item.filePath),
      duration = 0L, // Duration unknown for streams
      durationFormatted = "00:00",
      size = 0L, // Size unknown for streams
      sizeFormatted = "0 B",
      dateModified = item.addedAt,
      dateAdded = item.addedAt,
      mimeType = "video/*",
      bucketId = "m3u_playlist_$playlistId",
      bucketDisplayName = playlistName,
      width = 0,
      height = 0,
      fps = 0f,
      resolution = "Unknown",
    )

  override fun refresh() {
    // Refresh is handled automatically through Flow observation
    viewModelScope.launch(Dispatchers.IO) { refreshNow() }
  }

  /**
   * Refresh playlist items and associated [Video] metadata, awaiting completion.
   *
   * This is useful for UI gestures like pull-to-refresh that need to know when refreshing is done.
   */
  suspend fun refreshNow() {
    try {
      // Trigger a refresh by reloading playlist items
      val items = playlistRepository.getPlaylistItems(playlistId)
      if (items.isNotEmpty()) showItems(loadVideoItems(items, reuseLoaded = false))
    } catch (e: Exception) {
      Log.e(TAG, "Error refreshing playlist videos", e)
    } finally {
      _isLoading.value = false
    }
  }

  suspend fun updatePlaylistName(newName: String) {
    _playlist.value?.let { playlist ->
      playlistRepository.updatePlaylist(playlist.copy(name = newName))
    }
  }

  suspend fun removeVideoFromPlaylist(video: Video) {
    val items = playlistRepository.getPlaylistItems(playlistId)
    val itemToRemove = items.find { it.filePath == video.path }
    itemToRemove?.let {
      playlistRepository.removeItemFromPlaylist(it)
    }
  }

  suspend fun removeVideosFromPlaylist(videos: List<Video>) {
    val items = playlistRepository.getPlaylistItems(playlistId)
    val videoPaths = videos.map { it.path }.toSet()
    val itemsToRemove = items.filter { it.filePath in videoPaths }
    playlistRepository.removeItemsFromPlaylist(itemsToRemove)
  }

  suspend fun removePlaylistItems(items: List<PlaylistItemEntity>) {
    playlistRepository.removeItemsFromPlaylist(items)
  }

  suspend fun updatePlayHistory(filePath: String, position: Long = 0) {
    playlistRepository.updatePlayHistory(playlistId, filePath, position)
  }

  /** Moves an item on screen only. Call [saveOrder] once the move is finished. */
  fun moveItem(fromIndex: Int, toIndex: Int) {
    val items = _videoItems.value
    if (fromIndex == toIndex || fromIndex !in items.indices || toIndex !in items.indices) return
    // Raised first, so a list arriving from the database right now keeps the order on screen.
    orderVersion++
    _videoItems.update { current ->
      if (fromIndex !in current.indices || toIndex !in current.indices) return@update current
      current.toMutableList().apply { add(toIndex, removeAt(fromIndex)) }
    }
  }

  /** Writes the order on screen to the database if it changed since the last save. */
  fun saveOrder() {
    val version = orderVersion
    if (version == savedOrderVersion) return
    val newOrder = _videoItems.value.map { it.playlistItem.id }
    // Outlives this ViewModel, so leaving the screen right after a move still saves it.
    orderSaveScope.launch {
      orderSaveMutex.withLock {
        // A newer order was saved first.
        if (version <= savedOrderVersion) return@withLock
        try {
          playlistRepository.reorderPlaylistItems(playlistId, newOrder)
        } catch (e: Exception) {
          Log.e(TAG, "Error saving playlist order", e)
        }
        savedOrderVersion = version
      }
    }
  }
}
