package app.marlboroadvance.mpvex.ui.player.controls.components.panels

import `is`.xyz.mpv.MPVLib
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.SelectableDropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontFamily
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.preferences.DEFAULT_SUBTITLE_FONT
import app.marlboroadvance.mpvex.preferences.SubtitleJustification
import app.marlboroadvance.mpvex.preferences.SubtitlesPreferences
import app.marlboroadvance.mpvex.preferences.preference.collectAsState
import app.marlboroadvance.mpvex.preferences.preference.deleteAndGet
import app.marlboroadvance.mpvex.presentation.components.SheetGroup
import app.marlboroadvance.mpvex.presentation.components.SheetRow
import app.marlboroadvance.mpvex.presentation.components.SheetRowAction
import app.marlboroadvance.mpvex.presentation.components.SheetSlot
import app.marlboroadvance.mpvex.presentation.components.sheetConnectedShapes
import app.marlboroadvance.mpvex.presentation.components.sheetToggleColors
import app.marlboroadvance.mpvex.ui.player.controls.components.panels.components.PanelSlider
import app.marlboroadvance.mpvex.ui.player.controls.components.sheets.SheetDimens
import app.marlboroadvance.mpvex.ui.theme.ComponentSize
import app.marlboroadvance.mpvex.ui.theme.RobotoFontFamily
import app.marlboroadvance.mpvex.ui.theme.spacing
import org.koin.compose.koinInject

/** Rows of the two groups below. */
private const val FONT_ROWS = 3
private const val SIZE_ROWS = 4

