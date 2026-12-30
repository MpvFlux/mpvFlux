package app.marlboroadvance.mpvex.ui.preferences.components

import androidx.compose.foundation.selection.selectable
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.ui.theme.AppTheme
import app.marlboroadvance.mpvex.ui.theme.LocalAmoledMode
import app.marlboroadvance.mpvex.ui.theme.Stroke
import app.marlboroadvance.mpvex.ui.theme.spacing
import app.marlboroadvance.mpvex.ui.theme.surfacePureBlack

/**
 * Horizontal row of small app previews, one per theme. Each is painted with the colors the theme
 * actually applies (light, dark or AMOLED). The Dynamic theme is only offered on Android 12+,
 * where it previews the device's wallpaper colors; older devices show Default as selected.
 */
@Composable
fun ThemePicker(
  currentTheme: AppTheme,
  isDarkMode: Boolean,
  onThemeSelected: (AppTheme) -> Unit,
  modifier: Modifier = Modifier,
) {
  val dynamicSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
  val themes = remember(dynamicSupported) {
    AppTheme.entries.filter { dynamicSupported || !it.isDynamic }
  }
  val selectedTheme = if (currentTheme.isDynamic && !dynamicSupported) AppTheme.Default else currentTheme
  val listState = rememberLazyListState()

  // Runs once: jump to the saved theme (no animation, so tapping a swatch never moves the row).
  // A saved Dynamic choice on a device that cannot show it is left untouched in storage.
  LaunchedEffect(Unit) {
    val index = themes.indexOf(selectedTheme)
    if (index > 1) listState.scrollToItem(index - 1)
  }

  Column(modifier = modifier.fillMaxWidth()) {
    Text(
      text = stringResource(R.string.pref_appearance_theme_picker_label),
      style = MaterialTheme.typography.bodyLarge,
      modifier = Modifier.padding(start = MaterialTheme.spacing.medium, end = MaterialTheme.spacing.medium, bottom = MaterialTheme.spacing.small),
    )

    LazyRow(
      modifier = Modifier.fillMaxWidth(),
      state = listState,
      contentPadding = PaddingValues(horizontal = MaterialTheme.spacing.medium),
      horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
    ) {
      items(themes, key = { it.name }, contentType = { "theme" }) { theme ->
        ThemePreviewCard(
          theme = theme,
          isSelected = theme == selectedTheme,
          isDarkMode = isDarkMode,
          onClick = { onThemeSelected(theme) },
        )
      }
    }
  }
}

private class SwatchColors(
  val background: Color,
  val primary: Color,
  val secondary: Color,
  val tertiary: Color,
  val onBackground: Color,
  val onPrimary: Color,
)

@Composable
private fun rememberSwatchColors(theme: AppTheme, isDarkMode: Boolean): SwatchColors {
  val context = LocalContext.current
  val amoled = LocalAmoledMode.current && isDarkMode
  return remember(theme, isDarkMode, amoled) {
    val scheme = if (theme.isDynamic && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      val dynamic = if (isDarkMode) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
      if (amoled) dynamic.copy(surface = surfacePureBlack) else dynamic
    } else {
      theme.getColorScheme(dark = isDarkMode, amoled = amoled)
    }
    SwatchColors(
      background = scheme.surface,
      primary = scheme.primary,
      secondary = scheme.secondary,
      tertiary = scheme.tertiary,
      onBackground = scheme.onSurface,
      onPrimary = scheme.onPrimary,
    )
  }
}

@Composable
private fun ThemePreviewCard(
  theme: AppTheme,
  isSelected: Boolean,
  isDarkMode: Boolean,
  onClick: () -> Unit,
) {
  val colors = rememberSwatchColors(theme, isDarkMode)
  val borderColor by animateColorAsState(
    targetValue = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
    label = "swatchBorderColor",
  )
  val borderWidth by animateDpAsState(
    targetValue = if (isSelected) Stroke.thick else Stroke.thin,
    label = "swatchBorderWidth",
  )
  val checkProgress by animateFloatAsState(
    targetValue = if (isSelected) 1f else 0f,
    label = "swatchCheck",
  )

  Column(
    modifier = Modifier
      .width(PreviewWidth)
      .clip(MaterialTheme.shapes.large)
      .selectable(selected = isSelected, role = Role.RadioButton, onClick = onClick),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .height(PreviewHeight)
        .background(colors.background, MaterialTheme.shapes.large)
        .border(borderWidth, borderColor, MaterialTheme.shapes.large)
        .padding(MaterialTheme.spacing.smaller + MaterialTheme.spacing.extraSmall / 2),
      verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
    ) {
      // Title bar, two list rows and a button, like the library.
      Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(34.dp, 7.dp).background(colors.onBackground, CircleShape))
        Spacer(Modifier.weight(1f))
        Box(Modifier.size(12.dp).background(colors.secondary, CircleShape))
      }
      PreviewRow(colors.secondary, colors.onBackground)
      PreviewRow(colors.tertiary, colors.onBackground)
      Spacer(Modifier.weight(1f))
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(20.dp)
          .background(colors.primary, CircleShape),
        contentAlignment = Alignment.Center,
      ) {
        // Scale and fade driven by an animated value (no scoped AnimatedVisibility overloads).
        Icon(
          imageVector = ImageVector.vectorResource(R.drawable.ic_sym_check_fill),
          contentDescription = null,
          tint = colors.onPrimary,
          modifier = Modifier
            .size(16.dp)
            .graphicsLayer {
              val scale = 0.6f + 0.4f * checkProgress
              scaleX = scale
              scaleY = scale
              alpha = checkProgress
            },
        )
      }
    }
    Text(
      text = stringResource(theme.titleRes),
      style = MaterialTheme.typography.labelMedium,
      color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
private fun PreviewRow(thumbnail: Color, text: Color) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .background(text.copy(alpha = 0.08f), MaterialTheme.shapes.extraSmall)
      .padding(5.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(5.dp),
  ) {
    Box(Modifier.size(22.dp, 14.dp).background(thumbnail, RoundedCornerShape(3.dp)))
    Box(Modifier.weight(1f).height(5.dp).background(text.copy(alpha = 0.4f), CircleShape))
  }
}

private val PreviewWidth = 96.dp
private val PreviewHeight = 132.dp
