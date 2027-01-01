@file:androidx.annotation.OptIn(markerClass = [androidx.media3.common.util.UnstableApi::class])

package app.marlboroadvance.mpvex.ui.player

import android.app.PendingIntent
import android.content.Context
import android.os.Bundle
import androidx.core.app.NotificationCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.media3.common.Player
import androidx.media3.session.CommandButton
import androidx.media3.session.CustomCommandPendingIntentBuilder
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaNotification
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionCommand
import app.marlboroadvance.mpvex.R
import com.google.common.collect.ImmutableList

/**
 * Media3's standard media notification, with all three buttons sent as custom session
 * commands. Its built-in buttons arrive as media-button events, which would make the
 * "Hardware media buttons" setting switch the notification controls off too.
 */
class PlaybackNotificationProvider(
  private val context: Context,
  notificationId: Int,
  channelId: String,
) : DefaultMediaNotificationProvider(
    context,
    DefaultMediaNotificationProvider.NotificationIdProvider { notificationId },
    channelId,
    R.string.notification_channel_name,
  ) {
  init {
    setSmallIcon(R.drawable.ic_launcher_foreground)
  }

  override fun getMediaButtons(
    session: MediaSession,
    playerCommands: Player.Commands,
    mediaButtonPreferences: ImmutableList<CommandButton>,
    showPauseButton: Boolean,
  ): ImmutableList<CommandButton> =
    ImmutableList.of(
      button(CommandButton.ICON_PREVIOUS, PREVIOUS, "Previous"),
      if (showPauseButton) {
        button(CommandButton.ICON_PAUSE, TOGGLE_PAUSE, "Pause")
      } else {
        button(CommandButton.ICON_PLAY, TOGGLE_PAUSE, "Play")
      },
      button(CommandButton.ICON_NEXT, NEXT, "Next"),
    )

  /**
   * Media3 gives the PendingIntent of every custom command a random request code, so each
   * notification update registered three new ones with the system instead of reusing them.
   * They are counted per app, across restarts, and Xiaomi devices crash the app once there
   * are too many. A button's position is its request code here, so three are reused forever.
   */
  override fun addNotificationActions(
    mediaSession: MediaSession,
    mediaButtons: ImmutableList<CommandButton>,
    builder: NotificationCompat.Builder,
    actionFactory: MediaNotification.ActionFactory,
  ): IntArray {
    mediaButtons.forEachIndexed { index, button ->
      builder.addAction(
        NotificationCompat.Action(
          IconCompat.createWithResource(context, button.iconResId),
          button.displayName,
          commandIntent(mediaSession, checkNotNull(button.sessionCommand), requestCode = index),
        ),
      )
    }
    // All three buttons are shown in the compact notification.
    return mediaButtons.indices.toList().toIntArray()
  }

  private fun commandIntent(
    session: MediaSession,
    command: SessionCommand,
    requestCode: Int,
  ): PendingIntent =
    PendingIntent.getService(
      context,
      requestCode,
      CustomCommandPendingIntentBuilder.createCustomCommandIntent(
        context,
        command,
        session.id,
        MediaPlaybackService::class.java,
      ),
      PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

  private fun button(
    icon: Int,
    command: SessionCommand,
    name: String,
  ): CommandButton =
    CommandButton
      .Builder(icon)
      .setSessionCommand(command)
      .setDisplayName(name)
      .build()

  companion object {
    val PREVIOUS = SessionCommand("app.marlboroadvance.mpvex.command.PREVIOUS", Bundle.EMPTY)
    val TOGGLE_PAUSE = SessionCommand("app.marlboroadvance.mpvex.command.TOGGLE_PAUSE", Bundle.EMPTY)
    val NEXT = SessionCommand("app.marlboroadvance.mpvex.command.NEXT", Bundle.EMPTY)
  }
}
