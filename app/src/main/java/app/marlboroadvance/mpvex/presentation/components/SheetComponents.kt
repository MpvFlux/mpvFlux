@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package app.marlboroadvance.mpvex.presentation.components

import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.TextAutoSize
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonColors
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.material3.WavyProgressIndicatorDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.ui.theme.Alpha
import app.marlboroadvance.mpvex.ui.theme.ComponentSize
import app.marlboroadvance.mpvex.ui.theme.IconSize
import app.marlboroadvance.mpvex.ui.theme.spacing

/*
 * Building blocks shared by every bottom sheet, so the library, settings and player sheets
 * look alike: header, section label, grouped rows, tiles, buttons and value card.
 */

private val TileInnerCorner = 4.dp
private val StackedButtonMinHeight = 64.dp

// ── Header ──

/**
 * Title of a sheet. [subtitle] sits under it with the small [subtitleIcon]; [leading] is a back
 * button or a [SheetBadge], [trailing] an action.
 */
@Composable
fun SheetTitleBar(
  title: String,
  modifier: Modifier = Modifier,
  subtitle: String? = null,
  @DrawableRes subtitleIcon: Int? = null,
  subtitleMaxLines: Int = 1,
  subtitleModifier: Modifier = Modifier,
  leading: (@Composable () -> Unit)? = null,
  trailing: (@Composable RowScope.() -> Unit)? = null,
) {
  Row(
    modifier = modifier
      .fillMaxWidth()
      .padding(bottom = MaterialTheme.spacing.medium),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
  ) {
    leading?.invoke()
    Column(
      modifier = Modifier.weight(1f),
      verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall),
    ) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.semantics { heading() },
      )
      if (subtitle != null) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
        ) {
          if (subtitleIcon != null) {
            Icon(
              imageVector = ImageVector.vectorResource(subtitleIcon),
              contentDescription = null,
              modifier = Modifier.size(IconSize.small),
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = subtitleMaxLines,
            overflow = TextOverflow.Ellipsis,
            modifier = subtitleModifier,
          )
        }
      }
    }
    trailing?.invoke(this)
  }
}

/** Round button on a sheet, such as back, close, minus or plus. */
@Composable
fun SheetIconButton(
  @DrawableRes icon: Int,
  contentDescription: String?,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  size: Dp = ComponentSize.container,
) {
  FilledTonalIconButton(
    onClick = onClick,
    shapes = IconButtonDefaults.shapes(),
    modifier = modifier.size(size),
    enabled = enabled,
    colors = sheetIconButtonColors(),
  ) {
    Icon(ImageVector.vectorResource(icon), contentDescription = contentDescription)
  }
}

@Composable
fun SheetBackButton(onClick: () -> Unit) {
  SheetIconButton(R.drawable.ic_sym_arrow_back, stringResource(R.string.back), onClick)
}

/** Round icon badge that leads a row, a tile or a header. */
@Composable
fun SheetBadge(
  @DrawableRes icon: Int,
  modifier: Modifier = Modifier,
  containerColor: Color = MaterialTheme.colorScheme.secondaryContainer,
  contentColor: Color = MaterialTheme.colorScheme.onSecondaryContainer,
  size: Dp = ComponentSize.container,
) {
  Surface(shape = CircleShape, color = containerColor, contentColor = contentColor, modifier = modifier.size(size)) {
    Box(contentAlignment = Alignment.Center) {
      Icon(
        imageVector = ImageVector.vectorResource(icon),
        contentDescription = null,
        modifier = Modifier.size(IconSize.medium),
      )
    }
  }
}

/** [SheetBadge] in the primary colour, for the highlighted row or a finished job. */
@Composable
fun SheetPrimaryBadge(@DrawableRes icon: Int, modifier: Modifier = Modifier, size: Dp = ComponentSize.container) {
  SheetBadge(
    icon = icon,
    modifier = modifier,
    containerColor = MaterialTheme.colorScheme.primary,
    contentColor = MaterialTheme.colorScheme.onPrimary,
    size = size,
  )
}

/** Label above a group of rows, chips or buttons. The [first] one follows the header's own gap. */
@Composable
fun SheetSectionLabel(text: String, modifier: Modifier = Modifier, first: Boolean = false) {
  Text(
    text = text,
    style = MaterialTheme.typography.labelLarge,
    color = MaterialTheme.colorScheme.primary,
    modifier = modifier
      .padding(top = if (first) 0.dp else MaterialTheme.spacing.medium, bottom = MaterialTheme.spacing.smaller)
      .semantics { heading() },
  )
}

