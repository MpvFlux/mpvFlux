@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package app.marlboroadvance.mpvex.ui.player.controls.components

import kotlin.math.ceil
import kotlinx.coroutines.delay
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.computedStateOf
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import kotlin.math.abs
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.Surface
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.ui.unit.DpSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.preferences.SeekbarStyle
import app.marlboroadvance.mpvex.preferences.TimerColor
import app.marlboroadvance.mpvex.ui.player.controls.LocalPlayerButtonsClickEvent
import app.marlboroadvance.mpvex.ui.player.controls.PlayerChrome
import app.marlboroadvance.mpvex.ui.player.controls.rememberReduceMotion
import app.marlboroadvance.mpvex.ui.theme.Alpha
import app.marlboroadvance.mpvex.ui.theme.spacing
import dev.vivvvek.seeker.Segment
import `is`.xyz.mpv.Utils
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.StateFlow

@Composable
fun SeekbarWithTimers(
    positionFlow: StateFlow<Float>,
    durationFlow: StateFlow<Float>,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    timersInverted: Pair<Boolean, Boolean>,
    positionTimerOnClick: (() -> Unit)?,
    durationTimerOnCLick: () -> Unit,
    chapters: ImmutableList<Segment>,
    seekbarStyle: SeekbarStyle = SeekbarStyle.Thick,
    loopStart: Float? = null,
    loopEnd: Float? = null,
    modifier: Modifier = Modifier,
    hideBackground: Boolean = false,
    timerColor: TimerColor = TimerColor.White,
) {
    val clickEvent = LocalPlayerButtonsClickEvent.current
    val haptics = LocalHapticFeedback.current
    var isUserInteracting by remember { mutableStateOf(false) }
    // Changes on every pointer event. Composition only reads what is derived from it below.
    val userPosition = remember { mutableFloatStateOf(0f) }
    val dragSecond by remember { computedStateOf { userPosition.floatValue.toInt() } }
    // Where the current drag started, for the "+0:45" in the bubble.
    var dragStartPosition by remember { mutableFloatStateOf(0f) }

    val position by positionFlow.collectAsState()
    val duration by durationFlow.collectAsState()

    SideEffect(isUserInteracting) {
        if (isUserInteracting) dragStartPosition = position
    }
    // 1 = normal scrub; below 1 while the finger is held away from the bar (fine scrub).
    var fineScrubRate by remember { mutableFloatStateOf(1f) }
    val reduceMotion = rememberReduceMotion()
    // One confirming tick when playback reaches the end.
    val atEnd = duration > 0f && position >= duration - 1f && !isUserInteracting
    SideEffect(atEnd) {
        if (atEnd) haptics.performHapticFeedback(HapticFeedbackType.Confirm)
    }
    // A light tick when a drag crosses into another chapter.
    val dragChapter by remember(chapters) {
        derivedStateOf {
            if (isUserInteracting && chapters.size > 1) {
                chapters.indexOfLast { it.start <= userPosition.floatValue }
            } else {
                -1
            }
        }
    }
    var lastDragChapter by remember { mutableStateOf(-1) }
    SideEffect(dragChapter) {
        if (dragChapter >= 0 && lastDragChapter >= 0 && dragChapter != lastDragChapter) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        lastDragChapter = dragChapter
    }

    val glidePosition = remember { mutableFloatStateOf(positionFlow.value) }
    // Only read by the glide below, so a new size doesn't recompose anything.
    val barWidthPx = remember { mutableIntStateOf(0) }

    // Position now arrives at ~1 Hz (whole-second ticks) to save battery. Bridge the gap over
    // 1 s so the thumb glides at playback rate between ticks, but only redraw when the thumb has
    // moved half a pixel, and at most 30 times a second. On a long video a whole second is less
    // than that, so it takes a single redraw instead of one per display frame. Large deltas
    // (user seeks, playlist/file changes) snap instantly instead of slow-crawling across the bar.
    LaunchedEffect(position, isUserInteracting) {
        val start = glidePosition.floatValue
        val delta = position - start
        if (isUserInteracting || delta == 0f) return@LaunchedEffect
        val length = durationFlow.value
        val steps = when {
            abs(delta) > 2f || length <= 0f -> 1
            else -> ceil(abs(delta) / length * barWidthPx.intValue * 2f).toInt().coerceIn(1, 30)
        }
        for (step in 1..steps) {
            glidePosition.floatValue = if (step == steps) position else start + delta * step / steps
            if (step < steps) delay(1000L / steps)
        }
    }

    Row(
        modifier = modifier.height(MaterialTheme.spacing.extraLarge),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall),
    ) {
        VideoTimer(
            value = if (isUserInteracting) dragSecond.toFloat() else position,
            isInverted = timersInverted.first,
            // Only tappable when it has a job; otherwise plain text with no ripple.
            onClick = positionTimerOnClick?.let { handler ->
                {
                    clickEvent()
                    handler()
                }
            },
            hideBackground = hideBackground,
            timerColor = timerColor,
            modifier = Modifier.widthIn(min = 72.dp),
        )

        Box(
            // The whole 48dp row height is the touch area: the Slider itself handles
            // taps and drags, with no extra gesture layer underneath.
            modifier = Modifier.weight(1f).height(MaterialTheme.spacing.extraLarge).onSizeChanged { barWidthPx.intValue = it.width },
            contentAlignment = Alignment.Center,
        ) {
            // glidePosition can change up to 30 times a second between position ticks.
            // Reading it here re-ran this whole composable (timers, gesture modifiers and all)
            // on every step while the controls were visible. It's now read only
            // inside AnimatedSeekbar, so just the seekbar itself recomposes per frame.
            AnimatedSeekbar(
                position = { if (isUserInteracting) userPosition.floatValue else glidePosition.floatValue },
                duration = duration,
                chapters = chapters,
                seekbarStyle = seekbarStyle,
                onSeek = { newPos -> if (!isUserInteracting) isUserInteracting = true; userPosition.floatValue = newPos; onValueChange(newPos) },
                onSeekFinished = { glidePosition.floatValue = userPosition.floatValue; isUserInteracting = false; onValueChangeFinished() },
                loopStart = loopStart,
                loopEnd = loopEnd,
                onFineScrubRate = { fineScrubRate = it },
            )

            // Time bubble above the thumb while dragging. It pops out of the handle: the
            // bubble itself (not the full-width row) springs up from its bottom centre.
            androidx.compose.animation.AnimatedVisibility(
                visible = isUserInteracting && duration > 0f,
                enter = androidx.compose.animation.fadeIn(tween(120)),
                exit = androidx.compose.animation.fadeOut(tween(150)),
                modifier = Modifier.align(Alignment.TopCenter).offset(y = (-36).dp),
            ) {
                @OptIn(ExperimentalAnimationApi::class)
                SeekBubble(
                    position = { userPosition.floatValue },
                    duration = duration,
                    startPosition = dragStartPosition,
                    chapters = chapters,
                    thumbSlotWidth = seekbarMetrics(seekbarStyle).thumbWidth,
                    fineScrubRate = fineScrubRate,
                    popModifier = Modifier.animateEnterExit(
                        enter = if (reduceMotion) EnterTransition.None else scaleIn(
                            animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                            initialScale = 0.5f,
                            transformOrigin = TransformOrigin(0.5f, 1f),
                        ),
                        exit = if (reduceMotion) ExitTransition.None else scaleOut(
                            animationSpec = tween(150),
                            targetScale = 0.8f,
                            transformOrigin = TransformOrigin(0.5f, 1f),
                        ),
                    ),
                )
            }
        }

        VideoTimer(
            value = if (timersInverted.second) position - duration else duration,
            isInverted = timersInverted.second,
            onClick = {
                clickEvent()
                durationTimerOnCLick()
            },
            hideBackground = hideBackground,
            timerColor = timerColor,
            modifier = Modifier.widthIn(min = 72.dp),
        )
    }
}