@Composable
fun SubtitleTypographySettings(fontFamilies: Map<String, FontFamily?>, modifier: Modifier = Modifier) {
  val preferences = koinInject<SubtitlesPreferences>()
  val isBold by MPVLib.propBoolean["sub-bold"].collectAsState()
  val isItalic by MPVLib.propBoolean["sub-italic"].collectAsState()
  val mpvJustify by MPVLib.propString["sub-justify"].collectAsState()
  val justify = SubtitleJustification.entries.firstOrNull { it.value == mpvJustify }
  val mpvFontSize by MPVLib.propInt["sub-font-size"].collectAsState()
  val fontSize = mpvFontSize ?: preferences.fontSize.get()
  val mpvBorderStyle by MPVLib.propString["sub-border-style"].collectAsState()
  val borderStyle = SubtitlesBorderStyle.entries.firstOrNull { it.value == mpvBorderStyle } ?: preferences.borderStyle.get()
  val mpvBorderSize by MPVLib.propInt["sub-outline-size"].collectAsState()
  val borderSize = mpvBorderSize ?: preferences.borderSize.get()
  val mpvShadowOffset by MPVLib.propInt["sub-shadow-offset"].collectAsState()
  val shadowOffset = mpvShadowOffset ?: preferences.shadowOffset.get()
  val useSystemFont by preferences.usePhoneFontForTextSubs.collectAsState()

  Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)) {
    SheetGroup {
      SheetSlot(index = 0, count = FONT_ROWS) {
        // Two connected groups: style (independent toggles) and alignment (one or none).
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        ) {
          StyleToggle(
            icon = ImageVector.vectorResource(R.drawable.ic_sym_format_bold_fill),
            label = stringResource(R.string.cd_sub_bold),
            checked = isBold == true,
            shapes = ButtonGroupDefaults.connectedLeadingButtonShapes(),
            onCheckedChange = {
              preferences.bold.set(it)
              MPVLib.setPropertyBoolean("sub-bold", it)
            },
          )
          StyleToggle(
            icon = ImageVector.vectorResource(R.drawable.ic_sym_format_italic_fill),
            label = stringResource(R.string.cd_sub_italic),
            checked = isItalic == true,
            shapes = ButtonGroupDefaults.connectedTrailingButtonShapes(),
            onCheckedChange = {
              preferences.italic.set(it)
              MPVLib.setPropertyString("sub-italic", if (it) "yes" else "no")
              MPVLib.setPropertyBoolean("sub-italic", it)
            },
          )
          Spacer(Modifier.width(MaterialTheme.spacing.smaller))
          val alignments = SubtitleJustification.entries.minus(SubtitleJustification.Auto)
          alignments.forEachIndexed { index, justification ->
            StyleToggle(
              icon = ImageVector.vectorResource(justification.icon),
              label = stringResource(
                when (justification) {
                  SubtitleJustification.Left -> R.string.cd_sub_align_left
                  SubtitleJustification.Right -> R.string.cd_sub_align_right
                  else -> R.string.cd_sub_align_center
                },
              ),
              checked = justify == justification,
              shapes = sheetConnectedShapes(index, alignments.size),
              onCheckedChange = {
                MPVLib.setPropertyBoolean("sub-ass-justify", it)
                if (it) {
                  preferences.justification.set(justification)
                  MPVLib.setPropertyString("sub-justify", justification.value)
                } else {
                  preferences.justification.set(SubtitleJustification.Auto)
                  MPVLib.setPropertyString("sub-justify", SubtitleJustification.Auto.value)
                }
              },
            )
          }
        }
      }
      FontRow(fontFamilies, preferences, useSystemFont)
      SheetRow(
        title = stringResource(R.string.pref_sub_phone_font_title),
        titleStyle = MaterialTheme.typography.bodyLarge,
        supporting = stringResource(R.string.sub_phone_font_short_summary),
        index = 2,
        count = FONT_ROWS,
        leading = { Icon(ImageVector.vectorResource(R.drawable.ic_sym_phone_android_fill), contentDescription = null) },
        action = SheetRowAction.Toggle(useSystemFont) { preferences.usePhoneFontForTextSubs.set(it) },
      )
    }

    SheetGroup {
      PanelSlider(
        label = stringResource(R.string.player_sheets_sub_typography_font_size),
        max = 100,
        min = 1,
        value = fontSize,
        valueText = fontSize.toString(),
        onChange = {
          preferences.fontSize.set(it)
          MPVLib.setPropertyInt("sub-font-size", it)
        },
        icon = R.drawable.ic_sym_format_size_fill,
        index = 0,
        count = SIZE_ROWS,
      )
      PanelSlider(
        label = stringResource(R.string.player_sheets_sub_typography_border_size),
        value = borderSize,
        valueText = borderSize.toString(),
        onChange = {
          preferences.borderSize.set(it)
          MPVLib.setPropertyInt("sub-outline-size", it)
        },
        max = 20,
        icon = R.drawable.ic_sym_border_color_fill,
        index = 1,
        count = SIZE_ROWS,
      )
      MenuRow(
        title = stringResource(R.string.player_sheets_subtitles_border_style),
        value = stringResource(borderStyle.titleRes),
        icon = R.drawable.ic_sym_border_style_fill,
        index = 2,
        count = SIZE_ROWS,
        options = SubtitlesBorderStyle.entries,
        selected = borderStyle,
        onSelect = {
          preferences.borderStyle.set(it)
          MPVLib.setPropertyString("sub-border-style", it.value)
        },
      ) { Text(stringResource(it.titleRes), style = MaterialTheme.typography.bodyLarge) }
      PanelSlider(
        label = stringResource(R.string.player_sheets_subtitles_shadow_offset),
        value = shadowOffset,
        valueText = shadowOffset.toString(),
        onChange = {
          preferences.shadowOffset.set(it)
          MPVLib.setPropertyInt("sub-shadow-offset", it)
        },
        max = 100,
        icon = R.drawable.ic_sym_shadow_fill,
        index = 3,
        count = SIZE_ROWS,
      )
    }
  }
}

/** Picks the subtitle font; off while the phone's own font is used. */
@Composable
private fun FontRow(
  fontFamilies: Map<String, FontFamily?>,
  preferences: SubtitlesPreferences,
  useSystemFont: Boolean,
) {
  val fontName by preferences.font.collectAsState()
  val availableFonts = remember(fontFamilies) { listOf("") + fontFamilies.keys }
  val defaultFontLabel = stringResource(R.string.player_sheets_sub_default_font, DEFAULT_SUBTITLE_FONT)

  MenuRow(
    title = stringResource(R.string.player_sheets_sub_select_font),
    value = when {
      useSystemFont -> stringResource(R.string.player_sheets_sub_using_system_font)
      fontName.isEmpty() -> defaultFontLabel
      else -> fontName
    },
    valueFontFamily = when {
      useSystemFont -> FontFamily.Default
      fontName.isEmpty() -> RobotoFontFamily
      else -> fontFamilies[fontName]
    },
    icon = R.drawable.ic_sym_text_fields_fill,
    index = 1,
    count = FONT_ROWS,
    enabled = !useSystemFont,
    options = availableFonts,
    selected = fontName,
    onSelect = { font ->
      preferences.font.set(font)
      val mpvFont = font.ifEmpty { DEFAULT_SUBTITLE_FONT }
      MPVLib.setPropertyString("sub-font", mpvFont)
      MPVLib.setPropertyString("secondary-sub-font", mpvFont)
    },
  ) { font ->
    Text(
      text = font.ifEmpty { defaultFontLabel },
      style = MaterialTheme.typography.bodyLarge,
      fontFamily = if (font.isEmpty()) RobotoFontFamily else fontFamilies[font],
    )
  }
}

