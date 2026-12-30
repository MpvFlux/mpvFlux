@file:OptIn(
  androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
  androidx.compose.foundation.ExperimentalFoundationApi::class,
  androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
)

package app.marlboroadvance.mpvex.ui.mediainfo

import androidx.compose.ui.res.vectorResource
import app.marlboroadvance.mpvex.ui.theme.orBlackInAmoled
import app.marlboroadvance.mpvex.ui.theme.spacing
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.ui.theme.ComponentSize
import app.marlboroadvance.mpvex.ui.theme.IconSize
import app.marlboroadvance.mpvex.ui.utils.readableContentWidth

private val TwoPaneBreakpoint = 720.dp
private const val COLLAPSED_TRACK_COUNT = 5

@Composable
internal fun MediaInfoOverview(
  details: MediaInfoDetails,
  copyActions: CopyActions,
) {
  val bottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + MaterialTheme.spacing.large
  val contentPadding = PaddingValues(top = MaterialTheme.spacing.smaller, bottom = bottomPadding)
  var audioExpanded by rememberSaveable { mutableStateOf(false) }
  var subtitlesExpanded by rememberSaveable { mutableStateOf(false) }

  BoxWithConstraints(Modifier.fillMaxSize()) {
    // The left pane is only worth its space when there's a phone card to put in it.
    if (maxWidth >= TwoPaneBreakpoint && details.decoder != null) {
      Row(Modifier.fillMaxSize()) {
        LazyColumn(
          modifier = Modifier.weight(0.42f).fillMaxHeight(),
          contentPadding = contentPadding,
        ) {
          headerItems(details)
        }
        LazyColumn(
          modifier = Modifier.weight(0.58f).fillMaxHeight(),
          contentPadding = contentPadding,
        ) {
          sectionItems(
            details = details,
            copyActions = copyActions,
            audioExpanded = audioExpanded,
            onToggleAudio = { audioExpanded = !audioExpanded },
            subtitlesExpanded = subtitlesExpanded,
            onToggleSubtitles = { subtitlesExpanded = !subtitlesExpanded },
          )
        }
      }
    } else {
      LazyColumn(
        modifier = Modifier.fillMaxSize().readableContentWidth(),
        contentPadding = contentPadding,
      ) {
        headerItems(details)
        sectionItems(
          details = details,
          copyActions = copyActions,
          audioExpanded = audioExpanded,
          onToggleAudio = { audioExpanded = !audioExpanded },
          subtitlesExpanded = subtitlesExpanded,
          onToggleSubtitles = { subtitlesExpanded = !subtitlesExpanded },
        )
      }
    }
  }
}

private fun LazyListScope.headerItems(details: MediaInfoDetails) {
  if (details.badges.isNotEmpty()) {
    item(key = "badges", contentType = "badge_row") { BadgeRow(details.badges) }
  }
  details.decoder?.let { verdict ->
    item(key = "decoder", contentType = "decoder_card") { DecoderCard(verdict) }
  }
}