/** Passes the (per-frame) animated position down as a lambda so only the draw/sync phase reads it. */
@Composable
private fun AnimatedSeekbar(
    position: () -> Float,
    duration: Float,
    chapters: ImmutableList<Segment>,
    seekbarStyle: SeekbarStyle,
    onSeek: (Float) -> Unit,
    onSeekFinished: () -> Unit,
    loopStart: Float?,
    loopEnd: Float?,
    onFineScrubRate: (Float) -> Unit,
) {
    StandardSeekbarImpl(
        position = position,
        duration = duration,
        chapters = chapters,
        seekbarStyle = seekbarStyle,
        onSeek = onSeek,
        onSeekFinished = onSeekFinished,
        loopStart = loopStart,
        loopEnd = loopEnd,
        onFineScrubRate = onFineScrubRate,
    )
}

@Composable
fun VideoTimer(
    value: Float,
    isInverted: Boolean,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    hideBackground: Boolean = false,
    timerColor: TimerColor = TimerColor.White,
) {
    // A round dark pill in both themes, so white and the light accent stay readable over
    // video. Follows "hide button background" like every other control.
    // The accent is darker than white, so it needs a denser scrim to reach 4.5:1 on bright video.
    val scrimAlpha = when (timerColor) {
        TimerColor.Primary -> PlayerChrome.StrongFillAlpha
        TimerColor.White -> PlayerChrome.ScrimAlpha
    }
    val containerColor = if (hideBackground) Color.Transparent else Color.Black.copy(alpha = scrimAlpha)
    val contentColor = when (timerColor) {
        // The light tone of the theme's primary, the same in light and dark theme.
        TimerColor.Primary -> MaterialTheme.colorScheme.primaryFixedDim
        TimerColor.White -> Color.White
    }
    // Clean M3 label type with tabular numerals so digits don't jitter as they tick.
    val timeText: @Composable () -> Unit = {
        Text(
            text = Utils.prettyTime(value.toInt(), isInverted),
            maxLines = 1,
            softWrap = false,
            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
            textAlign = TextAlign.Center,
        )
    }
    if (onClick != null) {
        // Extra-small button; it adds the 48dp touch target around itself.
        FilledTonalButton(
            onClick = onClick,
            modifier = modifier.heightIn(min = ButtonDefaults.ExtraSmallContainerHeight),
            shapes = ButtonDefaults.shapes(shape = CircleShape),
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = containerColor,
                contentColor = contentColor,
            ),
            elevation = null,
            contentPadding = PaddingValues(
                horizontal = MaterialTheme.spacing.small,
                vertical = PlayerChrome.PillVerticalPadding,
            ),
        ) {
            timeText()
        }
    } else {
        // Nothing to press, so plain text on the same pill.
        Surface(
            modifier = modifier.heightIn(min = ButtonDefaults.ExtraSmallContainerHeight),
            shape = CircleShape,
            color = containerColor,
            contentColor = contentColor,
        ) {
            Box(
                modifier = Modifier.padding(
                    horizontal = MaterialTheme.spacing.small,
                    vertical = PlayerChrome.PillVerticalPadding,
                ),
                contentAlignment = Alignment.Center,
            ) {
                timeText()
            }
        }
    }
}