/** Row that shows the current value and opens a menu to change it. */
@Composable
private fun <T> MenuRow(
  title: String,
  value: String,
  @DrawableRes icon: Int,
  index: Int,
  count: Int,
  options: List<T>,
  selected: T,
  onSelect: (T) -> Unit,
  enabled: Boolean = true,
  valueFontFamily: FontFamily? = null,
  optionText: @Composable (T) -> Unit,
) {
  var expanded by remember { mutableStateOf(false) }
  Box {
    SheetRow(
      title = title,
      titleStyle = MaterialTheme.typography.bodyLarge,
      supporting = value,
      supportingStyle = MaterialTheme.typography.bodyMedium.let {
        if (valueFontFamily != null) it.copy(fontFamily = valueFontFamily) else it
      },
      index = index,
      count = count,
      enabled = enabled,
      leading = { Icon(ImageVector.vectorResource(icon), contentDescription = null) },
      trailing = { Icon(ImageVector.vectorResource(R.drawable.ic_sym_arrow_drop_down_fill), contentDescription = null) },
      action = SheetRowAction.Click { expanded = true },
    )
    DropdownMenu(
      expanded = expanded,
      onDismissRequest = { expanded = false },
      shape = MaterialTheme.shapes.large,
      containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
      modifier = Modifier.widthIn(min = ComponentSize.menuMinWidth),
    ) {
      options.forEachIndexed { optionIndex, option ->
        SelectableDropdownMenuItem(
          selected = option == selected,
          onClick = {
            onSelect(option)
            expanded = false
          },
          text = { optionText(option) },
          shapes = MenuDefaults.itemShape(optionIndex, options.size),
          selectedLeadingIcon = {
            Icon(ImageVector.vectorResource(R.drawable.ic_sym_check_fill), contentDescription = null)
          },
        )
      }
    }
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RowScope.StyleToggle(
  icon: ImageVector,
  label: String,
  checked: Boolean,
  shapes: ToggleButtonShapes,
  onCheckedChange: (Boolean) -> Unit,
) {
  ToggleButton(
    checked = checked,
    onCheckedChange = onCheckedChange,
    shapes = shapes,
    colors = sheetToggleColors(),
    contentPadding = PaddingValues(),
    modifier = Modifier
      .weight(1f)
      .heightIn(min = SheetDimens.MinTouchTarget),
  ) {
    Icon(icon, contentDescription = label)
  }
}

fun resetTypography(preferences: SubtitlesPreferences) {
  MPVLib.setPropertyBoolean("sub-bold", preferences.bold.deleteAndGet())
  MPVLib.setPropertyBoolean("sub-italic", preferences.italic.deleteAndGet())
  MPVLib.setPropertyBoolean("sub-ass-justify", false)
  MPVLib.setPropertyString("sub-justify", preferences.justification.deleteAndGet().value)

  val font = preferences.font.deleteAndGet().ifEmpty { DEFAULT_SUBTITLE_FONT }
  MPVLib.setPropertyString("sub-font", font)
  MPVLib.setPropertyString("secondary-sub-font", font)

  MPVLib.setPropertyInt("sub-font-size", preferences.fontSize.deleteAndGet())
  MPVLib.setPropertyInt("sub-border-size", preferences.borderSize.deleteAndGet())
  MPVLib.setPropertyInt("sub-shadow-offset", preferences.shadowOffset.deleteAndGet())
  MPVLib.setPropertyString("sub-border-style", preferences.borderStyle.deleteAndGet().value)
}

enum class SubtitlesBorderStyle(
  val value: String,
  @StringRes val titleRes: Int,
) {
  OutlineAndShadow("outline-and-shadow", R.string.player_sheets_subtitles_border_style_outline_and_shadow),
  OpaqueBox("opaque-box", R.string.player_sheets_subtitles_border_style_opaque_box),
}
