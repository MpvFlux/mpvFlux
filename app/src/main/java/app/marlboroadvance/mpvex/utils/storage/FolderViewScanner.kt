package app.marlboroadvance.mpvex.utils.storage

import android.content.Context
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import app.marlboroadvance.mpvex.domain.media.model.VideoFolder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.koin.java.KoinJavaComponent
import java.io.File
import java.util.Locale

/**
 * Folder View Scanner - library-wide scan used to SEED / RECONCILE the persistent folder index.
 *
 * Opening a folder never calls this; only [FolderIndexRepository.seedIfEmpty] and
 * [FolderIndexRepository.reconcileAll] do. Results are not cached here any more: the
 * persistent index in Room is the cache.
 */
object FolderViewScanner {
    private const val TAG = "FolderViewScanner"

    /**
     * Kept for source compatibility. There is no in-memory cache to clear any more;
     * use [FolderIndexRepository] to invalidate folders.
     */
    @Suppress("unused")
    fun clearCache() {
    }

    /**
     * Folder metadata (direct children only)
     */
    data class FolderData(
        val path: String,
        val name: String,
        val videoCount: Int,
        val totalSize: Long,
        val totalDuration: Long,
        val lastModified: Long,
        val hasSubfolders: Boolean = false
    )

    /**
     * Helper data class for folder stats during scanning
     */
    private data class FolderStats(
        var count: Int = 0,
        var size: Long = 0L,
        var duration: Long = 0L,
        var lastModified: Long = 0L
    )

    /**
     * Get all video folders for folder list view. Served from the persistent index
     * (seeded on first use). Kept for source compatibility.
     */
    suspend fun getAllVideoFolders(context: Context): List<VideoFolder> =
        KoinJavaComponent.get<FolderIndexRepository>(FolderIndexRepository::class.java).getVideoFolders()

    /**
     * Summary of one folder's MediaStore rows, whether or not the files still exist. Two equal
     * summaries mean MediaStore reports nothing new for the folder.
     */
    data class RowSummary(
        val count: Int,
        val hash: Long,
        val hasSubfolders: Boolean
    )

    /**
     * Result of [scanAllFolders] or [scanChangedFolders]. [completeRoots] are the volumes that
     * were read in full and [rows] summarizes every folder in MediaStore. [checked] holds the
     * folders that were looked at, or null when that was the whole library.
     */
    data class ScanResult(
        val folders: Map<String, FolderData>,
        val completeRoots: Set<String>,
        val rows: Map<String, RowSummary>,
        val checked: Set<String>? = null
    )

    /**
     * Library-wide scan: MediaStore plus a filesystem walk of external volumes.
     * Returns null when MediaStore could not be queried, so callers never treat a
     * failed scan as "the library is empty".
     */
    suspend fun scanAllFolders(context: Context): ScanResult? = withContext(Dispatchers.IO) {
        val allFolders = mutableMapOf<String, FolderData>()
        val rows = scanMediaStoreImmediateChildren(context, allFolders) { true } ?: return@withContext null
        val completeRoots = scanExternalVolumes(context, allFolders).toMutableSet()
        val primaryStorage = Environment.getExternalStorageDirectory()
        // The primary volume is covered by MediaStore alone, unless hidden videos are shown:
        // MediaStore never lists those.
        if (FileFilterUtils.showHidden) scanDirectoryRecursive(primaryStorage, allFolders, maxDepth = 20)
        completeRoots += primaryStorage.absolutePath
        UnfinishedVideos.save()
        ScanResult(allFolders, completeRoots, rows)
    }

    /**
     * Compares MediaStore with [previous], the rows of the last scan, and checks files on disk only
     * in folders whose rows changed or that aren't in [indexedFolders]. External volumes aren't
     * walked. Returns null when MediaStore could not be queried.
     */
    suspend fun scanChangedFolders(
        context: Context,
        previous: ScanResult,
        indexedFolders: Set<String>
    ): ScanResult? = withContext(Dispatchers.IO) {
        val folders = mutableMapOf<String, FolderData>()
        val checked = mutableSetOf<String>()
        val rows = scanMediaStoreImmediateChildren(context, folders) { (path, summary) ->
            val changed = previous.rows[path] != summary || path !in indexedFolders
            if (changed) checked += path
            changed
        } ?: return@withContext null

        // Nothing left in MediaStore. On an external volume the folder can still hold videos that
        // MediaStore doesn't index, which the full scan would find on disk.
        checked += previous.rows.keys - rows.keys
        val primaryRoot = Environment.getExternalStorageDirectory().absolutePath
        for (path in checked - folders.keys) {
            val directory = File(path)
            if (!path.startsWith("$primaryRoot/") && !FileFilterUtils.shouldSkipFolder(directory)) {
                scanDirectoryRecursive(directory, folders, maxDepth = 1)
            }
        }
        UnfinishedVideos.save()
        ScanResult(folders, previous.completeRoots, rows, checked)
    }

    private class VideoRow(
        val path: String,
        val size: Long,
        val duration: Long,
        val dateModified: Long
    )

