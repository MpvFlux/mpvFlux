package app.marlboroadvance.mpvex.ui.preferences.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import app.marlboroadvance.mpvex.ui.preferences.PreferenceRowIcon
import app.marlboroadvance.mpvex.ui.theme.Alpha
import app.marlboroadvance.mpvex.ui.theme.spacing
import kotlin.math.roundToInt

/** Above this many steps the tick marks blur into a line, so they are not drawn. */
private const val MaxVisibleTicks = 30

/**
 * Integer slider row, snapped to [step] between [min] and [max], with the value next to the title.
 *
 * [value] may be off the grid (for example a custom value saved earlier). The thumb then shows
 * the nearest step, but nothing is written until the user moves the slider, and [valueLabel]
 * keeps showing the real saved value until then. [onValueChangeFinished] gets the snapped value
 * when a drag ends. [trailing] is an optional action after the value.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PreferenceSlider(
    title: String,
    value: Int,
    onValueChangeFinished: (Int) -> Unit,
    min: Int,
    max: Int,
    step: Int,
    valueLabel: @Composable (Int) -> String,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null,
    summary: String? = null,
    enabled: Boolean = true,
    trailing: (@Composable () -> Unit)? = null,
) {
    val minF = min.toFloat()
    val maxF = max.toFloat()
    val steps = ((max - min) / step - 1).coerceAtLeast(0)

    fun snap(raw: Float): Int =
        (min + ((raw - minF) / step).roundToInt() * step).coerceIn(min, max)

    val sliderState = remember(minF, maxF, steps) {
        SliderState(value = value.toFloat().coerceIn(minF, maxF), steps = steps, trackRange = minF..maxF)
    }
    var dragging by remember { mutableStateOf(false) }
    val currentOnFinished by rememberUpdatedState(onValueChangeFinished)

    // Follow the saved value whenever the user is not dragging, so external changes sync.
    SideEffect(value, sliderState) {
        if (!dragging) sliderState.value = value.toFloat().coerceIn(minF, maxF)
    }
    val shown = if (dragging) snap(sliderState.value) else value

    val shownLabel = valueLabel(shown)
    val scheme = MaterialTheme.colorScheme

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = MaterialTheme.spacing.medium)
            .padding(top = MaterialTheme.spacing.small, bottom = MaterialTheme.spacing.extraSmall)
            .alpha(if (enabled) 1f else Alpha.disabled),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
        ) {
            if (icon != null) PreferenceRowIcon(icon, tint = scheme.onSurfaceVariant)
            Column(Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.bodyLarge, color = scheme.onSurface)
                if (summary != null) {
                    Text(text = summary, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                }
            }
            Text(
                text = shownLabel,
                style = MaterialTheme.typography.labelLarge,
                color = scheme.primary,
                // The slider below reads the same value.
                modifier = Modifier.clearAndSetSemantics { },
            )
            if (trailing != null) trailing()
        }
        Slider(
            state = sliderState,
            onValueChange = {
                dragging = true
                sliderState.value = it
            },
            onValueChangeFinished = {
                dragging = false
                currentOnFinished(snap(sliderState.value))
            },
            enabled = enabled,
            track = { state ->
                if (steps <= MaxVisibleTicks) {
                    SliderDefaults.Track(sliderState = state, enabled = enabled)
                } else {
                    SliderDefaults.Track(sliderState = state, enabled = enabled, drawTick = { _, _ -> })
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .semantics {
                    contentDescription = title
                    stateDescription = shownLabel
                },
        )
    }
}
