package app.marlboroadvance.mpvex.ui.player.controls.components.sheets

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.presentation.components.SheetAction
import app.marlboroadvance.mpvex.presentation.components.SheetSectionLabel
import app.marlboroadvance.mpvex.ui.player.TrackNode
import app.marlboroadvance.mpvex.ui.theme.spacing
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

sealed class SubtitleItem {
  data object Off : SubtitleItem()
  data class Track(val node: TrackNode, val position: RowPosition) : SubtitleItem()
  data class Header(val title: String) : SubtitleItem()
}

@Composable
fun SubtitlesSheet(
  tracks: ImmutableList<TrackNode>,
  onToggleSubtitle: (Int) -> Unit,
  isSubtitleSelected: (Int) -> Boolean,
  onAddSubtitle: () -> Unit,
  onOpenSubtitleSettings: () -> Unit,
  onOpenSubtitleDelay: () -> Unit,
  onRemoveSubtitle: (Int) -> Unit,
  onOpenOnlineSearch: () -> Unit,
  modifier: Modifier = Modifier
) {
  val embeddedLabel = stringResource(R.string.track_header_embedded)
  val externalLabel = stringResource(R.string.track_header_external)
  val items = remember(tracks, embeddedLabel, externalLabel) {
    val list = mutableListOf<SubtitleItem>()
    // "Off" row sits at the very top so disabling subtitles is one tap from the top of the list.
    list.add(SubtitleItem.Off)

    val internal = tracks.filter { it.external != true }
    val external = tracks.filter { it.external == true }

    if (internal.isNotEmpty()) {
      list.add(SubtitleItem.Header(embeddedLabel))
      list.addAll(internal.mapIndexed { i, node -> SubtitleItem.Track(node, rowPosition(i, internal.size)) })
    }

    if (external.isNotEmpty()) {
      list.add(SubtitleItem.Header(externalLabel))
      list.addAll(external.mapIndexed { i, node -> SubtitleItem.Track(node, rowPosition(i, external.size)) })
    }

    list.toImmutableList()
  }

  GenericTracksSheet(
    tracks = items,
    trackContentType = { it::class },
    trackKey = { item ->
      when (item) {
        SubtitleItem.Off -> "off"
        is SubtitleItem.Track -> "track_${item.node.id}"
        is SubtitleItem.Header -> "header_${item.title}"
      }
    },
    header = {
      Column {
        SheetHeader(
          title = stringResource(R.string.pref_subtitles),
          subtitle = if (tracks.isEmpty()) {
            null
          } else {
            pluralStringResource(R.plurals.player_track_count, tracks.size, tracks.size)
          },
          subtitleIcon = R.drawable.ic_sym_subtitles_fill,
        )
        TrackActionsRow(
          listOf(
            SheetAction(stringResource(R.string.add), R.drawable.ic_sym_add_fill, onClick = onAddSubtitle),
            SheetAction(stringResource(R.string.settings_search_title), R.drawable.ic_sym_search_fill, onClick = onOpenOnlineSearch),
            SheetAction(stringResource(R.string.track_action_style), R.drawable.ic_sym_palette_fill, onClick = onOpenSubtitleSettings),
            SheetAction(stringResource(R.string.track_action_sync), R.drawable.ic_sym_more_time_fill, onClick = onOpenSubtitleDelay),
          ),
        )
      }
    },
    track = { _, item ->
      when (item) {
        is SubtitleItem.Off -> {
          val isOffSelected = tracks.none { isSubtitleSelected(it.id) }
          TrackSelectableBar(
            modifier   = Modifier.padding(top = MaterialTheme.spacing.medium),
            title      = stringResource(R.string.player_sheets_tracks_off),
            isSelected = isOffSelected,
            onClick    = {
              // Tap "Off" → toggle whichever track is currently selected so subtitles disable
              if (!isOffSelected) {
                tracks.firstOrNull { isSubtitleSelected(it.id) }?.let { onToggleSubtitle(it.id) }
              }
            },
            leading    = {
              Icon(ImageVector.vectorResource(R.drawable.ic_sym_subtitles_off_fill), contentDescription = null)
            },
          )
        }
        is SubtitleItem.Track -> {
          val track = item.node
          val isSelected = isSubtitleSelected(track.id)
          // "ASS · ENG"
          val details = remember(track) {
            listOfNotNull(
              track.codec?.takeIf { it.isNotBlank() }?.uppercase(),
              track.lang?.takeIf { it.isNotBlank() && track.title?.contains(it, ignoreCase = true) != true }?.uppercase(),
            ).joinToString(" · ")
          }

          TrackSelectableBar(
            title = getTrackTitle(track),
            isSelected = isSelected,
            onClick = { onToggleSubtitle(track.id) },
            supporting = details.ifEmpty { null },
            position = item.position,
            trailing = if (track.external == true) {
              {
                IconButton(onClick = { onRemoveSubtitle(track.id) }, shapes = IconButtonDefaults.shapes()) {
                  Icon(
                    ImageVector.vectorResource(R.drawable.ic_sym_delete_fill),
                    contentDescription = stringResource(R.string.cd_remove_subtitle),
                  )
                }
              }
            } else {
              null
            },
          )
        }
        is SubtitleItem.Header -> {
          SheetSectionLabel(item.title)
        }
      }
    },
    footer = {
      // Clean bottom padding is handled by GenericTracksSheet
    },
    modifier = modifier,
  )
}