// ── Rows ──

/** How a [SheetRow] behaves when it is tapped. */
sealed interface SheetRowAction {
  /** Just runs [onClick]. */
  data class Click(val onClick: () -> Unit) : SheetRowAction

  /** One of several choices: the selected one is highlighted, and ticked unless [showCheck] is false. */
  data class Choice(
    val selected: Boolean,
    val showCheck: Boolean = true,
    val onClick: () -> Unit,
  ) : SheetRowAction

  /** One of several boxes: highlighted while checked, with a checkbox at the end. */
  data class Check(val checked: Boolean, val onChange: (Boolean) -> Unit) : SheetRowAction

  /** An on/off setting, with a switch at the end. */
  data class Toggle(val checked: Boolean, val onChange: (Boolean) -> Unit) : SheetRowAction
}

/**
 * A row of a connected group: the first and last of the [count] rows have the large corners.
 * Without an [action] it only shows something. [highlighted] gives it the selected colours.
 * [containerColor] is for rows that sit on a screen or a dialog instead of a sheet. Put [sheetRowSpacing] between the rows.
 */
@Composable
fun SheetRow(
  title: String,
  modifier: Modifier = Modifier,
  index: Int = 0,
  count: Int = 1,
  action: SheetRowAction? = null,
  highlighted: Boolean = false,
  supporting: String? = null,
  leading: (@Composable () -> Unit)? = null,
  trailing: (@Composable () -> Unit)? = null,
  enabled: Boolean = true,
  titleStyle: TextStyle = MaterialTheme.typography.titleMedium,
  titleModifier: Modifier = Modifier,
  titleMaxLines: Int = 2,
  supportingStyle: TextStyle = MaterialTheme.typography.bodyMedium,
  supportingMaxLines: Int = Int.MAX_VALUE,
  supportingColor: Color = Color.Unspecified,
  contentPadding: PaddingValues = ListItemDefaults.ContentPadding,
  containerColor: Color = sheetRowColor(),
) {
  val shapes = sheetRowShapes(index, count)
  val colors = sheetRowColors(highlighted, containerColor = containerColor)
  // A row that can't be used is dimmed as a whole, so its colours stay the same.
  val rowModifier = modifier
    .fillMaxWidth()
    .alpha(if (enabled) 1f else Alpha.disabled)
  val supportingContent: (@Composable () -> Unit)? = supporting?.let {
    {
      Text(
        text = it,
        style = supportingStyle,
        color = supportingColor,
        maxLines = supportingMaxLines,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
  val headline: @Composable () -> Unit = {
    Text(
      text = title,
      style = titleStyle,
      maxLines = titleMaxLines,
      overflow = TextOverflow.Ellipsis,
      modifier = titleModifier,
    )
  }

  when (action) {
    null -> SegmentedListItem(
      shapes = shapes,
      modifier = rowModifier,
      leadingContent = leading,
      trailingContent = trailing,
      supportingContent = supportingContent,
      verticalAlignment = Alignment.CenterVertically,
      colors = colors,
      contentPadding = contentPadding,
      content = headline,
    )
    is SheetRowAction.Click -> SegmentedListItem(
      onClick = action.onClick,
      shapes = shapes,
      modifier = rowModifier,
      enabled = enabled,
      leadingContent = leading,
      trailingContent = trailing,
      supportingContent = supportingContent,
      verticalAlignment = Alignment.CenterVertically,
      colors = colors,
      contentPadding = contentPadding,
      content = headline,
    )
    is SheetRowAction.Choice -> SegmentedListItem(
      selected = action.selected,
      onClick = action.onClick,
      shapes = shapes,
      modifier = rowModifier,
      enabled = enabled,
      leadingContent = leading,
      trailingContent = if ((action.selected && action.showCheck) || trailing != null) {
        {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
          ) {
            if (trailing != null) trailing()
            if (action.selected && action.showCheck) SelectedCheck()
          }
        }
      } else {
        null
      },
      supportingContent = supportingContent,
      verticalAlignment = Alignment.CenterVertically,
      colors = colors,
      contentPadding = contentPadding,
      content = headline,
    )
    is SheetRowAction.Check -> SegmentedListItem(
      checked = action.checked,
      onCheckedChange = action.onChange,
      shapes = shapes,
      modifier = rowModifier,
      enabled = enabled,
      leadingContent = leading,
      trailingContent = {
        Checkbox(
          checked = action.checked,
          onCheckedChange = null,
          colors = CheckboxDefaults.colors(
            checkedColor = MaterialTheme.colorScheme.onSecondaryContainer,
            checkmarkColor = MaterialTheme.colorScheme.secondaryContainer,
          ),
        )
      },
      supportingContent = supportingContent,
      verticalAlignment = Alignment.CenterVertically,
      colors = colors,
      contentPadding = contentPadding,
      content = headline,
    )
    is SheetRowAction.Toggle -> SegmentedListItem(
      checked = action.checked,
      onCheckedChange = action.onChange,
      shapes = shapes,
      modifier = rowModifier.semantics { role = Role.Switch },
      enabled = enabled,
      leadingContent = leading,
      trailingContent = { Switch(checked = action.checked, onCheckedChange = null) },
      supportingContent = supportingContent,
      verticalAlignment = Alignment.CenterVertically,
      // The switch already shows the state, so the row keeps its colour.
      colors = sheetRowColors(highlighted = false, highlightSelected = false, containerColor = containerColor),
      contentPadding = contentPadding,
      content = headline,
    )
  }
}

@Composable
private fun SelectedCheck() {
  Icon(imageVector = ImageVector.vectorResource(R.drawable.ic_sym_check_circle_fill), contentDescription = null)
}

/** Gap between the rows of a group. */
val sheetRowSpacing: Arrangement.HorizontalOrVertical = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)

/** Place in a connected group for content that isn't a [SheetRow], such as a slider. */
@Composable
fun SheetSlot(
  index: Int,
  count: Int,
  modifier: Modifier = Modifier,
  contentPadding: PaddingValues = PaddingValues(
    horizontal = MaterialTheme.spacing.medium,
    vertical = MaterialTheme.spacing.small,
  ),
  content: @Composable ColumnScope.() -> Unit,
) {
  SheetCard(
    modifier = modifier,
    contentPadding = contentPadding,
    shape = sheetRowShapes(index, count).shape,
    content = content,
  )
}

/** A connected group of rows that is not a lazy list. */
@Composable
fun SheetGroup(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
  Column(modifier = modifier.fillMaxWidth(), verticalArrangement = sheetRowSpacing, content = content)
}

/** Corners of row [index] of [count]. They stay the same when the row is selected. */
@Composable
fun sheetRowShapes(index: Int, count: Int): ListItemShapes {
  val shapes = ListItemDefaults.segmentedShapes(index = index, count = count)
  return shapes.copy(selectedShape = shapes.shape)
}

@Composable
fun sheetRowColors(
  highlighted: Boolean = false,
  highlightSelected: Boolean = true,
  containerColor: Color = sheetRowColor(),
): ListItemColors {
  val scheme = MaterialTheme.colorScheme
  val container = if (highlighted) scheme.secondaryContainer else containerColor
  val content = if (highlighted) scheme.onSecondaryContainer else scheme.onSurface
  val detail = if (highlighted) scheme.onSecondaryContainer else scheme.onSurfaceVariant
  val selectedContainer = if (highlightSelected) scheme.secondaryContainer else container
  val selectedContent = if (highlightSelected) scheme.onSecondaryContainer else content
  val selectedDetail = if (highlightSelected) scheme.onSecondaryContainer else detail
  return ListItemDefaults.segmentedColors(
    containerColor = container,
    contentColor = content,
    leadingContentColor = detail,
    trailingContentColor = detail,
    overlineContentColor = detail,
    supportingContentColor = detail,
    disabledContainerColor = container,
    disabledContentColor = content,
    disabledLeadingContentColor = detail,
    disabledTrailingContentColor = detail,
    disabledOverlineContentColor = detail,
    disabledSupportingContentColor = detail,
    selectedContainerColor = selectedContainer,
    selectedContentColor = selectedContent,
    selectedLeadingContentColor = selectedDetail,
    selectedTrailingContentColor = selectedDetail,
    selectedOverlineContentColor = selectedDetail,
    selectedSupportingContentColor = selectedDetail,
  )
}

/** The arrow at the end of a row that opens something. */
@Composable
fun SheetRowChevron() {
  Icon(imageVector = ImageVector.vectorResource(R.drawable.ic_sym_chevron_right), contentDescription = null)
}

/** Plain card with the row colour, for content that isn't a row. */
@Composable
fun SheetCard(
  modifier: Modifier = Modifier,
  contentPadding: PaddingValues = PaddingValues(MaterialTheme.spacing.medium),
  shape: Shape = MaterialTheme.shapes.large,
  content: @Composable ColumnScope.() -> Unit,
) {
  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = shape,
    color = sheetRowColor(),
    contentColor = MaterialTheme.colorScheme.onSurface,
  ) {
    Column(modifier = Modifier.padding(contentPadding), content = content)
  }
}

