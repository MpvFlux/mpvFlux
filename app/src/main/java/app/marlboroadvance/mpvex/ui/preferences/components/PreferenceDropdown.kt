package app.marlboroadvance.mpvex.ui.preferences.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.SelectableDropdownMenuItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.presentation.components.sheetButtonColor
import app.marlboroadvance.mpvex.ui.preferences.PreferenceItem
import app.marlboroadvance.mpvex.ui.theme.Alpha
import app.marlboroadvance.mpvex.ui.theme.ComponentSize
import app.marlboroadvance.mpvex.ui.theme.IconSize
import app.marlboroadvance.mpvex.ui.theme.spacing

/** Widest a value may get before it is cut off, so the row title keeps its room. */
private val ValuePillMaxWidth = 168.dp

/**
 * Current value of a row that opens a menu or a bottom sheet, with a down arrow. Not a button:
 * the whole row is. [arrowRotation] is read while drawing.
 */
@Composable
fun PreferenceValuePill(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    arrowRotation: () -> Float = { 0f },
) {
    val content = MaterialTheme.colorScheme.onSurface
    Surface(
        shape = CircleShape,
        color = sheetButtonColor(),
        contentColor = if (enabled) content else content.copy(alpha = Alpha.disabled),
        modifier = modifier.widthIn(max = ValuePillMaxWidth),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(
                start = MaterialTheme.spacing.small,
                end = MaterialTheme.spacing.extraSmall,
                top = MaterialTheme.spacing.extraSmall,
                bottom = MaterialTheme.spacing.extraSmall,
            ),
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Icon(
                imageVector = ImageVector.vectorResource(R.drawable.ic_sym_arrow_drop_down_fill),
                contentDescription = null,
                modifier = Modifier.size(IconSize.medium).graphicsLayer { rotationZ = arrowRotation() },
            )
        }
    }
}

/** Row whose current [value] is picked in a bottom sheet or a menu that [onClick] opens. */
@Composable
fun ValuePreference(
    title: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null,
    summary: String? = null,
    enabled: Boolean = true,
    arrowRotation: () -> Float = { 0f },
) {
    PreferenceItem(
        title = title,
        summary = summary,
        icon = icon,
        enabled = enabled,
        onClick = onClick,
        trailingContent = { PreferenceValuePill(value, enabled = enabled, arrowRotation = arrowRotation) },
        modifier = modifier.semantics { role = Role.DropdownList },
    )
}

/**
 * Single-choice setting with a short list of options in an anchored menu. [valueLabel] replaces the
 * shown value when it isn't one of the options, such as a custom number.
 */
@Composable
fun <T> ListPreference(
    title: String,
    value: T,
    onValueChange: (T) -> Unit,
    values: List<T>,
    label: @Composable (T) -> String,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null,
    summary: String? = null,
    valueLabel: String = label(value),
    enabled: Boolean = true,
) {
    var expanded by remember { mutableStateOf(false) }
    val arrowRotation = animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "preference_dropdown_arrow",
    )

    Box(modifier = modifier) {
        ValuePreference(
            title = title,
            value = valueLabel,
            onClick = { expanded = true },
            icon = icon,
            summary = summary,
            enabled = enabled,
            arrowRotation = { arrowRotation.value },
        )
        // The menu opens under the value, at the end of the row.
        Box(Modifier.align(Alignment.BottomEnd)) {
            PreferenceMenu(
                expanded = expanded,
                onDismiss = { expanded = false },
                values = values,
                selected = value,
                onSelect = onValueChange,
                label = label,
            )
        }
    }
}

/** The menu of a [ListPreference], for other things that open one. */
@Composable
fun <T> PreferenceMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    values: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    label: @Composable (T) -> String,
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        modifier = Modifier.widthIn(min = ComponentSize.menuMinWidth),
        offset = DpOffset(x = -MaterialTheme.spacing.medium, y = 0.dp),
        shape = MaterialTheme.shapes.large,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {
        values.forEachIndexed { index, option ->
            SelectableDropdownMenuItem(
                selected = option == selected,
                onClick = {
                    onDismiss()
                    onSelect(option)
                },
                text = { Text(text = label(option), style = MaterialTheme.typography.bodyLarge) },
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
