package app.marlboroadvance.mpvex.ui.browser.recentlyplayed

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.marlboroadvance.mpvex.database.MpvExDatabase
import app.marlboroadvance.mpvex.database.entities.RecentlyPlayedEntity
import app.marlboroadvance.mpvex.database.repository.PlaylistRepository
import app.marlboroadvance.mpvex.database.repository.VideoMetadataCacheRepository
import app.marlboroadvance.mpvex.domain.media.model.Video
import app.marlboroadvance.mpvex.domain.playbackstate.repository.PlaybackStateRepository
import app.marlboroadvance.mpvex.domain.recentlyplayed.repository.RecentlyPlayedRepository
import app.marlboroadvance.mpvex.domain.thumbnail.ThumbnailRepository
import app.marlboroadvance.mpvex.preferences.BrowserPreferences
import app.marlboroadvance.mpvex.utils.permission.PermissionUtils
import app.marlboroadvance.mpvex.utils.permission.hasStorageAccess
import app.marlboroadvance.mpvex.utils.storage.VideoScanUtils


import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.koin.java.KoinJavaComponent.inject
import java.io.File

class RecentlyPlayedViewModel(application: Application) : AndroidViewModel(application) {
  private val recentlyPlayedRepository by inject<RecentlyPlayedRepository>(RecentlyPlayedRepository::class.java)
  private val playlistRepository by inject<PlaylistRepository>(PlaylistRepository::class.java)
  private val metadataCache by inject<VideoMetadataCacheRepository>(VideoMetadataCacheRepository::class.java)
  private val playbackStateRepository by inject<PlaybackStateRepository>(PlaybackStateRepository::class.java)
  private val browserPreferences by inject<BrowserPreferences>(BrowserPreferences::class.java)
  private val thumbnailRepository by inject<ThumbnailRepository>(ThumbnailRepository::class.java)

  private val _recentItems = MutableStateFlow<List<RecentlyPlayedItem>>(emptyList())
  val recentItems: StateFlow<List<RecentlyPlayedItem>> = _recentItems.asStateFlow()

  // Keep for backward compatibility
  private val _recentVideos = MutableStateFlow<List<Video>>(emptyList())
  val recentVideos: StateFlow<List<Video>> = _recentVideos.asStateFlow()

  private val _isLoading = MutableStateFlow(true)
  val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

  // Without storage access only network streams can play, so local entries are hidden.
  private val storageAccess = MutableStateFlow(hasStorageAccess(application))

  fun setStorageAccess(granted: Boolean) {
    storageAccess.value = granted
  }

  init {
    // Observe recently played changes and update automatically. Runs on IO because the
    // per-emission rebuild (loadRecentVideosFromEntities) does DB lookups + metadata extraction.
    // collectLatest cancels a stale rebuild when a newer DB emission arrives; distinctUntilChanged
    // drops Room re-emissions that carry identical content.
    //
    // Only runs while the screen collects [recentItems], so starting a video doesn't rebuild the
    // list behind the player. Coming back rebuilds it only if the history changed meanwhile.
    viewModelScope.launch(Dispatchers.IO) {
      val db = org.koin.java.KoinJavaComponent.get<MpvExDatabase>(MpvExDatabase::class.java)

      // Combine both flows - entities and playlists
      val history =
        kotlinx.coroutines.flow.combine(
          recentlyPlayedRepository.observeRecentlyPlayed(limit = 50),
          db.recentlyPlayedDao().observeRecentlyPlayedPlaylists(limit = 50),
          storageAccess,
        ) { entities, playlists, hasAccess ->
          Triple(entities, playlists, hasAccess)
        }.distinctUntilChanged()

      // What the current list was built from.
      var shown: Any? = null
      _recentItems.subscriptionCount
        .map { it > 0 }
        .distinctUntilChanged()
        .collectLatest { isVisible ->
          if (!isVisible) return@collectLatest
          history.collectLatest { current ->
            if (current == shown) return@collectLatest
            val (entities, playlists, hasAccess) = current
            loadRecentVideosFromEntities(entities, playlists, hasAccess)
            shown = current
          }
        }
    }
  }

