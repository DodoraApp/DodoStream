package app.dodora.dodostream.core.designsystem.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.testTag
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoMotion
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Sun
import com.composables.icons.lucide.Volume2
import com.composables.icons.lucide.VolumeX
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

/** Something between 0 and 1 that a finger sets by moving up and down over the picture. */
@Immutable
class DodoPlayerLevel(
    /** Null if it cannot be set at the moment. */
    val read: () -> Float?,
    val change: (Float) -> Unit,
)

/** What a finger sets on the right and on the left half of the picture. */
@Immutable
class DodoPlayerLevels(
    val volume: DodoPlayerLevel,
    val brightness: DodoPlayerLevel,
)

private enum class LevelKind { Volume, Brightness }

/** Which level a finger is setting, and how far it is. */
@Stable
internal class LevelState(
    private val levels: DodoPlayerLevels,
) {
    /** Stays after the finger is gone, so that the bar can fade. */
    private var kind by mutableStateOf(LevelKind.Volume)

    /** Finer than the steps of the device, which a slow finger would never leave otherwise. */
    var value by mutableFloatStateOf(0f)
        private set
    var isHeld by mutableStateOf(false)
        private set
    var isShown by mutableStateOf(false)
        private set

    val isVolume get() = kind == LevelKind.Volume

    /** False if this half of the picture has nothing to set. */
    fun begin(isRightHalf: Boolean): Boolean {
        val next = if (isRightHalf) LevelKind.Volume else LevelKind.Brightness
        value = levels.of(next).read() ?: return false
        kind = next
        isHeld = true
        isShown = true
        return true
    }

    fun move(by: Float) {
        if (!isHeld) return
        value = (value + by).coerceIn(0f, 1f)
        levels.of(kind).change(value)
    }

    fun end() {
        isHeld = false
    }

    fun hide() {
        isShown = false
    }

    private fun DodoPlayerLevels.of(kind: LevelKind) = if (kind == LevelKind.Volume) volume else brightness
}

/** The edges at the top and at the bottom belong to the system, which shows its bars there. */
internal fun Modifier.setsLevels(
    state: LevelState?,
    onBegin: () -> Unit,
): Modifier =
    if (state == null) {
        this
    } else {
        pointerInput(state) {
            val edge = DodoDimens.player.levelDeadEdge.toPx()
            awaitEachGesture {
                // Where the finger came down: a drag is only known as one further along.
                val down = awaitFirstDown(requireUnconsumed = false)
                if (down.position.y !in edge..size.height - edge) return@awaitEachGesture
                val isRightHalf = down.position.x > size.width / 2
                var isUpright = false
                // Taken in every direction, because a swipe is no tap either.
                val drag =
                    awaitTouchSlopOrCancellation(down.id) { change, over ->
                        isUpright = abs(over.y) > abs(over.x)
                        change.consume()
                    } ?: return@awaitEachGesture
                if (!isUpright || !state.begin(isRightHalf)) return@awaitEachGesture
                onBegin()
                try {
                    verticalDrag(drag.id) { change ->
                        state.move(-change.positionChange().y / (size.height * LEVEL_TRAVEL))
                        change.consume()
                    }
                } finally {
                    state.end()
                }
            }
        }
    }

/** On the other side of the picture than the finger, which would cover it. */
@Composable
internal fun BoxScope.LevelBar(state: LevelState) {
    LaunchedEffect(state.isShown, state.isHeld) {
        if (!state.isShown || state.isHeld) return@LaunchedEffect
        delay(DodoMotion.PLAYER_LEVEL_MILLIS)
        state.hide()
    }
    val isShown = state.isShown
    val alpha = animateFloatAsState(if (isShown) 1f else 0f, if (isShown) snap() else DodoMotion.medium(), label = "playerLevel")
    if (!isShown && alpha.value == 0f) return
    val colors = DodoTheme.colors
    val track = colors.onSurface.copy(alpha = TRACK_ALPHA)
    Column(
        Modifier
            .align(if (state.isVolume) AbsoluteAlignment.CenterLeft else AbsoluteAlignment.CenterRight)
            .windowInsetsPadding(WindowInsets.displayCutout)
            .padding(horizontal = gutter())
            .graphicsLayer { this.alpha = alpha.value }
            .background(colors.scrim.copy(alpha = PILL_ALPHA), CircleShape)
            .width(DodoDimens.player.levelWidth)
            .padding(vertical = DodoDimens.spacing.m)
            .testTag(if (state.isVolume) "player-level-volume" else "player-level-brightness"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.s),
    ) {
        DodoText(
            (state.value * 100).roundToInt().toString(),
            Modifier.testTag("player-level-value"),
            style = DodoTheme.typography.bodySmall,
            maxLines = 1,
        )
        Box(
            Modifier
                .size(DodoDimens.player.levelTrackWidth, DodoDimens.player.levelTrackHeight)
                .clip(CircleShape)
                .drawBehind {
                    drawRect(track)
                    val filled = size.height * state.value
                    drawRect(colors.primary, Offset(0f, size.height - filled), Size(size.width, filled))
                },
        )
        DodoIcon(
            imageVector =
                when {
                    !state.isVolume -> Lucide.Sun
                    state.value == 0f -> Lucide.VolumeX
                    else -> Lucide.Volume2
                },
            contentDescription = null,
            tint = colors.onSurface,
            size = DodoDimens.iconSizes.small,
        )
    }
}

/** From nothing to everything, as a part of the height of the picture. */
private const val LEVEL_TRAVEL = 0.7f
private const val TRACK_ALPHA = 0.25f
private const val PILL_ALPHA = 0.72f
