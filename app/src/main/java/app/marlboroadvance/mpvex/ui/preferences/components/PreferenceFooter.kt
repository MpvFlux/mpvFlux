package app.marlboroadvance.mpvex.ui.preferences.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.SegmentedListItem
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.ui.preferences.preferenceRowColors
import app.marlboroadvance.mpvex.ui.preferences.preferenceRowShapes

/** Note under a group of settings: an info icon and small text. Nothing to tap. */
@Composable
fun FooterPreference(
    summary: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    SegmentedListItem(
        shapes = preferenceRowShapes(),
        modifier = modifier.fillMaxWidth(),
        leadingContent = {
            Icon(
                imageVector = ImageVector.vectorResource(R.drawable.ic_sym_info_fill),
                contentDescription = null,
            )
        },
        colors = preferenceRowColors(),
    ) {
        ProvideTextStyle(MaterialTheme.typography.bodySmall, summary)
    }
}