  private suspend fun loadRecentVideosFromEntities(
    allRecentEntities: List<RecentlyPlayedEntity>,
    recentPlaylists: List<app.marlboroadvance.mpvex.database.dao.RecentlyPlayedDao.RecentlyPlayedPlaylistInfo>,
    hasAccess: Boolean = true,
  ) {
    try {
      val items = mutableListOf<RecentlyPlayedItem>()

      // Group videos by playlist and standalone videos
      val playlistMap = mutableMapOf<Int, MutableList<Pair<String, Long>>>()
      val standaloneVideos = mutableListOf<Pair<String, Long>>()
      
      // Get a set of all network playlist IDs to filter them out
      val networkPlaylistIds = mutableSetOf<Int>()
      for (playlistId in allRecentEntities.mapNotNull { it.playlistId }.distinct()) {
        val playlist = playlistRepository.getPlaylistById(playlistId)
        if (playlist?.isM3uPlaylist == true) {
          networkPlaylistIds.add(playlistId)
        }
      }

      for (entity in allRecentEntities) {
        // Skip videos from network playlists
        if (entity.playlistId != null) {
          if (entity.playlistId in networkPlaylistIds) {
            // Skip videos from network playlists
            continue
          }
          playlistMap.getOrPut(entity.playlistId) { mutableListOf() }
            .add(Pair(entity.filePath, entity.timestamp))
        } else {
          standaloneVideos.add(Pair(entity.filePath, entity.timestamp))
        }
      }

      // Create playlist items (excluding network/M3U playlists)
      for (playlistInfo in recentPlaylists) {
        val playlist = playlistRepository.getPlaylistById(playlistInfo.playlistId)
        
        // Skip M3U/network playlists - only include local playlists
        if (hasAccess && playlist != null && !playlist.isM3uPlaylist) {
          val playlistVideos = playlistMap[playlistInfo.playlistId] ?: emptyList()
          val mostRecent = playlistVideos.maxByOrNull { it.second }
          if (mostRecent != null) {
            val itemCount = playlistRepository.getPlaylistItemCount(playlist.id)
            items.add(
              RecentlyPlayedItem.PlaylistItem(
                playlist = playlist,
                videoCount = itemCount,
                mostRecentVideoPath = mostRecent.first,
                timestamp = playlistInfo.timestamp,
              ),
            )
          }
        }
      }

      // Saved progress of every video in one query, keyed by file name
      val db = org.koin.java.KoinJavaComponent.get<MpvExDatabase>(MpvExDatabase::class.java)
      val savedProgress = db.videoDataDao().observePlaybackBadgeRows().first().associateBy { it.mediaTitle }
      val entitiesByPath = allRecentEntities.asReversed().associateBy { it.filePath }

      // Create standalone video items
      for ((filePath, timestamp) in standaloneVideos) {
        val entity = entitiesByPath[filePath]

        // Check if this is a network URL
        val isNetworkUri = filePath.startsWith("http://", ignoreCase = true) ||
          filePath.startsWith("https://", ignoreCase = true) ||
          filePath.startsWith("rtmp://", ignoreCase = true) ||
          filePath.startsWith("rtsp://", ignoreCase = true)

        // Skip any kind of streaming playlist entries
        if (isStreamingPlaylist(filePath)) {
          // Skip streaming playlist entries
          continue
        }

        val video = if (isNetworkUri) {
          // For network URLs, create video object directly using parsed title from entity
          createNetworkVideoFromUrl(filePath, entity?.videoTitle, entity)
        } else if (!hasAccess) {
          null
        } else {
          // For local files, check if they exist
          val file = File(filePath)
          if (file.exists()) {
            createVideoFromFilePath(filePath, file, entity?.videoTitle)
          } else {
            null
          }
        }

        if (video != null) {
          // Fetch playback info for this video
          val playbackState = savedProgress[video.displayName]
          val watchedThreshold = browserPreferences.watchedThreshold.get()

          var progress: Float? = null
          var isWatched = false

          if (playbackState != null) {
            // Saved position + time remaining is the duration the player saw; fall back to
            // the library duration (milliseconds) only when it was never saved.
            val savedTotal = playbackState.lastPosition.toLong() + playbackState.timeRemaining.toLong()
            val totalSeconds = if (savedTotal > 0) savedTotal else video.duration / 1000
            val progressValue = if (totalSeconds > 0) {
              (playbackState.lastPosition.toFloat() / totalSeconds.toFloat()).coerceIn(0f, 1f)
            } else {
              null
            }

            // Only show progress for videos that are 1-99% complete
            if (progressValue != null && progressValue in 0.01f..0.99f) {
                progress = progressValue
            }

            val calculatedWatched = progressValue != null && progressValue >= (watchedThreshold / 100f)
            isWatched = playbackState.hasBeenWatched || calculatedWatched
          }

          items.add(RecentlyPlayedItem.VideoItem(
            video = video,
            timestamp = timestamp,
            progressPercentage = progress,
            isWatched = isWatched
          ))
        }
      }

      // Sort by timestamp
      // Newest first; distinctBy keeps the newest row so the screen's id-only list keys stay unique.
      val sortedItems = items.sortedByDescending { it.timestamp }.distinctBy { item ->
        when (item) {
          is RecentlyPlayedItem.VideoItem -> "video_${item.video.id}"
          is RecentlyPlayedItem.PlaylistItem -> "playlist_${item.playlist.id}"
        }
      }
      _recentItems.value = sortedItems

      // Keep backward compatibility
      val videos = sortedItems.filterIsInstance<RecentlyPlayedItem.VideoItem>().map { it.video }
      _recentVideos.value = videos
    } catch (e: CancellationException) {
      // A newer DB emission superseded this rebuild (collectLatest). Leave the current list intact
      // for the replacement pass to overwrite, and don't report it as an error.
      throw e
    } catch (e: Exception) {
      Log.e("RecentlyPlayedViewModel", "Error loading recent videos", e)
      _recentItems.value = emptyList()
      _recentVideos.value = emptyList()
    }
    // Not reached when cancelled: the next pass still has to fill the list.
    _isLoading.value = false
  }

