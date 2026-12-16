package app.marlboroadvance.mpvex.presentation.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import app.marlboroadvance.mpvex.ui.theme.LocalAmoledMode

/** Container color of every bottom and side sheet: pure black in AMOLED dark, else surfaceContainerHigh. */
@Composable
@ReadOnlyComposable
fun sheetContainerColor(): Color =
  if (LocalAmoledMode.current) Color.Black else MaterialTheme.colorScheme.surfaceContainerHigh