// ── Tiles ──

/**
 * [count] tiles in a connected grid of [columns] columns; the grid's own corners are large.
 * Tiles of one row share the height of the tallest. [tile] gets the shape its surface must use.
 */
@Composable
fun SheetTileGrid(
  count: Int,
  columns: Int,
  modifier: Modifier = Modifier,
  tile: @Composable (index: Int, shape: Shape, modifier: Modifier) -> Unit,
) {
  Column(modifier = modifier.fillMaxWidth(), verticalArrangement = sheetRowSpacing) {
    val rows = (count + columns - 1) / columns
    repeat(rows) { row ->
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .height(IntrinsicSize.Max),
        horizontalArrangement = sheetRowSpacing,
      ) {
        repeat(columns) { column ->
          val index = row * columns + column
          val tileModifier = Modifier
            .weight(1f)
            .fillMaxHeight()
          if (index < count) {
            tile(index, tileShape(row, column, rows, columns), tileModifier)
          } else {
            Spacer(tileModifier)
          }
        }
      }
    }
  }
}

@Composable
private fun tileShape(row: Int, column: Int, rows: Int, columns: Int): Shape {
  val outer = MaterialTheme.shapes.large
  val inner = CornerSize(TileInnerCorner)
  return RoundedCornerShape(
    topStart = if (row == 0 && column == 0) outer.topStart else inner,
    topEnd = if (row == 0 && column == columns - 1) outer.topEnd else inner,
    bottomEnd = if (row == rows - 1 && column == columns - 1) outer.bottomEnd else inner,
    bottomStart = if (row == rows - 1 && column == 0) outer.bottomStart else inner,
  )
}