  private suspend fun createVideoFromFilePath(
    filePath: String,
    file: File,
    parsedVideoTitle: String? = null,
  ): Video? {
    return try {
      val context = getApplication<Application>()

      // Extract metadata directly from file using metadata cache
      val uri = Uri.fromFile(file)
      val displayName = file.name
      val title = file.nameWithoutExtension

      // Get metadata from cache or extract it
      val metadataCache by inject<VideoMetadataCacheRepository>(VideoMetadataCacheRepository::class.java)
      val metadata = metadataCache.getOrExtractMetadata(file, uri, displayName)

      val duration = metadata?.durationMs ?: 0L
      val width = metadata?.width ?: 0
      val height = metadata?.height ?: 0
      val fps = metadata?.fps ?: 0f
      val size = if (metadata?.sizeBytes != null && metadata.sizeBytes > 0) {
        metadata.sizeBytes
      } else {
        file.length()
      }

      val dateModified = file.lastModified() / 1000
      val dateAdded = dateModified
      val parent = file.parent ?: ""
      val bucketId = parent.hashCode().toString()
      val bucketDisplayName = File(parent).name

      // Determine mime type from extension
      val mimeType = when (file.extension.lowercase()) {
        "mp4" -> "video/mp4"
        "mkv" -> "video/x-matroska"
        "webm" -> "video/webm"
        "avi" -> "video/x-msvideo"
        "mov" -> "video/quicktime"
        "flv" -> "video/x-flv"
        "wmv" -> "video/x-ms-wmv"
        "m4v" -> "video/x-m4v"
        "3gp" -> "video/3gpp"
        "ts" -> "video/mp2t"
        else -> "video/*"
      }

      Video(
        id = app.marlboroadvance.mpvex.domain.media.model.VideoIds.fromPath(file.absolutePath),
        title = title,
        displayName = displayName,
        path = filePath,
        uri = uri,
        duration = duration,
        durationFormatted = VideoScanUtils.formatDuration(duration),
        size = size,
        sizeFormatted = VideoScanUtils.formatFileSize(size),
        dateModified = dateModified,
        dateAdded = dateAdded,
        mimeType = mimeType,
        bucketId = bucketId,
        bucketDisplayName = bucketDisplayName,
        width = width,
        height = height,
        fps = fps,
        resolution = formatResolution(width, height),
      )
    } catch (e: Exception) {
      Log.e("RecentlyPlayedViewModel", "Error creating video from path: $filePath", e)
      null
    }
  }

