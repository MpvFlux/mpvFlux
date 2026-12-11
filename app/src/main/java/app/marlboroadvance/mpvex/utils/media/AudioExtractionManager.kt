package app.marlboroadvance.mpvex.utils.media

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import android.system.ErrnoException
import android.system.OsConstants
import android.util.Log
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.utils.storage.AudioFolderStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * Runs one audio extraction at a time in an app-wide scope, so it keeps going when the
 * screen rotates or the user navigates. UI observes [state].
 */
object AudioExtractionManager {
  private const val TAG = "AudioExtraction"
  private const val PREFS = "audio_extraction"
  private const val KEY_PENDING = "pending_output"
  private const val CANCEL_TIMEOUT_MS = 4000L

  sealed interface State {
    data object Idle : State

    /** [progress] is 0..1, or -1 when the length is unknown. */
    data class Running(val videoName: String, val progress: Float, val paused: Boolean = false) : State

    /** Cancel was requested; the partial file is being deleted. Goes back to [Idle] when done. */
    data class Cancelling(val videoName: String) : State

    /** The user stopped the extraction and the partial file is gone. Cleared by [reset]. */
    data class Cancelled(val videoName: String) : State

    data class Done(
      val fileUri: Uri,
      val fileName: String,
      val folderName: String,
      val videoName: String,
      /** Container, e.g. "M4A". */
      val format: String,
      /** Codec, e.g. "AAC". */
      val codec: String,
      /** 0 when unknown. */
      val sizeBytes: Long,
      /** 0 when unknown. */
      val durationUs: Long,
      /** "Stereo", "5.1"... empty when unknown. */
      val channels: String,
      val language: String?,
      val elapsedMs: Long,
    ) : State

    data class Error(val message: String) : State
  }

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
  private var job: Job? = null

  /** Read by the extractor loop on another thread. */
  @Volatile private var paused = false

  private val _state = MutableStateFlow<State>(State.Idle)
  val state: StateFlow<State> = _state.asStateFlow()

  /** Emits after every successful extraction (the Audio tab refreshes on it). */
  private val _finished = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
  val finished: SharedFlow<Unit> = _finished.asSharedFlow()

  /** True while extracting or while a cancel is still cleaning up. */
  val isRunning: Boolean
    get() = _state.value.let { it is State.Running || it is State.Cancelling }

  fun start(
    context: Context,
    videoUri: Uri,
    videoName: String,
    track: AudioExtractor.AudioTrack,
    outputBaseName: String,
    treeUri: Uri,
    onSuccess: () -> Unit = {},
  ) {
    if (isRunning) return
    val output = track.output ?: return
    val appContext = context.applicationContext
    paused = false
    _state.value = State.Running(videoName, if (track.durationUs > 0) 0f else -1f)
    val startedAt = SystemClock.elapsedRealtime()

    job = scope.launch {
      var outputUri: Uri? = null
      try {
        val folderName = withContext(Dispatchers.IO) { AudioFolderStore.displayName(appContext, treeUri) }

        // The Uri is stored from inside the block: if Cancel lands while the file is being
        // created, withContext would throw instead of returning it, and the new (empty) file
        // would never be deleted.
        withContext(NonCancellable + Dispatchers.IO) {
          outputUri = AudioFolderStore.createFile(appContext, treeUri, AudioFolderStore.sanitize(outputBaseName), output.extension)
            ?.also { savePending(appContext, it) }
        }
        val created = outputUri ?: throw CreateFileException()

        var lastPercent = -1
        AudioExtractor.extract(appContext, videoUri, track, created, isPaused = { paused }) { progress ->
          val percent = (progress * 100).toInt()
          if (percent != lastPercent) {
            lastPercent = percent
            // update{} so a late progress report can't overwrite Cancelling; copy() keeps `paused`.
            _state.update { if (it is State.Running) it.copy(progress = progress) else it }
          }
        }

        val entry = withContext(Dispatchers.IO) {
          // Only for the name and size shown afterwards: a failed read must not fail the extraction.
          runCatching { AudioFolderStore.list(appContext, treeUri) }.getOrNull()?.firstOrNull { it.uri == created }
        }
        // Finished: the file is complete, so it is no longer "pending".
        withContext(NonCancellable + Dispatchers.IO) { clearPending(appContext, created.toString()) }

        _state.value = State.Done(
          fileUri = created,
          fileName = entry?.name ?: "$outputBaseName.${output.extension}",
          folderName = folderName,
          videoName = videoName,
          format = output.extension.uppercase(),
          codec = track.codecLabel,
          sizeBytes = entry?.size?.toLong() ?: 0L,
          durationUs = track.durationUs,
          channels = track.channelsLabel,
          language = track.languageLabel,
          elapsedMs = SystemClock.elapsedRealtime() - startedAt,
        )
        _finished.tryEmit(Unit)
        onSuccess()
      } catch (e: CancellationException) {
        Log.d(TAG, "Extraction cancelled")
        deletePartial(appContext, outputUri)
        throw e
      } catch (e: Throwable) {
        Log.e(TAG, "Extraction failed", e)
        deletePartial(appContext, outputUri)
        // A failure caused by the user's own Cancel (e.g. a stream closing mid-write) is just a
        // cancel, not an error to show.
        if (_state.value !is State.Cancelling) _state.value = State.Error(errorMessage(appContext, e))
      } finally {
        // Whatever happened above, never leave the UI waiting on "Stopping…". Only touches
        // Cancelling, so it can't overwrite Done/Error or a newer extraction's state.
        _state.update { if (it is State.Cancelling) State.Cancelled(it.videoName) else it }
      }
    }
  }

