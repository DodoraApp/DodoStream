package app.dodora.dodostream.core.designsystem.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.lerp
import app.dodora.dodostream.core.designsystem.focus.requestFocusAfterFrame
import app.dodora.dodostream.core.designsystem.focus.screenFocus
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.player_next_in
import app.dodora.dodostream.core.designsystem.resources.player_next_now
import app.dodora.dodostream.core.designsystem.resources.player_next_stay
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoMotion
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Play
import com.composables.icons.lucide.X
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

/**
 * The [picture] of the player, whole or, with something [beside] it, smaller. It is the same picture in both cases, so
 * the video never stops for it. Beside it in a wide window, above it in a tall one.
 */
@Composable
fun DodoPlayerStage(
    picture: @Composable () -> Unit,
    beside: (@Composable () -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val progress = animateFloatAsState(if (beside == null) 0f else 1f, DodoMotion.long(), label = "playerStage")
    Layout(
        contents =
            listOf(
                picture,
                { if (beside != null) Box(Modifier.graphicsLayer { alpha = progress.value }) { beside() } },
            ),
        modifier = modifier.fillMaxSize(),
    ) { (pictures, besides), constraints ->
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val gutter = DodoDimens.player.gutter.roundToPx()
        val isWide = width >= height
        val smallWidth = if (isWide) ((width - 3 * gutter) * PICTURE_SHARE).roundToInt() else width - 2 * gutter
        val smallHeight = (smallWidth / PICTURE_RATIO).roundToInt()
        val top = if (isWide) (height - smallHeight) / 2 else gutter
        val small = IntRect(gutter, top, gutter + smallWidth, top + smallHeight)
        val now = lerp(IntRect(0, 0, width, height), small, progress.value)
        val shown = pictures.map { it.measure(Constraints.fixed(now.width, now.height)) }
        // The place beside the small picture from the start, so nothing in it moves while the picture shrinks.
        val left = if (isWide) small.right + gutter else gutter
        val upper = if (isWide) gutter / 2 else small.bottom + gutter
        val room = Constraints(maxWidth = width - gutter - left, maxHeight = height - gutter / 2 - upper)
        val placed = besides.map { it.measure(room) }
        layout(width, height) {
            shown.forEach { it.place(now.left, now.top) }
            placed.forEach { it.place(left, if (isWide) (height - it.height) / 2 else upper) }
        }
    }
}

/** The offer of the next episode beside the end of this one. [secondsLeft] is read on its own, so only the number follows it. */
@Composable
fun DodoNextUp(
    title: String,
    imageUrl: String?,
    secondsLeft: () -> Int?,
    onPlay: () -> Unit,
    onStay: () -> Unit,
    onTogglePlay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val play = remember { FocusRequester() }
    LaunchedEffect(play) { play.requestFocusAfterFrame() }
    Column(
        modifier
            .fillMaxWidth()
            .onPreviewKeyEvent { event ->
                val isToggle = event.key in PlayPauseKeys
                if (isToggle && event.type == KeyEventType.KeyDown) onTogglePlay()
                isToggle
            }.testTag("player-next-up"),
        verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.m),
    ) {
        // As large as a low window lets it be.
        CardArt(
            imageUrl = imageUrl,
            title = title,
            shape = CardShape,
            modifier = Modifier.weight(1f, fill = false).aspectRatio(PICTURE_RATIO),
        )
        DodoText(title, style = DodoTheme.typography.title, maxLines = 2)
        Row(
            horizontalArrangement = Arrangement.spacedBy(DodoDimens.components.controlGap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PlayNow(
                secondsLeft,
                onPlay,
                Modifier.focusRequester(play).screenFocus("next-now", initial = true).testTag("player-next-now"),
            )
            DodoIconButton(
                icon = Lucide.X,
                contentDescription = stringResource(Res.string.player_next_stay),
                onClick = onStay,
                variant = DodoIconButtonVariant.Tonal,
                modifier = Modifier.screenFocus("next-stay").testTag("player-next-stay"),
            )
        }
    }
}

/** Counts down by itself, so nothing around it follows the time. */
@Composable
private fun PlayNow(
    secondsLeft: () -> Int?,
    onPlay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val seconds by remember(secondsLeft) { derivedStateOf(secondsLeft) }
    val description = stringResource(Res.string.player_next_now)
    // It counts down, so the first number is the longest.
    val first = remember(secondsLeft) { secondsLeft() }
    DodoButton(
        text = seconds?.let { stringResource(Res.string.player_next_in, it) }.orEmpty(),
        longestText = first?.let { stringResource(Res.string.player_next_in, it) },
        onClick = onPlay,
        icon = Lucide.Play,
        modifier = modifier.semantics { contentDescription = description },
    )
}

/** Lets a finger bring the small picture back to its full size. */
fun Modifier.returnsToFullSize(onReturn: (() -> Unit)?): Modifier =
    if (onReturn == null) this else pointerInput(onReturn) { detectTapGestures { onReturn() } }

private val PlayPauseKeys = setOf(Key.MediaPlayPause, Key.MediaPlay, Key.MediaPause)

private const val PICTURE_SHARE = 0.58f
private const val PICTURE_RATIO = 16f / 9f
