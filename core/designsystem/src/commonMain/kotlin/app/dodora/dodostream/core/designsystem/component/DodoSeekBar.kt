package app.dodora.dodostream.core.designsystem.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoMotion
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/** Where the video is. Read only while drawing the bar and its times. */
@Stable
class DodoVideoTime(
    val positionMs: Long,
    /** For live where the live edge is. Null while there is no end: then there is no bar. */
    val durationMs: Long?,
    val bufferedMs: Long = 0,
)

/** A part of the video with a name. */
@Immutable
data class DodoVideoChapter(
    val startMs: Long,
    val title: String?,
)

/**
 * The place the user is looking for. Several quick steps are one jump: the video follows once the steps stop, because
 * every jump throws away what was loaded.
 */
@Stable
internal class SeekState(
    private val time: () -> DodoVideoTime,
    private val onSeek: (Long) -> Unit,
) {
    /** Null while the bar follows the video. */
    var wanted by mutableStateOf<Long?>(null)
        private set
    private var steps by mutableIntStateOf(0)

    val shownMs: Long get() = wanted ?: time().positionMs

    /** Of the video after the shown place; null while its length is unknown. */
    fun leftMs(): Long? = time().durationMs?.let { (it - shownMs).coerceAtLeast(0) }

    /** Ten seconds, and more the longer the key is held. */
    fun step(forward: Boolean) {
        val duration = time().durationMs ?: return
        steps++
        val size = stepMs(steps)
        wanted = (shownMs + if (forward) size else -size).coerceIn(0, duration)
    }

    /** How far the next press goes. */
    val nextStepMs: Long get() = stepMs(steps + 1)

    private fun stepMs(count: Int) = STEP_MILLIS * (1 + count / STEPS_UNTIL_FASTER).coerceAtMost(MOST_STEPS)

    fun moveTo(share: Float) {
        val duration = time().durationMs ?: return
        wanted = (duration * share.coerceIn(0f, 1f)).toLong()
    }

    fun commit() {
        wanted?.let(onSeek)
        wanted = null
        steps = 0
    }

    private companion object {
        const val STEP_MILLIS = 10_000L
        const val STEPS_UNTIL_FASTER = 6
        const val MOST_STEPS = 6
    }
}

/** Jumps once the last step is [DodoMotion.LONG_MILLIS] ago. */
@Composable
internal fun CommitSeekEffect(state: SeekState) {
    val wanted = state.wanted
    LaunchedEffect(wanted) {
        if (wanted == null) return@LaunchedEffect
        delay(DodoMotion.LONG_MILLIS.toLong())
        state.commit()
    }
}

/**
 * The bar with the times at its ends, divided by the [chapters]. Left and right look for a place, OK goes there at once,
 * a finger drags. The name of the chapter stands above the place while somebody looks for one.
 */
@Composable
internal fun DodoSeekBar(
    state: SeekState,
    time: () -> DodoVideoTime,
    contentDescription: String,
    modifier: Modifier = Modifier,
    trackModifier: Modifier = Modifier,
    chapters: List<DodoVideoChapter> = emptyList(),
    /** Instead of the times. */
    start: (@Composable () -> Unit)? = null,
    end: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(DodoDimens.spacing.m),
    ) {
        val longest by remember(time) { derivedStateOf { videoTimeText(time().durationMs ?: 0) } }
        if (start == null) {
            // As wide as it will ever be, or the bar would move with the digits.
            VideoTime(Modifier.widthIn(min = widthOf(longest, DodoTheme.typography.bodySmall))) { state.shownMs }
        } else {
            start()
        }
        Box(Modifier.weight(1f)) {
            val interactions = remember { MutableInteractionSource() }
            val isFocused by interactions.collectIsFocusedAsState()
            SeekTrack(state, time, contentDescription, chapters, interactions, trackModifier.fillMaxWidth())
            if (isFocused || state.wanted != null) ChapterName(state, time, chapters, Modifier.testTag("player-chapter"))
        }
        if (end == null) VideoTime { time().durationMs ?: 0 } else end()
    }
}

/** The name of the chapter at the place somebody looks for, right above it. It takes no room, so nothing moves for it. */
@Composable
private fun ChapterName(
    state: SeekState,
    time: () -> DodoVideoTime,
    chapters: List<DodoVideoChapter>,
    modifier: Modifier = Modifier,
) {
    val name by remember(state, chapters) { derivedStateOf { chapters.lastOrNull { it.startMs <= state.shownMs }?.title } }
    DodoText(
        name ?: return,
        modifier.layout { measurable, constraints ->
            val text = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
            layout(constraints.maxWidth, 0) {
                val share = state.shownMs.toFloat() / (time().durationMs ?: 1).coerceAtLeast(1)
                val left = constraints.maxWidth * share - text.width / 2
                text.place(left.roundToInt().coerceIn(0, (constraints.maxWidth - text.width).coerceAtLeast(0)), -text.height)
            }
        },
        style = DodoTheme.typography.label,
        maxLines = 1,
    )
}