  /**
   * Creates a Video object from a network URL
   */
  private fun createNetworkVideoFromUrl(
    url: String,
    parsedVideoTitle: String?,
    entity: RecentlyPlayedEntity?,
  ): Video {
    // Extract URI components
    val uri = Uri.parse(url)
    
    // Use parsed title from database if available, otherwise fallback to URI path
    val videoTitle = parsedVideoTitle ?: uri.lastPathSegment ?: "Stream"
    val displayName = videoTitle
    
    // Use metadata from entity if available
    val duration = entity?.duration ?: 0L
    val size = entity?.fileSize ?: 0L
    val width = entity?.width ?: 0
    val height = entity?.height ?: 0
    
    // Current timestamp for dates (network streams don't have file dates)
    val dateModified = System.currentTimeMillis() / 1000
    val dateAdded = dateModified
    
    // Use host as bucket ID (grouping by domain)
    val bucketId = (uri.host ?: "network").hashCode().toString()
    val bucketDisplayName = uri.host ?: "Network Streams"
    
    // Determine mime type based on URL extension, default to generic video
    val extension = uri.lastPathSegment?.substringAfterLast('.', "")?.lowercase() ?: ""
    val mimeType = when (extension) {
      "mp4" -> "video/mp4"
      "mkv" -> "video/x-matroska"
      "webm" -> "video/webm"
      "m3u8" -> "application/x-mpegURL"
      "m3u" -> "application/x-mpegURL"
      "mpd" -> "application/dash+xml"
      else -> "video/*"
    }
    
    return Video(
      id = app.marlboroadvance.mpvex.domain.media.model.VideoIds.fromPath(url),
      title = videoTitle,
      displayName = displayName,
      path = url,
      uri = uri,
      duration = duration,
      durationFormatted = VideoScanUtils.formatDuration(duration),
      size = size,
      sizeFormatted = VideoScanUtils.formatFileSize(size),
      dateModified = dateModified,
      dateAdded = dateAdded,
      mimeType = mimeType,
      bucketId = bucketId,
      bucketDisplayName = bucketDisplayName,
      width = width,
      height = height,
      fps = 0f, // Network videos typically don't have fps metadata stored
      resolution = formatResolution(width, height),
    )
  }

  // Basic video creation function removed as it's no longer used

  suspend fun clearAllRecentlyPlayed() {
    try {
      recentlyPlayedRepository.clearAll()
      // The observe flow will automatically update the UI
    } catch (e: Exception) {
      Log.e("RecentlyPlayedViewModel", "Error clearing recent videos", e)
    }
  }

