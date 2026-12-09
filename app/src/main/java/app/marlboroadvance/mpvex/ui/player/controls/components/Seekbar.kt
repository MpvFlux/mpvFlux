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
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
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
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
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
import app.marlboroadvance.mpvex.preferences.SeekbarStyle
import app.marlboroadvance.mpvex.ui.player.controls.LocalPlayerButtonsClickEvent
import app.marlboroadvance.mpvex.ui.player.controls.playerChromeContentColor
import app.marlboroadvance.mpvex.ui.player.controls.playerGlass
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
    paused: Boolean,
    seekbarStyle: SeekbarStyle = SeekbarStyle.Thick,
    loopStart: Float? = null,
    loopEnd: Float? = null,
    modifier: Modifier = Modifier,
    hideBackground: Boolean = false,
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
                isPaused = paused,
                isScrubbing = isUserInteracting,
                seekbarStyle = seekbarStyle,
                onSeek = { newPos -> if (!isUserInteracting) isUserInteracting = true; userPosition = newPos; onValueChange(newPos) },
                onSeekFinished = { scope.launch { animatedPosition.snapTo(userPosition) }; isUserInteracting = false; onValueChangeFinished() },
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
                    position = userPosition,
                    duration = duration,
                    startPosition = dragStartPosition,
                    chapters = chapters,
                    thumbSlotWidth = seekbarMetrics(seekbarStyle).thumbWidth,
                    fineScrubRate = fineScrubRate,
                    popModifier = Modifier.animateEnterExit(
                        enter = if (reduceMotion) EnterTransition.None else scaleIn(
                            animationSpec = spring(dampingRatio = SeekbarSprings.FastSpatialDamping, stiffness = SeekbarSprings.FastSpatialStiffness),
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
    isPaused: Boolean,
    isScrubbing: Boolean,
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
        isPaused = isPaused,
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
) {
    val interactionSource = remember { MutableInteractionSource() }
    // Same round Standard-glass pill as the player's icon buttons; follows
    // "hide button background" like every other control.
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
                .playerGlass(shape, hideBackground)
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
                color = playerChromeContentColor(hideBackground),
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
    isPaused: Boolean = false,
    isScrubbing: Boolean = false,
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
        isPaused = isPaused,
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
    isPaused: Boolean,
    isScrubbing: Boolean,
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
    val activeColor = MaterialTheme.colorScheme.primary.let { if (ready) it else it.copy(alpha = Alpha.disabled) }
    // The unplayed part is a lower-emphasis take on the same accent, so it follows
    // dynamic colour in both light and dark themes.
    val inactiveColor = seekbarInactiveColor(activeColor)
    // Faint dark backing under the unplayed track so it stays visible over bright frames.
    val scrimColor = MaterialTheme.colorScheme.scrim.copy(alpha = Alpha.scrim)
    val reduceMotion = rememberReduceMotion()
    // A-B loop markers use the theme's tertiary so they follow dynamic colour.
    val loopColor = MaterialTheme.colorScheme.tertiary
    val interactionSource = remember { MutableInteractionSource() }
    val metrics = seekbarMetrics(seekbarStyle)
    // Track geometry never changes while dragging: nothing shrinks or grows, so the bar
    // never jumps under the finger. Only the thumb reacts (below), plus the time bubble.

    // Thumb micro-interaction, M3 Expressive fast-spatial spring:
    //  - Standard widens subtly (5 -> 7dp) while scrubbing.
    //  - Expressive stretches slightly taller (30 -> 34dp) while scrubbing.
    //  - Thick stays put; its presence is the track itself.
    // Each style's *Drag* metric equals its resting one where it shouldn't react, so no
    // per-style branching is needed here.
    val thumbWidth by animateDpAsState(
        targetValue = if (isScrubbing) metrics.thumbDragWidth else metrics.thumbWidth,
        animationSpec = if (reduceMotion) snap() else spring(dampingRatio = SeekbarSprings.FastSpatialDamping, stiffness = SeekbarSprings.FastSpatialStiffness),
        label = "seekThumbWidth",
    )
    val thumbHeight by animateDpAsState(
        targetValue = if (isScrubbing) metrics.thumbDragHeight else metrics.thumbHeight,
        animationSpec = if (reduceMotion) snap() else spring(dampingRatio = SeekbarSprings.FastSpatialDamping, stiffness = SeekbarSprings.FastSpatialStiffness),
        label = "seekThumbHeight",
    )
    // Soft accent glow behind the thumb while scrubbing; read in the draw phase only.
    val glow by animateFloatAsState(
        targetValue = if (isScrubbing && ready) 1f else 0f,
        animationSpec = if (reduceMotion) snap() else tween(150),
        label = "seekThumbGlow",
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

    Slider(
        state = sliderState,
        onValueChange = { onSeek(fine.map(it, seekRange)) },
        onValueChangeFinished = { fine.reset(); onFineScrubRate(1f); onSeekFinished() },
        enabled = ready,
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .semantics {
                contentDescription = "Seek"
                stateDescription = "${Utils.prettyTime(spokenSeconds.value)} of ${Utils.prettyTime(duration.toInt())}"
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
        track = { sliderState ->
            Canvas(modifier = Modifier.fillMaxWidth().height(metrics.activeTrackHeight)) {
                val range = (sliderState.trackRange.endInclusive - sliderState.trackRange.start).takeIf { it > 0f } ?: 1f
                val fraction = ((sliderState.value - sliderState.trackRange.start) / range).coerceIn(0f, 1f)
                val scrimHeight = metrics.inactiveTrackHeight.toPx()
                drawRoundRect(
                    color = scrimColor,
                    topLeft = Offset(0f, (size.height - scrimHeight) / 2f),
                    size = Size(size.width, scrimHeight),
                    cornerRadius = CornerRadius(scrimHeight / 2f),
                )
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
                // A-B loop markers and range highlight. Guarded against unknown/zero
                // duration so fractions never divide by zero or go out of range.
                if (duration > 0f && (loopStart != null || loopEnd != null)) {
                    if (loopStart != null) { val startPx = (loopStart / duration).coerceIn(0f, 1f) * size.width; drawLine(color = loopColor, start = Offset(startPx, 0f), end = Offset(startPx, size.height), strokeWidth = 2.dp.toPx()) }
                    if (loopEnd != null) { val endPx = (loopEnd / duration).coerceIn(0f, 1f) * size.width; drawLine(color = loopColor, start = Offset(endPx, 0f), end = Offset(endPx, size.height), strokeWidth = 2.dp.toPx()) }
                    if (loopStart != null && loopEnd != null) { val minPx = (minOf(loopStart, loopEnd) / duration).coerceIn(0f, 1f) * size.width; val maxPx = (maxOf(loopStart, loopEnd) / duration).coerceIn(0f, 1f) * size.width; drawRect(color = loopColor.copy(alpha = Alpha.loopRange), topLeft = Offset(minPx, 0f), size = Size(maxPx - minPx, size.height)) }
                }
            }
        },
        thumb = {
            // Vertically rounded pill in the accent colour, one geometry per style.
            Box(
                modifier = Modifier
                    .width(thumbWidth)
                    .height(thumbHeight)
                    .drawBehind {
                        val g = glow
                        if (g > 0f) {
                            val radius = 24.dp.toPx()
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(activeColor.copy(alpha = 0.35f * g), Color.Transparent),
                                    center = center,
                                    radius = radius,
                                ),
                                radius = radius,
                                center = center,
                            )
                        }
                    }
                    .background(activeColor, CircleShape),
            )
        }
    )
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
 * Standard   - slim, minimal M3: 4dp track, 4x24dp pill thumb (widens to 8dp on drag).
 * Thick      - bold media-player track: 12dp track, 8x24dp pill thumb (widens to 12dp on drag).
 * Expressive - M3 Expressive-inspired asymmetric timeline: the played side runs 16dp
 *              tall against an 8dp unplayed side, both centred on the same axis, with an
 *              8x32dp pill thumb (grows to 36dp on drag). (A custom style inspired by
 *              M3 Expressive, not an official slider preset.)
 * All values sit on the 4dp grid.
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
        activeTrackHeight = 4.dp, inactiveTrackHeight = 4.dp,
        thumbWidth = 4.dp, thumbDragWidth = 8.dp, thumbHeight = 24.dp, thumbDragHeight = 24.dp,
        thumbClearance = 4.dp, chapterGapHalf = 2.dp, innerCorner = 2.dp, stopDotRadius = 2.dp,
    )
    SeekbarStyle.Thick -> SeekbarMetrics(
        activeTrackHeight = 12.dp, inactiveTrackHeight = 12.dp,
        thumbWidth = 8.dp, thumbDragWidth = 12.dp, thumbHeight = 24.dp, thumbDragHeight = 24.dp,
        thumbClearance = 4.dp, chapterGapHalf = 2.dp, innerCorner = 4.dp, stopDotRadius = 4.dp,
    )
    SeekbarStyle.Expressive -> SeekbarMetrics(
        activeTrackHeight = 16.dp, inactiveTrackHeight = 8.dp,
        thumbWidth = 8.dp, thumbDragWidth = 8.dp, thumbHeight = 32.dp, thumbDragHeight = 36.dp,
        thumbClearance = 4.dp, chapterGapHalf = 2.dp, innerCorner = 4.dp, stopDotRadius = 4.dp,
    )
}

