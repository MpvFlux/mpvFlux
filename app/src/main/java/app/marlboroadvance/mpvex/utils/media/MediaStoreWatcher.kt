package app.marlboroadvance.mpvex.utils.media

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.Log
import androidx.core.content.ContextCompat
import app.marlboroadvance.mpvex.utils.storage.StorageVolumeUtils

/**
 * Live "new video" detection that replaces the old manifest MediaScanReceiver.
 *
 * Android 8+ no longer delivers MEDIA_SCANNER_* broadcasts to manifest receivers, so that
 * receiver never fired (and, being exported with no permission, any app could send it a
 * fake event). Instead this watches MediaStore's video table while the library screens
 * are visible ([start] in MainActivity.onStart, [stop] in onStop):
 *
 * - Changes are coalesced for [DEBOUNCE_MS], so a download that updates its MediaStore row
 *   many times triggers one refresh, not dozens.
 * - SD cards and USB drives being mounted or removed trigger the same refresh, since a drive
 *   MediaStore doesn't index never changes its table.
 * - Nothing is registered while the app is in the background or the player is open, so
 *   downloads finishing during playback don't make hidden lists reload.
 * - On return, the set of mounted volumes and MediaStore's generation counter (Android 11+)
 *   tell us whether anything changed while we were away, so lists only refresh when needed.
 */
object MediaStoreWatcher {
  private const val TAG = "MediaStoreWatcher"
  private const val DEBOUNCE_MS = 1_000L

  private val handler = Handler(Looper.getMainLooper())
  private val notifyRunnable = Runnable { MediaLibraryEvents.notifyChanged() }

  private var observer: ContentObserver? = null
  private var volumeReceiver: BroadcastReceiver? = null
  private var stoppedOnce = false
  private var generationAtStop = -1L
  private var volumesAtStop = emptySet<String>()

  fun start(context: Context) {
    if (observer != null || volumeReceiver != null) return
    val appContext = context.applicationContext

    if (stoppedOnce && changedWhileStopped(appContext)) {
      scheduleNotify()
    }

    watchMediaStore(appContext)
    watchVolumes(appContext)
  }

  fun stop(context: Context) {
    if (observer == null && volumeReceiver == null) return
    val appContext = context.applicationContext
    handler.removeCallbacks(notifyRunnable)
    observer?.let { runCatching { appContext.contentResolver.unregisterContentObserver(it) } }
    observer = null
    volumeReceiver?.let { runCatching { appContext.unregisterReceiver(it) } }
    volumeReceiver = null
    stoppedOnce = true
    generationAtStop = currentGeneration(appContext)
    volumesAtStop = mountedVolumes(appContext)
  }

  private fun watchMediaStore(appContext: Context) {
    val newObserver = object : ContentObserver(handler) {
      override fun onChange(selfChange: Boolean) {
        scheduleNotify()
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

  private fun watchVolumes(appContext: Context) {
    val newReceiver = object : BroadcastReceiver() {
      override fun onReceive(context: Context, intent: Intent) {
        scheduleNotify()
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

  private fun scheduleNotify() {
    handler.removeCallbacks(notifyRunnable)
    handler.postDelayed(notifyRunnable, DEBOUNCE_MS)
  }

  private fun changedWhileStopped(context: Context): Boolean {
    if (mountedVolumes(context) != volumesAtStop) return true
    // Below Android 11 there is no generation counter, so assume something changed.
    if (generationAtStop < 0) return true
    val now = currentGeneration(context)
    return now < 0 || now != generationAtStop
  }

  /** Paths of the mounted volumes, to notice a card or drive added or removed while away. */
  private fun mountedVolumes(context: Context): Set<String> =
    StorageVolumeUtils.getAllStorageVolumes(context)
      .filter { it.state == Environment.MEDIA_MOUNTED || it.state == Environment.MEDIA_MOUNTED_READ_ONLY }
      .map { StorageVolumeUtils.getVolumePath(it) ?: it.uuid.orEmpty() }
      .toSet()

  /** Sum of the generation counters of all external volumes, or -1 if unavailable. */
  private fun currentGeneration(context: Context): Long {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return -1L
    return runCatching {
      MediaStore.getExternalVolumeNames(context).sumOf { volume ->
        MediaStore.getGeneration(context, volume)
      }
    }.getOrDefault(-1L)
  }
}