@Composable
fun StandardSeekbar(
    position: Float,
    duration: Float,
    chapters: ImmutableList<Segment>,
    seekbarStyle: SeekbarStyle = SeekbarStyle.Standard,
    onSeek: (Float) -> Unit,
    onSeekFinished: () -> Unit,
    loopStart: Float? = null,
    loopEnd: Float? = null,
    modifier: Modifier = Modifier,
) {
    StandardSeekbarImpl(
        position = { position },
        duration = duration,
        chapters = chapters,
        seekbarStyle = seekbarStyle,
        onSeek = onSeek,
        onSeekFinished = onSeekFinished,
        loopStart = loopStart,
        loopEnd = loopEnd,
        modifier = modifier,
    )
}

/** Caches the chapter clip path, which only depends on the track size, so it isn't rebuilt on every draw frame. */
private class ChapterGapCache {
    private var trackSize: Size? = null
    private var stopInset = 0f
    private var path: Path? = null

    /** The track minus a cut at each chapter start, or null when there is nothing to cut. */
    fun get(scope: DrawScope, chapters: List<Segment>, duration: Float, stopInset: Float): Path? {
        if (scope.size != trackSize || stopInset != this.stopInset) {
            trackSize = scope.size
            this.stopInset = stopInset
            path = with(scope) {
                chapterGapPath(visibleChapterFractions(chapters, duration, size.width, 12.dp.toPx()), stopInset)
            }
        }
        return path
    }
}

