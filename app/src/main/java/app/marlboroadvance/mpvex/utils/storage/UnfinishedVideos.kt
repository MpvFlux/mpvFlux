package app.marlboroadvance.mpvex.utils.storage

import android.content.Context
import android.system.ErrnoException
import android.system.Os
import android.system.StructStat
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.koin.java.KoinJavaComponent
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.util.concurrent.ConcurrentHashMap

/**
 * Finds videos that are still downloading, or whose download stopped halfway, so the library can
 * leave them out.
 *
 * Files found complete are remembered until their size or modification time changes, also across
 * restarts, so a scan normally costs one stat per video. The files left out are kept in memory;
 * [takeFinished] tells which of them have been completed since.
 */
object UnfinishedVideos {
  private const val TAG = "UnfinishedVideos"

  /** A file changed this recently is taken to be still in use by the app that writes it. */
  private const val WRITING_WINDOW_MS = 15_000L

  /** Files changed longer ago aren't sampled, so the first scan of a large library stays short. */
  private const val SAMPLING_WINDOW_MS = 30L * 24 * 60 * 60 * 1000

  /** Complete files can have small holes too, such as the space Android's camera reserves. */
  private const val MAX_HOLES = 1024L * 1024

  private const val STAT_BLOCK_SIZE = 512L
  private const val PENDING_PREFIX = ".pending-"
  private val SIDECAR_SUFFIXES = listOf(".aria2", ".part")

  private const val CACHE_FILE = "complete_videos"
  private const val MAX_REMEMBERED = 100_000

  // Value for a hidden file that must be checked again even if it doesn't change.
  private const val CHECK_AGAIN = 0L

  private val complete: MutableSet<Long> by lazy { ConcurrentHashMap.newKeySet<Long>().apply { addAll(readSaved()) } }

  @Volatile
  private var hasUnsaved = false

  // Path to the state it was last checked in.
  private val hidden = ConcurrentHashMap<String, Long>()

  private val _hasHidden = MutableStateFlow(false)

  /** True while at least one video is left out of the library. */
  val hasHidden: StateFlow<Boolean> = _hasHidden

  /** Reads the file, so not for the main thread. False when it can't be told. */
  fun isUnfinished(file: File): Boolean {
    val path = file.absolutePath
    val state =
      try {
        check(file, Os.stat(path))
      } catch (_: ErrnoException) {
        null
      } catch (e: IOException) {
        Log.w(TAG, "Could not check $path", e)
        null
      }
    // One that is complete now stays until takeFinished() reports it, whoever notices first.
    if (state != null) {
      hidden[path] = state
      _hasHidden.value = true
    }
    return state != null
  }

  /** Checks the hidden videos again and returns, once, those that are complete now. */
  fun takeFinished(): List<File> {
    val finished = hidden.keys.map(::File).filter { !isUnfinished(it) }
    finished.forEach { hidden.remove(it.absolutePath) }
    _hasHidden.value = hidden.isNotEmpty()
    return finished.filter { it.exists() }
  }

  /** Remembers the files found complete for the next start of the app. */
  fun save() {
    if (!hasUnsaved) return
    hasUnsaved = false
    if (complete.size > MAX_REMEMBERED) complete.clear()
    try {
      val target = cacheFile()
      val temp = File(target.path + ".tmp")
      DataOutputStream(temp.outputStream().buffered()).use { out -> complete.forEach(out::writeLong) }
      if (!temp.renameTo(target)) temp.delete()
    } catch (e: IOException) {
      Log.w(TAG, "Could not save the checked videos", e)
    }
  }

  /** Null if the file is complete, otherwise what to store in [hidden]. */
  private fun check(
    file: File,
    stat: StructStat,
  ): Long? {
    if (file.name.startsWith(PENDING_PREFIX)) return CHECK_AGAIN
    val now = System.currentTimeMillis()
    // Seconds, as everywhere in the library; a time in the future is ignored.
    val age = now - stat.st_mtime * 1000
    if (age in 0 until WRITING_WINDOW_MS) return CHECK_AGAIN

    val fingerprint = fingerprint(file.path, stat.st_size, stat.st_mtime)
    if (fingerprint in complete) return null
    val state = fingerprint * 31 + stat.st_blocks
    if (hidden[file.absolutePath] == state) return state

    if (SIDECAR_SUFFIXES.any { File(file.path + it).exists() }) return CHECK_AGAIN
    if (hasHoles(stat)) return state
    val isMissingData =
      RandomAccessFile(file, "r").use {
        VideoFileCheck.isMissingData(it, sampleContent = age < SAMPLING_WINDOW_MS)
      }
    if (isMissingData) return state

    complete += fingerprint
    hasUnsaved = true
    return null
  }

  /**
   * Torrent apps give a file its full size at once and fill it in piece by piece. Until then it
   * takes up less storage than its size. Zero blocks can also mean the drive doesn't report them.
   */
  private fun hasHoles(stat: StructStat): Boolean =
    stat.st_blocks > 0 && stat.st_size - stat.st_blocks * STAT_BLOCK_SIZE > MAX_HOLES

  private fun fingerprint(
    path: String,
    size: Long,
    modified: Long,
  ): Long {
    var hash = 1125899906842597L
    for (char in path) hash = hash * 31 + char.code
    hash = hash * 1_000_003L + size
    return hash * 1_000_003L + modified
  }

  private fun cacheFile() = File(KoinJavaComponent.get<Context>(Context::class.java).cacheDir, CACHE_FILE)

  private fun readSaved(): List<Long> =
    try {
      val file = cacheFile()
      if (!file.exists()) {
        emptyList()
      } else {
        DataInputStream(file.inputStream().buffered()).use { input ->
          List((file.length() / Long.SIZE_BYTES).toInt()) { input.readLong() }
        }
      }
    } catch (e: IOException) {
      Log.w(TAG, "Could not read the checked videos", e)
      emptyList()
    }
}
