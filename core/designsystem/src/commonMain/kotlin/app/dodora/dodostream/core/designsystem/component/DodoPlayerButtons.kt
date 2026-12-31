package app.dodora.dodostream.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.dodora.dodostream.core.designsystem.focus.screenFocus
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.common_more_options
import app.dodora.dodostream.core.designsystem.resources.player_back
import app.dodora.dodostream.core.designsystem.resources.player_forward
import app.dodora.dodostream.core.designsystem.resources.player_label_back
import app.dodora.dodostream.core.designsystem.resources.player_label_forward
import app.dodora.dodostream.core.designsystem.resources.player_label_more
import app.dodora.dodostream.core.designsystem.resources.player_label_play
import app.dodora.dodostream.core.designsystem.resources.player_pause
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import app.dodora.dodostream.core.designsystem.theme.DodoWidthSizeClass
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Pause
import com.composables.icons.lucide.Play
import com.composables.icons.lucide.RotateCcw
import com.composables.icons.lucide.RotateCw
import org.jetbrains.compose.resources.stringResource

/** A button at the edge of the player. The [label] is one short word, the [description] says it in full. */
@Immutable
class DodoPlayerAction(
    val id: String,
    val icon: ImageVector,
    val label: String,
    val onClick: () -> Unit,
    val description: String = label,
    /** Gets the focus when nothing else has it. */
    val isFirst: Boolean = false,
    /** For fingers: what is chosen behind this button. */
    val badge: DodoPlayerBadge? = null,
)

/** A few letters at the corner of a button, and the same in full for a screen reader. */
@Immutable
class DodoPlayerBadge(
    val text: String,
    val description: String,
)

/**
 * Play in the middle with the jumps beside it, everything else at the edges. A narrow window has the edges in a row of
 * their own. The label of a button shows while it has focus; a finger has no focus, so for it all of them show.
 */
@Composable
internal fun PlayerButtons(
    state: DodoPlayerControlsState,
    seek: SeekState,
    isPlaying: Boolean,
    onTogglePlay: () -> Unit,
    leading: List<DodoPlayerAction>,
    trailing: List<DodoPlayerAction>,
    more: List<DodoMenuItem>,
    canSeek: Boolean,
) {
    val isNarrow = DodoTheme.windowSizeClass.width == DodoWidthSizeClass.Compact
    val item = DodoDimens.player.buttonWidth
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // The discs of the outer buttons end where the bar ends.
        val overhang = (item - DodoDimens.components.buttonHeight) / 2
        val room = overhang + if (isNarrow) maxWidth + overhang - item * leading.size else maxWidth / 2 - item * 3 / 2
        val fitting = (room / item).toInt()
        val shown =
            if (trailing.size + (if (more.isEmpty()) 0 else 1) <=
                fitting
            ) {
                trailing
            } else {
                trailing.take((fitting - 1).coerceAtLeast(0))
            }
        val rest = trailing.drop(shown.size).map { DodoMenuItem(it.description, it.onClick, it.icon) } + more
        val edges = @Composable {
            Box(Modifier.fillMaxWidth()) {
                Row(Modifier.align(Alignment.TopStart).offset(x = -overhang)) { leading.forEach { ActionButton(it) } }
                Row(Modifier.align(Alignment.TopEnd).offset(x = overhang)) {
                    shown.forEach { ActionButton(it) }
                    if (rest.isNotEmpty()) MoreButton(rest, onOpenChange = { state.isHeld = it })
                }
            }
        }
        val transport = @Composable { modifier: Modifier -> Transport(state, seek, isPlaying, onTogglePlay, canSeek, modifier) }
        if (isNarrow) {
            Column(verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.s)) {
                transport(Modifier.align(Alignment.CenterHorizontally))
                edges()
            }
        } else {
            edges()
            transport(Modifier.align(Alignment.TopCenter))
        }
    }
}

