package app.marlboroadvance.mpvex.ui.player.controls.components.panels

import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.core.graphics.alpha
import androidx.core.graphics.blue
import androidx.core.graphics.green
import androidx.core.graphics.red
import androidx.core.graphics.toColorInt
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.preferences.SubtitlesPreferences
import app.marlboroadvance.mpvex.preferences.preference.Preference
import app.marlboroadvance.mpvex.preferences.preference.deleteAndGet
import app.marlboroadvance.mpvex.ui.player.controls.components.panels.components.PanelResetButton
import app.marlboroadvance.mpvex.ui.player.controls.components.panels.components.PanelSection
import app.marlboroadvance.mpvex.ui.player.controls.components.panels.components.PanelSlider
import app.marlboroadvance.mpvex.ui.theme.spacing
import androidx.compose.foundation.layout.size
import app.marlboroadvance.mpvex.ui.player.controls.components.sheets.SheetDimens
import app.marlboroadvance.mpvex.ui.preferences.components.PreferenceChoice
import `is`.xyz.mpv.MPVLib
import org.koin.compose.koinInject

@Composable
fun SubtitleSettingsColorsCard(modifier: Modifier = Modifier) {
  val preferences = koinInject<SubtitlesPreferences>()
  var currentColorType by remember { mutableStateOf(SubColorType.Text) }
  var currentColor by remember { mutableIntStateOf(getCurrentMPVColor(currentColorType)) }
  LaunchedEffect(currentColorType) {
    currentColor = getCurrentMPVColor(currentColorType)
  }
  PanelSection(
    modifier = modifier,
    title = stringResource(R.string.player_sheets_sub_colors_card_title),
    icon = ImageVector.vectorResource(R.drawable.ic_sym_palette_fill),
    action = {
      // Resets only the colour type that is selected below.
      PanelResetButton(
        onClick = {
          resetColors(preferences, currentColorType)
          currentColor = getCurrentMPVColor(currentColorType)
        },
      )
    },
  ) {
    Column {
      PreferenceChoice(
        options = SubColorType.entries,
        selected = currentColorType,
        onSelect = { currentColorType = it },
        label = { stringResource(it.titleRes) },
      )
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = MaterialTheme.spacing.medium, vertical = MaterialTheme.spacing.smaller),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
      ) {
        Box(
          Modifier
            .size(SheetDimens.PanelHeaderIconSize)
            .background(Color(currentColor), CircleShape)
            .border(SheetDimens.SwatchBorderWidth, MaterialTheme.colorScheme.outline, CircleShape),
        )
        Text(
          text = currentColor.toColorHexString(),
          style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      SubtitlesColorPicker(
        currentColor,
        onColorChange = {
          currentColor = it
          currentColorType.preference(preferences).set(it)
          MPVLib.setPropertyString(currentColorType.property, it.toColorHexString())
        },
      )
    }
  }
}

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

val getCurrentMPVColor: (SubColorType) -> Int = {
  MPVLib.getPropertyString(it.property)?.uppercase()?.toColorInt() ?: 0xFFFFFFFF.toInt()
}

@Composable
fun SubtitlesColorPicker(
  color: Int,
  onColorChange: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(modifier) {
    PanelSlider(
      label = stringResource(R.string.player_sheets_sub_color_red),
      value = color.red,
      valueText = color.red.toString(),
      onChange = { onColorChange(color.copyAsArgb(red = it)) },
      max = 255,
      colors = channelSliderColors(Color.Red),
    )

    PanelSlider(
      label = stringResource(R.string.player_sheets_sub_color_green),
      value = color.green,
      valueText = color.green.toString(),
      onChange = { onColorChange(color.copyAsArgb(green = it)) },
      max = 255,
      colors = channelSliderColors(Color.Green),
    )

    PanelSlider(
      label = stringResource(R.string.player_sheets_sub_color_blue),
      value = color.blue,
      valueText = color.blue.toString(),
      onChange = { onColorChange(color.copyAsArgb(blue = it)) },
      max = 255,
      colors = channelSliderColors(Color.Blue),
    )

    // Theme colours for opacity: a white thumb vanishes on the light theme.
    PanelSlider(
      label = stringResource(R.string.player_sheets_sub_color_alpha),
      value = color.alpha,
      valueText = color.alpha.toString(),
      onChange = { onColorChange(color.copyAsArgb(alpha = it)) },
      max = 255,
    )
  }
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