@Composable
private fun StandardSeekbarImpl(
    position: () -> Float,
    duration: Float,
    chapters: ImmutableList<Segment>,
    seekbarStyle: SeekbarStyle,
    onSeek: (Float) -> Unit,
    onSeekFinished: () -> Unit,
    loopStart: Float?,
    loopEnd: Float?,
    modifier: Modifier = Modifier,
    onFineScrubRate: (Float) -> Unit = {},
) {
    // Until the duration is known the bar is dimmed and not interactive.
    val ready = duration > 0f
    // primaryFixedDim stays light in both themes, so the played track reads over dimmed video.
    val activeColor = MaterialTheme.colorScheme.primaryFixedDim.let { if (ready) it else it.copy(alpha = Alpha.disabled) }
    // The unplayed part is a lower-emphasis take on the same accent, so it follows
    // dynamic colour in both light and dark themes.
    val inactiveColor = seekbarInactiveColor(activeColor)
    // A-B loop markers use the theme's tertiary so they follow dynamic colour.
    val loopColor = MaterialTheme.colorScheme.tertiary
    val interactionSource = remember { MutableInteractionSource() }
    val metrics = seekbarMetrics(seekbarStyle)
    // Material3 1.5.0: a Slider with custom thumb/track takes a SliderState. The range is part of
    // the key so the state is rebuilt when the duration becomes known. The (per-frame) position
    // is pushed into the state from a snapshotFlow, so the slider itself doesn't recompose per
    // frame (drags update the state themselves and report through onSeek).
    val seekRange = 0f..duration.coerceAtLeast(0.1f)
    val sliderState = remember(seekRange) { SliderState(value = position(), trackRange = seekRange) }
    LaunchedEffect(sliderState) {
        snapshotFlow { position() }.collect { if (sliderState.value != it) sliderState.value = it }
    }
    val chapterCache = remember(chapters, duration) { ChapterGapCache() }
    val fine = remember { FineScrub() }
    // Whole seconds only, read inside the semantics block, so TalkBack updates ~1 Hz
    // without recomposing per frame.
    val spokenSeconds = remember(sliderState) { derivedStateOf { sliderState.value.toInt() } }

    val seekLabel = stringResource(R.string.seekbar_description)
    val positionTemplate = stringResource(R.string.seekbar_position)

    // The accent goes into the disabled slots too: activeColor is already dimmed until ready.
    val colors = SliderDefaults.colors(
        thumbColor = activeColor,
        activeTrackColor = activeColor,
        inactiveTrackColor = inactiveColor,
        disabledThumbColor = activeColor,
        disabledActiveTrackColor = activeColor,
        disabledInactiveTrackColor = inactiveColor,
    )

    Slider(
        state = sliderState,
        onValueChange = { onSeek(fine.map(it, seekRange)) },
        onValueChangeFinished = { fine.reset(); onFineScrubRate(1f); onSeekFinished() },
        enabled = ready,
        modifier = modifier
            .fillMaxWidth()
            .height(MaterialTheme.spacing.extraLarge)
            .semantics {
                contentDescription = seekLabel
                stateDescription = positionTemplate.format(
                    Utils.prettyTime(spokenSeconds.value),
                    Utils.prettyTime(duration.toInt()),
                )
            }
            // Watches the pointer (without consuming) so holding the finger away from the
            // bar slows the scrub: 1x near the bar, then 0.5x, 0.25x and 0.1x further away.
            .pointerInput(fine) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    do {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        val distance = (abs(change.position.y - size.height / 2f) - size.height / 2f).coerceAtLeast(0f)
                        val rate = when {
                            distance < 32.dp.toPx() -> 1f
                            distance < 96.dp.toPx() -> 0.5f
                            distance < 160.dp.toPx() -> 0.25f
                            else -> 0.1f
                        }
                        if (rate != fine.rate) {
                            fine.rate = rate
                            onFineScrubRate(rate)
                        }
                    } while (change.pressed)
                    if (fine.rate != 1f) onFineScrubRate(1f)
                    fine.rate = 1f
                }
            },
        interactionSource = interactionSource,
        track = { state ->
            // Chapter cuts and loop markers are draw-only and scoped to the track slot, so
            // the thumb, touch area and semantics are untouched.
            Box(
                modifier = Modifier.drawWithContent {
                    val kept = chapterCache.get(this, chapters, duration, metrics.trackCorner.toPx())
                    if (kept == null) drawContent() else clipPath(kept) { this@drawWithContent.drawContent() }
                    drawLoopMarkers(duration, loopStart, loopEnd, loopColor)
                },
            ) {
                // Passing trackCornerSize selects the library track whose ends shrink as the
                // thumb approaches, instead of vanishing. The corner is the Material 3 track shape.
                val cornerSize = metrics.trackCorner
                // That track keeps drawing its stop dot under the thumb, so only draw the dot
                // while it is clear of the thumb and its gap.
                val stopIndicator: DrawScope.(Offset) -> Unit = { offset ->
                    val thumbEdge = size.width * (state.value / state.trackRange.endInclusive) +
                        (metrics.thumbWidth / 2 + metrics.thumbGap).toPx()
                    if (offset.x - SliderDefaults.TrackStopIndicatorSize.toPx() / 2f > thumbEdge) {
                        with(SliderDefaults) {
                            drawStopIndicator(offset, TrackStopIndicatorSize, activeColor)
                        }
                    }
                }
                if (seekbarStyle == SeekbarStyle.Standard) {
                    // Default Material 3 height and thumb gap.
                    SliderDefaults.Track(
                        sliderState = state,
                        trackCornerSize = cornerSize,
                        enabled = ready,
                        colors = colors,
                        drawStopIndicator = stopIndicator,
                    )
                } else {
                    SliderDefaults.Track(
                        sliderState = state,
                        trackCornerSize = cornerSize,
                        modifier = Modifier.height(metrics.trackHeight),
                        enabled = ready,
                        colors = colors,
                        drawStopIndicator = stopIndicator,
                        thumbTrackGapSize = metrics.thumbGap,
                    )
                }
            }
        },
        thumb = {
            // The library's thumb halves its width while pressed or dragged.
            if (seekbarStyle == SeekbarStyle.Standard) {
                SliderDefaults.Thumb(interactionSource = interactionSource, colors = colors, enabled = ready)
            } else {
                SliderDefaults.Thumb(
                    interactionSource = interactionSource,
                    colors = colors,
                    enabled = ready,
                    thumbSize = DpSize(metrics.thumbWidth, metrics.thumbHeight),
                )
            }
        },
    )
}

