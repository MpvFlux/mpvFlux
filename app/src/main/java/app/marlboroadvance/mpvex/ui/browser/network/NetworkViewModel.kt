package app.marlboroadvance.mpvex.ui.browser.network

import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.core.net.toUri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.marlboroadvance.mpvex.database.dao.SavedStreamDao
import app.marlboroadvance.mpvex.database.entities.RecentlyPlayedEntity
import app.marlboroadvance.mpvex.database.entities.SavedStreamEntity
import app.marlboroadvance.mpvex.domain.recentlyplayed.repository.RecentlyPlayedRepository
import app.marlboroadvance.mpvex.utils.media.HttpUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.koin.java.KoinJavaComponent.inject

@Immutable
data class NetworkStreamItem(
  val url: String,
  val title: String,
  val timestamp: Long,
  val entity: RecentlyPlayedEntity,
)

class NetworkViewModel : ViewModel() {
  private val recentlyPlayedRepository: RecentlyPlayedRepository by inject(RecentlyPlayedRepository::class.java)
  private val savedStreamDao: SavedStreamDao by inject(SavedStreamDao::class.java)

  val recentStreams: StateFlow<List<NetworkStreamItem>> =
    recentlyPlayedRepository
      .observeRecentlyPlayed(limit = 100)
      .map { entities ->
        entities
          .filter { HttpUtils.isNetworkStream(it.filePath.toUri()) }
          .sortedByDescending { it.timestamp }
          .distinctBy { it.filePath }
          .map { entity ->
            NetworkStreamItem(
              url = entity.filePath,
              title = entity.videoTitle?.takeIf { it.isNotBlank() }
                ?: entity.fileName.takeIf { it.isNotBlank() }
                ?: entity.filePath,
              timestamp = entity.timestamp,
              entity = entity,
            )
          }
      }.flowOn(Dispatchers.Default)
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

  val savedStreams: StateFlow<List<SavedStreamEntity>> =
    savedStreamDao
      .observeAll()
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

  fun save(name: String, url: String) {
    viewModelScope.launch {
      savedStreamDao.upsert(SavedStreamEntity(name = name, url = url, addedAt = System.currentTimeMillis()))
    }
  }

  fun update(stream: SavedStreamEntity, name: String, url: String) {
    viewModelScope.launch { savedStreamDao.update(stream.copy(name = name, url = url)) }
  }

  fun deleteSaved(stream: SavedStreamEntity) {
    viewModelScope.launch { savedStreamDao.delete(stream) }
  }

  fun restoreSaved(stream: SavedStreamEntity) {
    viewModelScope.launch { savedStreamDao.upsert(stream) }
  }

  fun remove(item: NetworkStreamItem) {
    viewModelScope.launch { recentlyPlayedRepository.deleteByFilePath(item.url) }
  }

  fun clearHistory(items: List<NetworkStreamItem>) {
    viewModelScope.launch { items.forEach { recentlyPlayedRepository.deleteByFilePath(it.url) } }
  }

  /** Re-adds removed history, oldest first so the original order comes back. */
  fun restore(items: List<NetworkStreamItem>) {
    viewModelScope.launch {
      items.sortedBy { it.timestamp }.forEach { item ->
        val e = item.entity
        recentlyPlayedRepository.addRecentlyPlayed(
          filePath = e.filePath,
          fileName = e.fileName,
          videoTitle = e.videoTitle,
          duration = e.duration,
          fileSize = e.fileSize,
          width = e.width,
          height = e.height,
          launchSource = e.launchSource,
          playlistId = e.playlistId,
        )
      }
    }
  }

  companion object {
    /** Returns a playable network URI, or null when the input isn't a valid stream link. */
    fun parseStreamUrl(input: String): Uri? {
      val trimmed = input.trim()
      if (trimmed.isEmpty() || trimmed.any { it.isWhitespace() }) return null
      val withScheme = if ("://" in trimmed) trimmed else "https://$trimmed"
      val uri = runCatching { withScheme.toUri() }.getOrNull() ?: return null
      if (!HttpUtils.isNetworkStream(uri) || uri.host.isNullOrBlank()) return null
      return uri
    }

    fun defaultStreamName(uri: Uri): String =
      uri.lastPathSegment
        ?.substringBeforeLast('.')
        ?.takeIf { it.isNotBlank() }
        ?: uri.host?.takeIf { it.isNotBlank() }
        ?: uri.toString()
  }
}