/**
 * M3 Expressive spring values (same as MotionScheme.expressive()), kept here so the
 * seekbar doesn't need the experimental expressive API.
 */
internal object SeekbarSprings {
    /** Small, quick, bouncy moves: the handle and the bubble. */
    const val FastSpatialDamping = 0.6f
    const val FastSpatialStiffness = 800f

    /** Larger, calmer moves. */
    const val DefaultSpatialDamping = 0.8f
    const val DefaultSpatialStiffness = 380f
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
        val (activeH, inactiveH, thumbH) = when (style) {
            SeekbarStyle.Standard -> Triple(4.dp.toPx(), 4.dp.toPx(), 16.dp.toPx())
            SeekbarStyle.Thick -> Triple(8.dp.toPx(), 8.dp.toPx(), 16.dp.toPx())
            SeekbarStyle.Expressive -> Triple(12.dp.toPx(), 4.dp.toPx(), 20.dp.toPx())
        }
        val thumbW = 4.dp.toPx()
        drawSeekTrack(
            fraction = fraction,
            chapterFractions = if (showChapters) listOf(0.18f, 0.72f) else emptyList(),
            activeColor = activeColor,
            inactiveColor = inactiveColor,
            activeTrackHeightPx = activeH,
            inactiveTrackHeightPx = inactiveH,
            innerCornerPx = 2.dp.toPx(),
            chapterGapHalfPx = 2.dp.toPx(),
            thumbGapHalfPx = thumbW / 2f + 4.dp.toPx(),
            stopDotRadiusPx = 2.dp.toPx(),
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
                        text = "Fine ${fineScrubRate}x",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Normal, fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.7f),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