/** Reads the time itself, so only this text follows it. */
@Composable
internal fun VideoTime(
    modifier: Modifier = Modifier,
    millis: () -> Long,
) {
    DodoText(videoTimeText(millis()), modifier, style = DodoTheme.typography.bodySmall, maxLines = 1)
}

/** "4:07" or "1:04:07". */
internal fun videoTimeText(millis: Long): String {
    val seconds = millis / 1_000
    val hours = seconds / 3_600
    val minutes = seconds / 60 % 60

    fun Long.padded() = toString().padStart(2, '0')
    val end = (seconds % 60).padded()
    return if (hours > 0) "$hours:${minutes.padded()}:$end" else "$minutes:$end"
}

@Composable
private fun SeekTrack(
    state: SeekState,
    time: () -> DodoVideoTime,
    contentDescription: String,
    chapters: List<DodoVideoChapter>,
    interactions: MutableInteractionSource,
    modifier: Modifier = Modifier,
) {
    val colors = DodoTheme.colors
    val isFocused by interactions.collectIsFocusedAsState()
    val growth = animateFloatAsState(if (isFocused) 1f else 0f, DodoMotion.short(), label = "seekBar")
    val currentState by rememberUpdatedState(state)
    val currentTime by rememberUpdatedState(time)
    Canvas(
        modifier
            .height(DodoDimens.player.seekBarHeight)
            .onKeyEvent { event ->
                val forward = event.key == Key.DirectionRight
                when {
                    forward || event.key == Key.DirectionLeft -> {
                        if (event.type == KeyEventType.KeyDown) state.step(forward)
                        true
                    }

                    event.key in ConfirmKeys && state.wanted != null -> {
                        if (event.type == KeyEventType.KeyUp) state.commit()
                        true
                    }

                    else -> {
                        false
                    }
                }
            }.focusable(interactionSource = interactions)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    currentState.moveTo(down.position.x / size.width)
                    val _ =
                        horizontalDrag(down.id) {
                            it.consume()
                            currentState.moveTo(it.position.x / size.width)
                        }
                    currentState.commit()
                }
            }.semantics {
                this.contentDescription = contentDescription
                val now = currentTime()
                val duration = now.durationMs ?: 0
                progressBarRangeInfo =
                    ProgressBarRangeInfo(if (duration > 0) now.positionMs.toFloat() / duration else 0f, 0f..1f)
                setProgress {
                    currentState.moveTo(it)
                    currentState.commit()
                    true
                }
            },
    ) {
        val now = time()
        val duration = (now.durationMs ?: return@Canvas).coerceAtLeast(1).toFloat()
        val dimens = DodoDimens.player
        val thickness = (dimens.seekTrack + (dimens.seekTrackFocused - dimens.seekTrack) * growth.value).toPx()
        val top = (size.height - thickness) / 2
        val corner = CornerRadius(thickness / 2)

        // Each chapter is a piece of its own. The first one begins with the video, whatever the file says.
        val gap = dimens.seekGap.toPx()
        val starts = listOf(0f) + chapters.map { it.startMs / duration * size.width }.filter { it > gap && it < size.width - gap }

        fun bar(
            share: Float,
            color: Color,
        ) {
            val end = size.width * share.coerceIn(0f, 1f)
            starts.forEachIndexed { index, start ->
                val right = minOf(end, starts.getOrNull(index + 1)?.minus(gap) ?: size.width)
                if (right > start) drawRoundRect(color, Offset(start, top), Size(right - start, thickness), corner)
            }
        }
        bar(1f, colors.onSurface.copy(alpha = TRACK_ALPHA))
        bar(now.bufferedMs / duration, colors.onSurface.copy(alpha = BUFFER_ALPHA))
        val share = (state.shownMs / duration).coerceIn(0f, 1f)
        bar(share, colors.primary)
        val radius = (dimens.seekThumb / 2 + (dimens.seekThumbFocused - dimens.seekThumb) / 2 * growth.value).toPx()
        val center = Offset((size.width * share).coerceIn(radius, size.width - radius), size.height / 2)
        if (growth.value > 0f) drawCircle(colors.onSurface, radius + dimens.seekRing.toPx() * growth.value, center)
        drawCircle(colors.primary, radius, center)
    }
}

internal val ConfirmKeys = setOf(Key.DirectionCenter, Key.Enter, Key.NumPadEnter, Key.Spacebar)

private const val TRACK_ALPHA = 0.24f
private const val BUFFER_ALPHA = 0.3f
