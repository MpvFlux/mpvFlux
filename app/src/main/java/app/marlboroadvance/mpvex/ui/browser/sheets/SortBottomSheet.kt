@file:OptIn(
  ExperimentalMaterial3Api::class,
  ExperimentalMaterial3ExpressiveApi::class,
  ExperimentalFoundationApi::class,
)

package app.marlboroadvance.mpvex.ui.browser.sheets

import androidx.compose.material.icons.rounded.RestartAlt
import app.marlboroadvance.mpvex.presentation.components.sheetContainerColor
import app.marlboroadvance.mpvex.ui.theme.spacing
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.text.style.TextOverflow
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.ui.browser.dialogs.VisibilityToggle

// ── Layout constants ──
private const val OptionColumns = 2
// From this font scale up, options stack in one column so labels stay readable.
private const val SingleColumnFontScale = 1.3f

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
 * Pinned header with a quiet Reset action, a "Sort by" type grid, an "Order by" connected
 * button group and an optional "View options" section, placed straight on the sheet so
 * light, dark and AMOLED look alike. Labels stay on one line and shrink to fit, and the
 * grid drops to one column at large font sizes.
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

  val defaultSubtitle = stringResource(R.string.sort_sheet_subtitle)
  val subtitle = remember(showSortOptions, options, sortType, sortOrderAsc, ascLabel, descLabel, defaultSubtitle) {
    if (showSortOptions) {
      val selectedLabel = options.firstOrNull { it.key == sortType }?.label ?: sortType
      "$selectedLabel · ${if (sortOrderAsc) ascLabel else descLabel}"
    } else {
      defaultSubtitle
    }
  }

  ModalBottomSheet(
    containerColor = sheetContainerColor(),
    onDismissRequest = onDismiss,
    modifier = modifier,
    sheetState = sheetState,
    contentWindowInsets = { WindowInsets.navigationBars },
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
          Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        if (onReset != null) {
          TextButton(onClick = onReset, shapes = ButtonDefaults.shapes()) {
            Icon(
              imageVector = Icons.Rounded.RestartAlt,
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

/** The "Sort by" type grid and, as its own section under it, the "Order by" group. */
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
  val columns = optionColumns()

  SheetSection(title = stringResource(R.string.sort_by)) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .selectableGroup(),
      verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
    ) {
      val optionRows = remember(options, columns) { options.chunked(columns) }
      optionRows.forEach { rowOptions ->
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
        ) {
          rowOptions.forEach { option ->
            val checked = option.key == sortType
            ToggleButton(
              checked = checked,
              // Tapping the selected type flips direction; tapping another type selects it.
              onCheckedChange = {
                haptic.performHapticFeedback(HapticFeedbackType.ToggleOn)
                if (checked) onSortOrderChange(!sortOrderAsc) else onSortTypeChange(option.key)
              },
              shapes = optionShapes(),
              colors = optionColors(),
              modifier = Modifier
                .weight(1f)
                .minimumInteractiveComponentSize()
                .semantics {
                  role = Role.RadioButton
                  selected = checked
                  if (checked) stateDescription = if (sortOrderAsc) ascLabel else descLabel
                },
            ) {
              option.icon?.let {
                OptionIcon(it)
                Spacer(Modifier.width(ToggleButtonDefaults.IconSpacing))
              }
              FitLabel(text = option.label)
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
          .minimumInteractiveComponentSize()
          .semantics {
            role = Role.RadioButton
            selected = checked
          },
      ) {
        FitLabel(text = if (ascending) ascLabel else descLabel)
      }
    }
  }
}

@Composable
private fun ViewOptionsSection(
  toggles: List<VisibilityToggle>,
) {
  val haptic = LocalHapticFeedback.current
  val columns = optionColumns()

  SheetSection(title = stringResource(R.string.view_options)) {
    Column(
      modifier = Modifier.fillMaxWidth(),
      verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
    ) {
      val toggleRows = remember(toggles, columns) { toggles.chunked(columns) }
      toggleRows.forEach { rowToggles ->
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
        ) {
          rowToggles.forEach { toggle ->
            // Off: rounded rectangle on a neutral container. On: full pill in primary.
            ToggleButton(
              checked = toggle.checked,
              onCheckedChange = {
                haptic.performHapticFeedback(
                  if (it) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff,
                )
                toggle.onCheckedChange(it)
              },
              shapes = optionShapes(),
              colors = optionColors(),
              modifier = Modifier
                .weight(1f)
                .minimumInteractiveComponentSize(),
            ) {
              FitLabel(text = toggle.label)
            }
          }
          if (rowToggles.size < columns) {
            Spacer(Modifier.weight((columns - rowToggles.size).toFloat()))
          }
        }
      }
    }
  }
}

// ── Shared building blocks ──

@Composable
private fun optionColumns(): Int =
  if (LocalDensity.current.fontScale >= SingleColumnFontScale) 1 else OptionColumns

/** Off: rounded rectangle. On: full pill. Shared by sort types and view options. */
@Composable
private fun optionShapes() = ToggleButtonShapes(
  shape = MaterialTheme.shapes.large,
  pressedShape = MaterialTheme.shapes.medium,
  checkedShape = CircleShape,
)

/** Off: neutral container. On: primary. Shared by sort types and view options. */
@Composable
private fun optionColors() = ToggleButtonDefaults.colors(
  containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
)

@Composable
private fun OptionIcon(icon: ImageVector) {
  Icon(
    imageVector = icon,
    contentDescription = null,
    modifier = Modifier.size(ToggleButtonDefaults.IconSize),
  )
}

/** One-line label that shrinks (down to labelMedium size) rather than truncating or wrapping. */
@Composable
private fun RowScope.FitLabel(text: String) {
  val style = MaterialTheme.typography.labelLargeEmphasized
  Text(
    text = text,
    style = style,
    maxLines = 1,
    overflow = TextOverflow.Ellipsis,
    autoSize = TextAutoSize.StepBased(minFontSize = MaterialTheme.typography.labelMedium.fontSize, maxFontSize = style.fontSize),
    // Measured after the icons, so a long label can't squeeze them out.
    modifier = Modifier.weight(1f, fill = false),
  )
}
