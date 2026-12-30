package app.marlboroadvance.mpvex.ui.browser.network

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.presentation.components.SheetBadge
import app.marlboroadvance.mpvex.presentation.components.SheetButtonPair
import app.marlboroadvance.mpvex.presentation.components.SheetPrimaryButton
import app.marlboroadvance.mpvex.presentation.components.SheetSecondaryButton
import app.marlboroadvance.mpvex.ui.preferences.preferenceCardColor
import app.marlboroadvance.mpvex.ui.theme.spacing

/** Shown in streaming-only mode so local playback stays one tap away. */
@Composable
fun GrantAccessBanner(
  onGrant: () -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.largeIncreased,
    color = preferenceCardColor(),
    contentColor = MaterialTheme.colorScheme.onSurface,
  ) {
    Column(
      modifier = Modifier.padding(MaterialTheme.spacing.medium),
      verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium),
    ) {
      Row(
        modifier = Modifier.semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        SheetBadge(R.drawable.ic_sym_folder_open_fill)
        Column {
          Text(
            text = stringResource(R.string.grant_banner_title),
            style = MaterialTheme.typography.titleMedium,
          )
          Text(
            text = stringResource(R.string.grant_banner_message),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
      SheetButtonPair(
        start = { SheetSecondaryButton(stringResource(R.string.grant_banner_not_now), onDismiss, it) },
        end = { SheetPrimaryButton(stringResource(R.string.grant_access), onGrant, it) },
      )
    }
  }
}
