@file:androidx.annotation.OptIn(markerClass = [androidx.media3.common.util.UnstableApi::class])

package app.marlboroadvance.mpvex.ui.player

import android.graphics.Bitmap
import android.os.Looper
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.SimpleBasePlayer
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import `is`.xyz.mpv.MPVLib
import java.io.ByteArrayOutputStream

/**
 * Presents mpv to the MediaSession as a Media3 [Player]. It holds no playback state of its
 * own: every [getState] reads mpv, and [refresh] tells the session that something changed.
 * All calls happen on the main thread.
 */
class MpvPlayer(
  private val callbacks: Callbacks,
) : SimpleBasePlayer(Looper.getMainLooper()) {
  interface Callbacks {
    val title: String
    val artist: String
    val artwork: Bitmap?

    /** Previous (-1) or next (+1) from the lock screen or system media controls. */
    fun skip(direction: Int)

    fun stopPlayback()
  }

  // The encoded artwork is cached, so it is only compressed again when the bitmap changes.
  private var artworkSource: Bitmap? = null
  private var artworkBytes: ByteArray? = null

  // Set for one getState() call, so a completed seek is reported whatever its size.
  private var seekCompleted = false

  fun refresh() = invalidateState()

  /**
   * [refresh] after a seek. Media3 ignores position changes under a second unless told there
   * was a jump, so a run of short seeks while paused would otherwise never be reported.
   */
  fun refreshAfterSeek() {
    seekCompleted = true
    invalidateState()
    seekCompleted = false
  }

  override fun getState(): State {
    val commands =
      Player.Commands
        .Builder()
        .addAll(
          Player.COMMAND_PLAY_PAUSE,
          Player.COMMAND_STOP,
          Player.COMMAND_RELEASE,
          Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM,
          Player.COMMAND_SEEK_TO_PREVIOUS,
          Player.COMMAND_SEEK_TO_NEXT,
          Player.COMMAND_GET_CURRENT_MEDIA_ITEM,
          Player.COMMAND_GET_TIMELINE,
          Player.COMMAND_GET_METADATA,
        ).build()
    val state = State.Builder().setAvailableCommands(commands)

    // mpv may already be torn down while the service is stopping.
    if (!MpvSession.isAlive) return state.setPlaybackState(Player.STATE_IDLE).build()

    val paused = runCatching { MPVLib.getPropertyBoolean("pause") }.getOrNull() == true
    val durationMs = readMillis("duration")
    val positionMs = readMillis("time-pos")
    val speed =
      runCatching { MPVLib.getPropertyDouble("speed")?.toFloat() }.getOrNull()?.takeIf { it > 0f } ?: 1f

    val title = callbacks.title.ifBlank { "Unknown Video" }
    val metadata =
      MediaMetadata
        .Builder()
        .setTitle(title)
        .setDisplayTitle(title)
        .setArtist(callbacks.artist)
    encodedArtwork()?.let { metadata.setArtworkData(it, MediaMetadata.PICTURE_TYPE_FRONT_COVER) }

    val item =
      MediaItemData
        .Builder(ITEM_UID)
        .setMediaItem(MediaItem.Builder().setMediaId(ITEM_UID).build())
        .setMediaMetadata(metadata.build())
        .setDurationUs(if (durationMs > 0) durationMs * 1000 else C.TIME_UNSET)
        .setIsSeekable(true)
        .build()

    if (seekCompleted) state.setPositionDiscontinuity(Player.DISCONTINUITY_REASON_SEEK, positionMs)

    return state
      .setPlaylist(listOf(item))
      .setCurrentMediaItemIndex(0)
      .setPlaybackState(Player.STATE_READY)
      .setPlayWhenReady(!paused, Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST)
      .setPlaybackParameters(PlaybackParameters(speed))
      // The system extrapolates the position while playing, so time-pos isn't observed.
      .setContentPositionMs(
        if (paused) {
          PositionSupplier { positionMs }
        } else {
          PositionSupplier.getExtrapolating(positionMs, speed)
        },
      ).build()
  }

  override fun handleSetPlayWhenReady(playWhenReady: Boolean): ListenableFuture<*> {
    MediaButtonHandler.setPaused(!playWhenReady)
    return Futures.immediateVoidFuture()
  }

  override fun handleSeek(
    mediaItemIndex: Int,
    positionMs: Long,
    seekCommand: Int,
  ): ListenableFuture<*> {
    // There is only one item, so previous and next are told apart by the command.
    when (seekCommand) {
      Player.COMMAND_SEEK_TO_PREVIOUS -> callbacks.skip(-1)
      Player.COMMAND_SEEK_TO_NEXT -> callbacks.skip(1)
      else ->
        if (MpvSession.isAlive && positionMs != C.TIME_UNSET) {
          MPVLib.setPropertyDouble("time-pos", positionMs / 1000.0)
        }
    }
    return Futures.immediateVoidFuture()
  }

  override fun handleStop(): ListenableFuture<*> {
    callbacks.stopPlayback()
    return Futures.immediateVoidFuture()
  }

  override fun handleRelease(): ListenableFuture<*> = Futures.immediateVoidFuture()

  private fun readMillis(property: String): Long =
    runCatching { MPVLib.getPropertyDouble(property)?.times(1000)?.toLong() }.getOrNull() ?: 0L

  private fun encodedArtwork(): ByteArray? {
    val bitmap = callbacks.artwork
    if (bitmap !== artworkSource) {
      artworkSource = bitmap
      artworkBytes =
        bitmap?.let {
          runCatching {
            ByteArrayOutputStream()
              .also { out -> it.compress(Bitmap.CompressFormat.JPEG, ARTWORK_QUALITY, out) }
              .toByteArray()
          }.getOrNull()
        }
    }
    return artworkBytes
  }

  private companion object {
    const val ITEM_UID = "current"
    const val ARTWORK_QUALITY = 90
  }
}
