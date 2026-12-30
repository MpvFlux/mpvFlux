@file:OptIn(
  ExperimentalMaterial3Api::class,
  ExperimentalMaterial3ExpressiveApi::class,
  ExperimentalFoundationApi::class,
)

package app.marlboroadvance.mpvex.ui.browser.sheets

import androidx.compose.ui.res.vectorResource
import app.marlboroadvance.mpvex.presentation.components.sheetContainerColor
import app.marlboroadvance.mpvex.ui.theme.spacing
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.ui.browser.dialogs.VisibilityToggle

// ── Layout constants ──
private const val SortColumns = 4
// Above this font scale the sort types use two rows so their labels stay readable.
private const val LargeFontScale = 1.15f
private const val LargeFontSortColumns = 2
// Fits a two-line label, so every sort type keeps the same height.
private val SortTypeMinHeight = 76.dp
private val SortTypeOuterCorner = 24.dp
private val SortTypeInnerCorner = 8.dp
private val OrderButtonMinHeight = 48.dp
private val MinLabelSize = 10.sp

/**
 * A single sort choice. [key] is the stable identifier passed back through
 * [SortBottomSheet]'s callbacks; [label] is the localized text shown to the user.
 */
@Immutable
data class SortOption(
  val key: String,
  val label: String,
  val icon: ImageVector? = null,
)

/**
 * Localized names for each sort direction. Resolved during composition so the
 * non-composable [SortBottomSheet] getLabelForType lambdas can use them.
 */
@Immutable
class SortOrderLabels(
  val oldest: String,
  val newest: String,
  val smallest: String,
  val largest: String,
  val fewest: String,
  val most: String,
  val shortest: String,
  val longest: String,
  val asc: String,
  val desc: String,
  val aToZ: String,
  val zToA: String,
)

@Composable
fun rememberSortOrderLabels(): SortOrderLabels {
  val oldest = stringResource(R.string.sort_oldest)
  val newest = stringResource(R.string.sort_newest)
  val smallest = stringResource(R.string.sort_smallest)
  val largest = stringResource(R.string.sort_largest)
  val fewest = stringResource(R.string.sort_fewest)
  val most = stringResource(R.string.sort_most)
  val shortest = stringResource(R.string.sort_shortest)
  val longest = stringResource(R.string.sort_longest)
  val asc = stringResource(R.string.sort_asc)
  val desc = stringResource(R.string.sort_desc)
  val aToZ = stringResource(R.string.sort_a_to_z)
  val zToA = stringResource(R.string.sort_z_to_a)
  return remember(oldest, newest, smallest, largest, fewest, most, shortest, longest, asc, desc, aToZ, zToA) {
    SortOrderLabels(oldest, newest, smallest, largest, fewest, most, shortest, longest, asc, desc, aToZ, zToA)
  }
}

/**
 * SortBottomSheet — M3 Expressive
 *
 * Pinned header with a quiet Reset action, a connected row of "Sort by" types, an "Order by"
 * connected button group and an optional "View options" section of filter chips, placed
 * straight on the sheet so light, dark and AMOLED look alike. Sort labels shrink
 * to fit, and the sort types use two rows at large font sizes.
 *
 * [sortType] is the [SortOption.key] of the selected option. [getLabelForType]
 * receives that key and the current direction.
 */
