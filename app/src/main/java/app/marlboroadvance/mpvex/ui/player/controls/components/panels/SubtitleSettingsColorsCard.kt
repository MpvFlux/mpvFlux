package app.marlboroadvance.mpvex.ui.player.controls.components.panels

import `is`.xyz.mpv.MPVLib
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.core.graphics.alpha
import androidx.core.graphics.blue
import androidx.core.graphics.green
import androidx.core.graphics.red
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.preferences.SubtitlesPreferences
import app.marlboroadvance.mpvex.preferences.preference.Preference
import app.marlboroadvance.mpvex.preferences.preference.collectAsState
import app.marlboroadvance.mpvex.preferences.preference.deleteAndGet
import app.marlboroadvance.mpvex.presentation.components.SheetChoiceGroup
import app.marlboroadvance.mpvex.presentation.components.SheetGroup
import app.marlboroadvance.mpvex.presentation.components.SheetRow
import app.marlboroadvance.mpvex.ui.player.controls.components.panels.components.PanelSlider
import app.marlboroadvance.mpvex.ui.player.controls.components.sheets.SheetDimens
import app.marlboroadvance.mpvex.ui.theme.ComponentSize
import app.marlboroadvance.mpvex.ui.theme.spacing
import org.koin.compose.koinInject

/** Colour of the text, the border or the background, one at a time. */
@Composable
fun SubtitleColorSettings(modifier: Modifier = Modifier) {
  val preferences = koinInject<SubtitlesPreferences>()
  var colorType by rememberSaveable { mutableStateOf(SubColorType.Text) }
  val color by colorType.preference(preferences).collectAsState()

  Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)) {
    SheetChoiceGroup(
      options = SubColorType.entries,
      selected = colorType,
      onSelect = { colorType = it },
      label = { stringResource(it.titleRes) },
    )
    SheetGroup {
      SheetRow(
        title = stringResource(colorType.titleRes),
        titleStyle = MaterialTheme.typography.bodyLarge,
        index = 0,
        count = COLOR_ROWS,
        leading = {
          Box(
            Modifier
              .size(ComponentSize.container)
              .background(Color(color), CircleShape)
              .border(SheetDimens.SwatchBorderWidth, MaterialTheme.colorScheme.outline, CircleShape),
          )
        },
        trailing = {
          Text(
            text = color.toColorHexString(),
            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
          )
        },
      )
      ColorChannelSliders(
        color = color,
        onColorChange = {
          colorType.preference(preferences).set(it)
          MPVLib.setPropertyString(colorType.property, it.toColorHexString())
        },
      )
    }
  }
}

/** The colour itself, then red, green, blue and opacity. */
private const val COLOR_ROWS = 5

fun Int.copyAsArgb(
  alpha: Int = this.alpha,
  red: Int = this.red,
  green: Int = this.green,
  blue: Int = this.blue,
) = (alpha shl 24) or (red shl 16) or (green shl 8) or blue

@OptIn(ExperimentalStdlibApi::class)
fun Int.toColorHexString() = "#" + this.toHexString().uppercase()

enum class SubColorType(
  @StringRes val titleRes: Int,
  val property: String,
  val preference: (SubtitlesPreferences) -> Preference<Int>,
) {
  Text(
    R.string.player_sheets_subtitles_color_text,
    "sub-color",
    preference = SubtitlesPreferences::textColor,
  ),
  Border(
    R.string.player_sheets_subtitles_color_border,
    "sub-border-color",
    preference = SubtitlesPreferences::borderColor,
  ),
  Background(
    R.string.player_sheets_subtitles_color_background,
    "sub-back-color",
    preference = SubtitlesPreferences::backgroundColor,
  ),
}

fun resetColors(
  preferences: SubtitlesPreferences,
  type: SubColorType,
) {
  when (type) {
    SubColorType.Text -> {
      MPVLib.setPropertyString("sub-color", preferences.textColor.deleteAndGet().toColorHexString())
    }

    SubColorType.Border -> {
      MPVLib.setPropertyString("sub-border-color", preferences.borderColor.deleteAndGet().toColorHexString())
    }

    SubColorType.Background -> {
      MPVLib.setPropertyString("sub-back-color", preferences.backgroundColor.deleteAndGet().toColorHexString())
    }
  }
}

@Composable
private fun ColorChannelSliders(color: Int, onColorChange: (Int) -> Unit) {
  PanelSlider(
    label = stringResource(R.string.player_sheets_sub_color_red),
    value = color.red,
    valueText = color.red.toString(),
    onChange = { onColorChange(color.copyAsArgb(red = it)) },
    index = 1,
    count = COLOR_ROWS,
    max = 255,
    colors = channelSliderColors(Color.Red),
  )

  PanelSlider(
    label = stringResource(R.string.player_sheets_sub_color_green),
    value = color.green,
    valueText = color.green.toString(),
    onChange = { onColorChange(color.copyAsArgb(green = it)) },
    index = 2,
    count = COLOR_ROWS,
    max = 255,
    colors = channelSliderColors(Color.Green),
  )

  PanelSlider(
    label = stringResource(R.string.player_sheets_sub_color_blue),
    value = color.blue,
    valueText = color.blue.toString(),
    onChange = { onColorChange(color.copyAsArgb(blue = it)) },
    index = 3,
    count = COLOR_ROWS,
    max = 255,
    colors = channelSliderColors(Color.Blue),
  )

  // Theme colours for opacity: a white thumb vanishes on the light theme.
  PanelSlider(
    label = stringResource(R.string.player_sheets_sub_color_alpha),
    value = color.alpha,
    valueText = color.alpha.toString(),
    onChange = { onColorChange(color.copyAsArgb(alpha = it)) },
    index = 4,
    count = COLOR_ROWS,
    max = 255,
  )
}

/** Slider tinted with the colour channel it edits. */
@Composable
private fun channelSliderColors(tint: Color): SliderColors =
  SliderDefaults.colors(
    thumbColor = tint,
    activeTrackColor = tint,
    activeTickColor = Color.Transparent,
    inactiveTickColor = Color.Transparent,
  )
