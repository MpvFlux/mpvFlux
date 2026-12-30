package app.marlboroadvance.mpvex.ui.player.controls.components.sheets

import `is`.xyz.mpv.MPVLib
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.preferences.AudioChannels
import app.marlboroadvance.mpvex.preferences.AudioPreferences
import app.marlboroadvance.mpvex.preferences.preference.collectAsState
import app.marlboroadvance.mpvex.presentation.components.SheetAction
import app.marlboroadvance.mpvex.presentation.components.SheetSectionLabel
import app.marlboroadvance.mpvex.ui.player.TrackNode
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
        track = { index, channel ->
          TrackSelectableBar(
            title = stringResource(channel.title),
            supporting = stringResource(channel.description),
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
            position = rowPosition(index, channels.size),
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
          Column {
            SheetHeader(
              title = stringResource(R.string.pref_audio),
              subtitle = if (tracks.isEmpty()) {
                null
              } else {
                pluralStringResource(R.plurals.player_track_count, tracks.size, tracks.size)
              },
              subtitleIcon = R.drawable.ic_sym_music_note,
            )
            TrackActionsRow(
              listOf(
                SheetAction(stringResource(R.string.track_action_add_track), R.drawable.ic_sym_add_fill, onClick = onAddAudioTrack),
                SheetAction(stringResource(R.string.track_action_sync_delay), R.drawable.ic_sym_more_time_fill, onClick = onOpenDelayPanel),
                SheetAction(stringResource(audioChannels.title), R.drawable.ic_sym_headphones) { isChannelSelectionMode = true },
              ),
            )
          }
        },
        track = { _, item ->
          when (item) {
            is AudioItem.Track -> {
              val node = item.node
              // "AAC · Stereo · JPN"
              val details = remember(node) {
                listOfNotNull(
                  node.codec?.takeIf { it.isNotBlank() }?.uppercase(),
                  node.audioChannels?.let { count ->
                    (node.demuxChannels ?: "${count}CH").replaceFirstChar { it.uppercase() }
                  },
                  node.lang?.takeIf { it.isNotBlank() && node.title?.contains(it, ignoreCase = true) != true }?.uppercase(),
                ).joinToString(" · ")
              }

              TrackSelectableBar(
                title = getTrackTitle(node),
                isSelected = node.isSelected,
                onClick = { onSelect(node) },
                supporting = details.ifEmpty { null },
                position = item.position,
              )
            }
            is AudioItem.Header -> {
              SheetSectionLabel(item.title)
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

private val AudioChannels.description: Int
  get() = when (this) {
    AudioChannels.Auto -> R.string.pref_audio_channels_auto_desc
    AudioChannels.AutoSafe -> R.string.pref_audio_channels_auto_safe_desc
    AudioChannels.Mono -> R.string.pref_audio_channels_mono_desc
    AudioChannels.Stereo -> R.string.pref_audio_channels_stereo_desc
    AudioChannels.ReverseStereo -> R.string.pref_audio_channels_reverse_stereo_desc
  }
