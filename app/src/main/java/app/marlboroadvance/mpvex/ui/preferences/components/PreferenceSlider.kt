package app.marlboroadvance.mpvex.ui.preferences.components

import app.marlboroadvance.mpvex.ui.preferences.preferenceRowColors
import app.marlboroadvance.mpvex.ui.preferences.preferenceRowShapes
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SegmentedListItem
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.SliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import app.marlboroadvance.mpvex.ui.preferences.PreferenceTitle
import kotlin.math.roundToInt

/** Above this many steps the tick marks blur into a line, so they are not drawn. */
private const val MaxVisibleTicks = 30

/**
 * Integer slider row in the shared list-item layout, snapped to [step] between [min] and [max].
 *
 * [value] may be off the grid (for example a custom value saved earlier). The thumb then shows
 * the nearest step, but nothing is written until the user moves the slider, and [valueLabel]
 * keeps showing the real saved value until then. [onValueChangeFinished] gets the snapped value
 * when a drag ends. [trailing] is an optional action next to the title.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PreferenceSlider(
    value: Int,
    onValueChangeFinished: (Int) -> Unit,
    min: Int,
    max: Int,
    step: Int,
    title: @Composable () -> Unit,
    valueLabel: @Composable (Int) -> String,
    modifier: Modifier = Modifier,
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
    LaunchedEffect(value, sliderState) {
        if (!dragging) sliderState.value = value.toFloat().coerceIn(minF, maxF)
    }
    val shown = if (dragging) snap(sliderState.value) else value

    SegmentedListItem(
        shapes = preferenceRowShapes(),
        modifier = modifier,
        enabled = enabled,
        trailingContent = trailing,
        supportingContent = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(text = valueLabel(shown), style = MaterialTheme.typography.bodySmall)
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
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        colors = preferenceRowColors(),
    ) {
        PreferenceTitle(title)
    }
}
