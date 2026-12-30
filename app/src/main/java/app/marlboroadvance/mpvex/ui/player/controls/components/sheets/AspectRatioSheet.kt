package app.marlboroadvance.mpvex.ui.player.controls.components.sheets

import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.role
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.presentation.components.SheetChip
import app.marlboroadvance.mpvex.presentation.components.SheetSectionLabel
import app.marlboroadvance.mpvex.presentation.components.SheetTileGrid
import app.marlboroadvance.mpvex.presentation.components.sheetRowColor
import app.marlboroadvance.mpvex.presentation.components.sheetTextFieldColors
import app.marlboroadvance.mpvex.ui.theme.ComponentSize
import app.marlboroadvance.mpvex.ui.theme.spacing

data class AspectRatio(
  val label: String,
  val ratio: Double,
  val isCustom: Boolean = false,
)

/** The video's own ratio. */
private const val DEFAULT_RATIO = -1.0

private val presetRatios =
  listOf(
    AspectRatio("Default", DEFAULT_RATIO),
    AspectRatio("4:3", 4.0 / 3.0),
    AspectRatio("16:9", 16.0 / 9.0),
    AspectRatio("16:10", 16.0 / 10.0),
    AspectRatio("21:9", 21.0 / 9.0),
    AspectRatio("32:9", 32.0 / 9.0),
    AspectRatio("1:1", 1.0),
    AspectRatio("2.35:1", 2.35),
    AspectRatio("2.39:1", 2.39),
  )

/** Name of the ratio in use: a preset, one of [customRatios], or the plain number. */
@Composable
internal fun aspectRatioLabel(currentRatio: Double?, customRatios: List<AspectRatio>): String {
  val match = (presetRatios + customRatios).firstOrNull { it.isSelected(currentRatio) }
  return when {
    match != null -> match.displayLabel()
    currentRatio == null || currentRatio < 0 -> stringResource(R.string.theme_default)
    else -> "%.2f:1".format(currentRatio)
  }
}

private fun AspectRatio.isSelected(currentRatio: Double?): Boolean =
  currentRatio?.let { abs(it - ratio) < 0.01 } ?: (ratio == DEFAULT_RATIO)

@Composable
private fun AspectRatio.displayLabel(): String =
  if (ratio == DEFAULT_RATIO) stringResource(R.string.theme_default) else label

@Composable
fun AspectRatioSheet(
  currentRatio: Double?,
  customRatios: List<AspectRatio>,
  onSelectRatio: (Double) -> Unit,
  onAddCustomRatio: (String, Double) -> Unit,
  onDeleteCustomRatio: (AspectRatio) -> Unit,
  onDismissRequest: () -> Unit,
  modifier: Modifier = Modifier,
) {
  PlayerOptionsSheet(
    title = stringResource(R.string.aspect_ratio),
    onDismissRequest = onDismissRequest,
    dimBackground = false,
    modifier = modifier,
  ) {
    SheetTileGrid(
      count = presetRatios.size,
      columns = 3,
      modifier = Modifier.selectableGroup(),
    ) { index, shape, tileModifier ->
      val ratio = presetRatios[index]
      RatioTile(
        ratio = ratio,
        selected = ratio.isSelected(currentRatio),
        shape = shape,
        onClick = { onSelectRatio(ratio.ratio) },
        modifier = tileModifier,
      )
    }

    SheetSectionLabel(stringResource(R.string.pref_gesture_double_tap_custom))
    if (customRatios.isNotEmpty()) {
      FlowRow(
        modifier = Modifier.padding(bottom = MaterialTheme.spacing.smaller),
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
      ) {
        customRatios.forEach { ratio ->
          SheetChip(
            label = ratio.label,
            selected = ratio.isSelected(currentRatio),
            onClick = { onSelectRatio(ratio.ratio) },
            trailingIcon = {
              // IconButton keeps a 48dp touch target, so these chips are a little taller.
              IconButton(onClick = { onDeleteCustomRatio(ratio) }, shapes = IconButtonDefaults.shapes()) {
                Icon(
                  ImageVector.vectorResource(R.drawable.ic_sym_close),
                  contentDescription = stringResource(R.string.cd_delete_item, ratio.label),
                  modifier = Modifier.size(FilterChipDefaults.IconSize),
                )
              }
            },
          )
        }
      }
    }
    AddCustomRatioRow(onAdd = onAddCustomRatio)
  }
}