/**
 * The track area with a small see-through cut at each chapter start, or null without chapters.
 * The track is clipped to it, so the cuts are left out rather than painted over. [fractions] map
 * to the track width the same way the slider places its thumb. A cut that would slice the track's
 * stop dot is shortened.
 */
private fun DrawScope.chapterGapPath(fractions: List<Float>, stopInset: Float): Path? {
    if (fractions.isEmpty()) return null
    val halfGap = 2.dp.toPx()
    val corner = CornerRadius(2.dp.toPx())
    // The library centres its stop dot one corner radius in from the end.
    val dotStart = size.width - stopInset - 2.dp.toPx()
    val dotEnd = dotStart + 4.dp.toPx()
    val kept = Path()
    var cursor = 0f
    fun keep(end: Float) {
        if (end <= cursor) return
        val left = if (cursor <= 0f) CornerRadius.Zero else corner
        val right = if (end >= size.width) CornerRadius.Zero else corner
        kept.addRoundRect(
            RoundRect(
                left = cursor, top = 0f, right = end, bottom = size.height,
                topLeftCornerRadius = left, bottomLeftCornerRadius = left,
                topRightCornerRadius = right, bottomRightCornerRadius = right,
            ),
        )
    }
    for (fraction in fractions) {
        val start = size.width * fraction - halfGap
        var end = start + halfGap * 2f
        if (end > dotStart && start < dotEnd) end = dotStart
        if (end <= start) continue
        keep(start)
        cursor = end
    }
    keep(size.width)
    return kept
}

/** A-B loop markers and range highlight, drawn over either track. */
private fun DrawScope.drawLoopMarkers(duration: Float, loopStart: Float?, loopEnd: Float?, color: Color) {
    // Guarded against unknown/zero duration so fractions never divide by zero.
    if (duration <= 0f || (loopStart == null && loopEnd == null)) return
    // Never shorter than 16dp, so they stay visible on a slim track.
    val markerHeight = maxOf(16.dp.toPx(), size.height)
    val top = (size.height - markerHeight) / 2f
    fun xOf(seconds: Float) = (seconds / duration).coerceIn(0f, 1f) * size.width
    listOfNotNull(loopStart, loopEnd).forEach { marker ->
        drawLine(color = color, start = Offset(xOf(marker), top), end = Offset(xOf(marker), top + markerHeight), strokeWidth = 2.dp.toPx())
    }
    if (loopStart != null && loopEnd != null) {
        val minPx = xOf(minOf(loopStart, loopEnd))
        val maxPx = xOf(maxOf(loopStart, loopEnd))
        drawRect(color = color.copy(alpha = Alpha.loopRange), topLeft = Offset(minPx, top), size = Size(maxPx - minPx, markerHeight))
    }
}

/**
 * Maps the slider's raw (finger-driven) value to the scrub position. At rate 1 it is the raw
 * value; at a lower rate movement is scaled from an anchor set when the rate changed, so the
 * thumb never jumps when you slide your finger up or down.
 */
private class FineScrub {
    var rate = 1f
    private var applied = 1f
    private var anchorRaw = 0f
    private var anchorOut = 0f
    private var lastOut = 0f

