package app.marlboroadvance.mpvex.utils.media

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.annotation.RequiresApi
import app.marlboroadvance.mpvex.utils.storage.StorageVolumeUtils

/**
 * What the folder index was last synchronized against, per MediaStore volume.
 *
 * A generation is only comparable while the volume's version is unchanged, and a changed version
 * means media IDs may have been reassigned. Android 11+ records both, Android 10 the version only,
 * and older versions nothing. Records of unmounted volumes are never removed.
 */
object MediaSyncState {
  private const val TAG = "MediaSyncState"
  private const val PREFS_NAME = "media_sync_state"
  private const val NO_GENERATION = -1L

  data class Volume(
    val name: String,
    val root: String,
    val version: String?, // null when it couldn't be read
    val generation: Long, // NO_GENERATION below Android 11 or when it couldn't be read
  )

  /** Current values of the mounted volumes MediaStore indexes; empty below Android 10. */
  fun capture(context: Context): List<Volume> {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return emptyList()
    return runCatching { captureVolumes(context) }
      .onFailure { e -> Log.w(TAG, "Could not read MediaStore volumes", e) }
      .getOrDefault(emptyList())
  }

  @RequiresApi(Build.VERSION_CODES.Q)
  private fun captureVolumes(context: Context): List<Volume> {
    val indexed = MediaStore.getExternalVolumeNames(context)
    return StorageVolumeUtils.getAllStorageVolumes(context)
      .filter { it.state == Environment.MEDIA_MOUNTED || it.state == Environment.MEDIA_MOUNTED_READ_ONLY }
      .mapNotNull { volume ->
        val name =
          when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> volume.mediaStoreVolumeName
            volume.isPrimary -> MediaStore.VOLUME_EXTERNAL_PRIMARY
            else -> volume.uuid?.lowercase()
          }
        if (name == null || name !in indexed) return@mapNotNull null
        val root =
          if (volume.isPrimary) {
            Environment.getExternalStorageDirectory().absolutePath
          } else {
            StorageVolumeUtils.getVolumePath(volume) ?: return@mapNotNull null
          }
        Volume(
          name = name,
          root = root,
          version = runCatching { MediaStore.getVersion(context, name) }.getOrNull(),
          generation =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
              runCatching { MediaStore.getGeneration(context, name) }.getOrDefault(NO_GENERATION)
            } else {
              NO_GENERATION
            },
        )
      }
  }

  /** True if the record of [volume] is missing or was made under another MediaStore version. */
  fun isVersionStale(
    context: Context,
    volume: Volume,
  ): Boolean = volume.version != null && prefs(context).getString(versionKey(volume.name), null) != volume.version

  /**
   * True if a mounted volume differs from its record or can't be compared. Always false below
   * Android 10, where nothing is recorded.
   */
  fun hasUnsyncedChanges(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
    val prefs = prefs(context)
    return capture(context).any { volume ->
      volume.version == null ||
        prefs.getString(versionKey(volume.name), null) != volume.version ||
        (
          Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
            (
              volume.generation == NO_GENERATION ||
                prefs.getLong(generationKey(volume.name), NO_GENERATION) != volume.generation
            )
        )
    }
  }

  /** Records [volumes] as synchronized. Pass the values captured BEFORE the scan that covered them. */
  fun save(
    context: Context,
    volumes: List<Volume>,
  ) {
    val editor = prefs(context).edit()
    for (volume in volumes) {
      val version = volume.version ?: continue
      editor.putString(versionKey(volume.name), version)
      editor.putLong(generationKey(volume.name), volume.generation)
    }
    editor.apply()
  }

  private fun prefs(context: Context): SharedPreferences =
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  private fun versionKey(name: String) = "$name.version"

  private fun generationKey(name: String) = "$name.generation"
}
