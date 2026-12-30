package app.marlboroadvance.mpvex.utils.storage

import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.util.Log
import android.webkit.MimeTypeMap
import androidx.core.content.ContextCompat
import app.marlboroadvance.mpvex.database.dao.FolderIndexDao
import app.marlboroadvance.mpvex.database.entities.FolderIndexEntity
import app.marlboroadvance.mpvex.database.entities.FolderVideoEntity
import app.marlboroadvance.mpvex.domain.media.model.Video
import app.marlboroadvance.mpvex.domain.media.model.VideoFolder
import app.marlboroadvance.mpvex.utils.media.MediaSyncState
import app.marlboroadvance.mpvex.utils.permission.PermissionUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.koin.java.KoinJavaComponent
import java.io.File
import java.nio.file.Files
import java.nio.file.NoSuchFileException
import java.nio.file.NotDirectoryException
import java.nio.file.attribute.BasicFileAttributes
import java.util.Locale
import java.util.Objects
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/**
 * Persistent per-folder index (Room).
 *
 * - Each folder is stored independently: aggregates of its DIRECT videos plus one row per
 *   direct video, so opening a folder can render from disk with no MediaStore/filesystem scan.
 * - The index is seeded once by a library-wide pass ([seedIfEmpty]) that stores folder rows only;
 *   a folder's video rows are stored the first time that folder is opened ([updateFolderVideos]).
 * - After that only affected folders are re-read ([refreshFolder]); [reconcileAll] is a cheap
 *   diff-and-write-changes pass used for unscoped "library changed" events.
 * - Recursive totals for the tree view are rolled up in memory from the stored rows.
 * - Folders on an unmounted volume keep their rows but are left out of every list, and a row is
 *   only deleted as gone or empty when [folderState] can confirm it.
 *
 * All work runs on [Dispatchers.IO].
 */