@Composable
private fun Transport(
    state: DodoPlayerControlsState,
    seek: SeekState,
    isPlaying: Boolean,
    onTogglePlay: () -> Unit,
    canSeek: Boolean,
    modifier: Modifier = Modifier,
) {
    // More after several presses in a row, because the jumps get longer then.
    val seconds = (seek.nextStepMs / 1_000).toString()
    Row(modifier) {
        if (canSeek) {
            val back = stringResource(Res.string.player_back)
            Labelled(stringResource(Res.string.player_label_back, seconds), isAlwaysThere = false) {
                DodoIconButton(Lucide.RotateCcw, back, onClick = { seek.step(forward = false) }, Modifier.testTag("player-back"))
            }
        }
        val play = stringResource(if (isPlaying) Res.string.player_pause else Res.string.player_label_play)
        Labelled(play, isAlwaysThere = false) {
            DodoIconButton(
                icon = if (isPlaying) Lucide.Pause else Lucide.Play,
                contentDescription = play,
                onClick = onTogglePlay,
                variant = DodoIconButtonVariant.Tonal,
                modifier = Modifier.focusRequester(state.play).testTag("player-play"),
            )
        }
        if (canSeek) {
            val forward = stringResource(Res.string.player_forward)
            Labelled(stringResource(Res.string.player_label_forward, seconds), isAlwaysThere = false) {
                DodoIconButton(Lucide.RotateCw, forward, onClick = { seek.step(forward = true) }, Modifier.testTag("player-forward"))
            }
        }
    }
}

@Composable
internal fun ActionButton(
    action: DodoPlayerAction,
    alignment: Alignment.Horizontal = Alignment.CenterHorizontally,
) {
    val badge = action.badge?.takeIf { LocalInputModeManager.current.inputMode == InputMode.Touch }
    Labelled(action.label, alignment = alignment) {
        // The badge is smaller than the button, so it moves and resizes nothing.
        Box {
            DodoIconButton(
                icon = action.icon,
                contentDescription = action.description,
                onClick = action.onClick,
                modifier =
                    Modifier
                        .screenFocus("player-${action.id}", initial = action.isFirst)
                        .testTag("player-${action.id}")
                        .then(if (badge == null) Modifier else Modifier.semantics { stateDescription = badge.description }),
            )
            if (badge != null) {
                ButtonBadge(
                    badge.text,
                    Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = DodoDimens.player.badgeOverhangX, y = -DodoDimens.player.badgeOverhangY)
                        .testTag("player-${action.id}-badge"),
                )
            }
        }
    }
}

@Composable
private fun ButtonBadge(
    text: String,
    modifier: Modifier = Modifier,
) {
    val colors = DodoTheme.colors
    DodoText(
        text = text,
        modifier =
            modifier
                .background(colors.onSurface, CircleShape)
                .padding(horizontal = DodoDimens.spacing.xs)
                // The button says it already.
                .semantics { hideFromAccessibility() },
        style = DodoTheme.typography.label.copy(fontSize = 10.sp, lineHeight = 14.sp, letterSpacing = 0.sp),
        color = colors.background,
        maxLines = 1,
    )
}

@Composable
private fun MoreButton(
    items: List<DodoMenuItem>,
    onOpenChange: (Boolean) -> Unit,
) {
    Labelled(stringResource(Res.string.player_label_more)) {
        DodoOverflowMenu(
            items = items,
            contentDescription = stringResource(Res.string.common_more_options),
            modifier = Modifier.screenFocus("player-more").testTag("player-more"),
            onOpenChange = onOpenChange,
        )
    }
}

/** The label has its place from the start, so nothing moves when it shows. It may be wider than the button. */
@Composable
private fun Labelled(
    label: String,
    /** With fingers. The symbols in the middle need no words. */
    isAlwaysThere: Boolean = true,
    /** At the end, button and label end together, and the label takes the room it needs. */
    alignment: Alignment.Horizontal = Alignment.CenterHorizontally,
    button: @Composable () -> Unit,
) {
    var isFocused by remember { mutableStateOf(false) }
    val isTouch = LocalInputModeManager.current.inputMode == InputMode.Touch
    val isShown = if (isTouch) isAlwaysThere else isFocused
    Column(
        Modifier
            .then(if (alignment == Alignment.End) Modifier else Modifier.width(DodoDimens.player.buttonWidth))
            .onFocusChanged { isFocused = it.hasFocus },
        horizontalAlignment = alignment,
    ) {
        button()
        DodoText(
            text = label,
            style = DodoTheme.typography.label.copy(fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.sp),
            color = DodoTheme.colors.onSurface,
            maxLines = 1,
            modifier =
                Modifier
                    // Clear of the focus ring too.
                    .padding(top = DodoDimens.player.labelGap)
                    .wrapContentWidth(unbounded = true)
                    .graphicsLayer { alpha = if (isShown) 1f else 0f }
                    // The button says it already.
                    .clearAndSetSemantics {},
        )
    }
}