    /**
     * Scan MediaStore for all videos and build the folder map (immediate children only) of the
     * folders [shouldCheck] accepts; only their files are checked on disk.
     * Returns the row summary of every folder, or null if the query failed.
     */
    private fun scanMediaStoreImmediateChildren(
        context: Context,
        folders: MutableMap<String, FolderData>,
        shouldCheck: (Map.Entry<String, RowSummary>) -> Boolean
    ): Map<String, RowSummary>? {
        val projection = arrayOf(
            MediaStore.Video.Media.DATA,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.DATE_MODIFIED
        )
        
        try {
            val result = context.contentResolver.query(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                projection,
                null,
                null,
                null
            ) ?: return null
            return result.use { cursor ->
                val dataColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATA)
                val sizeColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
                val durationColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
                val dateColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_MODIFIED)
                
                val rowsByFolder = mutableMapOf<String, MutableList<VideoRow>>()
                while (cursor.moveToNext()) {
                    val videoPath = cursor.getString(dataColumn) ?: continue
                    val folderPath = File(videoPath).parent ?: continue
                    rowsByFolder.getOrPut(folderPath) { mutableListOf() } += VideoRow(
                        path = videoPath,
                        size = cursor.getLong(sizeColumn),
                        duration = cursor.getLong(durationColumn),
                        dateModified = cursor.getLong(dateColumn)
                    )
                }

                val parents = rowsByFolder.keys.mapNotNullTo(HashSet()) { File(it).parent }
                val summaries = rowsByFolder.mapValues { (folderPath, rows) ->
                    RowSummary(rows.size, hashOf(rows), hasSubfolders = folderPath in parents)
                }

                for (entry in summaries) {
                    if (!shouldCheck(entry)) continue
                    val folderPath = entry.key
                    val stats = FolderStats()
                    for (row in rowsByFolder.getValue(folderPath)) {
                        val file = File(row.path)
                        if (!file.exists() || UnfinishedVideos.isUnfinished(file)) continue
                        stats.count += 1
                        stats.size += row.size
                        stats.duration += row.duration
                        if (row.dateModified > stats.lastModified) {
                            stats.lastModified = row.dateModified
                        }
                    }
                    if (stats.count == 0) continue

                    folders[folderPath] = FolderData(
                        path = folderPath,
                        name = File(folderPath).name,
                        videoCount = stats.count,
                        totalSize = stats.size,
                        totalDuration = stats.duration,
                        lastModified = stats.lastModified,
                        hasSubfolders = entry.value.hasSubfolders
                    )
                }
                summaries
            }
        } catch (e: Exception) {
            Log.e(TAG, "MediaStore scan error", e)
            return null
        }
    }
    
    /** Hash of a folder's rows that doesn't depend on the order MediaStore returns them in. */
    private fun hashOf(rows: List<VideoRow>): Long =
        rows.sumOf { row ->
            var hash = row.path.hashCode().toLong()
            hash = hash * 1_000_003L + row.size
            hash = hash * 1_000_003L + row.duration
            hash * 1_000_003L + row.dateModified
        }

    /**
     * Scan external volumes (USB OTG, SD cards) via filesystem.
     * Returns the roots of the volumes that were read without errors.
     */
    private fun scanExternalVolumes(
        context: Context,
        folders: MutableMap<String, FolderData>
    ): Set<String> {
        val completeRoots = mutableSetOf<String>()
        try {
            val externalVolumes = StorageVolumeUtils.getExternalStorageVolumes(context)

            for (volume in externalVolumes) {
                val volumePath = StorageVolumeUtils.getVolumePath(volume)
                if (volumePath == null) {
                    continue
                }
                
                val volumeDir = File(volumePath)
                if (!volumeDir.exists() || !volumeDir.canRead()) {
                    continue
                }
                
                if (scanDirectoryRecursive(volumeDir, folders, maxDepth = 20)) {
                    completeRoots += volumePath
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "External volume scan error", e)
        }
        return completeRoots
    }
    
    /**
     * Recursively scan directory for videos. Returns false if any part couldn't be read.
     */
    private fun scanDirectoryRecursive(
        directory: File,
        folders: MutableMap<String, FolderData>,
        maxDepth: Int,
        currentDepth: Int = 0
    ): Boolean {
        if (currentDepth >= maxDepth) return true
        if (!directory.exists() || !directory.canRead() || !directory.isDirectory) return false

        var complete = true
        try {
            val files = directory.listFiles() ?: return false

            val videoFiles = mutableListOf<File>()
            val subdirectories = mutableListOf<File>()
            
            for (file in files) {
                try {
                    when {
                        file.isDirectory -> {
                            if (!FileFilterUtils.shouldSkipFolder(file)) {
                                subdirectories.add(file)
                            }
                        }
                        file.isFile && !FileFilterUtils.shouldSkipFile(file) -> {
                            val extension = file.extension.lowercase(Locale.getDefault())
                            if (FileTypeUtils.VIDEO_EXTENSIONS.contains(extension) &&
                                !UnfinishedVideos.isUnfinished(file)
                            ) {
                                videoFiles.add(file)
                            }
                        }
                    }
                } catch (e: SecurityException) {
                    complete = false
                    continue
                }
            }
            
            // Add folder if it has videos
            if (videoFiles.isNotEmpty()) {
                val folderPath = directory.absolutePath
                
                // Skip if already from MediaStore, unless the walk found videos it left out
                val known = folders[folderPath]
                if (known == null || (FileFilterUtils.showHidden && videoFiles.size > known.videoCount)) {
                    var totalSize = 0L
                    var lastModified = 0L
                    
                    for (video in videoFiles) {
                        totalSize += video.length()
                        val modified = video.lastModified()
                        if (modified > lastModified) {
                            lastModified = modified
                        }
                    }
                    
                    folders[folderPath] = FolderData(
                        path = folderPath,
                        name = directory.name,
                        videoCount = videoFiles.size,
                        totalSize = totalSize,
                        totalDuration = 0L, // Duration not available from filesystem
                        lastModified = lastModified / 1000,
                        hasSubfolders = subdirectories.isNotEmpty()
                    )
                }
            }
            
            // Recurse into subdirectories
            for (subdir in subdirectories) {
                if (!scanDirectoryRecursive(subdir, folders, maxDepth, currentDepth + 1)) complete = false
            }
        } catch (e: Exception) {
            Log.w(TAG, "Error scanning: ${directory.absolutePath}", e)
            complete = false
        }
        return complete
    }
}
