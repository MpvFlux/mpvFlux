@file:androidx.annotation.OptIn(markerClass = [androidx.media3.common.util.UnstableApi::class])

package app.marlboroadvance.mpvex.ui.player

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.os.Binder
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import android.view.KeyEvent
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.media3.session.MediaNotification
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.MediaStyleNotificationHelper
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import app.marlboroadvance.mpvex.R
import `is`.xyz.mpv.MPVLib
import `is`.xyz.mpv.MPVNode
import app.marlboroadvance.mpvex.preferences.GesturePreferences
import app.marlboroadvance.mpvex.preferences.PlayerPreferences
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

/**
 * Background playback service for mpv with MediaSession integration.
 */
class MediaPlaybackService :
  MediaSessionService(),
  MPVLib.EventObserver,
  KoinComponent {
  companion object {
    private const val TAG = "MediaPlaybackService"
    private const val NOTIFICATION_ID = 1
    private const val NOTIFICATION_CHANNEL_ID = "mpvex_playback_channel"

    @Volatile
    internal var thumbnail: Bitmap? = null
    
    @Volatile
    private var isServiceRunning = false

    fun createNotificationChannel(context: Context) {
      val channel =
        NotificationChannel(
          NOTIFICATION_CHANNEL_ID,
          context.getString(R.string.notification_channel_name),
          NotificationManager.IMPORTANCE_LOW,
        ).apply {
          description = context.getString(R.string.notification_channel_description)
          setShowBadge(false)
          enableLights(false)
          enableVibration(false)
        }

      (context.getSystemService(NOTIFICATION_SERVICE) as NotificationManager)
        .createNotificationChannel(channel)
    }
  }

  private val binder = MediaPlaybackBinder()
  private lateinit var player: MpvPlayer
  private lateinit var mediaSession: MediaSession
  private val playerPreferences: PlayerPreferences by inject()
  private val gesturePreferences: GesturePreferences by inject()

  private var mediaTitle = ""
  private var mediaArtist = ""

  private val mainHandler = Handler(Looper.getMainLooper())

  /**
   * Called right before the process is killed in [onTaskRemoved], so the player can save
   * the playback position synchronously. Set by PlayerActivity while it's bound.
   */
  var onTaskRemovedSave: (() -> Unit)? = null

  inner class MediaPlaybackBinder : Binder() {
    fun getService() = this@MediaPlaybackService
  }

  override fun onCreate() {
    super.onCreate()
    Log.d(TAG, "Service created")
    
    isServiceRunning = true

    // Ensure notification channel exists before starting foreground service
    createNotificationChannel(this)

    // While paused the service leaves the foreground at once but keeps its notification, so
    // the system may reclaim the memory held by mpv and the decoder. Media3 promotes it
    // again when playback resumes.
    setForegroundServiceTimeoutMs(0)
    setMediaNotificationProvider(
      PlaybackNotificationProvider(this, NOTIFICATION_ID, NOTIFICATION_CHANNEL_ID),
    )
    setupMediaSession()
    
    // Only add MPV observer if MPV is initialized
    try {
      MPVLib.addObserver(this)
      // Make sure these properties are observed, without registering them twice.
      // Calling MPVLib.observeProperty() directly added a new mpv registration every time
      // the service was created, on top of the ones the player already had, so each change
      // arrived several times (several notification rebuilds per pause). The shared
      // property flows register a property only on first use and are re-registered for
      // every new mpv instance, so reading them here is idempotent. Events still reach
      // this service through the EventObserver callbacks below.
      MPVLib.propBoolean["pause"]
      MPVLib.propString["media-title"]
      MPVLib.propString["metadata/artist"]
      MPVLib.propFloat["speed"]
      // NOTE: time-pos is intentionally NOT observed. The MediaSession reports a
      // position + playback speed once per real transition (play/pause/seek/speed) and the
      // system media controls extrapolate the elapsed time from there. Observing
      // time-pos (a sub-second DOUBLE) just to re-post the notification every second
      // is pure battery waste, especially during screen-off background audio.
      Log.d(TAG, "MPV observer registered")
    } catch (e: Exception) {
      Log.e(TAG, "Error registering MPV observer", e)
    }
  }

  // PlayerActivity binds without an action; Media3 and platform media clients use one.
  override fun onBind(intent: Intent?): IBinder? =
    if (intent?.action == null) binder else super.onBind(intent)

  override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession = mediaSession

  @SuppressLint("ForegroundServiceType")
  override fun onStartCommand(
    intent: Intent?,
    flags: Int,
    startId: Int,
  ): Int {
    Log.d(TAG, "Service starting with startId: $startId")

    // Hands media-button intents to the session callback's onMediaButtonEvent.
    super.onStartCommand(intent, flags, startId)

    intent?.let {
      // Get media info from intent extras if available
      val title = it.getStringExtra("media_title")
      val artist = it.getStringExtra("media_artist")

      if (!title.isNullOrBlank()) {
        mediaTitle = title
        mediaArtist = artist ?: ""
        Log.d(TAG, "Media info from intent: $mediaTitle")
      }
    }

    // Fallback: Read current state from MPV if not provided via intent
    if (MpvSession.isAlive && mediaTitle.isBlank()) {
      mediaTitle = MPVLib.getPropertyString("media-title") ?: ""
      mediaArtist = MPVLib.getPropertyString("metadata/artist") ?: ""
    }

    player.refresh()

    // PlayerActivity's start (no action) uses startForegroundService(), which must be followed
    // by startForeground() even if playback is paused, and Media3 only calls that for a
    // playing session. Its own notification then replaces this placeholder.
    if (intent?.action == null) {
      promoteToForeground()
      if (!player.playWhenReady) {
        runCatching { ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_DETACH) }
          .onFailure { e -> Log.e(TAG, "Error leaving foreground", e) }
      }
      triggerNotificationUpdate()
    }

    // Return START_NOT_STICKY so service doesn't restart if killed
    return START_NOT_STICKY
  }

  private fun promoteToForeground() {
    try {
      val type =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
          ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
        } else {
          0
        }
      ServiceCompat.startForeground(this, NOTIFICATION_ID, buildPlaceholderNotification(), type)
      Log.d(TAG, "Foreground service started successfully")
    } catch (e: Exception) {
      Log.e(TAG, "Error starting foreground service", e)
    }
  }

  /**
   * Replace the notification / lock-screen artwork (e.g. with a frame of the new episode)
   * without touching the title, which the media-title observer keeps up to date.
   */
  fun setArtwork(artwork: Bitmap?) {
    thumbnail = artwork
    refreshPlayer()
  }

  fun setMediaInfo(
    title: String,
    artist: String,
    thumbnail: Bitmap? = null,
  ) {
    MediaPlaybackService.thumbnail = thumbnail
    mediaTitle = title
    mediaArtist = artist
    refreshPlayer()
  }

  private fun refreshPlayer() {
    mainHandler.post { player.refresh() }
  }

  private val refreshAfterSeek = Runnable { player.refreshAfterSeek() }
  private val refreshSpeed = Runnable { player.refresh() }

  /** Runs [refresh] once for a burst of events, such as dragging the seekbar or the speed. */
  private fun postOnce(refresh: Runnable) {
    mainHandler.removeCallbacks(refresh)
    mainHandler.post(refresh)
  }

  /** Previous / next seek by the user's double-tap seek duration. */
  private fun skip(direction: Int) =
    MediaButtonHandler.seek(direction * gesturePreferences.doubleTapToSeekDuration.get(), playerPreferences)

  /** Playback actions for hardware media buttons while the session handles them. */
  private val mediaButtonActions =
    object : MediaButtonHandler.Actions {
      override fun togglePause() = MediaButtonHandler.togglePause()

      override fun setPaused(paused: Boolean) = MediaButtonHandler.setPaused(paused)

      override fun seekBy(seconds: Int) = MediaButtonHandler.seek(seconds, playerPreferences)

      override fun stop() = stopSelf()
    }

  private val playerCallbacks =
    object : MpvPlayer.Callbacks {
      override val title get() = mediaTitle.ifBlank { getString(R.string.player_unknown_video) }
      override val artist get() = mediaArtist
      override val artwork get() = thumbnail

      override fun skip(direction: Int) = this@MediaPlaybackService.skip(direction)

      override fun stopPlayback() = stopSelf()
    }

  private val sessionCallback =
    object : MediaSession.Callback {
      // The notification may only send custom commands it was granted on connecting.
      override fun onConnectAsync(
        session: MediaSession,
        controller: MediaSession.ControllerInfo,
      ): ListenableFuture<MediaSession.ConnectionResult> {
        val result = MediaSession.ConnectionResult.AcceptedResultBuilder(session, controller)
        if (session.isMediaNotificationController(controller)) {
          result.setAvailableSessionCommands(
            MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS
              .buildUpon()
              .add(PlaybackNotificationProvider.PREVIOUS)
              .add(PlaybackNotificationProvider.TOGGLE_PAUSE)
              .add(PlaybackNotificationProvider.NEXT)
              .build(),
          )
        }
        return Futures.immediateFuture(result.build())
      }

      // Notification buttons: always honoured, independent of the hardware-button setting.
      override fun onCustomCommand(
        session: MediaSession,
        controller: MediaSession.ControllerInfo,
        customCommand: SessionCommand,
        args: Bundle,
      ): ListenableFuture<SessionResult> {
        when (customCommand.customAction) {
          PlaybackNotificationProvider.PREVIOUS.customAction -> skip(-1)
          PlaybackNotificationProvider.TOGGLE_PAUSE.customAction -> MediaButtonHandler.togglePause()
          PlaybackNotificationProvider.NEXT.customAction -> skip(1)
        }
        return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
      }

      /**
       * Hardware media buttons (headset, Bluetooth, car kits) arrive here before being turned
       * into player commands. They are handled entirely by [MediaButtonHandler] so the
       * "Hardware media buttons" switch and the per-button actions in Settings → Gestures →
       * Media controls apply. Transport controls (lock screen, system media controls) don't
       * come through here and keep working.
       */
      override fun onMediaButtonEvent(
        session: MediaSession,
        controllerInfo: MediaSession.ControllerInfo,
        intent: Intent,
      ): Boolean {
        // Swiping the notification away is not a button press; Media3 stops the player.
        if (intent.hasExtra(MediaNotification.NOTIFICATION_DISMISSED_EVENT_KEY)) return false

        val keyEvent: KeyEvent? =
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_KEY_EVENT, KeyEvent::class.java)
          } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra<KeyEvent>(Intent.EXTRA_KEY_EVENT)
          }
        return keyEvent != null &&
          MediaButtonHandler.handle(keyEvent, gesturePreferences, mediaButtonActions)
      }
    }

  private fun setupMediaSession() {
    player = MpvPlayer(playerCallbacks)
    mediaSession =
      MediaSession
        .Builder(this, player)
        .setCallback(sessionCallback)
        .setSessionActivity(openPlayerIntent())
        .build()
    // No Media3 controller connects to start it, so register the session directly.
    addSession(mediaSession)
  }

  private fun openPlayerIntent(): PendingIntent {
    val openAppIntent =
      Intent(this, PlayerActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
      }
    return PendingIntent.getActivity(
      this,
      0,
      openAppIntent,
      PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
  }

  private fun buildPlaceholderNotification(): Notification =
    NotificationCompat
      .Builder(this, NOTIFICATION_CHANNEL_ID)
      .setContentTitle(mediaTitle.ifBlank { getString(R.string.player_unknown_video) })
      .setContentText(mediaArtist)
      .setSmallIcon(R.drawable.ic_launcher_foreground)
      .setContentIntent(openPlayerIntent())
      .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
      .setOnlyAlertOnce(true)
      .setStyle(MediaStyleNotificationHelper.MediaStyle(mediaSession))
      .build()

  // ==================== MPV Event Observers ====================

  override fun eventProperty(property: String) {}

  override fun eventProperty(
    property: String,
    value: Long,
  ) {}

  override fun eventProperty(
    property: String,
    value: Boolean,
  ) {
    if (property == "pause") refreshPlayer()
  }

  override fun eventProperty(
    property: String,
    value: String,
  ) {
    when (property) {
      "media-title" -> {
        if (value.isNotBlank() && value != mediaTitle) {
          mediaTitle = value
          refreshPlayer()
        }
      }
      "metadata/artist" -> {
        if (value != mediaArtist) {
          mediaArtist = value
          refreshPlayer()
        }
      }
    }
  }

  override fun eventProperty(
    property: String,
    value: Double,
  ) {
    if (property == "speed") postOnce(refreshSpeed)
  }

  override fun eventProperty(
    property: String,
    value: MPVNode,
  ) {}

  override fun event(eventId: Int, data: MPVNode) {
    when (eventId) {
      // Sent once a seek has finished and once a new file starts playing, so this also picks
      // up a duration that wasn't known yet when the title changed.
      MPVLib.MpvEvent.MPV_EVENT_PLAYBACK_RESTART -> postOnce(refreshAfterSeek)

      MPVLib.MpvEvent.MPV_EVENT_SHUTDOWN -> {
        Log.d(TAG, "MPV shutdown event received, stopping service")
        stopSelf()
      }
    }
  }

  override fun onDestroy() {
    try {
      Log.d(TAG, "Service destroyed")

      isServiceRunning = false
      mainHandler.removeCallbacksAndMessages(null)
      onTaskRemovedSave = null
      
      // Remove MPV observer safely
      try {
        MPVLib.removeObserver(this)
      } catch (e: Exception) {
        Log.e(TAG, "Error removing MPV observer", e)
      }
      
      // Stop foreground and remove notification explicitly
      try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
          stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
          @Suppress("DEPRECATION")
          stopForeground(true)
        }
      } catch (e: Exception) {
        Log.e(TAG, "Error stopping foreground", e)
      }
      
      // Cancel notification explicitly to ensure cleanup
      try {
        val notificationManager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.cancel(NOTIFICATION_ID)
      } catch (e: Exception) {
        Log.e(TAG, "Error canceling notification", e)
      }
      
      // Release media session
      try {
        mediaSession.release()
        player.release()
      } catch (e: Exception) {
        Log.e(TAG, "Error releasing media session", e)
      }
      
      // Clear thumbnail to prevent memory leak
      thumbnail = null
      
      Log.d(TAG, "Service cleanup completed")
      super.onDestroy()
    } catch (e: Exception) {
      Log.e(TAG, "Error in onDestroy", e)
      super.onDestroy()
    }
  }

  override fun onTaskRemoved(rootIntent: Intent?) {
    Log.d(TAG, "Task removed - killing playback and cleaning up service")
    try {
      // Save the playback position first: the process is killed below, so nothing that
      // runs asynchronously (like the player's usual save on exit) would get to finish.
      runCatching { onTaskRemovedSave?.invoke() }
        .onFailure { e -> Log.e(TAG, "Error saving progress on task removal", e) }

      // Kill MPV playback immediately when task is removed
      try {
        if (MpvSession.isAlive) MPVLib.command("quit")
        Log.d(TAG, "MPV quit command sent")
      } catch (e: Exception) {
        Log.e(TAG, "Error sending quit command to MPV", e)
      }
      
      // Stop foreground and remove notification when task is removed
      try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
          stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
          @Suppress("DEPRECATION")
          stopForeground(true)
        }
      } catch (e: Exception) {
        Log.e(TAG, "Error stopping foreground in onTaskRemoved", e)
      }
      
      // Cancel notification explicitly
      try {
        val notificationManager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.cancel(NOTIFICATION_ID)
      } catch (e: Exception) {
        Log.e(TAG, "Error canceling notification in onTaskRemoved", e)
      }
      
      // Clear thumbnail
      thumbnail = null
      
      // Stop the service which will trigger cleanup
      stopSelf()
      
      // Force kill the process to ensure everything stops
      android.os.Process.killProcess(android.os.Process.myPid())
    } catch (e: Exception) {
      Log.e(TAG, "Error in onTaskRemoved", e)
      // Force kill even if there's an error
      android.os.Process.killProcess(android.os.Process.myPid())
    }
    super.onTaskRemoved(rootIntent)
  }
}