  /** Freezes the extraction where it is (used while the "Stop?" question is shown). */
  fun pause() {
    val current = _state.value as? State.Running ?: return
    paused = true
    _state.value = current.copy(paused = true)
  }

  /** Continues a paused extraction from the same point. */
  fun resume() {
    val current = _state.value as? State.Running ?: return
    paused = false
    _state.value = current.copy(paused = false)
  }

  /** Stops the running extraction and deletes the partial file. Does nothing if not running. */
  fun cancel() {
    val current = _state.value as? State.Running ?: return
    val running = job
    if (running == null || !running.isActive) {
      // Nothing left to stop (already finished): don't wait for a cleanup that won't come.
      _state.value = State.Idle
      return
    }
    paused = false
    _state.value = State.Cancelling(current.videoName)
    running.cancel()

    // Safety net: if the extraction thread is stuck in a native/IO call and can't react to the
    // cancel, release the UI anyway. The coroutine still deletes its partial file when it
    // finally unwinds, and the pending-file marker covers the rest.
    scope.launch {
      delay(CANCEL_TIMEOUT_MS)
      val waiting = _state.value as? State.Cancelling
      if (job === running && waiting != null) {
        Log.w(TAG, "Cancel timed out after ${CANCEL_TIMEOUT_MS}ms, releasing the UI")
        _state.value = State.Cancelled(waiting.videoName)
      }
    }
  }

  /** Clears a finished/failed result. Does nothing while an extraction runs or is cancelling. */
  fun reset() {
    if (!isRunning) _state.value = State.Idle
  }

  /**
   * Deletes a file left behind when the app was killed mid-extraction. Safe to call often
   * (for example from the screen that hosts the Extract audio sheet); does nothing while an
   * extraction is running.
   */
  fun recoverInterrupted(context: Context) {
    if (isRunning) return
    val appContext = context.applicationContext
    val pending = prefs(appContext).getString(KEY_PENDING, null) ?: return
    scope.launch {
      withContext(Dispatchers.IO) {
        runCatching { AudioFolderStore.delete(appContext, Uri.parse(pending)) }
        clearPending(appContext, pending)
      }
    }
  }

  private class CreateFileException : Exception()

  private fun errorMessage(context: Context, e: Throwable): String = context.getString(
    when {
      e is CreateFileException -> R.string.audio_extract_create_failed
      e is AudioExtractor.DurationMismatchException -> R.string.audio_extract_duration_mismatch
      isOutOfSpace(e) -> R.string.audio_extract_no_space
      else -> R.string.audio_extract_failed
    },
  )

  private fun isOutOfSpace(e: Throwable): Boolean = generateSequence(e) { it.cause }.any {
    (it is ErrnoException && it.errno == OsConstants.ENOSPC) ||
      (it is IOException && it.message?.contains("No space left", ignoreCase = true) == true) ||
      (it is IOException && it.message?.contains("ENOSPC") == true)
  }

  private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

  private fun savePending(context: Context, uri: Uri) {
    prefs(context).edit().putString(KEY_PENDING, uri.toString()).commit()
  }

  /** Clears the marker only if it still points at [uri] (a newer extraction may own it). */
  private fun clearPending(context: Context, uri: String) {
    val prefs = prefs(context)
    if (prefs.getString(KEY_PENDING, null) == uri) prefs.edit().remove(KEY_PENDING).commit()
  }

  /** Deletes the partial output. Never throws, so a failed delete can't block the state reset. */
  private suspend fun deletePartial(context: Context, uri: Uri?) {
    if (uri == null) return
    withContext(NonCancellable + Dispatchers.IO) {
      runCatching { AudioFolderStore.delete(context, uri) }
        .onFailure { Log.e(TAG, "Couldn't delete partial file", it) }
      runCatching { clearPending(context, uri.toString()) }
    }
  }
}
