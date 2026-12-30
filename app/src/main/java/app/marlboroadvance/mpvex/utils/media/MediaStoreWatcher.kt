package app.marlboroadvance.mpvex.utils.media

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.Log
import androidx.core.content.ContextCompat
import app.marlboroadvance.mpvex.utils.storage.FolderIndexRepository
import app.marlboroadvance.mpvex.utils.storage.StorageVolumeUtils
import app.marlboroadvance.mpvex.utils.storage.UnfinishedVideos
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.resume

/**
 * Live "new video" detection that replaces the old manifest MediaScanReceiver.
 *
 * Android 8+ no longer delivers MEDIA_SCANNER_* broadcasts to manifest receivers, so that
 * receiver never fired (and, being exported with no permission, any app could send it a
 * fake event). Instead this watches MediaStore's video table while the library screens
 * are visible ([start] in MainActivity.onStart, [stop] in onStop):
 *
 * - Changes are coalesced for [DEBOUNCE_MS], so a download that updates its MediaStore row
 *   many times triggers one refresh, not dozens. That refresh only re-reads the folders whose
 *   MediaStore rows changed.
 * - SD cards and USB drives being mounted or removed trigger a full refresh, since a drive
 *   MediaStore doesn't index never changes its table.
 * - Nothing is registered while the app is in the background or the player is open, so
 *   downloads finishing during playback don't make hidden lists reload.
 * - While unfinished downloads are hidden, they are checked every [UNFINISHED_CHECK_MS] so each one
 *   shows up once it is complete, even if the app that downloaded it doesn't tell MediaStore.
 * - On start, each volume's MediaStore version and generation are compared with what the folder
 *   index was last synchronized against ([MediaSyncState]), so lists only refresh when needed.
 */
object MediaStoreWatcher {
  private const val TAG = "MediaStoreWatcher"
  private const val DEBOUNCE_MS = 1_000L
  private const val UNFINISHED_CHECK_MS = 5_000L
  private const val MEDIA_SCAN_TIMEOUT_MS = 5_000L

  private val handler = Handler(Looper.getMainLooper())
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private var unfinishedCheck: Job? = null
  // True when more than MediaStore rows may have changed since the last notification.
  private var fullScanNeeded = false
  private val notifyRunnable =
    Runnable {
      if (fullScanNeeded) MediaLibraryEvents.notifyChanged() else MediaLibraryEvents.notifyMediaStoreChanged()
      fullScanNeeded = false
    }

  private var observer: ContentObserver? = null
  private var volumeReceiver: BroadcastReceiver? = null
  private var stoppedOnce = false
  private var volumesAtStop = emptySet<String>()

  fun start(context: Context) {
    if (observer != null || volumeReceiver != null) return
    val appContext = context.applicationContext

    watchMediaStore(appContext)
    watchVolumes(appContext)
    watchUnfinished(appContext)

    // Checked after registering, so a change can't slip in between.
    if (needsRefresh(appContext)) {
      scheduleNotify(fullScan = true)
    }
  }

  fun stop(context: Context) {
    if (observer == null && volumeReceiver == null) return
    val appContext = context.applicationContext
    handler.removeCallbacks(notifyRunnable)
    unfinishedCheck?.cancel()
    unfinishedCheck = null
    observer?.let { val _ = runCatching { appContext.contentResolver.unregisterContentObserver(it) } }
    observer = null
    volumeReceiver?.let { val _ = runCatching { appContext.unregisterReceiver(it) } }
    volumeReceiver = null
    stoppedOnce = true
    volumesAtStop = mountedVolumes(appContext)
  }

  private fun watchMediaStore(appContext: Context) {
    val newObserver = object : ContentObserver(handler) {
      override fun onChange(selfChange: Boolean) {
        scheduleNotify(fullScan = false)
      }
    }
    runCatching {
      appContext.contentResolver.registerContentObserver(
        MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
        true,
        newObserver,
      )
    }.onSuccess {
      observer = newObserver
    }.onFailure { e ->
      Log.w(TAG, "Could not watch MediaStore", e)
    }
  }