@Composable
fun SortBottomSheet(
  isOpen: Boolean,
  onDismiss: () -> Unit,
  title: String,
  sortType: String,
  onSortTypeChange: (String) -> Unit,
  sortOrderAsc: Boolean,
  onSortOrderChange: (Boolean) -> Unit,
  options: List<SortOption>,
  getLabelForType: (String, Boolean) -> Pair<String, String>,
  modifier: Modifier = Modifier,
  visibilityToggles: List<VisibilityToggle> = emptyList(),
  showSortOptions: Boolean = true,
  onReset: (() -> Unit)? = null,
) {
  if (!isOpen) return

  val (ascLabel, descLabel) = getLabelForType(sortType, sortOrderAsc)
  // No partially expanded stop: the sheet always opens fully.
  val sheetState = rememberBottomSheetState(
    initialValue = SheetValue.Hidden,
    enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
  )

  ModalBottomSheet(
    containerColor = sheetContainerColor(),
    onDismissRequest = onDismiss,
    modifier = modifier,
    sheetState = sheetState,
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      // ── Pinned header ──
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(start = MaterialTheme.spacing.large, end = MaterialTheme.spacing.medium, top = MaterialTheme.spacing.smaller, bottom = MaterialTheme.spacing.medium),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
          )
          // The selection is already visible in the buttons, so only the options-only sheet has a subtitle.
          if (!showSortOptions) {
            Text(
              text = stringResource(R.string.sort_sheet_subtitle),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        if (onReset != null) {
          TextButton(onClick = onReset, shapes = ButtonDefaults.shapes()) {
            Icon(
              imageVector = ImageVector.vectorResource(R.drawable.ic_sym_restart_alt_fill),
              contentDescription = null,
              modifier = Modifier.size(ToggleButtonDefaults.IconSize),
            )
            Spacer(Modifier.width(ToggleButtonDefaults.IconSpacing))
            Text(text = stringResource(R.string.generic_reset))
          }
        }
      }

      // ── Scrolling options ──
      Column(
        modifier = Modifier
          .weight(1f, fill = false)
          .verticalScroll(rememberScrollState())
          .padding(horizontal = MaterialTheme.spacing.large)
          .padding(bottom = MaterialTheme.spacing.large),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.large),
      ) {
        if (showSortOptions) {
          SortSection(
            sortType = sortType,
            onSortTypeChange = onSortTypeChange,
            options = options,
            sortOrderAsc = sortOrderAsc,
            onSortOrderChange = onSortOrderChange,
            ascLabel = ascLabel,
            descLabel = descLabel,
          )
        }

        if (visibilityToggles.isNotEmpty()) {
          ViewOptionsSection(toggles = visibilityToggles)
        }
      }
    }
  }
}

@Composable
private fun SheetSection(
  title: String,
  content: @Composable () -> Unit,
) {
  Column(
    modifier = Modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
  ) {
    Text(
      text = title,
      style = MaterialTheme.typography.labelLargeEmphasized,
      color = MaterialTheme.colorScheme.primary,
      modifier = Modifier.semantics { heading() },
    )
    content()
  }
}

/** The "Sort by" types and, as its own section under it, the "Order by" group. */
@Composable
private fun SortSection(
  sortType: String,
  onSortTypeChange: (String) -> Unit,
  options: List<SortOption>,
  sortOrderAsc: Boolean,
  onSortOrderChange: (Boolean) -> Unit,
  ascLabel: String,
  descLabel: String,
) {
  val haptic = LocalHapticFeedback.current
  val columns = if (LocalDensity.current.fontScale > LargeFontScale) LargeFontSortColumns else SortColumns

  SheetSection(title = stringResource(R.string.sort_by)) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .selectableGroup(),
      verticalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
      val optionRows = remember(options, columns) { options.chunked(columns) }
      optionRows.forEach { rowOptions ->
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        ) {
          rowOptions.forEachIndexed { index, option ->
            val checked = option.key == sortType
            ToggleButton(
              checked = checked,
              // Tapping the selected type flips direction; tapping another type selects it.
              onCheckedChange = {
                haptic.performHapticFeedback(HapticFeedbackType.ToggleOn)
                if (checked) onSortOrderChange(!sortOrderAsc) else onSortTypeChange(option.key)
              },
              shapes = sortTypeShapes(isFirst = index == 0, isLast = index == columns - 1),
              colors = optionColors(),
              contentPadding = PaddingValues(MaterialTheme.spacing.extraSmall),
              modifier = Modifier
                .weight(1f)
                .heightIn(min = SortTypeMinHeight)
                .semantics {
                  role = Role.RadioButton
                  selected = checked
                  if (checked) stateDescription = if (sortOrderAsc) ascLabel else descLabel
                },
            ) {
              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall),
              ) {
                option.icon?.let { Icon(imageVector = it, contentDescription = null) }
                FitLabel(
                  text = option.label,
                  style = if (checked) {
                    MaterialTheme.typography.labelMediumEmphasized
                  } else {
                    MaterialTheme.typography.labelMedium
                  },
                  maxLines = 2,
                )
              }
            }
          }
          if (rowOptions.size < columns) {
            Spacer(Modifier.weight((columns - rowOptions.size).toFloat()))
          }
        }
      }
    }
  }

  SheetSection(title = stringResource(R.string.sort_order_by)) {
    SortOrderGroup(
      sortOrderAsc = sortOrderAsc,
      onSortOrderChange = onSortOrderChange,
      ascLabel = ascLabel,
      descLabel = descLabel,
    )
  }
}

