@file:androidx.annotation.OptIn(markerClass = [androidx.media3.common.util.UnstableApi::class])

package app.marlboroadvance.mpvex.ui.player

import android.content.Context
import android.os.Bundle
import androidx.media3.common.Player
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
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
  context: Context,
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