    fun map(raw: Float, range: ClosedFloatingPointRange<Float>): Float {
        if (rate != applied) {
            anchorRaw = raw
            anchorOut = lastOut
            applied = rate
        }
        val out = if (rate >= 1f) raw else (anchorOut + (raw - anchorRaw) * rate).coerceIn(range.start, range.endInclusive)
        lastOut = out
        return out
    }

    fun reset() {
        rate = 1f
        applied = 1f
    }
}

/**
 * Per-style seekbar sizes. All styles use the Material 3 slider's track and thumb, whose
 * thumb halves its width on press.
 *
 * Standard - Material 3 XS, the library default: no sizes are passed to the player. The
 *            values here only mirror SliderTokens (material3 1.5.0) for the time bubble and
 *            the settings picker.
 * Slim     - 6dp track, 4x24dp thumb, 4dp gap. Custom: below the smallest M3 size.
 * Thick    - 20dp track with 8dp corners, 6x32dp thumb, 6dp gap. Custom: close to M3 S.
 */
internal data class SeekbarMetrics(
    val trackHeight: Dp,
    val trackCorner: Dp,
    val thumbWidth: Dp,
    val thumbHeight: Dp,
    val thumbGap: Dp,
)

internal fun seekbarMetrics(style: SeekbarStyle): SeekbarMetrics = when (style) {
    SeekbarStyle.Slim -> SeekbarMetrics(trackHeight = 6.dp, trackCorner = 3.dp, thumbWidth = 4.dp, thumbHeight = 24.dp, thumbGap = 4.dp)
    SeekbarStyle.Standard -> SeekbarMetrics(trackHeight = 16.dp, trackCorner = 8.dp, thumbWidth = 4.dp, thumbHeight = 44.dp, thumbGap = 6.dp)
    SeekbarStyle.Thick -> SeekbarMetrics(trackHeight = 20.dp, trackCorner = 8.dp, thumbWidth = 6.dp, thumbHeight = 32.dp, thumbGap = 6.dp)
}

/** Unplayed-track colour: the accent at 40%, a lower-emphasis tone that still reads over video. */
internal fun seekbarInactiveColor(activeColor: Color) = activeColor.copy(alpha = Alpha.seekbarInactiveTrack * activeColor.alpha)

/** Chapter starts as fractions of [duration], skipping a chapter at the very start. */
internal fun chapterFractions(chapters: List<Segment>, duration: Float): List<Float> {
    if (duration <= 0f || chapters.size < 2) return emptyList()
    return chapters.map { it.start / duration }.filter { it > 0.005f && it < 0.995f }.sorted()
}

/**
 * Visual-only chapter filtering shared by every style.
 * Does not change the chapters used for seeking, scrubbing, haptics or chapter menus.
 * Generic numbered scene markers are omitted; other boundaries are kept only when
 * there is enough horizontal room for them to remain individually legible.
 */
private val genericSceneChapter = Regex("^scene(?:[\\s_.:#-]*)(?:\\d+|[ivxlcdm]+)$", RegexOption.IGNORE_CASE)

internal fun visibleChapterFractions(
    chapters: List<Segment>,
    duration: Float,
    widthPx: Float,
    minimumSpacingPx: Float,
): List<Float> {
    if (!duration.isFinite() || duration <= 0f || chapters.size < 2 ||
        !widthPx.isFinite() || widthPx <= 0f
    ) return emptyList()

    val candidates = chapters.asSequence()
        .filterNot { genericSceneChapter.matches(it.name.trim()) }
        .map { it.start / duration }
        .filter { it.isFinite() && it > 0.005f && it < 0.995f }
        .distinct()
        .sorted()
        .toList()

    val minGap = minimumSpacingPx.coerceAtLeast(0f)
    val selected = ArrayList<Float>(candidates.size)
    for (fraction in candidates) {
        if (selected.isEmpty() || (fraction - selected.last()) * widthPx >= minGap) {
            selected.add(fraction)
        }
    }
    return selected
}

/**
 * Draws the settings picker's seek track: played pieces at [activeTrackHeightPx] in [activeColor], unplayed
 * pieces at [inactiveTrackHeightPx] in [inactiveColor], both centred on the same axis, a
 * gap around the thumb, small gaps where chapters start, and a stop dot. Outer ends use
 * [outerCornerPx]; edges next to a gap get smaller inside corners so the pieces read as one
 * track with cuts in it.
 */