  suspend fun deleteVideosFromHistory(videos: List<Video>, deleteFiles: Boolean = false): Pair<Int, Int> {
    return try {
      var successCount = 0
      var failCount = 0

      videos.forEach { video ->
        try {
          // Delete from history database
          recentlyPlayedRepository.deleteByFilePath(video.path)

          // If deleteFiles is true and it's a local file, delete the actual file
          if (deleteFiles) {
            // Check if it's a local file (not a network URL)
            val isNetworkUri = video.path.startsWith("http://", ignoreCase = true) ||
              video.path.startsWith("https://", ignoreCase = true) ||
              video.path.startsWith("rtmp://", ignoreCase = true) ||
              video.path.startsWith("rtsp://", ignoreCase = true)

            if (!isNetworkUri) {
              val (deleted, failed) =
                PermissionUtils.StorageOps.deleteVideos(
                  getApplication(),
                  listOf(video),
                )
              if (deleted <= 0 || failed > 0) {
                Log.w("RecentlyPlayedViewModel", "Failed to delete file: ${video.path}")
                failCount++
              } else {
                // Purge remaining traces to match the unified cleanup in
                // BaseBrowserViewModel.purgeVideoTraces (history is already removed above).
                metadataCache.invalidateVideos(listOf(video.path))
                thumbnailRepository.removeThumbnail(video)
                val _ = runCatching { playbackStateRepository.deleteByTitle(video.displayName) }
                Log.d("RecentlyPlayedViewModel", "Deleted file: ${video.path}")
              }
            }
          }

          successCount++
        } catch (e: Exception) {
          Log.e("RecentlyPlayedViewModel", "Error deleting video from history: ${video.path}", e)
          failCount++
        }
      }

      Pair(successCount, failCount)
    } catch (e: Exception) {
      Log.e("RecentlyPlayedViewModel", "Error deleting videos from history", e)
      Pair(0, videos.size)
    }
  }

  suspend fun deletePlaylistsFromHistory(playlistIds: List<Int>): Pair<Int, Int> {
    return try {
      var successCount = 0
      var failCount = 0
      
      playlistIds.forEach { playlistId ->
        try {
          recentlyPlayedRepository.deleteByPlaylistId(playlistId)
          successCount++
        } catch (e: Exception) {
          Log.e("RecentlyPlayedViewModel", "Error deleting playlist from history: $playlistId", e)
          failCount++
        }
      }
      
      Pair(successCount, failCount)
    } catch (e: Exception) {
      Log.e("RecentlyPlayedViewModel", "Error deleting playlists from history", e)
      Pair(0, playlistIds.size)
    }
  }

  private fun formatResolution(width: Int, height: Int): String {
    if (width <= 0 || height <= 0) return "--"

    return when {
      width >= 7680 || height >= 4320 -> "4320p"
      width >= 3840 || height >= 2160 -> "2160p"
      width >= 2560 || height >= 1440 -> "1440p"
      width >= 1920 || height >= 1080 -> "1080p"
      width >= 1280 || height >= 720 -> "720p"
      width >= 854 || height >= 480 -> "480p"
      width >= 640 || height >= 360 -> "360p"
      width >= 426 || height >= 240 -> "240p"
      width >= 256 || height >= 144 -> "144p"
      else -> "${height}p"
    }
  }
  
  /**
   * Checks if a URL is likely a streaming playlist (M3U, HLS, DASH, etc.)
   * 
   * @param url The URL to check
   * @return True if the URL appears to be a streaming playlist
   */
  private fun isStreamingPlaylist(url: String): Boolean {
    val lowerCaseUrl = url.lowercase()
    
    // Direct extensions
    if (lowerCaseUrl.endsWith(".m3u") || 
        lowerCaseUrl.endsWith(".m3u8") ||
        lowerCaseUrl.endsWith(".mpd")) {
      return true
    }
    
    // Common playlist keywords
    if (lowerCaseUrl.contains("playlist") || 
        lowerCaseUrl.contains("manifest")) {
      return true
    }
    
    // Index files with streaming format indicators
    if (lowerCaseUrl.contains("index") && (
        lowerCaseUrl.contains(".m3u") ||
        lowerCaseUrl.contains("hls") ||
        lowerCaseUrl.contains("dash") ||
        lowerCaseUrl.contains("mpd"))) {
      return true
    }
    
    // IPTV and streaming service patterns
    if (lowerCaseUrl.contains("iptv") ||
        lowerCaseUrl.contains("channel") && lowerCaseUrl.contains("stream")) {
      return true
    }
    
    return false
  }


  
  companion object {
    fun factory(application: Application): ViewModelProvider.Factory = viewModelFactory {
      initializer {
        RecentlyPlayedViewModel(application)
      }
    }
  }
}
