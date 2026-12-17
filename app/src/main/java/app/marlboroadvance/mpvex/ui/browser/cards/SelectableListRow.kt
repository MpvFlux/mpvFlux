package app.marlboroadvance.mpvex.ui.browser.cards

import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import app.marlboroadvance.mpvex.R

/** Container colours of a browser list row: one step off the screen's surface, so groups show. */
@Composable
fun browserRowColors(): ListItemColors =
  ListItemDefaults.segmentedColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)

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
    leadingContent = leadingContent,
    trailingContent = trailingContent,
    supportingContent = supportingContent,
    content = content,
  )
}