/** Connected two-button group that shows both directions of the selected sort type. */
@Composable
private fun SortOrderGroup(
  sortOrderAsc: Boolean,
  onSortOrderChange: (Boolean) -> Unit,
  ascLabel: String,
  descLabel: String,
) {
  val haptic = LocalHapticFeedback.current

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .selectableGroup(),
    horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
  ) {
    listOf(true, false).forEach { ascending ->
      val checked = sortOrderAsc == ascending
      ToggleButton(
        checked = checked,
        onCheckedChange = {
          if (!checked) {
            haptic.performHapticFeedback(HapticFeedbackType.ToggleOn)
            onSortOrderChange(ascending)
          }
        },
        shapes = if (ascending) {
          ButtonGroupDefaults.connectedLeadingButtonShapes()
        } else {
          ButtonGroupDefaults.connectedTrailingButtonShapes()
        },
        colors = optionColors(),
        modifier = Modifier
          .weight(1f)
          .heightIn(min = OrderButtonMinHeight)
          .semantics {
            role = Role.RadioButton
            selected = checked
          },
      ) {
        Icon(
          imageVector = ImageVector.vectorResource(
            if (ascending) R.drawable.ic_sym_arrow_upward_fill else R.drawable.ic_sym_arrow_downward_fill,
          ),
          contentDescription = null,
          modifier = Modifier.size(ToggleButtonDefaults.IconSize),
        )
        Spacer(Modifier.width(ToggleButtonDefaults.IconSpacing))
        FitLabel(
          text = if (ascending) ascLabel else descLabel,
          style = MaterialTheme.typography.labelLargeEmphasized,
          // Measured after the icon, so a long label can't squeeze it out.
          modifier = Modifier.weight(1f, fill = false),
        )
      }
    }
  }
}

/** Each view option is a filter chip: outlined when off, filled with a check mark when on. */
@Composable
private fun ViewOptionsSection(
  toggles: List<VisibilityToggle>,
) {
  val haptic = LocalHapticFeedback.current

  SheetSection(title = stringResource(R.string.view_options)) {
    // Chips reserve a 48dp touch target, which already spaces the rows.
    FlowRow(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
    ) {
      toggles.forEach { toggle ->
        FilterChip(
          selected = toggle.checked,
          onClick = {
            val checked = !toggle.checked
            haptic.performHapticFeedback(
              if (checked) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff,
            )
            toggle.onCheckedChange(checked)
          },
          label = { Text(text = toggle.label) },
          leadingIcon = if (toggle.checked) {
            {
              Icon(
                imageVector = ImageVector.vectorResource(R.drawable.ic_sym_check_fill),
                contentDescription = null,
                modifier = Modifier.size(FilterChipDefaults.IconSize),
              )
            }
          } else {
            null
          },
          border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = toggle.checked,
            borderColor = MaterialTheme.colorScheme.outline,
          ),
        )
      }
    }
  }
}

// ── Shared building blocks ──

/** Connected-group shapes for a sort type: large corners on the row's ends, or all round when selected. */
@Composable
private fun sortTypeShapes(isFirst: Boolean, isLast: Boolean): ToggleButtonShapes {
  val start = if (isFirst) SortTypeOuterCorner else SortTypeInnerCorner
  val end = if (isLast) SortTypeOuterCorner else SortTypeInnerCorner
  return ToggleButtonShapes(
    shape = RoundedCornerShape(topStart = start, bottomStart = start, topEnd = end, bottomEnd = end),
    pressedShape = RoundedCornerShape(SortTypeInnerCorner),
    checkedShape = RoundedCornerShape(SortTypeOuterCorner),
  )
}

/** Off: a neutral that stands out from the sheet. On: primary. Shared by sort types and order. */
@Composable
private fun optionColors() = ToggleButtonDefaults.colors(
  containerColor = MaterialTheme.colorScheme.surfaceBright,
)

/** Centered label that shrinks to fit [maxLines] rather than truncating. */
@Composable
private fun FitLabel(
  text: String,
  style: TextStyle,
  modifier: Modifier = Modifier,
  maxLines: Int = 1,
) {
  Text(
    text = text,
    style = style,
    textAlign = TextAlign.Center,
    maxLines = maxLines,
    overflow = TextOverflow.Ellipsis,
    autoSize = TextAutoSize.StepBased(minFontSize = MinLabelSize, maxFontSize = style.fontSize),
    modifier = modifier,
  )
}
