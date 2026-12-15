@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package app.marlboroadvance.mpvex.ui.player.controls.components

import android.provider.Settings
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.indication
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.WavyProgressIndicatorDefaults
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.PI
import kotlin.math.sin
import kotlinx.coroutines.delay
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.preferences.SeekbarStyle
import app.marlboroadvance.mpvex.preferences.TimerColor
import app.marlboroadvance.mpvex.ui.player.controls.LocalPlayerButtonsClickEvent
import app.marlboroadvance.mpvex.ui.player.controls.PlayerChrome
import app.marlboroadvance.mpvex.ui.theme.Alpha
import app.marlboroadvance.mpvex.ui.theme.spacing
import dev.vivvvek.seeker.Segment
import `is`.xyz.mpv.Utils
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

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
    /** Drives the Expressive style's wave. */
    isPlaying: Boolean = false,
) {
    val clickEvent = LocalPlayerButtonsClickEvent.current
    val haptics = LocalHapticFeedback.current
    var isUserInteracting by remember { mutableStateOf(false) }
    var userPosition by remember { mutableFloatStateOf(0f) }
    // Where the current drag started, for the "+0:45" in the bubble.
    var dragStartPosition by remember { mutableFloatStateOf(0f) }

    val position by positionFlow.collectAsState()
    val duration by durationFlow.collectAsState()

    LaunchedEffect(isUserInteracting) {
        if (isUserInteracting) dragStartPosition = position
    }
    // 1 = normal scrub; below 1 while the finger is held away from the bar (fine scrub).
    var fineScrubRate by remember { mutableFloatStateOf(1f) }
    val reduceMotion = rememberReduceMotion()
    // One confirming tick when playback reaches the end.
    val atEnd = duration > 0f && position >= duration - 1f && !isUserInteracting
    LaunchedEffect(atEnd) {
        if (atEnd) haptics.performHapticFeedback(HapticFeedbackType.Confirm)
    }
    // A light tick when a drag crosses into another chapter.
    val dragChapter = if (isUserInteracting && chapters.size > 1) {
        chapters.indexOfLast { it.start <= userPosition }
    } else {
        -1
    }
    var lastDragChapter by remember { mutableStateOf(-1) }
    LaunchedEffect(dragChapter) {
        if (dragChapter >= 0 && lastDragChapter >= 0 && dragChapter != lastDragChapter) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        lastDragChapter = dragChapter
    }

    val scope = rememberCoroutineScope()
    val animatedPosition = remember { Animatable(positionFlow.value) }

    // Position now arrives at ~1 Hz (whole-second ticks) to save battery. Bridge the gap
    // with a 1s linear tween so the thumb glides at playback rate between ticks. Large
    // deltas (user seeks, playlist/file changes) snap instantly instead of slow-crawling
    // across the bar.
    LaunchedEffect(position, isUserInteracting) {
        if (!isUserInteracting && position != animatedPosition.value) {
            if (kotlin.math.abs(position - animatedPosition.value) > 2f) {
                animatedPosition.snapTo(position)
            } else {
                animatedPosition.animateTo(
                    targetValue = position,
                    animationSpec = tween(durationMillis = 1000, easing = LinearEasing),
                )
            }
        }
    }

    Row(
        modifier = modifier.height(48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall),
    ) {
        VideoTimer(
            value = if (isUserInteracting) userPosition else position,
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
            modifier = Modifier.weight(1f).height(48.dp),
            contentAlignment = Alignment.Center,
        ) {
            // animatedPosition changes on every frame of the 1 s glide between position ticks.
            // Reading it here re-ran this whole composable (timers, gesture modifiers and all)
            // at the display refresh rate while the controls were visible. It's now read only
            // inside AnimatedSeekbar, so just the seekbar itself recomposes per frame.
            AnimatedSeekbar(
                position = { if (isUserInteracting) userPosition else animatedPosition.value },
                duration = duration,
                chapters = chapters,
                isScrubbing = isUserInteracting,
                seekbarStyle = seekbarStyle,
                onSeek = { newPos -> if (!isUserInteracting) isUserInteracting = true; userPosition = newPos; onValueChange(newPos) },
                onSeekFinished = { scope.launch { animatedPosition.snapTo(userPosition) }; isUserInteracting = false; onValueChangeFinished() },
                loopStart = loopStart,
                loopEnd = loopEnd,
                onFineScrubRate = { fineScrubRate = it },
                isPlaying = isPlaying,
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
                    position = userPosition,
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
    isScrubbing: Boolean,
    seekbarStyle: SeekbarStyle,
    onSeek: (Float) -> Unit,
    onSeekFinished: () -> Unit,
    loopStart: Float?,
    loopEnd: Float?,
    onFineScrubRate: (Float) -> Unit,
    isPlaying: Boolean,
) {
    StandardSeekbarImpl(
        isPlaying = isPlaying,
        position = position,
        duration = duration,
        chapters = chapters,
        isScrubbing = isScrubbing,
        seekbarStyle = seekbarStyle,
        onSeek = onSeek,
        onSeekFinished = onSeekFinished,
        loopStart = loopStart,
        loopEnd = loopEnd,
        onFineScrubRate = onFineScrubRate,
    )
}

/** True when the system animation scale is 0 (reduced motion): decorative springs are skipped. */
@Composable
private fun rememberReduceMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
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
    val interactionSource = remember { MutableInteractionSource() }
    // A round dark pill in both themes, so white and the light accent stay readable over
    // video. Follows "hide button background" like every other control.
    val shape = CircleShape
    // Outer box = 48dp touch target; inner pill keeps its compact look and shows the
    // ripple. With no onClick the timer is plain text (no ripple, nothing to press).
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .then(
                if (onClick != null) {
                    Modifier.clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.Center,
        propagateMinConstraints = true,
    ) {
        Box(
            modifier = Modifier
                .wrapContentHeight()
                .clip(shape)
                .then(
                    if (hideBackground) {
                        Modifier
                    } else {
                        Modifier.background(Color.Black.copy(alpha = PlayerChrome.ScrimAlpha))
                    },
                )
                .then(if (onClick != null) Modifier.indication(interactionSource, ripple()) else Modifier)
                .padding(horizontal = MaterialTheme.spacing.small, vertical = PlayerChrome.PillVerticalPadding),
            contentAlignment = Alignment.Center,
        ) {
            // Clean M3 label type with tabular numerals so digits don't jitter as they tick.
            Text(
                text = Utils.prettyTime(value.toInt(), isInverted),
                maxLines = 1,
                softWrap = false,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Medium,
                    fontFeatureSettings = "tnum",
                ),
                color = when (timerColor) {
                    // The light tone of the theme's primary, the same in light and dark theme.
                    TimerColor.Primary -> MaterialTheme.colorScheme.primaryFixedDim
                    TimerColor.White -> Color.White
                },
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
fun StandardSeekbar(
    position: Float,
    duration: Float,
    chapters: ImmutableList<Segment>,
    isScrubbing: Boolean = false,
    seekbarStyle: SeekbarStyle = SeekbarStyle.Standard,
    onSeek: (Float) -> Unit,
    onSeekFinished: () -> Unit,
    loopStart: Float? = null,
    loopEnd: Float? = null,
    modifier: Modifier = Modifier,
    isPlaying: Boolean = false,
) {
    StandardSeekbarImpl(
        isPlaying = isPlaying,
        position = { position },
        duration = duration,
        chapters = chapters,
        isScrubbing = isScrubbing,
        seekbarStyle = seekbarStyle,
        onSeek = onSeek,
        onSeekFinished = onSeekFinished,
        loopStart = loopStart,
        loopEnd = loopEnd,
        modifier = modifier,
    )
}

/** Caches the width-dependent chapter filtering so it isn't redone on every draw frame. */
private class ChapterFractionCache {
    private var widthPx = -1f
    private var result: List<Float> = emptyList()

    fun get(chapters: List<Segment>, duration: Float, width: Float, minSpacing: Float): List<Float> {
        if (width != widthPx) {
            widthPx = width
            result = visibleChapterFractions(chapters, duration, width, minSpacing)
        }
        return result
    }
}

@Composable
private fun StandardSeekbarImpl(
    position: () -> Float,
    duration: Float,
    chapters: ImmutableList<Segment>,
    isScrubbing: Boolean,
    seekbarStyle: SeekbarStyle,
    onSeek: (Float) -> Unit,
    onSeekFinished: () -> Unit,
    loopStart: Float?,
    loopEnd: Float?,
    modifier: Modifier = Modifier,
    onFineScrubRate: (Float) -> Unit = {},
    isPlaying: Boolean = false,
) {
    // Until the duration is known the bar is dimmed and not interactive.
    val ready = duration > 0f
    // primaryFixedDim stays light in both themes, so the played track reads over dimmed video.
    val activeColor = MaterialTheme.colorScheme.primaryFixedDim.let { if (ready) it else it.copy(alpha = Alpha.disabled) }
    // The unplayed part is a lower-emphasis take on the same accent, so it follows
    // dynamic colour in both light and dark themes.
    val inactiveColor = seekbarInactiveColor(activeColor)
    val reduceMotion = rememberReduceMotion()
    // A-B loop markers use the theme's tertiary so they follow dynamic colour.
    val loopColor = MaterialTheme.colorScheme.tertiary
    val interactionSource = remember { MutableInteractionSource() }
    val metrics = seekbarMetrics(seekbarStyle)
    // Track geometry never changes while dragging: nothing shrinks or grows, so the bar
    // never jumps under the finger. Only the thumb reacts (below), plus the time bubble.

    // Thumb micro-interaction on the theme's fast spatial spring. While scrubbing, the
    // Standard and Thick pills narrow and Expressive's pill grows taller.
    val thumbWidth by animateDpAsState(
        targetValue = if (isScrubbing) metrics.thumbDragWidth else metrics.thumbWidth,
        animationSpec = if (reduceMotion) snap() else MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "seekThumbWidth",
    )
    val thumbHeight by animateDpAsState(
        targetValue = if (isScrubbing) metrics.thumbDragHeight else metrics.thumbHeight,
        animationSpec = if (reduceMotion) snap() else MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "seekThumbHeight",
    )
    // Material3 1.5.0: a Slider with custom thumb/track takes a SliderState. The range is part of
    // the key so the state is rebuilt when the duration becomes known. The (per-frame) position
    // is pushed into the state from a snapshotFlow, so the slider itself doesn't recompose per
    // frame (drags update the state themselves and report through onSeek).
    val seekRange = 0f..duration.coerceAtLeast(0.1f)
    val sliderState = remember(seekRange) { SliderState(value = position(), trackRange = seekRange) }
    LaunchedEffect(sliderState) {
        snapshotFlow { position() }.collect { if (sliderState.value != it) sliderState.value = it }
    }
    val chapterCache = remember(chapters, duration) { ChapterFractionCache() }
    val fine = remember { FineScrub() }
    // Whole seconds only, read inside the semantics block, so TalkBack updates ~1 Hz
    // without recomposing per frame.
    val spokenSeconds = remember(sliderState) { derivedStateOf { sliderState.value.toInt() } }

    val seekLabel = stringResource(R.string.seekbar_description)
    val positionTemplate = stringResource(R.string.seekbar_position)

    // Standard and Thick: one track drawn in pieces around the thumb and chapter starts.
    val cutTrack: @Composable (SliderState) -> Unit = { sliderState ->
        Canvas(modifier = Modifier.fillMaxWidth().height(metrics.activeTrackHeight)) {
            val range = (sliderState.trackRange.endInclusive - sliderState.trackRange.start).takeIf { it > 0f } ?: 1f
            val fraction = ((sliderState.value - sliderState.trackRange.start) / range).coerceIn(0f, 1f)
            drawSeekTrack(
                fraction = fraction,
                chapterFractions = chapterCache.get(chapters, duration, size.width, 12.dp.toPx()),
                activeColor = activeColor,
                inactiveColor = inactiveColor,
                activeTrackHeightPx = metrics.activeTrackHeight.toPx(),
                inactiveTrackHeightPx = metrics.inactiveTrackHeight.toPx(),
                innerCornerPx = metrics.innerCorner.toPx(),
                chapterGapHalfPx = metrics.chapterGapHalf.toPx(),
                thumbGapHalfPx = thumbWidth.toPx() / 2f + metrics.thumbClearance.toPx(),
                stopDotRadiusPx = metrics.stopDotRadius.toPx(),
            )
            drawLoopMarkers(duration, loopStart, loopEnd, loopColor)
        }
    }
    // The Expressive track is the library's wavy indicator. Chapter starts and the thumb gap
    // are clipped out of it, so it shows the same cuts as the other two styles.
    val waveTrack: @Composable (SliderState) -> Unit = { state ->
        val waving = isPlaying && !isScrubbing && !reduceMotion && ready
        val wavelength = WavyProgressIndicatorDefaults.LinearDeterminateWavelength
        // The wave keeps travelling until it has flattened, then its animation is stopped.
        var waveSpeed by remember { mutableStateOf(0.dp) }
        LaunchedEffect(waving) {
            if (!waving) delay(WAVE_FLATTEN_MILLIS)
            waveSpeed = if (waving) wavelength else 0.dp
        }
        val amplitude = remember(waving) { { _: Float -> if (waving) 1f else 0f } }
        fun fraction(): Float {
            val range = (state.trackRange.endInclusive - state.trackRange.start).takeIf { it > 0f } ?: 1f
            return ((state.value - state.trackRange.start) / range).coerceIn(0f, 1f)
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                // The slider already speaks the position; the indicator would repeat it.
                .clearAndSetSemantics {}
                .drawWithContent {
                    val thumbGapHalf = thumbWidth.toPx() / 2f + metrics.thumbClearance.toPx()
                    val chapterGapHalf = metrics.chapterGapHalf.toPx()
                    // The indicator mirrors itself in RTL, so the cuts must too.
                    fun xOf(f: Float) = size.width * if (layoutDirection == LayoutDirection.Rtl) 1f - f else f
                    val thumbX = xOf(fraction())
                    val gaps = chapterCache.get(chapters, duration, size.width, 12.dp.toPx())
                        .map { (xOf(it) - chapterGapHalf) to (xOf(it) + chapterGapHalf) }
                    withoutRanges(gaps + (thumbX - thumbGapHalf to thumbX + thumbGapHalf)) {
                        this@drawWithContent.drawContent()
                    }
                    drawLoopMarkers(duration, loopStart, loopEnd, loopColor)
                },
        ) {
            LinearWavyProgressIndicator(
                progress = { fraction() },
                modifier = Modifier.fillMaxWidth(),
                color = activeColor,
                trackColor = inactiveColor,
                gapSize = 0.dp,
                amplitude = amplitude,
                wavelength = wavelength,
                waveSpeed = waveSpeed,
            )
        }
    }

    Slider(
        state = sliderState,
        onValueChange = { onSeek(fine.map(it, seekRange)) },
        onValueChangeFinished = { fine.reset(); onFineScrubRate(1f); onSeekFinished() },
        enabled = ready,
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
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
        track = if (seekbarStyle == SeekbarStyle.Expressive) waveTrack else cutTrack,
        thumb = {
            if (seekbarStyle == SeekbarStyle.Expressive) {
                Box(
                    modifier = Modifier
                        .width(thumbWidth)
                        .height(thumbHeight)
                        .background(activeColor, CircleShape),
                )
            } else {
                // The library's thumb halves its width while pressed or dragged.
                SliderDefaults.Thumb(
                    interactionSource = interactionSource,
                    colors = SliderDefaults.colors(thumbColor = activeColor, disabledThumbColor = activeColor),
                    enabled = ready,
                    thumbSize = DpSize(metrics.thumbWidth, metrics.thumbHeight),
                )
            }
        },
    )
}

private const val WAVE_FLATTEN_MILLIS = 600L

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

/** Runs [block] with the horizontal [ranges] (start to end, in px) left undrawn. */
private fun DrawScope.withoutRanges(ranges: List<Pair<Float, Float>>, block: DrawScope.() -> Unit) {
    val range = ranges.firstOrNull() ?: return block()
    clipRect(left = range.first, top = -size.height, right = range.second, bottom = size.height * 2f, clipOp = ClipOp.Difference) {
        withoutRanges(ranges.drop(1), block)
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
 * Per-style seekbar geometry.
 *
 * Standard   - 8dp fully rounded track, the library's 4x28dp thumb (narrows to 2dp on press).
 * Thick      - 16dp fully rounded track, the library's 8x44dp thumb with a 6dp gap
 *              (narrows to 4dp on press).
 * Expressive - the library's wavy progress indicator as the track (waves while playing, flat
 *              when paused or scrubbing), with a 6x36dp pill thumb (grows to 40dp on drag).
 *              Its track is drawn by the indicator, so the track sizes here are its defaults.
 */
internal data class SeekbarMetrics(
    val activeTrackHeight: Dp,
    val inactiveTrackHeight: Dp,
    val thumbWidth: Dp,
    val thumbDragWidth: Dp,
    val thumbHeight: Dp,
    val thumbDragHeight: Dp,
    val thumbClearance: Dp,
    val chapterGapHalf: Dp,
    val innerCorner: Dp,
    val stopDotRadius: Dp,
)

internal fun seekbarMetrics(style: SeekbarStyle): SeekbarMetrics = when (style) {
    SeekbarStyle.Standard -> SeekbarMetrics(
        activeTrackHeight = 8.dp, inactiveTrackHeight = 8.dp,
        thumbWidth = 4.dp, thumbDragWidth = 2.dp, thumbHeight = 28.dp, thumbDragHeight = 28.dp,
        thumbClearance = 4.dp, chapterGapHalf = 2.dp, innerCorner = 2.dp, stopDotRadius = 2.dp,
    )
    SeekbarStyle.Thick -> SeekbarMetrics(
        activeTrackHeight = 16.dp, inactiveTrackHeight = 16.dp,
        thumbWidth = 8.dp, thumbDragWidth = 4.dp, thumbHeight = 44.dp, thumbDragHeight = 44.dp,
        thumbClearance = 6.dp, chapterGapHalf = 2.dp, innerCorner = 2.dp, stopDotRadius = 2.dp,
    )
    SeekbarStyle.Expressive -> SeekbarMetrics(
        activeTrackHeight = WavyProgressIndicatorDefaults.LinearContainerHeight,
        inactiveTrackHeight = WavyProgressIndicatorDefaults.LinearContainerHeight,
        thumbWidth = 6.dp, thumbDragWidth = 6.dp, thumbHeight = 36.dp, thumbDragHeight = 40.dp,
        thumbClearance = 4.dp, chapterGapHalf = 2.dp, innerCorner = 2.dp,
        stopDotRadius = WavyProgressIndicatorDefaults.LinearTrackStopIndicatorSize / 2,
    )
}

/** Unplayed-track colour: the accent at 40%, a lower-emphasis tone that still reads over video. */
internal fun seekbarInactiveColor(activeColor: Color) = activeColor.copy(alpha = 0.4f * activeColor.alpha)

/** Chapter starts as fractions of [duration], skipping a chapter at the very start. */
internal fun chapterFractions(chapters: List<Segment>, duration: Float): List<Float> {
    if (duration <= 0f || chapters.size < 2) return emptyList()
    return chapters.map { it.start / duration }.filter { it > 0.005f && it < 0.995f }.sorted()
}

/**
 * Visual-only chapter filtering shared by Standard, Thick and Expressive.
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
 * Draws the seek track: played pieces at [activeTrackHeightPx] in [activeColor], unplayed
 * pieces at [inactiveTrackHeightPx] in [inactiveColor], both centred on the same axis, a
 * gap around the thumb, small gaps where chapters start, and a stop dot. Outer ends are
 * fully rounded; edges next to a gap get smaller inside corners so the pieces read as one
 * track with cuts in it. Equal heights give the Standard/Thick look; unequal heights give
 * the Expressive asymmetric timeline.
 */
internal fun DrawScope.drawSeekTrack(
    fraction: Float,
    chapterFractions: List<Float>,
    activeColor: Color,
    inactiveColor: Color,
    activeTrackHeightPx: Float,
    inactiveTrackHeightPx: Float,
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
        val outerRadius = heightPx / 2f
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
        val dotX = width - inactiveTrackHeightPx / 2f
        val dotRadius = stopDotRadiusPx.coerceAtMost((inactiveTrackHeightPx / 2f - 0.5f).coerceAtLeast(0f))
        if (dotRadius > 0f && playedPx + thumbGapHalfPx < dotX - dotRadius) {
            drawCircle(color = activeColor, radius = dotRadius, center = Offset(dotX, canvasHeight / 2f))
        }
    }
}

/**
 * Small drawing of a seekbar style for the settings picker: sample chapter gaps,
 * 40% played and the style's thumb, at roughly 70% of the real geometry so each
 * preview mirrors its style (including Expressive's asymmetric track).
 */
@Composable
fun SeekbarStylePreview(style: SeekbarStyle, modifier: Modifier = Modifier, showChapters: Boolean = true) {
    val activeColor = MaterialTheme.colorScheme.primary
    val inactiveColor = seekbarInactiveColor(activeColor)
    Canvas(modifier = modifier.width(120.dp).height(28.dp)) {
        val fraction = 0.4f
        // Mini metrics, ~0.7x of the real styles so all three fit a 28dp strip.
        val (trackH, thumbH) = when (style) {
            SeekbarStyle.Standard -> 6.dp.toPx() to 20.dp.toPx()
            SeekbarStyle.Thick -> 11.dp.toPx() to 28.dp.toPx()
            SeekbarStyle.Expressive -> 3.dp.toPx() to 26.dp.toPx()
        }
        val thumbW = when (style) {
            SeekbarStyle.Standard -> 3.dp.toPx()
            SeekbarStyle.Thick -> 6.dp.toPx()
            SeekbarStyle.Expressive -> 4.dp.toPx()
        }
        val chapterFractions = if (showChapters) listOf(0.18f, 0.72f) else emptyList()
        val thumbGapHalf = thumbW / 2f + 4.dp.toPx()
        if (style == SeekbarStyle.Expressive) {
            // Still picture of the wave: played side waves, unplayed side is flat.
            val played = size.width * fraction
            val amplitude = 2.dp.toPx()
            val wavelength = 20.dp.toPx()
            val middle = size.height / 2f
            val wave = Path().apply {
                var x = trackH / 2f
                moveTo(x, middle)
                while (x < played - thumbGapHalf) {
                    lineTo(x, middle + amplitude * sin(x / wavelength * 2f * PI.toFloat()))
                    x += 1f
                }
            }
            val gaps = chapterFractions.map { (size.width * it - 2.dp.toPx()) to (size.width * it + 2.dp.toPx()) }
            withoutRanges(gaps) {
                drawPath(wave, activeColor, style = Stroke(width = trackH, cap = StrokeCap.Round))
                drawLine(
                    color = inactiveColor,
                    start = Offset(played + thumbGapHalf, middle),
                    end = Offset(size.width - trackH / 2f, middle),
                    strokeWidth = trackH,
                    cap = StrokeCap.Round,
                )
            }
        } else {
            drawSeekTrack(
                fraction = fraction,
                chapterFractions = chapterFractions,
                activeColor = activeColor,
                inactiveColor = inactiveColor,
                activeTrackHeightPx = trackH,
                inactiveTrackHeightPx = trackH,
                innerCornerPx = 2.dp.toPx(),
                chapterGapHalfPx = 2.dp.toPx(),
                thumbGapHalfPx = thumbGapHalf,
                stopDotRadiusPx = 1.5.dp.toPx(),
            )
        }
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
    position: Float,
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
    val fraction = if (duration > 0f) (position / duration).coerceIn(0f, 1f) else 0f
    val chapterName = chapters.lastOrNull { it.start <= position }?.name?.takeIf { it.isNotBlank() && chapters.size > 1 }
    val delta = position - startPosition
    val deltaText = (if (delta >= 0) "+" else "-") + Utils.prettyTime(kotlin.math.abs(delta).toInt())
    // Shadow tinted with the accent instead of neutral grey/black.
    val shadowTint = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
    // The outer Box is the full-width positioning layer; the Surface inside carries the shadow.
    Box(
        modifier = modifier.semantics(mergeDescendants = true) {}.layout { measurable, constraints ->
            val placeable = measurable.measure(constraints.copy(minWidth = 0))
            val slot = thumbSlotWidth.roundToPx()
            val trackWidth = (constraints.maxWidth - slot).coerceAtLeast(0)
            val centerX = slot / 2 + (trackWidth * fraction).toInt()
            val x = (centerX - placeable.width / 2).coerceIn(0, (constraints.maxWidth - placeable.width).coerceAtLeast(0))
            layout(constraints.maxWidth, placeable.height) { placeable.place(x, 0) }
        }.then(popModifier),
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.inverseSurface,
            contentColor = MaterialTheme.colorScheme.inverseOnSurface,
            modifier = Modifier.shadow(8.dp, CircleShape, ambientColor = shadowTint, spotColor = shadowTint),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = MaterialTheme.spacing.small, vertical = PlayerChrome.PillVerticalPadding),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
            ) {
                // Two weights only: Medium for the value, Normal for secondary text.
                Text(
                    text = Utils.prettyTime(position.toInt()) + (chapterName?.let { " · $it" } ?: ""),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium, fontFeatureSettings = "tnum"),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    // Takes only what is left after the drag hints, so they are never pushed out.
                    modifier = Modifier.weight(1f, fill = false),
                )
                // Secondary text is the same neutral at lower opacity, not a second hue.
                Text(
                    text = deltaText,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Normal, fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.7f),
                    maxLines = 1,
                )
                if (fineScrubRate < 1f) {
                    Text(
                        text = stringResource(R.string.seekbar_fine_scrub, fineScrubRate.toString()),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Normal, fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.7f),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