/** Tappable tile. Tall by default (badge above the text); [compact] puts the badge beside it. */
@Composable
fun SheetTile(
  title: String,
  @DrawableRes icon: Int,
  shape: Shape,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  supporting: String? = null,
  enabled: Boolean = true,
  compact: Boolean = false,
) {
  Surface(
    onClick = onClick,
    enabled = enabled,
    shape = shape,
    color = sheetRowColor(),
    contentColor = MaterialTheme.colorScheme.onSurface,
    modifier = modifier.semantics { role = Role.Button },
  ) {
    val alphaModifier = Modifier.alpha(if (enabled) 1f else Alpha.disabled)
    val text: @Composable (Modifier) -> Unit = { textModifier ->
      Column(modifier = textModifier) {
        Text(
          text = title,
          style = if (compact) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
        )
        if (supporting != null) {
          Text(
            text = supporting,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
    if (compact) {
      Row(
        modifier = alphaModifier.padding(MaterialTheme.spacing.small),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
      ) {
        SheetBadge(icon)
        text(Modifier.weight(1f))
      }
    } else {
      Column(
        modifier = alphaModifier.padding(MaterialTheme.spacing.medium),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
      ) {
        SheetBadge(icon)
        text(Modifier)
      }
    }
  }
}

// ── Buttons ──

@Composable
fun sheetTonalColors(contentColor: Color = MaterialTheme.colorScheme.onSurface): ButtonColors =
  ButtonDefaults.filledTonalButtonColors(containerColor = sheetButtonColor(), contentColor = contentColor)

@Composable
fun sheetIconButtonColors(): IconButtonColors =
  IconButtonDefaults.filledTonalIconButtonColors(
    containerColor = sheetButtonColor(),
    contentColor = MaterialTheme.colorScheme.onSurface,
  )

/** The two buttons at the end of a sheet, equally wide. */
@Composable
fun SheetButtonPair(
  modifier: Modifier = Modifier,
  start: @Composable (Modifier) -> Unit,
  end: @Composable (Modifier) -> Unit,
) {
  Row(
    modifier = modifier
      .fillMaxWidth()
      .height(IntrinsicSize.Max),
    horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
  ) {
    start(Modifier.weight(1f).fillMaxHeight())
    end(Modifier.weight(1f).fillMaxHeight())
  }
}

/** Quiet button, such as Cancel or Reset. */
@Composable
fun SheetSecondaryButton(
  text: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  @DrawableRes icon: Int? = null,
  colors: ButtonColors = sheetTonalColors(),
) {
  FilledTonalButton(
    onClick = onClick,
    shapes = ButtonDefaults.shapes(),
    modifier = modifier.heightIn(min = ComponentSize.containerLarge),
    enabled = enabled,
    colors = colors,
  ) {
    ButtonLabel(text, icon)
  }
}

/** The button that does what the sheet is for; [destructive] for a permanent delete. */
@Composable
fun SheetPrimaryButton(
  text: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  destructive: Boolean = false,
  @DrawableRes icon: Int? = null,
) {
  Button(
    onClick = onClick,
    shapes = ButtonDefaults.shapes(),
    modifier = modifier.heightIn(min = ComponentSize.containerLarge),
    enabled = enabled,
    colors = if (destructive) {
      ButtonDefaults.buttonColors(
        containerColor = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
      )
    } else {
      ButtonDefaults.buttonColors()
    },
  ) {
    ButtonLabel(text, icon)
  }
}

/** Small tonal button inside a header or a row, such as Change or New folder. */
@Composable
fun SheetSmallButton(
  text: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  @DrawableRes icon: Int? = null,
  colors: ButtonColors = ButtonDefaults.filledTonalButtonColors(),
) {
  FilledTonalButton(
    onClick = onClick,
    shapes = ButtonDefaults.shapes(),
    modifier = modifier,
    enabled = enabled,
    colors = colors,
    contentPadding = PaddingValues(
      start = if (icon != null) MaterialTheme.spacing.small else MaterialTheme.spacing.medium,
      end = MaterialTheme.spacing.medium,
    ),
  ) {
    ButtonLabel(text, icon)
  }
}

@Composable
private fun ButtonLabel(text: String, @DrawableRes icon: Int?) {
  if (icon != null) {
    Icon(
      imageVector = ImageVector.vectorResource(icon),
      contentDescription = null,
      modifier = Modifier.size(IconSize.small),
    )
    Spacer(Modifier.width(MaterialTheme.spacing.smaller))
  }
  Text(text = text, textAlign = TextAlign.Center)
}

/** One button of a [SheetActionGroup]. */
class SheetAction(
  val label: String,
  @DrawableRes val icon: Int? = null,
  val enabled: Boolean = true,
  val onClick: () -> Unit,
)

/** Connected group of plain buttons. Buttons with an icon show it above the label. */
@Composable
fun SheetActionGroup(actions: List<SheetAction>, modifier: Modifier = Modifier) {
  Row(
    modifier = modifier
      .fillMaxWidth()
      .height(IntrinsicSize.Max),
    horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
  ) {
    actions.forEachIndexed { index, action ->
      val shapes = sheetConnectedShapes(index, actions.size)
      FilledTonalButton(
        onClick = action.onClick,
        shapes = ButtonDefaults.shapes(shape = shapes.shape, pressedShape = shapes.pressedShape),
        modifier = Modifier
          .weight(1f)
          .fillMaxHeight()
          .heightIn(min = if (action.icon != null) StackedButtonMinHeight else ComponentSize.containerLarge),
        enabled = action.enabled,
        colors = sheetTonalColors(),
        contentPadding = PaddingValues(
          horizontal = MaterialTheme.spacing.extraSmall,
          vertical = MaterialTheme.spacing.smaller,
        ),
      ) {
        if (action.icon != null) {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall),
          ) {
            Icon(
              imageVector = ImageVector.vectorResource(action.icon),
              contentDescription = null,
              modifier = Modifier.size(IconSize.small),
            )
            Text(
              text = action.label,
              style = MaterialTheme.typography.labelMedium,
              textAlign = TextAlign.Center,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
          }
        } else {
          Text(text = action.label, maxLines = 1)
        }
      }
    }
  }
}

private val MinChoiceFontSize = 8.sp

/** Connected toggle buttons of which one is on: tabs, filters and short choices. */
@Composable
fun <T> SheetChoiceGroup(
  options: List<T>,
  selected: T,
  onSelect: (T) -> Unit,
  modifier: Modifier = Modifier,
  /** Read by TalkBack instead of the [label], when that is too short to understand. */
  description: @Composable (T) -> String? = { null },
  label: @Composable (T) -> String,
) {
  Row(
    modifier = modifier
      .fillMaxWidth()
      .height(IntrinsicSize.Max)
      .selectableGroup(),
    horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
  ) {
    options.forEachIndexed { index, option ->
      val checked = option == selected
      val spoken = description(option)
      ToggleButton(
        checked = checked,
        onCheckedChange = { if (!checked) onSelect(option) },
        shapes = sheetConnectedShapes(index, options.size),
        colors = sheetToggleColors(),
        contentPadding = PaddingValues(MaterialTheme.spacing.smaller),
        modifier = Modifier
          .weight(1f)
          .fillMaxHeight()
          .heightIn(min = ComponentSize.containerLarge)
          .semantics {
            role = Role.RadioButton
            this.selected = checked
            if (spoken != null) contentDescription = spoken
          },
      ) {
        val text = label(option)
        // One long word shrinks to fit instead of breaking in the middle.
        val isOneWord = ' ' !in text
        Text(
          text = text,
          textAlign = TextAlign.Center,
          maxLines = if (isOneWord) 1 else 2,
          softWrap = !isOneWord,
          overflow = TextOverflow.Ellipsis,
          autoSize = TextAutoSize.StepBased(
            minFontSize = MinChoiceFontSize,
            maxFontSize = MaterialTheme.typography.labelLarge.fontSize,
          ),
        )
      }
    }
  }
}

@Composable
fun sheetToggleColors() = ToggleButtonDefaults.colors(
  containerColor = sheetButtonColor(),
  contentColor = MaterialTheme.colorScheme.onSurface,
)

@Composable
fun sheetConnectedShapes(index: Int, count: Int): ToggleButtonShapes = when {
  count == 1 -> ToggleButtonDefaults.shapesFor(ComponentSize.containerLarge)
  index == 0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
  index == count - 1 -> ButtonGroupDefaults.connectedTrailingButtonShapes()
  else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
}

// ── Text fields and values ──

/** Colours of a filled text field on a sheet: no line under it. */
@Composable
fun sheetTextFieldColors(): TextFieldColors =
  TextFieldDefaults.colors(
    focusedContainerColor = sheetFieldColor(),
    unfocusedContainerColor = sheetFieldColor(),
    disabledContainerColor = sheetFieldColor(),
    errorContainerColor = sheetFieldColor(),
    focusedIndicatorColor = Color.Transparent,
    unfocusedIndicatorColor = Color.Transparent,
    disabledIndicatorColor = Color.Transparent,
    errorIndicatorColor = Color.Transparent,
  )

/** A big [value] between minus and plus, above its [slider]. */
@Composable
fun SheetStepperCard(
  value: String,
  decreaseLabel: String,
  increaseLabel: String,
  onDecrease: () -> Unit,
  onIncrease: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  slider: @Composable () -> Unit,
) {
  SheetCard(modifier = modifier) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      RepeatingIconButton(
        onClick = onDecrease,
        enabled = enabled,
        modifier = Modifier.size(ComponentSize.containerLarge),
        colors = sheetIconButtonColors(),
      ) {
        Icon(ImageVector.vectorResource(R.drawable.ic_sym_remove_fill), contentDescription = decreaseLabel)
      }
      Text(
        text = value,
        style = MaterialTheme.typography.displaySmall.copy(fontFeatureSettings = "tnum"),
        textAlign = TextAlign.Center,
        maxLines = 1,
        modifier = Modifier.weight(1f),
      )
      RepeatingIconButton(
        onClick = onIncrease,
        enabled = enabled,
        modifier = Modifier.size(ComponentSize.containerLarge),
        colors = sheetIconButtonColors(),
      ) {
        Icon(ImageVector.vectorResource(R.drawable.ic_sym_add_fill), contentDescription = increaseLabel)
      }
    }
    Spacer(Modifier.height(MaterialTheme.spacing.small))
    slider()
  }
}

// ── Whole-sheet pieces ──

/** Scrolling column of a bottom sheet, with the padding every sheet uses. */
@Composable
fun SheetContent(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
  Column(
    modifier = modifier
      .fillMaxWidth()
      .verticalScroll(rememberScrollState())
      .padding(horizontal = MaterialTheme.spacing.medium)
      .padding(bottom = MaterialTheme.spacing.larger),
    content = content,
  )
}

/** Text shown in a group when it has no rows, or under it. */
@Composable
fun SheetMessage(text: String, modifier: Modifier = Modifier, isError: Boolean = false) {
  Text(
    text = text,
    style = MaterialTheme.typography.bodyMedium,
    color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
    modifier = modifier
      .fillMaxWidth()
      .padding(vertical = MaterialTheme.spacing.medium),
  )
}

/**
 * Card of a running job: what is being worked on, the percentage and a bar. [progress] is 0..1,
 * or null while it isn't known. The wave stands still while [paused].
 */
@Composable
fun SheetProgressCard(
  title: String,
  progress: Float?,
  modifier: Modifier = Modifier,
  detail: String? = null,
  paused: Boolean = false,
) {
  SheetCard(modifier = modifier) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
    ) {
      if (!paused) LoadingIndicator(modifier = Modifier.size(ComponentSize.container))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleMedium,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        if (detail != null) {
          Text(
            text = detail,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
      if (progress != null) {
        Text(
          text = "${(progress * 100).toInt().coerceIn(0, 100)}%",
          style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
          color = MaterialTheme.colorScheme.primary,
        )
      }
    }
    Spacer(Modifier.height(MaterialTheme.spacing.medium))
    if (progress != null) {
      LinearWavyProgressIndicator(
        progress = { progress },
        modifier = Modifier.fillMaxWidth(),
        waveSpeed = if (paused) 0.dp else WavyProgressIndicatorDefaults.LinearDeterminateWavelength,
      )
    } else {
      LinearWavyProgressIndicator(modifier = Modifier.fillMaxWidth())
    }
  }
}

/** Tile that shows a number and what it is. */
@Composable
fun SheetStatTile(value: String, label: String, shape: Shape, modifier: Modifier = Modifier) {
  Surface(
    shape = shape,
    color = sheetRowColor(),
    contentColor = MaterialTheme.colorScheme.onSurface,
    modifier = modifier.semantics(mergeDescendants = true) {},
  ) {
    Column(modifier = Modifier.padding(MaterialTheme.spacing.small)) {
      Text(text = value, style = MaterialTheme.typography.titleMedium)
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

/** Filter chip on a sheet. Selected chips show a tick, unless they have an [icon] of their own. */
@Composable
fun SheetChip(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  @DrawableRes icon: Int? = null,
  trailingIcon: (@Composable () -> Unit)? = null,
) {
  val shownIcon = icon ?: if (selected) R.drawable.ic_sym_check_fill else null
  FilterChip(
    selected = selected,
    onClick = onClick,
    label = { Text(text = label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
    modifier = modifier,
    leadingIcon = shownIcon?.let {
      {
        Icon(
          imageVector = ImageVector.vectorResource(it),
          contentDescription = null,
          modifier = Modifier.size(FilterChipDefaults.IconSize),
        )
      }
    },
    trailingIcon = trailingIcon,
  )
}

/** Static label shaped like a chip. [highlighted] ones have a tick. */
@Composable
fun SheetTag(text: String, highlighted: Boolean, modifier: Modifier = Modifier) {
  Surface(
    shape = MaterialTheme.shapes.small,
    color = if (highlighted) MaterialTheme.colorScheme.secondaryContainer else sheetFieldColor(),
    contentColor = if (highlighted) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface,
    modifier = modifier.heightIn(min = IconSize.extraLarge),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = MaterialTheme.spacing.small, vertical = MaterialTheme.spacing.extraSmall),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
    ) {
      if (highlighted) {
        Icon(
          imageVector = ImageVector.vectorResource(R.drawable.ic_sym_check_fill),
          contentDescription = null,
          modifier = Modifier.size(FilterChipDefaults.IconSize),
        )
      }
      Text(text = text, style = MaterialTheme.typography.labelLarge)
    }
  }
}