internal fun DrawScope.drawSeekTrack(
    fraction: Float,
    chapterFractions: List<Float>,
    activeColor: Color,
    inactiveColor: Color,
    activeTrackHeightPx: Float,
    inactiveTrackHeightPx: Float,
    outerCornerPx: Float,
    innerCornerPx: Float,
    chapterGapHalfPx: Float,
    thumbGapHalfPx: Float,
    stopDotRadiusPx: Float,
) {
    val width = size.width
    val canvasHeight = size.height
    val playedPx = width * fraction.coerceIn(0f, 1f)

    // Cuts: the thumb gap and one small gap per chapter start.
    val cuts = buildList {
        if (thumbGapHalfPx > 0f) add((playedPx - thumbGapHalfPx) to (playedPx + thumbGapHalfPx))
        chapterFractions.forEach { f -> add((width * f - chapterGapHalfPx) to (width * f + chapterGapHalfPx)) }
    }.sortedBy { it.first }

    // Pieces of the track between cuts, split at the played position for colouring.
    val pieces = mutableListOf<Pair<Float, Float>>()
    var cursor = 0f
    for ((cutStart, cutEnd) in cuts) {
        if (cutStart > cursor) pieces += cursor to cutStart.coerceAtMost(width)
        cursor = maxOf(cursor, cutEnd)
    }
    if (cursor < width) pieces += cursor to width

    fun drawPiece(startX: Float, endX: Float, color: Color, heightPx: Float, roundLeft: Boolean, roundRight: Boolean) {
        if (endX - startX < 0.5f) return
        val outerRadius = outerCornerPx.coerceAtMost(heightPx / 2f)
        val inner = innerCornerPx.coerceAtMost(outerRadius)
        fun corner(x: Float): CornerRadius =
            if (x <= 0.5f || x >= width - 0.5f) CornerRadius(outerRadius) else CornerRadius(inner)
        val left = if (roundLeft) corner(startX) else CornerRadius.Zero
        val right = if (roundRight) corner(endX) else CornerRadius.Zero
        val top = (canvasHeight - heightPx) / 2f
        val path = Path()
        path.addRoundRect(
            RoundRect(
                left = startX, top = top, right = endX, bottom = top + heightPx,
                topLeftCornerRadius = left, bottomLeftCornerRadius = left,
                topRightCornerRadius = right, bottomRightCornerRadius = right,
            ),
        )
        drawPath(path, color)
    }

    for ((start, end) in pieces) {
        when {
            end <= playedPx -> drawPiece(start, end, activeColor, activeTrackHeightPx, roundLeft = true, roundRight = true)
            start >= playedPx -> drawPiece(start, end, inactiveColor, inactiveTrackHeightPx, roundLeft = true, roundRight = true)
            else -> {
                // Defensive: with a thumb gap a piece shouldn't span the play position,
                // but split it cleanly (each side at its own height) if it ever does.
                drawPiece(start, playedPx, activeColor, activeTrackHeightPx, roundLeft = true, roundRight = false)
                drawPiece(playedPx, end, inactiveColor, inactiveTrackHeightPx, roundLeft = false, roundRight = true)
            }
        }
    }

    // Stop indicator: a small dot at the end of the track while there is track left.
    if (stopDotRadiusPx > 0f) {
        val dotX = width - outerCornerPx.coerceAtMost(inactiveTrackHeightPx / 2f)
        val dotRadius = stopDotRadiusPx.coerceAtMost((inactiveTrackHeightPx / 2f - 0.5f).coerceAtLeast(0f))
        if (dotRadius > 0f && playedPx + thumbGapHalfPx < dotX - dotRadius) {
            drawCircle(color = activeColor, radius = dotRadius, center = Offset(dotX, canvasHeight / 2f))
        }
    }
}

/**
 * Small drawing of a seekbar style for the settings picker: sample chapter gaps,
 * 40% played and the style's thumb, at 60% of the real sizes so each
 * preview mirrors its style.
 */