private fun LazyListScope.sectionItems(
  details: MediaInfoDetails,
  copyActions: CopyActions,
  audioExpanded: Boolean,
  onToggleAudio: () -> Unit,
  subtitlesExpanded: Boolean,
  onToggleSubtitles: () -> Unit,
) {
  details.videoBlocks.forEachIndexed { blockIndex, block ->
    item(key = "video_${blockIndex}_header", contentType = "header") {
      SectionHeader(
        title = block.title,
        icon = ImageVector.vectorResource(R.drawable.ic_sym_movie_fill),
        accent = MaterialTheme.colorScheme.secondaryContainer,
        onAccent = MaterialTheme.colorScheme.onSecondaryContainer,
      )
    }
    fieldItems("video_$blockIndex", block.fields, copyActions)
  }
  if (details.audioTracks.isNotEmpty()) {
    item(key = "audio_header", contentType = "header") {
      SectionHeader(
        title = stringResource(R.string.media_info_section_audio),
        icon = ImageVector.vectorResource(R.drawable.ic_sym_music_note),
        accent = MaterialTheme.colorScheme.tertiaryContainer,
        onAccent = MaterialTheme.colorScheme.onTertiaryContainer,
        trailing = trackCount(details.audioTracks.size),
      )
    }
    trackItems("audio", details.audioTracks, audioExpanded, onToggleAudio, copyActions)
  }
  if (details.subtitleTracks.isNotEmpty()) {
    item(key = "subtitles_header", contentType = "header") {
      SectionHeader(
        title = stringResource(R.string.media_info_section_subtitles),
        icon = ImageVector.vectorResource(R.drawable.ic_sym_subtitles_fill),
        accent = MaterialTheme.colorScheme.primaryContainer,
        onAccent = MaterialTheme.colorScheme.onPrimaryContainer,
        trailing = trackCount(details.subtitleTracks.size),
      )
    }
    trackItems("subtitles", details.subtitleTracks, subtitlesExpanded, onToggleSubtitles, copyActions)
  }
  if (details.fileFields.isNotEmpty()) {
    item(key = "file_header", contentType = "header") {
      SectionHeader(
        title = stringResource(R.string.media_info_section_file),
        icon = ImageVector.vectorResource(R.drawable.ic_sym_description_fill),
        accent = MaterialTheme.colorScheme.surfaceContainerHighest,
        onAccent = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    fieldItems("file", details.fileFields, copyActions)
  }
}

/** Short values sit two to a row and wide ones get their own, keeping the original order. */
private fun gridRows(fields: List<InfoField>): List<List<InfoField>> =
  buildList {
    var pending: InfoField? = null
    fields.forEach { field ->
      val first = pending
      when {
        field.wide -> {
          first?.let { add(listOf(it)) }
          add(listOf(field))
          pending = null
        }
        first == null -> pending = field
        else -> {
          add(listOf(first, field))
          pending = null
        }
      }
    }
    pending?.let { add(listOf(it)) }
  }

private fun LazyListScope.fieldItems(
  keyPrefix: String,
  fields: List<InfoField>,
  copyActions: CopyActions,
) {
  val rows = gridRows(fields)
  rows.forEachIndexed { rowIndex, row ->
    item(key = "${keyPrefix}_$rowIndex", contentType = "field") {
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .padding(horizontal = MaterialTheme.spacing.medium)
            .padding(bottom = ListItemDefaults.SegmentedGap)
            // Both tiles take the height of the taller one.
            .height(IntrinsicSize.Max),
        horizontalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
      ) {
        row.forEachIndexed { column, field ->
          FieldTile(
            field = field,
            shape =
              gridTileShape(
                top = rowIndex == 0,
                bottom = rowIndex == rows.lastIndex,
                start = column == 0,
                end = column == row.lastIndex,
              ),
            copyActions = copyActions,
            modifier = Modifier.weight(1f).fillMaxHeight(),
          )
        }
      }
    }
  }
}

/** Segmented-list corners for a grid: rounded on the group's outer corners, tight inside. */
@Composable
internal fun gridTileShape(top: Boolean, bottom: Boolean, start: Boolean, end: Boolean): Shape {
  val outer = MaterialTheme.shapes.large
  val inner = MaterialTheme.shapes.extraSmall
  return outer.copy(
    topStart = if (top && start) outer.topStart else inner.topStart,
    topEnd = if (top && end) outer.topEnd else inner.topEnd,
    bottomEnd = if (bottom && end) outer.bottomEnd else inner.bottomEnd,
    bottomStart = if (bottom && start) outer.bottomStart else inner.bottomStart,
  )
}

@Composable
private fun FieldTile(
  field: InfoField,
  shape: Shape,
  copyActions: CopyActions,
  modifier: Modifier = Modifier,
) {
  val copyLabel = stringResource(R.string.media_info_copy)
  val copy = { copyActions.copyValue(field.label, field.value) }
  Column(
    modifier =
      modifier
        .clip(shape)
        .background(MaterialTheme.colorScheme.surfaceContainerLow.orBlackInAmoled())
        .combinedClickable(
          onClickLabel = copyLabel,
          onClick = copy,
          onLongClickLabel = copyLabel,
          onLongClick = copy,
        )
        .padding(horizontal = MaterialTheme.spacing.medium, vertical = MaterialTheme.spacing.small),
  ) {
    Text(
      text = field.label,
      style = MaterialTheme.typography.labelMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(MaterialTheme.spacing.extraSmall))
    Text(
      text = field.value,
      style =
        if (field.wide) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.titleSmallEmphasized,
      color = MaterialTheme.colorScheme.onSurface,
    )
  }
}

private fun LazyListScope.trackItems(
  keyPrefix: String,
  tracks: List<TrackRow>,
  expanded: Boolean,
  onToggle: () -> Unit,
  copyActions: CopyActions,
) {
  val shown = if (expanded) tracks else tracks.take(COLLAPSED_TRACK_COUNT)
  shown.forEachIndexed { index, track ->
    item(key = "${keyPrefix}_$index", contentType = "track") {
      TrackItem(track, index, shown.size, copyActions, Modifier.animateItem())
    }
  }
  if (tracks.size > COLLAPSED_TRACK_COUNT) {
    item(key = "${keyPrefix}_toggle", contentType = "toggle") {
      Box(Modifier.fillMaxWidth().animateItem(), contentAlignment = Alignment.Center) {
        TextButton(onClick = onToggle, shapes = ButtonDefaults.shapes()) {
          Text(
            if (expanded) {
              stringResource(R.string.media_info_show_less)
            } else {
              stringResource(R.string.media_info_show_all, tracks.size)
            },
          )
        }
      }
    }
  }
}

// ── Badges and phone card ──────────────────────────────────────────────────

@Composable
private fun BadgeRow(badges: List<InfoBadge>) {
  FlowRow(
    modifier = Modifier.fillMaxWidth().padding(horizontal = MaterialTheme.spacing.medium, vertical = MaterialTheme.spacing.smaller),
    horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
    verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
  ) {
    badges.forEach { badge ->
      Surface(
        shape = CircleShape,
        color =
          if (badge.highlighted) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.secondaryContainer,
        contentColor =
          if (badge.highlighted) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSecondaryContainer,
      ) {
        Text(
          text = badge.label,
          style = MaterialTheme.typography.labelLargeEmphasized,
          modifier = Modifier.padding(horizontal = MaterialTheme.spacing.small, vertical = MaterialTheme.spacing.smaller),
        )
      }
    }
  }
}

@Composable
private fun DecoderCard(verdict: DecoderVerdict) {
  val hardware = verdict is DecoderVerdict.Hardware
  val accent = if (hardware) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.tertiaryContainer
  val onAccent =
    if (hardware) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onTertiaryContainer

  Card(
    modifier = Modifier.fillMaxWidth().padding(horizontal = MaterialTheme.spacing.medium, vertical = MaterialTheme.spacing.smaller),
    shape = MaterialTheme.shapes.extraLarge,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow.orBlackInAmoled()),
  ) {
    Row(Modifier.padding(MaterialTheme.spacing.medium), verticalAlignment = Alignment.CenterVertically) {
      Box(
        modifier = Modifier.size(ComponentSize.containerLarge).clip(MaterialShapes.Cookie9Sided.toShape()).background(accent),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = if (hardware) ImageVector.vectorResource(R.drawable.ic_sym_memory_fill) else ImageVector.vectorResource(R.drawable.ic_sym_battery_alert_fill),
          contentDescription = null,
          modifier = Modifier.size(IconSize.medium),
          tint = onAccent,
        )
      }
      Spacer(Modifier.width(MaterialTheme.spacing.medium))
      Column(Modifier.weight(1f)) {
        Text(
          text = stringResource(R.string.media_info_phone_title),
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.height(MaterialTheme.spacing.extraSmall))
        Text(
          text =
            stringResource(if (hardware) R.string.media_info_hw_title else R.string.media_info_sw_title),
          style = MaterialTheme.typography.titleMediumEmphasized,
        )
        Spacer(Modifier.height(MaterialTheme.spacing.extraSmall))
        Text(
          text =
            when (verdict) {
              DecoderVerdict.Hardware -> stringResource(R.string.media_info_hw_body)
              is DecoderVerdict.Software -> stringResource(R.string.media_info_sw_body, verdict.reason)
            },
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

// ── Sections ───────────────────────────────────────────────────────────────

@Composable
private fun trackCount(count: Int): String = pluralStringResource(R.plurals.media_info_tracks, count, count)

@Composable
private fun SectionHeader(
  title: String,
  icon: ImageVector,
  accent: Color,
  onAccent: Color,
  trailing: String? = null,
) {
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .padding(horizontal = MaterialTheme.spacing.medium)
        .padding(top = MaterialTheme.spacing.medium, bottom = MaterialTheme.spacing.smaller),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(
      modifier = Modifier.size(ComponentSize.container).clip(CircleShape).background(accent),
      contentAlignment = Alignment.Center,
    ) {
      Icon(icon, contentDescription = null, modifier = Modifier.size(IconSize.small), tint = onAccent)
    }
    Spacer(Modifier.width(MaterialTheme.spacing.small))
    Text(
      text = title,
      style = MaterialTheme.typography.titleMediumEmphasized,
      modifier = Modifier.weight(1f).semantics { heading() },
    )
    trailing?.let {
      Text(
        text = it,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

/**
 * One track. With extra details, a tap shows or hides them and a long press copies; without, a tap
 * copies too.
 */
@Composable
private fun TrackItem(
  track: TrackRow,
  index: Int,
  count: Int,
  copyActions: CopyActions,
  modifier: Modifier = Modifier,
) {
  val expandable = track.details.isNotBlank()
  var expanded by rememberSaveable { mutableStateOf(false) }
  val chevronRotation by animateFloatAsState(
    targetValue = if (expanded) 180f else 0f,
    animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
    label = "track_chevron",
  )
  val copyLabel = stringResource(R.string.media_info_copy)
  val expandState =
    stringResource(if (expanded) R.string.media_info_expanded else R.string.media_info_collapsed)
  val copy = {
    copyActions.copyValue(
      track.headline,
      listOfNotNull(track.copyText, track.details.ifBlank { null }).joinToString(" · "),
    )
  }

  SegmentedListItem(
    onClick = if (expandable) ({ expanded = !expanded }) else copy,
    onLongClick = copy,
    onLongClickLabel = copyLabel,
    shapes = ListItemDefaults.segmentedShapes(index = index, count = count),
    colors = ListItemDefaults.segmentedColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow.orBlackInAmoled()),
    supportingContent =
      if (expandable || track.title != null || track.supporting.isNotBlank()) {
        { TrackSupportingText(track, expanded) }
      } else {
        null
      },
    trailingContent =
      if (expandable) {
        {
          Icon(
            ImageVector.vectorResource(R.drawable.ic_sym_expand_more),
            contentDescription = null,
            modifier = Modifier.graphicsLayer { rotationZ = chevronRotation },
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      } else {
        null
      },
    modifier =
      modifier
        .fillMaxWidth()
        .padding(horizontal = MaterialTheme.spacing.medium)
        .padding(bottom = ListItemDefaults.SegmentedGap)
        // Describes the tap for screen readers; the item supplies the action itself.
        .semantics {
          if (expandable) {
            stateDescription = expandState
          } else {
            onClick(label = copyLabel, action = null)
          }
        },
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Text(
        text = track.headline,
        style = MaterialTheme.typography.titleSmallEmphasized,
        modifier = Modifier.weight(1f, fill = false),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      track.tags.forEach { tag ->
        Spacer(Modifier.width(MaterialTheme.spacing.smaller))
        TrackTagChip(tag)
      }
    }
  }
}

@Composable
private fun TrackSupportingText(track: TrackRow, expanded: Boolean) {
  val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<IntSize>()
  val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
  Column {
    track.title?.let {
      Text(
        text = it,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
    }
    if (track.supporting.isNotBlank()) {
      Text(
        text = track.supporting,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    AnimatedVisibility(
      visible = expanded && track.details.isNotBlank(),
      enter = expandVertically(spatial) + fadeIn(effects),
      exit = shrinkVertically(spatial) + fadeOut(effects),
    ) {
      Text(
        text = track.details,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = MaterialTheme.spacing.extraSmall),
      )
    }
  }
}

@Composable
private fun TrackTagChip(tag: TrackTag) {
  val (label, container, content) =
    when (tag) {
      TrackTag.Default ->
        Triple(
          stringResource(R.string.media_info_tag_default),
          MaterialTheme.colorScheme.secondaryContainer,
          MaterialTheme.colorScheme.onSecondaryContainer,
        )
      TrackTag.Forced ->
        Triple(
          stringResource(R.string.media_info_tag_forced),
          MaterialTheme.colorScheme.tertiaryContainer,
          MaterialTheme.colorScheme.onTertiaryContainer,
        )
      TrackTag.ImageBased ->
        Triple(
          stringResource(R.string.media_info_tag_image),
          MaterialTheme.colorScheme.surfaceContainerHighest,
          MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
  Surface(shape = MaterialTheme.shapes.extraSmall, color = container, contentColor = content) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      modifier = Modifier.padding(horizontal = MaterialTheme.spacing.smaller, vertical = MaterialTheme.spacing.extraSmall),
    )
  }
}
