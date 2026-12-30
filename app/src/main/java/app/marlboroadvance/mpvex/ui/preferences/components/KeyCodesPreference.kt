package app.marlboroadvance.mpvex.ui.preferences.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.ui.preferences.PreferenceItem
import app.marlboroadvance.mpvex.ui.preferences.PreferenceRowIcon
import app.marlboroadvance.mpvex.ui.theme.IconSize
import app.marlboroadvance.mpvex.ui.theme.spacing

/**
 * Collapsed row that opens to the key code of each gesture or button in [codes] (name to code),
 * for people who bind their own actions in input.conf.
 */
@Composable
fun KeyCodesPreference(codes: List<Pair<String, String>>) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val arrowRotation = animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "key_codes_arrow",
    )
    val state = stringResource(if (expanded) R.string.cd_expanded else R.string.cd_collapsed)

    Column(Modifier.fillMaxWidth()) {
        PreferenceItem(
            title = stringResource(R.string.pref_gesture_key_codes_title),
            icon = R.drawable.ic_sym_code_fill,
            onClick = { expanded = !expanded },
            trailingContent = {
                PreferenceRowIcon(
                    icon = R.drawable.ic_sym_expand_more,
                    modifier = Modifier.graphicsLayer { rotationZ = arrowRotation.value },
                )
            },
            modifier = Modifier.semantics { stateDescription = state },
        )
        AnimatedVisibility(visible = expanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        // Under the title: row padding + icon + gap.
                        start = MaterialTheme.spacing.medium + IconSize.medium + MaterialTheme.spacing.small,
                        end = MaterialTheme.spacing.medium,
                        bottom = MaterialTheme.spacing.medium,
                    ),
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
            ) {
                Text(
                    text = stringResource(R.string.pref_gesture_key_codes_summary),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                codes.forEach { (name, code) ->
                    Row(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller)) {
                        Text(text = name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Text(
                            text = code,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }
    }
}
