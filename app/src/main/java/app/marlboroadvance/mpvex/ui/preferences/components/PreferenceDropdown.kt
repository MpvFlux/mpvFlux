package app.marlboroadvance.mpvex.ui.preferences.components

import app.marlboroadvance.mpvex.R
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.graphics.vector.ImageVector
import app.marlboroadvance.mpvex.ui.preferences.preferenceRowColors
import app.marlboroadvance.mpvex.ui.preferences.preferenceRowShapes
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.role
import androidx.compose.material3.SegmentedListItem
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.SelectableDropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.DpOffset
import app.marlboroadvance.mpvex.ui.preferences.PreferenceTitle
import app.marlboroadvance.mpvex.ui.preferences.preferenceSummary
import app.marlboroadvance.mpvex.ui.theme.ComponentSize
import app.marlboroadvance.mpvex.ui.theme.spacing

/**
 * Drop-in replacement for me.zhanghai's `ListPreference` (same parameters used by the settings
 * screens) that opens an anchored dropdown menu instead of a dialog. Intended for simple
 * single-choice settings with a short list of options.
 */
@Composable
fun <T> ListPreference(
    value: T,
    onValueChange: (T) -> Unit,
    values: List<T>,
    title: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: (@Composable () -> Unit)? = null,
    summary: (@Composable () -> Unit)? = null,
    valueToText: (T) -> AnnotatedString = { AnnotatedString(it.toString()) },
) {
    var expanded by remember { mutableStateOf(false) }
    val arrowRotation = animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "preference_dropdown_arrow",
    )

    Box(modifier = modifier) {
        SegmentedListItem(
            onClick = { expanded = true },
            shapes = preferenceRowShapes(),
            enabled = enabled,
            leadingContent = icon,
            trailingContent = {
                Icon(
                    imageVector = ImageVector.vectorResource(R.drawable.ic_sym_arrow_drop_down_fill),
                    contentDescription = null,
                    modifier = Modifier.graphicsLayer { rotationZ = arrowRotation.value },
                )
            },
            supportingContent = preferenceSummary(summary),
            colors = preferenceRowColors(),
            modifier = Modifier.semantics { role = Role.DropdownList },
        ) {
            PreferenceTitle(title)
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.widthIn(min = ComponentSize.menuMinWidth),
            offset = DpOffset(x = MaterialTheme.spacing.medium, y = 0.dp),
            shape = MaterialTheme.shapes.large,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            values.forEachIndexed { index, option ->
                SelectableDropdownMenuItem(
                    selected = option == value,
                    onClick = {
                        expanded = false
                        onValueChange(option)
                    },
                    text = {
                        Text(
                            text = valueToText(option),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    },
                    shapes = MenuDefaults.itemShape(index, values.size),
                    selectedLeadingIcon = {
                        Icon(
                            imageVector = ImageVector.vectorResource(R.drawable.ic_sym_check_fill),
                            contentDescription = null,
                        )
                    },
                )
            }
        }
    }
}
