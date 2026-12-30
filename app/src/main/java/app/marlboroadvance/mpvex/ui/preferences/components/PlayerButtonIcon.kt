package app.marlboroadvance.mpvex.ui.preferences.components

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import app.marlboroadvance.mpvex.preferences.PlayerButton
import app.marlboroadvance.mpvex.preferences.icon
import app.marlboroadvance.mpvex.ui.theme.IconSize

/** The icon the player shows for [button]. */
@Composable
fun PlayerButtonIcon(
  button: PlayerButton,
  modifier: Modifier = Modifier,
  size: Dp = IconSize.medium,
  tint: Color = LocalContentColor.current,
  contentDescription: String? = null,
) {
  Icon(
    imageVector = button.icon,
    contentDescription = contentDescription,
    tint = tint,
    modifier = modifier.size(size).then(if (button == PlayerButton.VERTICAL_FLIP) Modifier.rotate(90f) else Modifier),
  )
}
