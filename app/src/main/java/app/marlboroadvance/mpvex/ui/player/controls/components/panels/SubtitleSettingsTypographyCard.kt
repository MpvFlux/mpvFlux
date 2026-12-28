package app.marlboroadvance.mpvex.ui.player.controls.components.panels

import androidx.compose.ui.res.vectorResource
import android.graphics.Typeface
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.width
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.SelectableDropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.foundation.layout.heightIn
import app.marlboroadvance.mpvex.ui.player.controls.components.sheets.SheetDimens
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import app.marlboroadvance.mpvex.utils.media.loadCustomFontEntries
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.preferences.DEFAULT_SUBTITLE_FONT
import app.marlboroadvance.mpvex.preferences.SubtitleJustification
import app.marlboroadvance.mpvex.preferences.SubtitlesPreferences
import app.marlboroadvance.mpvex.preferences.preference.collectAsState
import app.marlboroadvance.mpvex.preferences.preference.deleteAndGet
import app.marlboroadvance.mpvex.ui.player.controls.components.panels.components.PanelResetButton
import app.marlboroadvance.mpvex.ui.player.controls.components.panels.components.PanelSection
import app.marlboroadvance.mpvex.ui.player.controls.components.panels.components.PanelSlider
import app.marlboroadvance.mpvex.ui.preferences.components.ListPreference
import app.marlboroadvance.mpvex.ui.preferences.components.SwitchPreference
import app.marlboroadvance.mpvex.ui.theme.RobotoFontFamily
import app.marlboroadvance.mpvex.ui.theme.spacing
import `is`.xyz.mpv.MPVLib
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.OutlinedTextField
import me.zhanghai.compose.preference.ProvidePreferenceLocals
import org.koin.compose.koinInject