/** Preset with a small drawing of its shape. */
@Composable
private fun RatioTile(
  ratio: AspectRatio,
  selected: Boolean,
  shape: Shape,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    selected = selected,
    onClick = onClick,
    shape = shape,
    color = if (selected) MaterialTheme.colorScheme.secondaryContainer else sheetRowColor(),
    contentColor = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface,
    modifier = modifier.semantics { role = Role.RadioButton },
  ) {
    Column(
      modifier = Modifier.padding(MaterialTheme.spacing.small),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
    ) {
      val color = LocalContentColor.current
      Canvas(modifier = Modifier.size(width = RatioDrawingWidth, height = RatioDrawingHeight)) {
        val isDefault = ratio.ratio == DEFAULT_RATIO
        val shownRatio = if (isDefault) size.width / size.height else ratio.ratio.toFloat()
        val stroke = 2.dp.toPx()
        // The largest frame of this ratio that fits.
        val width = minOf(size.width, size.height * shownRatio) - stroke
        val height = width / shownRatio
        drawRoundRect(
          color = color,
          topLeft = Offset((size.width - width) / 2, (size.height - height) / 2),
          size = Size(width, height),
          cornerRadius = CornerRadius(3.dp.toPx()),
          style = Stroke(
            width = stroke,
            pathEffect = if (isDefault) PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx())) else null,
          ),
        )
      }
      Text(
        text = ratio.displayLabel(),
        style = MaterialTheme.typography.labelLarge,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

private val RatioDrawingWidth = 32.dp
private val RatioDrawingHeight = 24.dp

@Composable
private fun AddCustomRatioRow(
  onAdd: (String, Double) -> Unit,
  modifier: Modifier = Modifier,
) {
  var widthText by remember { mutableStateOf("") }
  var heightText by remember { mutableStateOf("") }
  var errorMessage by remember { mutableStateOf<String?>(null) }
  val invalidRatioError = stringResource(R.string.aspect_ratio_invalid)
  val keyboardController = LocalSoftwareKeyboardController.current

  fun add() {
    val result = calculateRatio(widthText, heightText)
    if (result != null) {
      onAdd("$widthText:$heightText", result)
      widthText = ""
      heightText = ""
      keyboardController?.hide()
    } else {
      errorMessage = invalidRatioError
    }
  }

  Column(modifier = modifier.fillMaxWidth()) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
      modifier = Modifier.fillMaxWidth(),
    ) {
      // Width input
      TextField(
        value = widthText,
        onValueChange = {
          widthText = it.filter { char -> char.isDigit() || char == '.' }
          errorMessage = null
        },
        label = { Text(stringResource(R.string.width)) },
        isError = errorMessage != null,
        keyboardOptions =
          KeyboardOptions(
            keyboardType = KeyboardType.Decimal,
            imeAction = ImeAction.Next,
          ),
        modifier = Modifier.weight(1f),
        singleLine = true,
        shape = MaterialTheme.shapes.large,
        colors = sheetTextFieldColors(),
      )

      // Colon separator
      Text(
        text = ":",
        style = MaterialTheme.typography.titleLarge,
      )

      // Height input
      TextField(
        value = heightText,
        onValueChange = {
          heightText = it.filter { char -> char.isDigit() || char == '.' }
          errorMessage = null
        },
        label = { Text(stringResource(R.string.height)) },
        isError = errorMessage != null,
        keyboardOptions =
          KeyboardOptions(
            keyboardType = KeyboardType.Decimal,
            imeAction = ImeAction.Done,
          ),
        keyboardActions = KeyboardActions(onDone = { add() }),
        modifier = Modifier.weight(1f),
        singleLine = true,
        shape = MaterialTheme.shapes.large,
        colors = sheetTextFieldColors(),
      )

      // Add button
      FilledIconButton(
        onClick = { add() },
        shapes = IconButtonDefaults.shapes(),
        modifier = Modifier.size(ComponentSize.containerLarge),
      ) {
        Icon(ImageVector.vectorResource(R.drawable.ic_sym_add_fill), contentDescription = stringResource(R.string.add))
      }
    }

    errorMessage?.let { msg ->
      Text(
        text = msg,
        color = MaterialTheme.colorScheme.error,
        style = MaterialTheme.typography.bodySmall,
        modifier = Modifier.padding(start = MaterialTheme.spacing.small, top = MaterialTheme.spacing.extraSmall),
      )
    }
  }
}

private fun calculateRatio(
  widthStr: String,
  heightStr: String,
): Double? {
  if (widthStr.isEmpty() || heightStr.isEmpty()) return null

  return try {
    val width = widthStr.toDouble()
    val height = heightStr.toDouble()
    if (width > 0 && height > 0) width / height else null
  } catch (_: NumberFormatException) {
    null
  }
}

private fun abs(value: Double): Double = if (value < 0) -value else value