class FolderIndexRepository(
  private val context: Context,
  private val dao: FolderIndexDao,
) {
  /** Folder with RECURSIVE totals (tree view). */
  data class RolledFolder(
    val path: String,
    val name: String,
    val videoCount: Int,
    val totalSize: Long,
    val totalDuration: Long,
    val lastModified: Long,
    val hasSubfolders: Boolean,
  )

  /** What [checkOpenFolder] found on disk. */
  enum class FolderCheck {
    /** Gone or without a video: its record has been deleted. */
    EMPTIED,

    /** Its volume isn't mounted: the record is kept. */
    UNMOUNTED,

    /** Can't be inspected right now: the record is kept. */
    UNREADABLE,

    HAS_VIDEOS,
  }

  private enum class FolderState(
    val confirmedEmpty: Boolean = false,
  ) {
    MISSING(confirmedEmpty = true),
    NO_VIDEOS(confirmedEmpty = true),
    HAS_VIDEOS,
    UNKNOWN,
    UNMOUNTED,
  }

  // Mount paths of the mounted volumes; empty while unknown.
  private val mountedRoots = MutableStateFlow<Set<String>>(emptySet())

  private val writeMutex = Mutex()
  private val seedMutex = Mutex()

  // "volume:version" pairs whose cached videos were already reset in this process.
  private val resetVolumeVersions = ConcurrentHashMap.newKeySet<String>()

  // Bumped on every write; guards the in-memory rollup against being stored stale.
  private val version = AtomicLong(0)

  @Volatile
  private var lastSeedAttempt = 0L

  // The last scan that was written to the index and the volumes mounted then, for comparing
  // MediaStore against. Only kept in memory: the first scan of a process is always a full one.
  @Volatile
  private var lastScan: Pair<FolderViewScanner.ScanResult, Set<String>>? = null

  @Volatile
  private var rollupCache: Map<String, RolledFolder>? = null

  companion object {
    private const val TAG = "FolderIndexRepository"
    private const val SEED_RETRY_INTERVAL_MS = 30_000L

    fun get(): FolderIndexRepository = KoinJavaComponent.get(FolderIndexRepository::class.java)
  }

  // ---------------------------------------------------------------------------------------
  // Album view (folders that directly contain videos)
  // ---------------------------------------------------------------------------------------

  /** Emits the album-view folder list whenever a folder row or the set of mounted volumes changes. */
  fun observeVideoFolders(): Flow<List<VideoFolder>> =
    combine(dao.observeAllFolders(), mountedRoots) { rows, roots -> rows.onMounted(roots).toVideoFolders() }

  /** Cached folders; seeds the index first if it has never been built. */
  suspend fun getVideoFolders(): List<VideoFolder> =
    withContext(Dispatchers.IO) {
      seedIfEmpty()
      dao.getAllFolders().onMounted(refreshMountedRoots()).toVideoFolders()
    }

  suspend fun isEmpty(): Boolean = withContext(Dispatchers.IO) { dao.folderCount() == 0 }

  // ---------------------------------------------------------------------------------------
  // Seeding / reconciling (library-wide, background only)
  // ---------------------------------------------------------------------------------------

  /** Builds the folder rows with one library pass if the index is empty. */
  suspend fun seedIfEmpty() =
    withContext(Dispatchers.IO) {
      if (dao.folderCount() > 0) return@withContext
      seedMutex.withLock {
        if (dao.folderCount() > 0) return@withLock
        // A library with no videos at all stays "empty": don't rescan on every call.
        val now = System.currentTimeMillis()
        if (now - lastSeedAttempt < SEED_RETRY_INTERVAL_MS) return@withLock
        lastSeedAttempt = now
        reconcileAll()
      }
    }

  /**
   * One library-wide pass that writes ONLY the folders whose aggregates changed and removes
   * folders that no longer exist. Per-video rows of unchanged folders are left alone.
   *
   * With [onlyMediaStoreChanges] only the folders whose MediaStore rows changed since the last
   * pass are checked on disk, and external volumes aren't walked. It falls back to the full pass
   * when there is nothing to compare with.
   */
  suspend fun reconcileAll(onlyMediaStoreChanges: Boolean = false) =
    withContext(Dispatchers.IO) {
      // Also when the scan fails, so an ejected volume's folders still leave the lists.
      val scanRoots = refreshMountedRoots()
      // Read before the scan: a change made while it runs then differs from what gets saved.
      val volumes = MediaSyncState.capture(context)
      resetStaleVideoCaches(volumes)

      // Hidden videos aren't in MediaStore, so comparing its rows would miss them.
      val quick = onlyMediaStoreChanges && !FileFilterUtils.showHidden
      val previous = lastScan?.takeIf { (_, roots) -> quick && roots == scanRoots }?.first
      val indexed = if (previous != null) dao.getAllFolders().mapTo(HashSet()) { it.path } else emptySet()
      val result =
        if (previous != null && indexed.isNotEmpty()) {
          FolderViewScanner.scanChangedFolders(context, previous, indexed)
        } else {
          FolderViewScanner.scanAllFolders(context)
        }
      if (result == null) {
        Log.w(TAG, "Library scan failed, keeping existing index")
        return@withContext
      }
      val scanned = result.folders

      writeMutex.withLock {
        val roots = refreshMountedRoots()
        val existing = dao.getAllFolders().associateBy { it.path }
        val now = System.currentTimeMillis()

        val upserts = ArrayList<FolderIndexEntity>()
        for ((path, data) in scanned) {
          val old = existing[path]
          // The filesystem walk can't read durations (0 = unknown): keep the one worked out when the
          // folder was opened, as long as its videos look the same.
          val duration =
            if (data.totalDuration == 0L &&
              old != null &&
              old.videoCount == data.videoCount &&
              old.totalSize == data.totalSize &&
              old.lastModified == data.lastModified
            ) {
              old.totalDuration
            } else {
              data.totalDuration
            }
          if (old != null &&
            old.name == data.name &&
            old.videoCount == data.videoCount &&
            old.totalSize == data.totalSize &&
            old.totalDuration == duration &&
            old.lastModified == data.lastModified &&
            old.hasSubfolders == data.hasSubfolders
          ) {
            continue
          }
          upserts +=
            FolderIndexEntity(
              path = path,
              name = data.name,
              videoCount = data.videoCount,
              totalSize = data.totalSize,
              totalDuration = duration,
              lastModified = data.lastModified,
              hasSubfolders = data.hasSubfolders,
              // Keep the stored video rows/signature: they are revalidated the next time the
              // folder is opened, and the signature mismatch triggers a rewrite then.
              signature = old?.signature ?: "",
              videosIndexedAt = old?.videosIndexedAt ?: 0L,
              lastIndexed = now,
            )
        }

        // A folder missing from the scan is only dropped if it could be inspected. An empty scan can
        // also mean "MediaStore not ready", so then it must be confirmed gone or empty.
        val checked = result.checked
        val foundVideos = if (checked == null) scanned.isNotEmpty() else result.rows.isNotEmpty()
        val removed =
          existing.keys.filter { path ->
            // Folders a partial scan didn't look at are unchanged.
            if (path in scanned || (checked != null && path !in checked)) return@filter false
            val state = folderState(path, roots)
            state.confirmedEmpty || (state == FolderState.HAS_VIDEOS && foundVideos)
          }

        if (upserts.isNotEmpty() || removed.isNotEmpty()) {
          dao.applyChanges(upserts, removed)
          invalidateRollup()
        }
        lastScan = result to scanRoots
        Log.d(TAG, "Reconciled index: ${upserts.size} upserted, ${removed.size} removed, ${scanned.size} scanned")
      }

      // Only for volumes read in full and still mounted; without access MediaStore returns a partial list.
      ensureActive()
      if (hasStorageAccess()) {
        val roots = refreshMountedRoots()
        MediaSyncState.save(context, volumes.filter { it.root in result.completeRoots && it.root in roots })
      }
    }

  /**
   * Discards the cached videos of folders on volumes with no sync record or a new MediaStore
   * version, where stored media IDs and URIs may be wrong. The folder rows themselves are kept.
   */
  private suspend fun resetStaleVideoCaches(volumes: List<MediaSyncState.Volume>) {
    val stale =
      volumes.filter {
        MediaSyncState.isVersionStale(context, it) && "${it.name}:${it.version}" !in resetVolumeVersions
      }
    if (stale.isEmpty()) return

    writeMutex.withLock {
      val reset =
        dao
          .getAllFolders()
          .filter { row ->
            row.videosIndexedAt > 0L && stale.any { row.path == it.root || row.path.startsWith("${it.root}/") }
          }.map { it.copy(signature = "", videosIndexedAt = 0L) }
      if (reset.isNotEmpty()) dao.applyChanges(reset, emptyList())
    }
    resetVolumeVersions += stale.map { "${it.name}:${it.version}" }
  }

  /**
   * Stored folders to take off the list now: gone or without a video (deleted, renamed or moved
   * outside the app), or on an unmounted volume. Lists each folder only up to its first video, with
   * no MediaStore query or recursive walk, so it can run before the cached list is shown.
   */
  suspend fun findMissing(): Set<String> =
    withContext(Dispatchers.IO) {
      val roots = refreshMountedRoots()
      dao
        .getAllFolders()
        .map { it.path }
        .filter { path ->
          val state = folderState(path, roots)
          state.confirmedEmpty || state == FolderState.UNMOUNTED
        }.toSet()
    }

  /** Deletes the rows of [paths] that are confirmed gone or empty; the others are kept. */
  suspend fun removeFolders(paths: Set<String>) =
    withContext(Dispatchers.IO) {
      writeMutex.withLock {
        val roots = refreshMountedRoots()
        val confirmed = paths.filter { folderState(it, roots).confirmedEmpty }
        if (confirmed.isNotEmpty()) {
          dao.applyChanges(emptyList(), confirmed)
          invalidateRollup()
        }
      }
    }

  /** Checks the folder a screen is showing, and deletes its record if it is confirmed gone or empty. */
  suspend fun checkOpenFolder(folderPath: String): FolderCheck =
    withContext(Dispatchers.IO) {
      writeMutex.withLock {
        when (folderState(folderPath, refreshMountedRoots())) {
          FolderState.MISSING -> {
            removeSubtreeLocked(folderPath)
            FolderCheck.EMPTIED
          }
          FolderState.NO_VIDEOS -> {
            dao.applyChanges(emptyList(), listOf(folderPath))
            invalidateRollup()
            FolderCheck.EMPTIED
          }
          FolderState.UNMOUNTED -> FolderCheck.UNMOUNTED
          FolderState.UNKNOWN -> FolderCheck.UNREADABLE
          FolderState.HAS_VIDEOS -> FolderCheck.HAS_VIDEOS
        }
      }
    }

  private fun folderState(
    folderPath: String,
    roots: Set<String>,
  ): FolderState {
    // Without access every directory can look missing.
    if (!hasStorageAccess()) return FolderState.UNKNOWN
    if (isUnmounted(folderPath, roots)) return FolderState.UNMOUNTED
    // Without the volume list an absent folder can't be told from an ejected one.
    if (roots.isEmpty()) return FolderState.UNKNOWN

    val state = inspectDirectory(folderPath)
    // Ejected while it was being read: what was seen can't be trusted.
    if (state.confirmedEmpty && isUnmounted(folderPath, refreshMountedRoots())) return FolderState.UNMOUNTED
    return state
  }

  private fun inspectDirectory(folderPath: String): FolderState =
    try {
      val directory = File(folderPath).toPath()
      if (!Files.readAttributes(directory, BasicFileAttributes::class.java).isDirectory) {
        FolderState.MISSING
      } else {
        Files.newDirectoryStream(directory).use { entries ->
          val hasVideo =
            entries.any { isVideoName(it.fileName.toString()) && !UnfinishedVideos.isUnfinished(it.toFile()) }
          if (hasVideo) FolderState.HAS_VIDEOS else FolderState.NO_VIDEOS
        }
      }
    } catch (_: NoSuchFileException) {
      FolderState.MISSING
    } catch (_: NotDirectoryException) {
      FolderState.MISSING
    } catch (e: Exception) {
      // An access or I/O failure says nothing about what the folder holds.
      Log.w(TAG, "Could not inspect $folderPath", e)
      FolderState.UNKNOWN
    }

  private fun refreshMountedRoots(): Set<String> {
    val roots = readMountedRoots()
    if (mountedRoots.value != roots) {
      mountedRoots.value = roots
      invalidateRollup()
    }
    return roots
  }

  private fun readMountedRoots(): Set<String> {
    val mounted =
      StorageVolumeUtils.getAllStorageVolumes(context).filter {
        it.state == Environment.MEDIA_MOUNTED || it.state == Environment.MEDIA_MOUNTED_READ_ONLY
      }
    val roots =
      mounted.mapNotNull {
        if (it.isPrimary) Environment.getExternalStorageDirectory().absolutePath else StorageVolumeUtils.getVolumePath(it)
      }
    // A volume without a path would make its folders look unmounted, so the list counts as unknown.
    return if (roots.size == mounted.size) roots.toSet() else emptySet()
  }

  private fun isUnmounted(
    path: String,
    roots: Set<String>,
  ): Boolean =
    roots.isNotEmpty() &&
      path.startsWith("/storage/") &&
      roots.none { path == it || path.startsWith("$it/") }

  private fun List<FolderIndexEntity>.onMounted(roots: Set<String>) = filterNot { isUnmounted(it.path, roots) }

  private fun isVideoName(name: String): Boolean {
    if (FileFilterUtils.shouldSkipFileName(name)) return false
    val extension = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
    return extension in FileTypeUtils.VIDEO_EXTENSIONS ||
      MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension)?.startsWith("video/") == true
  }

  /** Same notion of "storage access" the browser uses: all-files access on Android 11+, else the runtime permission. */
  private fun hasStorageAccess(): Boolean =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      Environment.isExternalStorageManager()
    } else {
      ContextCompat.checkSelfPermission(context, PermissionUtils.getStoragePermission()) ==
        PackageManager.PERMISSION_GRANTED
    }

  // ---------------------------------------------------------------------------------------
  // Per-folder access
  // ---------------------------------------------------------------------------------------

  /**
   * Cached direct videos of [folderPath], or null when the folder's videos haven't been
   * indexed yet. Never touches MediaStore or the filesystem.
   */
  suspend fun getCachedVideos(folderPath: String): List<Video>? =
    withContext(Dispatchers.IO) {
      val folder = dao.getFolder(folderPath) ?: return@withContext null
      if (folder.videosIndexedAt == 0L) return@withContext null
      dao
        .getVideos(folderPath)
        .map { it.toVideo(folder.path) }
        .sortedBy { it.displayName.lowercase(Locale.getDefault()) }
    }

  /**
   * Stores freshly scanned [videos] for [folderPath]. A no-op when nothing changed
   * (same signature), so revalidating on every open costs one read and no write.
   */
  suspend fun updateFolderVideos(
    folderPath: String,
    videos: List<Video>,
  ) = withContext(Dispatchers.IO) {
    writeMutex.withLock {
      val existing = dao.getFolder(folderPath)
      if (existing == null && videos.isEmpty()) return@withLock

      // Nothing read can also mean the volume is gone or the folder can't be read: keep the row then.
      if (videos.isEmpty()) {
        val state = folderState(folderPath, refreshMountedRoots())
        if (state == FolderState.UNMOUNTED || state == FolderState.UNKNOWN) return@withLock
        if (state.confirmedEmpty) {
          dao.applyChanges(emptyList(), listOf(folderPath))
          invalidateRollup()
          return@withLock
        }
      }

      val signature = signatureOf(videos)
      // The duration is compared too: a library scan can overwrite the row's total without touching
      // its signature, and this is what puts it back.
      if (existing != null &&
        existing.videosIndexedAt > 0L &&
        existing.signature == signature &&
        existing.totalDuration == videos.sumOf { it.duration }
      ) {
        return@withLock
      }

      val now = System.currentTimeMillis()
      val folder =
        FolderIndexEntity(
          path = folderPath,
          name = File(folderPath).name,
          videoCount = videos.size,
          totalSize = videos.sumOf { it.size },
          totalDuration = videos.sumOf { it.duration },
          lastModified = videos.maxOfOrNull { it.dateModified } ?: 0L,
          hasSubfolders = existing?.hasSubfolders ?: false,
          signature = signature,
          videosIndexedAt = now,
          lastIndexed = now,
        )
      dao.replaceFolderWithVideos(folder, videos.map { it.toEntity(folderPath) })
      invalidateRollup()
    }
  }

  /** Re-reads ONE folder (live) and writes it to the index if it changed. */
  suspend fun refreshFolder(folderPath: String) =
    withContext(Dispatchers.IO) {
      if (!File(folderPath).exists()) {
        removeSubtree(folderPath)
        return@withContext
      }
      val videos = VideoScanUtils.getVideosInFolder(context, folderPath)
      updateFolderVideos(folderPath, videos)
    }

  /**
   * Refreshes only the folders affected by [paths] (folder paths or video file paths).
   */
  suspend fun refreshAffected(paths: Collection<String>) =
    withContext(Dispatchers.IO) {
      val folders =
        paths
          .mapNotNull { p ->
            val file = File(p)
            val isVideoFile = FileTypeUtils.VIDEO_EXTENSIONS.contains(file.extension.lowercase(Locale.getDefault()))
            if (isVideoFile) file.parent else p
          }.toSet()
      for (folder in folders) {
        try {
          refreshFolder(folder)
        } catch (e: Exception) {
          if (e is kotlinx.coroutines.CancellationException) throw e
          Log.w(TAG, "Failed to refresh $folder", e)
        }
      }
    }

  /** Removes a folder and everything under it, keeping any row that isn't confirmed gone or empty. */
  suspend fun removeSubtree(folderPath: String) =
    withContext(Dispatchers.IO) {
      writeMutex.withLock {
        val roots = refreshMountedRoots()
        removeSubtreeLocked(folderPath) { folderState(it, roots).confirmedEmpty }
      }
    }

  /**
   * Moves a folder's row to its new path right after a rename so lists don't flicker. The old
   * subtree is dropped; descendants and the folder's videos are re-indexed by the next
   * reconcile / the next time the folder is opened.
   */
  suspend fun renameFolder(
    oldPath: String,
    newPath: String,
  ) = withContext(Dispatchers.IO) {
    writeMutex.withLock {
      val old = dao.getFolder(oldPath)
      removeSubtreeLocked(oldPath)
      if (old != null) {
        dao.upsertFolder(
          old.copy(
            path = newPath,
            name = File(newPath).name,
            signature = "",
            videosIndexedAt = 0L,
            lastIndexed = System.currentTimeMillis(),
          ),
        )
        invalidateRollup()
      }
    }
  }

  private suspend fun removeSubtreeLocked(
    folderPath: String,
    canRemove: (String) -> Boolean = { true },
  ) {
    val prefix = folderPath.trimEnd('/') + "/"
    val paths =
      dao
        .getAllFolders()
        .map { it.path }
        .filter { (it == folderPath || it.startsWith(prefix)) && canRemove(it) }
    if (paths.isNotEmpty()) {
      dao.applyChanges(emptyList(), paths)
      invalidateRollup()
    }
  }

  /** Drops the whole index (it is rebuilt on the next use). */
  suspend fun clearAll() =
    withContext(Dispatchers.IO) {
      writeMutex.withLock {
        dao.clearAll()
        lastScan = null
        invalidateRollup()
      }
    }

  // ---------------------------------------------------------------------------------------
  // Tree view (recursive totals)
  // ---------------------------------------------------------------------------------------

  /**
   * Folders (including ancestors with no direct videos) with recursive totals, keyed by path.
   * Computed from the stored rows and kept in memory until the next write.
   */
  suspend fun rolledUp(): Map<String, RolledFolder> =
    withContext(Dispatchers.IO) {
      // First, so that a mount change drops the cached totals.
      val roots = refreshMountedRoots()
      rollupCache?.let { return@withContext it }
      seedIfEmpty()
      val startVersion = version.get()
      val computed = computeRollup(dao.getAllFolders().onMounted(roots))
      if (version.get() == startVersion) rollupCache = computed
      computed
    }

  private fun invalidateRollup() {
    version.incrementAndGet()
    rollupCache = null
  }

  private fun computeRollup(rows: List<FolderIndexEntity>): Map<String, RolledFolder> {
    if (rows.isEmpty()) return emptyMap()

    val direct = rows.associateBy { it.path }
    val allPaths = HashSet<String>(direct.keys)
    val sep = File.separatorChar

    for (path in direct.keys) {
      var current = File(path).parent
      while (current != null) {
        if (current == "/" || current.length <= 1) break
        if (!allPaths.add(current)) break // ancestors above were already added
        current = File(current).parent
      }
    }

    val childrenByParent = HashMap<String, MutableList<String>>()
    for (path in allPaths) {
      val parentSep = path.lastIndexOf(sep)
      if (parentSep > 0) {
        val parent = path.substring(0, parentSep)
        if (allPaths.contains(parent)) childrenByParent.getOrPut(parent) { mutableListOf() }.add(path)
      }
    }

    val totalCount = HashMap<String, Int>(allPaths.size)
    val totalSize = HashMap<String, Long>(allPaths.size)
    val totalDuration = HashMap<String, Long>(allPaths.size)
    val lastModified = HashMap<String, Long>(allPaths.size)
    for (path in allPaths) {
      val row = direct[path]
      totalCount[path] = row?.videoCount ?: 0
      totalSize[path] = row?.totalSize ?: 0L
      totalDuration[path] = row?.totalDuration ?: 0L
      lastModified[path] = row?.lastModified ?: 0L
    }

    // Deepest first so every child is complete before it is added to its parent.
    val sorted = allPaths.sortedByDescending { p -> p.count { it == sep } }
    for (path in sorted) {
      val parentSep = path.lastIndexOf(sep)
      if (parentSep <= 0) continue
      val parent = path.substring(0, parentSep)
      if (!allPaths.contains(parent)) continue

      totalCount[parent] = (totalCount[parent] ?: 0) + (totalCount[path] ?: 0)
      totalSize[parent] = (totalSize[parent] ?: 0L) + (totalSize[path] ?: 0L)
      totalDuration[parent] = (totalDuration[parent] ?: 0L) + (totalDuration[path] ?: 0L)
      val childLast = lastModified[path] ?: 0L
      if (childLast > (lastModified[parent] ?: 0L)) lastModified[parent] = childLast
    }

    val result = HashMap<String, RolledFolder>(allPaths.size)
    for (path in allPaths) {
      val count = totalCount[path] ?: 0
      if (count <= 0) continue
      result[path] =
        RolledFolder(
          path = path,
          name = File(path).name,
          videoCount = count,
          totalSize = totalSize[path] ?: 0L,
          totalDuration = totalDuration[path] ?: 0L,
          lastModified = lastModified[path] ?: 0L,
          hasSubfolders = childrenByParent[path]?.any { (totalCount[it] ?: 0) > 0 } == true,
        )
    }
    return result
  }

  // ---------------------------------------------------------------------------------------
  // Mapping helpers
  // ---------------------------------------------------------------------------------------

  private fun List<FolderIndexEntity>.toVideoFolders(): List<VideoFolder> =
    filter { it.videoCount > 0 }
      .map {
        VideoFolder(
          bucketId = it.path,
          name = it.name,
          path = it.path,
          videoCount = it.videoCount,
          totalSize = it.totalSize,
          totalDuration = it.totalDuration,
          lastModified = it.lastModified,
        )
      }.sortedBy { it.name.lowercase(Locale.getDefault()) }

  private fun signatureOf(videos: List<Video>): String {
    var pathHash = 0L
    var size = 0L
    var duration = 0L
    var newest = 0L
    var identity = 0L
    for (v in videos) {
      pathHash += v.path.hashCode().toLong() * 31 + v.dateModified
      // MediaStore can give an unchanged file a new ID and URI.
      identity += Objects.hash(v.path, v.id, v.uri.toString()).toLong()
      size += v.size
      duration += v.duration
      if (v.dateModified > newest) newest = v.dateModified
    }
    return "${videos.size}:$size:$duration:$newest:$pathHash:$identity"
  }

  private fun Video.toEntity(folderPath: String) =
    FolderVideoEntity(
      path = path,
      folderPath = folderPath,
      mediaId = id,
      uri = uri.toString(),
      displayName = displayName,
      size = size,
      duration = duration,
      dateModified = dateModified,
      dateAdded = dateAdded,
      mimeType = mimeType,
      width = width,
      height = height,
      fps = fps,
      hasEmbeddedSubtitles = hasEmbeddedSubtitles,
      subtitleCodec = subtitleCodec,
    )

  private fun FolderVideoEntity.toVideo(folderPath: String) =
    Video(
      id = mediaId,
      title = displayName.substringBeforeLast('.'),
      displayName = displayName,
      path = path,
      uri = Uri.parse(uri),
      duration = duration,
      durationFormatted = VideoScanUtils.formatDuration(duration),
      size = size,
      sizeFormatted = VideoScanUtils.formatFileSize(size),
      dateModified = dateModified,
      dateAdded = dateAdded,
      mimeType = mimeType,
      bucketId = folderPath,
      bucketDisplayName = File(folderPath).name,
      width = width,
      height = height,
      fps = fps,
      resolution = VideoScanUtils.formatResolution(width, height),
      hasEmbeddedSubtitles = hasEmbeddedSubtitles,
      subtitleCodec = subtitleCodec,
    )
}
