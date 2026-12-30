package app.marlboroadvance.mpvex.presentation.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import app.marlboroadvance.mpvex.ui.theme.LocalAmoledMode

/** Container color of every bottom and side sheet: pure black in AMOLED dark, else surfaceContainerHigh. */
@Composable
@ReadOnlyComposable
fun sheetContainerColor(): Color =
  if (LocalAmoledMode.current) Color.Black else MaterialTheme.colorScheme.surfaceContainerHigh

/** True inside a player sheet that is drawn on pure black (AMOLED mode). */
internal val LocalSheetAmoled = staticCompositionLocalOf { false }

/** Fill of the rows, cards and text fields that sit on a sheet. */
@Composable
@ReadOnlyComposable
fun sheetRowColor(): Color =
  if (LocalSheetAmoled.current) {
    MaterialTheme.colorScheme.surfaceContainerHigh
  } else {
    MaterialTheme.colorScheme.surfaceContainerHighest
  }

/** Fill of unselected buttons on a sheet. A step brighter than the rows, so buttons stand out from them. */
@Composable
@ReadOnlyComposable
fun sheetButtonColor(): Color = MaterialTheme.colorScheme.surfaceBright
