package app.marlboroadvance.mpvex.ui.player.controls.components.sheets

import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.ui.theme.spacing

data class AspectRatio(
  val label: String,
  val ratio: Double,
  val isCustom: Boolean = false,
)

private val presetRatios =
  listOf(
    AspectRatio("Default", -1.0),
    AspectRatio("4:3", 4.0 / 3.0),
    AspectRatio("16:9", 16.0 / 9.0),
    AspectRatio("16:10", 16.0 / 10.0),
    AspectRatio("21:9", 21.0 / 9.0),
    AspectRatio("32:9", 32.0 / 9.0),
    AspectRatio("1:1", 1.0),
    AspectRatio("2.35:1", 2.35),
    AspectRatio("2.39:1", 2.39),
  )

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
  ) {
    Column(
      modifier =
        modifier
          .verticalScroll(rememberScrollState())
          .padding(vertical = MaterialTheme.spacing.medium),
    ) {
      // A side sheet shows the title in its header.
      if (!LocalSheetShowsClose.current) {
        Text(
          text = stringResource(R.string.aspect_ratio),
          style = MaterialTheme.typography.headlineSmall,
          modifier =
            Modifier
              .padding(horizontal = MaterialTheme.spacing.medium)
              .padding(bottom = MaterialTheme.spacing.small),
        )
      }

      // Preset ratios
      Text(
        text = stringResource(R.string.presets),
        style = MaterialTheme.typography.titleSmall,
        modifier =
          Modifier
            .padding(horizontal = MaterialTheme.spacing.medium)
            .padding(top = MaterialTheme.spacing.small),
      )

      // A few fixed chips, so a plain row costs less than a lazy one.
      Row(
        modifier = Modifier
          .padding(horizontal = MaterialTheme.spacing.medium)
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall),
      ) {
        presetRatios.forEach { ratio ->
          FilterChip(
            selected = currentRatio?.let { abs(it - ratio.ratio) < 0.01 } ?: (ratio.ratio == -1.0),
            onClick = { onSelectRatio(ratio.ratio) },
            label = { Text(ratio.label) },
            leadingIcon = null,
          )
        }
      }

      // Custom ratios
      if (customRatios.isNotEmpty()) {
        Text(
          text = stringResource(R.string.pref_gesture_double_tap_custom),
          style = MaterialTheme.typography.titleSmall,
          modifier =
            Modifier
              .padding(horizontal = MaterialTheme.spacing.medium)
              .padding(top = MaterialTheme.spacing.medium),
        )

        LazyRow(
          modifier = Modifier.padding(horizontal = MaterialTheme.spacing.medium),
          horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall),
        ) {
          items(customRatios, key = { it.label }, contentType = { "ratio" }) { ratio ->
            FilterChip(
              selected = currentRatio?.let { abs(it - ratio.ratio) < 0.01 } ?: false,
              onClick = { onSelectRatio(ratio.ratio) },
              label = { Text(ratio.label) },
              leadingIcon = null,
              trailingIcon = {
                // IconButton keeps a 48dp touch target, so custom chips are taller than presets.
                IconButton(onClick = { onDeleteCustomRatio(ratio) }, shapes = IconButtonDefaults.shapes()) {
                  Icon(
                    ImageVector.vectorResource(R.drawable.ic_sym_close),
                    contentDescription = stringResource(R.string.cd_delete_item, ratio.label),
                    modifier = Modifier.size(FilterChipDefaults.IconSize),
                  )
                }
              },
              modifier = Modifier.animateItem(),
            )
          }
        }
      }

      // Add custom ratio
      AddCustomRatioRow(
        onAdd = onAddCustomRatio,
        modifier = Modifier.padding(top = MaterialTheme.spacing.medium),
      )
    }
  }
}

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

  Column(
    modifier =
      modifier
        .fillMaxWidth()
        .padding(horizontal = MaterialTheme.spacing.medium),
  ) {
    Text(
      text = stringResource(R.string.add_custom_ratio),
      style = MaterialTheme.typography.titleSmall,
      modifier = Modifier.padding(bottom = MaterialTheme.spacing.small),
    )

    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
      modifier = Modifier.fillMaxWidth(),
    ) {
      // Width input
      OutlinedTextField(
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
      )

      // Colon separator
      Text(
        text = ":",
        style = MaterialTheme.typography.headlineMedium,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(horizontal = MaterialTheme.spacing.extraSmall),
      )

      // Height input
      OutlinedTextField(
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
        keyboardActions =
          KeyboardActions(
            onDone = {
              val result = calculateRatio(widthText, heightText)
              if (result != null) {
                onAdd("$widthText:$heightText", result)
                widthText = ""
                heightText = ""
                keyboardController?.hide()
              } else {
                errorMessage = invalidRatioError
              }
            },
          ),
        modifier = Modifier.weight(1f),
        singleLine = true,
      )

      // Add button
      FilledTonalIconButton(
        onClick = {
          val result = calculateRatio(widthText, heightText)
          if (result != null) {
            onAdd("$widthText:$heightText", result)
            widthText = ""
            heightText = ""
            keyboardController?.hide()
          } else {
            errorMessage = invalidRatioError
          }
        },
        shapes = IconButtonDefaults.shapes(),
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
