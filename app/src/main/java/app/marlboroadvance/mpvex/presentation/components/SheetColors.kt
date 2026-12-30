package app.marlboroadvance.mpvex.presentation.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import app.marlboroadvance.mpvex.ui.theme.orBlackInAmoled

/** Container color of every bottom and side sheet: pure black in AMOLED dark, else surfaceContainerHigh. */
@Composable
@ReadOnlyComposable
fun sheetContainerColor(): Color =
  MaterialTheme.colorScheme.surfaceContainerHigh.orBlackInAmoled()

/** Fill of the rows and cards that sit on a sheet: pure black in AMOLED dark, like the sheet itself. */
@Composable
@ReadOnlyComposable
fun sheetRowColor(): Color = MaterialTheme.colorScheme.surfaceContainerHighest.orBlackInAmoled()

/** Fill of text fields and tags on a sheet. Stays visible in AMOLED dark, unlike [sheetRowColor]. */
@Composable
@ReadOnlyComposable
fun sheetFieldColor(): Color = MaterialTheme.colorScheme.surfaceContainerHighest

/** Fill of unselected buttons on a sheet. A step brighter than the rows, so buttons stand out from them. */
@Composable
@ReadOnlyComposable
fun sheetButtonColor(): Color = MaterialTheme.colorScheme.surfaceBright