  private fun watchUnfinished(appContext: Context) {
    unfinishedCheck?.cancel()
    unfinishedCheck =
      scope.launch {
        UnfinishedVideos.hasHidden.collectLatest { hasHidden ->
          while (hasHidden) {
            // Not cancelled halfway: a finished video is only reported once.
            withContext(NonCancellable) { showFinished(appContext) }
            delay(UNFINISHED_CHECK_MS)
          }
        }
      }
  }

  private suspend fun showFinished(appContext: Context) {
    try {
      val finished = UnfinishedVideos.takeFinished()
      if (finished.isEmpty()) return
      // MediaStore may have read the file while it was incomplete, without a duration.
      val _ = withTimeoutOrNull(MEDIA_SCAN_TIMEOUT_MS) { scanFiles(appContext, finished.map { it.path }) }
      val folders = finished.mapNotNullTo(HashSet()) { it.parent }
      FolderIndexRepository.get().refreshAffected(folders)
      MediaLibraryEvents.notifyChanged(folders)
    } catch (e: Exception) {
      Log.w(TAG, "Could not check the unfinished videos", e)
    }
  }

  private suspend fun scanFiles(
    appContext: Context,
    paths: List<String>,
  ) = suspendCancellableCoroutine<Unit> { continuation ->
    val remaining = AtomicInteger(paths.size)
    MediaScannerConnection.scanFile(appContext, paths.toTypedArray(), null) { _, _ ->
      if (remaining.decrementAndGet() == 0 && continuation.isActive) continuation.resume(Unit)
    }
  }

  private fun watchVolumes(appContext: Context) {
    val newReceiver = object : BroadcastReceiver() {
      override fun onReceive(context: Context, intent: Intent) {
        scheduleNotify(fullScan = true)
      }
    }
    val filter = IntentFilter().apply {
      addAction(Intent.ACTION_MEDIA_MOUNTED)
      addAction(Intent.ACTION_MEDIA_UNMOUNTED)
      // Sent while the volume is still mounted; UNMOUNTED follows and restarts the debounce.
      addAction(Intent.ACTION_MEDIA_EJECT)
      // Pulled out without ejecting.
      addAction(Intent.ACTION_MEDIA_REMOVED)
      addAction(Intent.ACTION_MEDIA_BAD_REMOVAL)
      // Volume broadcasts carry the mount point as a file URI and don't match without this.
      addDataScheme("file")
    }
    runCatching {
      ContextCompat.registerReceiver(appContext, newReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
    }.onSuccess {
      volumeReceiver = newReceiver
    }.onFailure { e ->
      Log.w(TAG, "Could not watch storage volumes", e)
    }
  }

  private fun scheduleNotify(fullScan: Boolean) {
    if (fullScan) fullScanNeeded = true
    handler.removeCallbacks(notifyRunnable)
    handler.postDelayed(notifyRunnable, DEBOUNCE_MS)
  }

  private fun needsRefresh(context: Context): Boolean {
    if (stoppedOnce) {
      // Below Android 11 there is no generation counter, so assume something changed.
      if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return true
      // Also covers drives MediaStore doesn't index.
      if (mountedVolumes(context) != volumesAtStop) return true
    }
    return MediaSyncState.hasUnsyncedChanges(context)
  }

  /** Paths of the mounted volumes, to notice a card or drive added or removed while away. */
  private fun mountedVolumes(context: Context): Set<String> =
    StorageVolumeUtils.getAllStorageVolumes(context)
      .filter { it.state == Environment.MEDIA_MOUNTED || it.state == Environment.MEDIA_MOUNTED_READ_ONLY }
      .map { StorageVolumeUtils.getVolumePath(it) ?: it.uuid.orEmpty() }
      .toSet()
}
