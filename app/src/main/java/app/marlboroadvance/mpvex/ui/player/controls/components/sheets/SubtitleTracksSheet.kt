package app.marlboroadvance.mpvex.ui.player.controls.components.sheets

import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.ui.player.TrackNode
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import androidx.compose.ui.semantics.Role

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
          title    = stringResource(R.string.pref_subtitles),
          trailing = if (tracks.isNotEmpty()) {
            { TrackCountPill(count = tracks.size) }
          } else {
            null
          },
        )
        // Leading: find/add (intent = "get more subs"). Trailing: configure (style/timing).
        val addLabel = stringResource(R.string.add)
        val searchLabel = stringResource(R.string.settings_search_title)
        val styleLabel = stringResource(R.string.track_action_style)
        val syncLabel = stringResource(R.string.track_action_sync)
        // Read in composition: drawables cannot be loaded inside remember.
        val addIcon = ImageVector.vectorResource(R.drawable.ic_sym_add_fill)
        val searchIcon = ImageVector.vectorResource(R.drawable.ic_sym_search_fill)
        val styleIcon = ImageVector.vectorResource(R.drawable.ic_sym_palette_fill)
        val delayIcon = ImageVector.vectorResource(R.drawable.ic_sym_more_time_fill)
        val leadingSubtitleActions = remember(addLabel, searchLabel) {
          listOf(
            TrackAction(label = addLabel,    icon = addIcon,    onClick = onAddSubtitle),
            TrackAction(label = searchLabel, icon = searchIcon, onClick = onOpenOnlineSearch),
          )
        }
        val trailingSubtitleActions = remember(styleLabel, syncLabel) {
          listOf(
            TrackAction(label = styleLabel, icon = styleIcon,  onClick = onOpenSubtitleSettings),
            TrackAction(label = syncLabel,  icon = delayIcon, onClick = onOpenSubtitleDelay),
          )
        }
        TrackActionsRow(
          leadingActions  = leadingSubtitleActions,
          trailingActions = trailingSubtitleActions,
        )
      }
    },
    track = { _, item ->
      when (item) {
        is SubtitleItem.Off -> {
          val isOffSelected = tracks.none { isSubtitleSelected(it.id) }
          TrackSelectableBar(
            id         = 0,
            title      = stringResource(R.string.player_sheets_tracks_off),
            isSelected = isOffSelected,
            onClick    = {
              // Tap "Off" → toggle whichever track is currently selected so subtitles disable
              if (!isOffSelected) {
                tracks.firstOrNull { isSubtitleSelected(it.id) }?.let { onToggleSubtitle(it.id) }
              }
            },
            badge      = {
              TrackBadge(isSelected = isOffSelected) {
                Icon(
                  imageVector        = ImageVector.vectorResource(R.drawable.ic_sym_subtitles_off_fill),
                  contentDescription = null,
                  tint               = trackBadgeContentColor(isOffSelected),
                  modifier           = Modifier.size(SheetDimens.BadgeIconSize),
                )
              }
            },
          )
        }
        is SubtitleItem.Track -> {
          val track = item.node
          val isSelected = isSubtitleSelected(track.id)
          val externalLabel = stringResource(R.string.generic_external)

          val metadata = remember(track) {
            mutableListOf<TrackMetadata>().apply {
              if (!track.codec.isNullOrBlank()) {
                add(TrackMetadata(track.codec.uppercase(), MetadataType.PRIMARY))
              }
              if (track.external == true) {
                add(TrackMetadata(externalLabel))
              }
              if (!track.lang.isNullOrBlank() && track.title?.contains(track.lang, ignoreCase = true) != true) {
                add(TrackMetadata(track.lang.uppercase()))
              }
            }
          }

          TrackSelectableBar(
            id = track.id,
            title = getTrackTitle(track),
            isSelected = isSelected,
            onClick = { onToggleSubtitle(track.id) },
            role = Role.Checkbox,
            metadata = metadata,
            position = item.position,
            trailingContent = if (track.external == true) {
              {
                FilledTonalIconButton(
                  onClick = { onRemoveSubtitle(track.id) },
                  modifier = Modifier.size(SheetDimens.TrailingActionSize),
                  colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                  ),
                  shapes = IconButtonDefaults.shapes(),
                ) {
                  Icon(
                    ImageVector.vectorResource(R.drawable.ic_sym_delete_fill),
                    contentDescription = stringResource(R.string.cd_remove_subtitle),
                    modifier = Modifier.size(SheetDimens.TrailingIconSize),
                  )
                }
              }
            } else null
          )
        }
        is SubtitleItem.Header -> {
          TrackHeaderPill(title = item.title)
        }
      }
    },
    footer = {
      // Clean bottom padding is handled by GenericTracksSheet
    },
    modifier = modifier,
  )
}