@Composable
fun SeekbarStylePreview(style: SeekbarStyle, modifier: Modifier = Modifier, showChapters: Boolean = true) {
    val activeColor = MaterialTheme.colorScheme.primary
    val inactiveColor = seekbarInactiveColor(activeColor)
    Canvas(modifier = modifier.width(120.dp).height(28.dp)) {
        val fraction = 0.4f
        // ~0.6x of the real sizes, so the tallest thumb (44dp) fits the 28dp strip.
        val scale = 0.6f
        val metrics = seekbarMetrics(style)
        val trackH = metrics.trackHeight.toPx() * scale
        val thumbH = metrics.thumbHeight.toPx() * scale
        val thumbW = metrics.thumbWidth.toPx() * scale
        val chapterFractions = if (showChapters) listOf(0.18f, 0.72f) else emptyList()
        val thumbGapHalf = thumbW / 2f + metrics.thumbGap.toPx() * scale
        drawSeekTrack(
            fraction = fraction,
            chapterFractions = chapterFractions,
            activeColor = activeColor,
            inactiveColor = inactiveColor,
            activeTrackHeightPx = trackH,
            inactiveTrackHeightPx = trackH,
            outerCornerPx = metrics.trackCorner.toPx() * scale,
            innerCornerPx = 2.dp.toPx() * scale,
            chapterGapHalfPx = 2.dp.toPx() * scale,
            thumbGapHalfPx = thumbGapHalf,
            stopDotRadiusPx = 2.dp.toPx() * scale,
        )
        // The style's pill thumb, standing taller than the track.
        val x = size.width * fraction
        drawRoundRect(
            color = activeColor,
            topLeft = Offset(x - thumbW / 2f, (size.height - thumbH) / 2f),
            size = Size(thumbW, thumbH),
            cornerRadius = CornerRadius(thumbW / 2f),
        )
    }
}

/**
 * Bubble shown above the thumb while dragging: target time, chapter name (if any) and how
 * far the drag moved, e.g. "12:34 · Part B" and "+0:45". A fully rounded inverse-surface
 * capsule with tabular numerals that follows the thumb and stays inside the seekbar's width.
 */
@Composable
internal fun SeekBubble(
    // A lambda: it changes on every pointer event, and only the layout block reads it directly.
    position: () -> Float,
    duration: Float,
    startPosition: Float,
    chapters: ImmutableList<Segment>,
    thumbSlotWidth: Dp,
    modifier: Modifier = Modifier,
    /** Applied to the bubble itself after it's positioned, e.g. a pop-in scale. */
    popModifier: Modifier = Modifier,
    /** Below 1 while a fine scrub is active; shows a "Fine 0.5x" hint. */
    fineScrubRate: Float = 1f,
) {
    val currentPosition by rememberUpdatedState(position)
    // The texts change about once per second of video, not with every finger movement.
    val timeText by remember(chapters) {
        derivedStateOf {
            val chapterName = chapters.lastOrNull { it.start <= currentPosition() }?.name?.takeIf { it.isNotBlank() && chapters.size > 1 }
            Utils.prettyTime(currentPosition().toInt()) + (chapterName?.let { " · $it" } ?: "")
        }
    }
    val deltaText by remember(startPosition) {
        derivedStateOf {
            val delta = currentPosition() - startPosition
            (if (delta >= 0) "+" else "-") + Utils.prettyTime(kotlin.math.abs(delta).toInt())
        }
    }
    // The outer Box is the full-width positioning layer; the Surface inside is the pill.
    Box(
        modifier = modifier.semantics(mergeDescendants = true) {}.layout { measurable, constraints ->
            val placeable = measurable.measure(constraints.copy(minWidth = 0))
            val slot = thumbSlotWidth.roundToPx()
            val trackWidth = (constraints.maxWidth - slot).coerceAtLeast(0)
            val fraction = if (duration > 0f) (currentPosition() / duration).coerceIn(0f, 1f) else 0f
            val centerX = slot / 2 + (trackWidth * fraction).toInt()
            val x = (centerX - placeable.width / 2).coerceIn(0, (constraints.maxWidth - placeable.width).coerceAtLeast(0))
            layout(constraints.maxWidth, placeable.height) { placeable.place(x, 0) }
        }.then(popModifier),
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.inverseSurface,
            contentColor = MaterialTheme.colorScheme.inverseOnSurface,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = MaterialTheme.spacing.small, vertical = PlayerChrome.PillVerticalPadding),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
            ) {
                // Label for the value, body for the secondary text.
                Text(
                    text = timeText,
                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    // Takes only what is left after the drag hints, so they are never pushed out.
                    modifier = Modifier.weight(1f, fill = false),
                )
                // Secondary text is the same neutral at lower opacity, not a second hue.
                Text(
                    text = deltaText,
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = Alpha.inverseSecondaryText),
                    maxLines = 1,
                )
                if (fineScrubRate < 1f) {
                    Text(
                        text = stringResource(R.string.seekbar_fine_scrub, fineScrubRate.toString()),
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = Alpha.inverseSecondaryText),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
