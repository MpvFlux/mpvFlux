package app.marlboroadvance.mpvex.ui.browser.cards

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.ui.theme.orBlackInAmoled

/** Container colours of a browser list row: clearly off the screen's surface, so groups show. */
@Composable
fun browserRowColors(): ListItemColors =
  ListItemDefaults.segmentedColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.orBlackInAmoled())

/**
 * Corners of row [index] in a run of [count] browser rows: rounder on the outside of the run than
 * the library's segmented shapes, tight where rows meet.
 */
@Composable
fun browserRowShapes(index: Int, count: Int): ListItemShapes {
  val base = ListItemDefaults.segmentedShapes(index = index, count = count)
  val outer = MaterialTheme.shapes.largeIncreased
  val inner = MaterialTheme.shapes.extraSmall
  val first = index == 0
  val last = index == count - 1
  return base.copy(
    shape = inner.copy(
      topStart = if (first) outer.topStart else inner.topStart,
      topEnd = if (first) outer.topEnd else inner.topEnd,
      bottomStart = if (last) outer.bottomStart else inner.bottomStart,
      bottomEnd = if (last) outer.bottomEnd else inner.bottomEnd,
    ),
  )
}

/** Tick at the end of a row while selecting: an empty ring, or filled with a check when on. */
@Composable
fun RowSelectionMark(checked: Boolean, modifier: Modifier = Modifier) {
  val colors = MaterialTheme.colorScheme
  if (checked) {
    Surface(
      shape = CircleShape,
      color = colors.onSecondaryContainer,
      contentColor = colors.secondaryContainer,
      modifier = modifier.size(SelectionMarkSize),
    ) {
      // The row itself already reports "checked" to screen readers.
      Icon(
        imageVector = ImageVector.vectorResource(R.drawable.ic_sym_check_fill),
        contentDescription = null,
        modifier = Modifier.padding(SelectionRingWidth),
      )
    }
  } else {
    Box(modifier.size(SelectionMarkSize).border(SelectionRingWidth, colors.outline, CircleShape))
  }
}

private val SelectionMarkSize = 22.dp
private val SelectionRingWidth = 2.dp

/**
 * A [SegmentedListItem] that opens on tap and joins multi-select on long press.
 *
 * The library's `selected` overload is announced as a radio button even when nothing is being
 * selected, so this uses the plain clickable overload, draws the selected look itself and reports
 * a checkbox only while selecting. One call site in both modes keeps the row's state and motion.
 */
@Composable
fun SelectableListRow(
  isSelected: Boolean,
  inSelectionMode: Boolean,
  onClick: () -> Unit,
  onLongClick: (() -> Unit)?,
  shapes: ListItemShapes,
  modifier: Modifier = Modifier,
  colors: ListItemColors = browserRowColors(),
  verticalAlignment: Alignment.Vertical = ListItemDefaults.verticalAlignment(),
  contentPadding: PaddingValues = ListItemDefaults.ContentPadding,
  leadingContent: (@Composable () -> Unit)? = null,
  trailingContent: (@Composable () -> Unit)? = null,
  supportingContent: (@Composable () -> Unit)? = null,
  content: @Composable () -> Unit,
) {
  val rowColors = if (isSelected) {
    ListItemDefaults.segmentedColors(
      containerColor = colors.selectedContainerColor,
      contentColor = colors.selectedContentColor,
      leadingContentColor = colors.selectedLeadingContentColor,
      trailingContentColor = colors.selectedTrailingContentColor,
      overlineContentColor = colors.selectedOverlineContentColor,
      supportingContentColor = colors.selectedSupportingContentColor,
    )
  } else {
    colors
  }

  SegmentedListItem(
    onClick = onClick,
    onLongClick = onLongClick,
    onLongClickLabel = if (onLongClick != null) stringResource(R.string.select) else null,
    shapes = if (isSelected) shapes.copy(shape = shapes.selectedShape) else shapes,
    colors = rowColors,
    modifier = modifier.semantics {
      if (inSelectionMode || isSelected) {
        role = Role.Checkbox
        toggleableState = ToggleableState(isSelected)
      }
    },
    verticalAlignment = verticalAlignment,
    contentPadding = contentPadding,
    leadingContent = leadingContent,
    trailingContent = trailingContent,
    supportingContent = supportingContent,
    content = content,
  )
}
