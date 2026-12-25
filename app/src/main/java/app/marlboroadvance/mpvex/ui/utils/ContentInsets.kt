package app.marlboroadvance.mpvex.ui.utils

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.runtime.Composable

/**
 * The left and right system bars and display cutout, without top and bottom. For screens whose top
 * bar and list padding already handle the top and bottom edges.
 */
val horizontalContentInsets: WindowInsets
  @Composable get() = ScaffoldDefaults.contentWindowInsets.only(WindowInsetsSides.Horizontal)
