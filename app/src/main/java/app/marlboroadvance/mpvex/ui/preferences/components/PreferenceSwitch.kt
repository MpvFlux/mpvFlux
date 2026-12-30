package app.marlboroadvance.mpvex.ui.preferences.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.ui.preferences.PreferenceRowIcon
import app.marlboroadvance.mpvex.ui.preferences.PreferenceTitle
import app.marlboroadvance.mpvex.ui.preferences.preferenceRowColors
import app.marlboroadvance.mpvex.ui.preferences.preferenceRowShapes
import app.marlboroadvance.mpvex.ui.preferences.preferenceSummary
import app.marlboroadvance.mpvex.ui.theme.IconSize
import app.marlboroadvance.mpvex.ui.theme.spacing

/**
 * Material 3 switch that shows a check when on and a cross when off.
 * The thumb, track and colors animate through the stock Switch; the icon cross-fades.
 */
@Composable
fun PreferenceSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier,
        enabled = enabled,
        thumbContent = {
            Crossfade(
                targetState = checked,
                animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                label = "preference_switch_icon",
            ) { on ->
                Icon(
                    imageVector = if (on) ImageVector.vectorResource(R.drawable.ic_sym_check_fill) else ImageVector.vectorResource(R.drawable.ic_sym_close),
                    contentDescription = null,
                    modifier = Modifier.size(SwitchDefaults.IconSize),
                )
            }
        },
    )
}

/** On/off setting. The whole row toggles; [titleBadge] sits after the title. */
@Composable
fun SwitchPreference(
    title: String,
    value: Boolean,
    onValueChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null,
    summary: String? = null,
    enabled: Boolean = true,
    titleBadge: (@Composable () -> Unit)? = null,
) {
    // TalkBack reads title + summary + on/off as one switch.
    SegmentedListItem(
        checked = value,
        onCheckedChange = onValueChange,
        shapes = preferenceRowShapes(),
        enabled = enabled,
        leadingContent = icon?.let { { PreferenceRowIcon(it) } },
        trailingContent = { PreferenceSwitch(checked = value, onCheckedChange = null, enabled = enabled) },
        supportingContent = preferenceSummary(summary?.let { { Text(it) } }),
        verticalAlignment = Alignment.CenterVertically,
        colors = preferenceRowColors(),
        modifier = modifier.semantics { role = Role.Switch },
    ) {
        PreferenceTitle {
            if (titleBadge == null) {
                Text(title)
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(title)
                    titleBadge()
                }
            }
        }
    }
}
