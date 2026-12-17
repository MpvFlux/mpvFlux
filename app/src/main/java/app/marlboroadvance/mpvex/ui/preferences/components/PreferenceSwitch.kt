package app.marlboroadvance.mpvex.ui.preferences.components

import app.marlboroadvance.mpvex.R
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.graphics.vector.ImageVector
import app.marlboroadvance.mpvex.ui.preferences.preferenceRowColors
import app.marlboroadvance.mpvex.ui.preferences.preferenceRowShapes
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.role
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import app.marlboroadvance.mpvex.ui.preferences.PreferenceTitle
import app.marlboroadvance.mpvex.ui.preferences.preferenceSummary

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

/**
 * Drop-in replacement for me.zhanghai's `SwitchPreference` (same parameters used by the
 * settings screens), rendered with the shared list-item layout and [PreferenceSwitch].
 */
@Composable
fun SwitchPreference(
    value: Boolean,
    onValueChange: (Boolean) -> Unit,
    title: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: (@Composable () -> Unit)? = null,
    summary: (@Composable () -> Unit)? = null,
) {
    // The whole row toggles, and TalkBack reads title + summary + on/off as one switch.
    SegmentedListItem(
        checked = value,
        onCheckedChange = onValueChange,
        shapes = preferenceRowShapes(),
        enabled = enabled,
        leadingContent = icon,
        trailingContent = { PreferenceSwitch(checked = value, onCheckedChange = null, enabled = enabled) },
        supportingContent = preferenceSummary(summary),
        colors = preferenceRowColors(),
        modifier = modifier.semantics { role = Role.Switch },
    ) {
        PreferenceTitle(title)
    }
}