@Composable
fun SubtitleSettingsTypographyCard(modifier: Modifier = Modifier) {
  val context = LocalContext.current
  val preferences = koinInject<SubtitlesPreferences>()
  PanelSection(
    modifier = modifier,
    title = stringResource(R.string.player_sheets_sub_typography_card_title),
    icon = ImageVector.vectorResource(R.drawable.ic_sym_format_color_text_fill),
    action = { PanelResetButton(onClick = { resetTypography(preferences) }) },
  ) {
    Column {
      val isBold by MPVLib.propBoolean["sub-bold"].collectAsState()
      val isItalic by MPVLib.propBoolean["sub-italic"].collectAsState()
      val mpvJustify by MPVLib.propString["sub-justify"].collectAsState()
      val justify by remember {
        derivedStateOf { SubtitleJustification.entries.first { it.value == mpvJustify } }
      }
      val fontSize by MPVLib.propInt["sub-font-size"].collectAsState()
      val mpvBorderStyle by MPVLib.propString["sub-border-style"].collectAsState()
      val borderStyle by remember {
        derivedStateOf { SubtitlesBorderStyle.entries.first { it.value == mpvBorderStyle } }
      }
      val borderSize by MPVLib.propInt["sub-outline-size"].collectAsState()
      val shadowOffset by MPVLib.propInt["sub-shadow-offset"].collectAsState()
      val fontName by preferences.font.collectAsState()
      val useSystemFont by preferences.usePhoneFontForTextSubs.collectAsState()

      // Two connected groups: style (independent toggles) and alignment (one or none).
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = MaterialTheme.spacing.medium, vertical = MaterialTheme.spacing.smaller),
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
            shapes = when (index) {
              0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
              alignments.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
              else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
            },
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

      var availableFonts by remember { mutableStateOf(listOf("")) }
      var fontTypefaces by remember { mutableStateOf<Map<String, FontFamily>>(emptyMap()) }
      var dropdownExpanded by remember { mutableStateOf(false) }

      LaunchedEffect(Unit) {
        val entries = loadCustomFontEntries(context)
        availableFonts = listOf("") + entries.map { it.familyName }
        val map = mutableMapOf<String, FontFamily>()
        for (entry in entries) {
          val _ = runCatching { map[entry.familyName] = FontFamily(Typeface.createFromFile(entry.file)) }
        }
        fontTypefaces = map
      }

      val defaultFontLabel = stringResource(R.string.player_sheets_sub_default_font, DEFAULT_SUBTITLE_FONT)

      ExposedDropdownMenuBox(
        expanded = dropdownExpanded && !useSystemFont,
        onExpandedChange = { dropdownExpanded = it },
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = MaterialTheme.spacing.medium, vertical = MaterialTheme.spacing.smaller),
      ) {
        OutlinedTextField(
          value = when {
            useSystemFont -> stringResource(R.string.player_sheets_sub_using_system_font)
            fontName.isEmpty() -> defaultFontLabel
            else -> fontName
          },
          onValueChange = {},
          readOnly = true,
          enabled = !useSystemFont,
          singleLine = true,
          textStyle = MaterialTheme.typography.bodyLarge.copy(
            fontFamily = when {
              useSystemFont -> FontFamily.Default
              fontName.isEmpty() -> RobotoFontFamily
              else -> fontTypefaces[fontName]
            },
          ),
          label = { Text(stringResource(R.string.player_sheets_sub_select_font)) },
          leadingIcon = { Icon(ImageVector.vectorResource(R.drawable.ic_sym_text_fields_fill), contentDescription = null) },
          trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = dropdownExpanded && !useSystemFont) },
          modifier = Modifier
            .fillMaxWidth()
            .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, enabled = !useSystemFont),
        )

        ExposedDropdownMenu(
          expanded = dropdownExpanded && !useSystemFont,
          onDismissRequest = { dropdownExpanded = false },
          shape = MaterialTheme.shapes.large,
          containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
          availableFonts.forEachIndexed { index, font ->
            SelectableDropdownMenuItem(
              selected = font == fontName,
              onClick = {
                preferences.font.set(font)
                val mpvFont = font.ifEmpty { DEFAULT_SUBTITLE_FONT }
                MPVLib.setPropertyString("sub-font", mpvFont)
                MPVLib.setPropertyString("secondary-sub-font", mpvFont)
                dropdownExpanded = false
              },
              text = {
                Text(
                  text = font.ifEmpty { defaultFontLabel },
                  style = MaterialTheme.typography.bodyLarge,
                  fontFamily = if (font.isEmpty()) RobotoFontFamily else fontTypefaces[font],
                )
              },
              shapes = MenuDefaults.itemShape(index, availableFonts.size),
              selectedLeadingIcon = {
                Icon(ImageVector.vectorResource(R.drawable.ic_sym_check_fill), contentDescription = null)
              },
            )
          }
        }
      }

      ProvidePreferenceLocals {
        Column {
          SwitchPreference(
            useSystemFont,
            onValueChange = { preferences.usePhoneFontForTextSubs.set(it) },
            { Text(stringResource(R.string.pref_sub_phone_font_title)) },
            summary = { Text(stringResource(R.string.pref_sub_phone_font_summary)) },
          )
        }
      }

      PanelSlider(
        label = stringResource(R.string.player_sheets_sub_typography_font_size),
        max = 100,
        min = 1,
        value = fontSize ?: preferences.fontSize.get(),
        valueText = (fontSize ?: preferences.fontSize.get()).toString(),
        onChange = {
          preferences.fontSize.set(it)
          MPVLib.setPropertyInt("sub-font-size", it)
        },
        icon = { Icon(ImageVector.vectorResource(R.drawable.ic_sym_format_size_fill), null) },
      )
      val borderStyleNames = SubtitlesBorderStyle.entries.associateWith { stringResource(it.titleRes) }
      ListPreference(
        value = borderStyle,
        onValueChange = {
          preferences.borderStyle.set(it)
          MPVLib.setPropertyString("sub-border-style", it.value)
        },
        values = SubtitlesBorderStyle.entries,
        title = { Text(stringResource(R.string.player_sheets_subtitles_border_style)) },
        icon = { Icon(ImageVector.vectorResource(R.drawable.ic_sym_border_style_fill), null) },
        summary = { Text(stringResource(borderStyle.titleRes)) },
        valueToText = { AnnotatedString(borderStyleNames[it] ?: "") },
      )
      PanelSlider(
        label = stringResource(R.string.player_sheets_sub_typography_border_size),
        value = borderSize ?: preferences.borderSize.get(),
        valueText = (borderSize ?: preferences.borderSize.get()).toString(),
        onChange = {
          preferences.borderSize.set(it)
          MPVLib.setPropertyInt("sub-outline-size", it)
        },
        max = 20,
        icon = { Icon(ImageVector.vectorResource(R.drawable.ic_sym_border_color_fill), null) },
      )
      PanelSlider(
        label = stringResource(R.string.player_sheets_subtitles_shadow_offset),
        value = shadowOffset ?: preferences.shadowOffset.get(),
        valueText = (shadowOffset ?: preferences.shadowOffset.get()).toString(),
        onChange = {
          preferences.shadowOffset.set(it)
          MPVLib.setPropertyInt("sub-shadow-offset", it)
        },
        max = 100,
        icon = { Icon(painterResource(R.drawable.ic_sym_shadow_fill), null) },
      )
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
    colors = ToggleButtonDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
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
