package app.marlboroadvance.mpvex.ui.player.controls.components.sheets

import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.animation.AnimatedContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.preferences.AudioChannels
import app.marlboroadvance.mpvex.preferences.AudioPreferences
import app.marlboroadvance.mpvex.preferences.preference.collectAsState
import app.marlboroadvance.mpvex.ui.player.TrackNode
import `is`.xyz.mpv.MPVLib
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import org.koin.compose.koinInject

sealed class AudioItem {
  data class Track(val node: TrackNode, val position: RowPosition) : AudioItem()
  data class Header(val title: String) : AudioItem()
  data object Empty : AudioItem()
}

@Composable
fun AudioTracksSheet(
  tracks: ImmutableList<TrackNode>,
  onSelect: (TrackNode) -> Unit,
  onAddAudioTrack: () -> Unit,
  onOpenDelayPanel: () -> Unit,
  modifier: Modifier = Modifier,
) {
  // Orientation branching (side sheet vs bottom sheet) lives in the shared
  // PlayerOverlayHost. The animated dismiss animates the sheet out before clearing
  // state, so e.g. picking an audio channel no longer pops the sheet instantly.
  AudioTracksSheetContent(
    tracks            = tracks,
    onSelect          = onSelect,
    onAddAudioTrack   = onAddAudioTrack,
    onOpenDelayPanel  = onOpenDelayPanel,
    onDismissRequest  = LocalOverlayDismiss.current,
    modifier          = modifier,
  )
}

/**
 * Inner content of the audio tracks sheet — the AnimatedContent swap between the
 * main view and the channel selection view. Hosted by [PlayerOverlayHost].
 */
@Composable
private fun AudioTracksSheetContent(
  tracks: ImmutableList<TrackNode>,
  onSelect: (TrackNode) -> Unit,
  onAddAudioTrack: () -> Unit,
  onOpenDelayPanel: () -> Unit,
  onDismissRequest: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val audioPreferences = koinInject<AudioPreferences>()
  val audioChannels by audioPreferences.audioChannels.collectAsState()
  var isChannelSelectionMode by remember { mutableStateOf(false) }

  AnimatedContent(
    targetState = isChannelSelectionMode,
    transitionSpec = { sheetSlideTransition(direction = if (targetState) 1 else -1) },
    label = "AudioSheetTransition"
  ) { selectionMode ->
    if (selectionMode) {
      val channels = remember { AudioChannels.entries.toImmutableList() }
      GenericTracksSheet(
        tracks = channels,
        trackKey = { it.name },
        header = {
          SheetHeader(
            title = stringResource(R.string.audio_channels),
            onBack = { isChannelSelectionMode = false },
          )
        },
        track = { channel ->
          TrackSelectableBar(
            id = channels.indexOf(channel) + 1,
            title = stringResource(channel.title),
            isSelected = audioChannels == channel,
            onClick = {
              audioPreferences.audioChannels.set(channel)
              if (channel == AudioChannels.ReverseStereo) {
                MPVLib.setPropertyString(AudioChannels.AutoSafe.property, AudioChannels.AutoSafe.value)
              } else {
                MPVLib.setPropertyString(AudioChannels.ReverseStereo.property, "")
              }
              MPVLib.setPropertyString(channel.property, channel.value)
              onDismissRequest()
            },
            position = rowPosition(channels.indexOf(channel), channels.size),
          )
        },
        modifier = modifier,
      )
    } else {
      val embeddedLabel = stringResource(R.string.track_header_embedded)
      val externalLabel = stringResource(R.string.track_header_external)
      val audioItems = remember(tracks, embeddedLabel, externalLabel) {
        val list = mutableListOf<AudioItem>()
        val internal = tracks.filter { it.external != true }
        val external = tracks.filter { it.external == true }

        if (internal.isNotEmpty()) {
          list.add(AudioItem.Header(embeddedLabel))
          list.addAll(internal.mapIndexed { i, node -> AudioItem.Track(node, rowPosition(i, internal.size)) })
        }

        if (external.isNotEmpty()) {
          list.add(AudioItem.Header(externalLabel))
          list.addAll(external.mapIndexed { i, node -> AudioItem.Track(node, rowPosition(i, external.size)) })
        }

        if (list.isEmpty()) list.add(AudioItem.Empty)

        list.toImmutableList()
      }

      GenericTracksSheet(
        tracks = audioItems,
        trackKey = { item ->
          when (item) {
            is AudioItem.Track -> "track_${item.node.id}"
            is AudioItem.Header -> "header_${item.title}"
            AudioItem.Empty -> "empty"
          }
        },
        trackContentType = { item -> item::class },
        header = {
          SheetHeader(
            title = stringResource(R.string.pref_audio),
            trailing = {
              SheetStatusBadge(
                text         = stringResource(audioChannels.title),
                onClick      = { isChannelSelectionMode = true },
                trailingIcon = ImageVector.vectorResource(R.drawable.ic_sym_keyboard_arrow_right_fill),
              )
            },
          )

          // Leading: add (intent = "get more audio"). Trailing: configure (timing).
          val addTrackLabel = stringResource(R.string.track_action_add_track)
          val syncDelayLabel = stringResource(R.string.track_action_sync_delay)
          // Read in composition: drawables cannot be loaded inside remember.
          val addIcon = ImageVector.vectorResource(R.drawable.ic_sym_add_fill)
          val delayIcon = ImageVector.vectorResource(R.drawable.ic_sym_more_time_fill)
          val leadingAudioActions = remember(addTrackLabel) {
            listOf(
              TrackAction(label = addTrackLabel, icon = addIcon, onClick = onAddAudioTrack),
            )
          }
          val trailingAudioActions = remember(syncDelayLabel) {
            listOf(
              TrackAction(label = syncDelayLabel, icon = delayIcon, onClick = onOpenDelayPanel),
            )
          }
          TrackActionsRow(
            leadingActions  = leadingAudioActions,
            trailingActions = trailingAudioActions,
          )
        },
        track = { item ->
          when (item) {
            is AudioItem.Track -> {
              val node = item.node
              val externalTag = stringResource(R.string.generic_external)
              val metadata = remember(node) {
                mutableListOf<TrackMetadata>().apply {
                  if (!node.codec.isNullOrBlank()) {
                    add(TrackMetadata(node.codec.uppercase(), MetadataType.PRIMARY))
                  }
                  if (node.audioChannels != null) {
                    add(TrackMetadata((node.demuxChannels ?: "${node.audioChannels}CH").uppercase()))
                  }
                  if (node.external == true) {
                    add(TrackMetadata(externalTag))
                  }
                  if (!node.lang.isNullOrBlank() && node.title?.contains(node.lang, ignoreCase = true) != true) {
                    add(TrackMetadata(node.lang.uppercase()))
                  }
                }
              }

              TrackSelectableBar(
                id = node.id,
                title = getTrackTitle(node),
                isSelected = node.isSelected,
                onClick = { onSelect(node) },
                metadata = metadata,
                position = item.position,
              )
            }
            is AudioItem.Header -> {
              TrackHeaderPill(title = item.title)
            }
            AudioItem.Empty -> {
              SheetEmptyState(
                icon = ImageVector.vectorResource(R.drawable.ic_sym_music_off_fill),
                title = stringResource(R.string.extract_audio_no_tracks),
              )
            }
          }
        },
        modifier = modifier,
      )
    }
  }
}
