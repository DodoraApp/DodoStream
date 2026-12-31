package app.dodora.dodostream.core.designsystem.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import app.dodora.dodostream.core.designsystem.focus.isRepeat
import app.dodora.dodostream.core.designsystem.focus.requestFocusAfterFrame
import app.dodora.dodostream.core.designsystem.focus.screenFocus
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.player_back_to_live
import app.dodora.dodostream.core.designsystem.resources.player_ends_at
import app.dodora.dodostream.core.designsystem.resources.player_live
import app.dodora.dodostream.core.designsystem.resources.player_position
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoMotion
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import app.dodora.dodostream.core.designsystem.theme.DodoWidthSizeClass
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

/** Whether the controls lie over the picture. */
@Stable
class DodoPlayerControlsState {
    var isVisible by mutableStateOf(false)
        private set

    /** Counts what the user does, so the controls leave only after a while without any of it. */
    var uses by mutableIntStateOf(0)
        private set

    /** While a menu of the controls is open. */
    var isHeld by mutableStateOf(false)
    internal val picture = FocusRequester()
    internal val play = FocusRequester()
    internal val bar = FocusRequester()
    internal val skip = FocusRequester()

    internal fun show() {
        isVisible = true
        uses++
    }

    fun hide() {
        isVisible = false
    }

    /** A finger sets a level, which has no use for the controls. */
    internal fun setLevel() {
        hide()
        uses++
    }
}

/**
 * The controls of the player over its picture. They are there from the start and only appear and disappear while
 * drawing, so a key answers at once however busy the device is with the video.
 *
 * Hidden: OK pauses, left and right look for a place, up and down only show the controls. Visible: they take the focus
 * and leave by themselves while the video plays. [skip] has the focus while the controls are hidden, so OK skips.
 */
@Composable
fun DodoPlayerControls(
    state: DodoPlayerControlsState,
    title: String,
    isPlaying: Boolean,
    time: () -> DodoVideoTime,
    onTogglePlay: () -> Unit,
    onSeek: (Long) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    /** What the picture and the sound are, for fingers. */
    quality: String? = null,
    chapters: List<DodoVideoChapter> = emptyList(),
    skip: DodoPlayerSkip? = null,
    /** Set for a live stream. Its [time] ends at the live edge, or has no end if it cannot be sought. */
    live: DodoPlayerLive? = null,
    /** The time of day in the corner, and when the video will be over. */
    clock: DodoPlayerClock? = null,
    /** At the start edge, and at the end edge the most important first: what does not fit there goes to [more]. */
    leading: List<DodoPlayerAction> = emptyList(),
    trailing: List<DodoPlayerAction> = emptyList(),
    more: List<DodoMenuItem> = emptyList(),
    /** What a finger sets by moving up and down over the picture, without the controls. */
    levels: DodoPlayerLevels? = null,
) {
    val level = remember(levels) { levels?.let(::LevelState) }
    var isSkipFresh by remember(skip?.text) { mutableStateOf(true) }
    LaunchedEffect(skip?.text) {
        delay(DodoMotion.PLAYER_SKIP_MILLIS)
        isSkipFresh = false
    }
    val seek = remember(time, onSeek) { SeekState(time, onSeek) }
    CommitSeekEffect(seek)
    val isVisible = state.isVisible
    LaunchedEffect(isVisible, isPlaying, state.uses, state.isHeld) {
        if (!isVisible || !isPlaying || state.isHeld) return@LaunchedEffect
        delay(DodoMotion.PLAYER_CONTROLS_MILLIS)
        state.hide()
    }
    val backToLive =
        live?.takeIf { it.isBehind }?.let {
            DodoPlayerSkip(stringResource(Res.string.player_back_to_live)) {
                // The button is gone in a moment, and the focus must not go with it.
                state.play.requestFocus()
                it.onGoLive()
            }
        }
    // Nobody who pauses for a moment wants OK to do something else than to go on.
    val shownSkip = skip?.takeIf { isVisible || isSkipFresh } ?: backToLive?.takeIf { isVisible }
    LaunchedEffect(isVisible, shownSkip == null) {
        if (!isVisible) (if (shownSkip == null) state.picture else state.skip).requestFocusAfterFrame()
    }
    // Appearing takes no time, because it is the answer to a key.
    val alpha = animateFloatAsState(if (isVisible) 1f else 0f, if (isVisible) snap() else DodoMotion.medium(), label = "playerControls")
    val hasSkip by rememberUpdatedState(shownSkip != null)
    val keys = remember(state, seek, onTogglePlay) { PlayerKeys(state, seek, time, onTogglePlay, hasSkip = { hasSkip }) }
    Box(modifier.fillMaxSize().onPreviewKeyEvent(keys::onKey)) {
        // Has the focus while the controls are hidden, and takes the taps beside them.
        Box(
            Modifier
                .fillMaxSize()
                .screenFocus("player-picture", initial = true)
                .focusRequester(state.picture)
                .focusProperties { canFocus = !state.isVisible }
                .focusable()
                .pointerInput(state) { detectTapGestures { if (state.isVisible) state.hide() else state.show() } }
                .setsLevels(level, onBegin = state::setLevel)
                .testTag("player-picture"),
        )
        val hidden = if (isVisible) Modifier else Modifier.clearAndSetSemantics {}
        Column(
            Modifier
                .fillMaxSize()
                .graphicsLayer { this.alpha = alpha.value }
                .then(hidden)
                .focusProperties { canFocus = state.isVisible }
                .testTag("player-controls"),
        ) {
            Heading(title, subtitle, quality, onBack) {
                if (clock != null) TimeOfDay(clock, isShown = isVisible, endsIn = if (live == null) seek::leftMs else null)
            }
            Spacer(Modifier.weight(1f))
            Bottom(state, seek, live, time, chapters) {
                PlayerButtons(state, seek, isPlaying, onTogglePlay, leading, trailing, more, canSeek = it)
            }
        }
        // Hidden controls must not catch a finger.
        if (!isVisible) {
            Box(
                Modifier
                    .fillMaxSize()
                    .pointerInput(state) { detectTapGestures { state.show() } }
                    .setsLevels(level, onBegin = state::setLevel),
            )
        }
        if (level != null) LevelBar(level)
        if (shownSkip != null) {
            val raised = playerControlsHeight() + DodoDimens.spacing.m
            DodoButton(
                text = shownSkip.text,
                onClick = shownSkip.onSkip,
                modifier =
                    Modifier
                        .align(Alignment.BottomEnd)
                        .windowInsetsPadding(WindowInsets.displayCutout)
                        .padding(horizontal = gutter())
                        .padding(bottom = DodoDimens.player.edge)
                        // In the corner of the bare picture, and above the controls as soon as they are there.
                        .graphicsLayer { translationY = -(raised - DodoDimens.player.edge).toPx() * alpha.value }
                        .focusRequester(state.skip)
                        .testTag("player-skip"),
            )
        }
    }
}

/** The way past an intro or a recap. */
@Immutable
class DodoPlayerSkip(
    val text: String,
    val onSkip: () -> Unit,
)

/** What the controls of a live stream show instead of a length. */
@Immutable
class DodoPlayerLive(
    /** The time of day at which a picture that many milliseconds behind the live edge was on air. */
    val clock: (behindMs: Long) -> String,
    val isBehind: Boolean,
    val onGoLive: () -> Unit,
)

@Composable
internal fun isNarrow() = DodoTheme.windowSizeClass.width == DodoWidthSizeClass.Compact

@Composable
internal fun gutter() = if (isNarrow()) DodoDimens.spacing.l else DodoDimens.player.gutter

/** The time of the wall clock in milliseconds, and how the device writes it. */
@Immutable
class DodoPlayerClock(
    val now: () -> Long,
    val format: (at: Long) -> String,
)

/** The room the bar and its buttons take at the bottom of the window. */
@Composable
internal fun playerControlsHeight() = if (isNarrow()) DodoDimens.player.controlsNarrow else DodoDimens.player.controls

@Composable
private fun Heading(
    title: String,
    subtitle: String?,
    quality: String?,
    onBack: () -> Unit,
    corner: @Composable () -> Unit,
) {
    val scrim = DodoTheme.colors.scrim
    Row(
        Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(scrim.copy(alpha = SCRIM_ALPHA), scrim.copy(alpha = 0f))))
            .windowInsetsPadding(WindowInsets.displayCutout)
            .padding(horizontal = gutter())
            .padding(top = DodoDimens.player.edge, bottom = DodoDimens.player.fade),
        horizontalArrangement = Arrangement.spacedBy(DodoDimens.spacing.l),
    ) {
        PlayerBackButton(onBack)
        Column(Modifier.weight(1f)) {
            DodoText(title, style = DodoTheme.typography.title, maxLines = 1)
            if (subtitle != null) {
                DodoText(subtitle, style = DodoTheme.typography.body, color = DodoTheme.colors.onSurfaceVariant, maxLines = 1)
            }
            if (quality != null && LocalInputModeManager.current.inputMode == InputMode.Touch) {
                DodoText(
                    quality,
                    Modifier.testTag("player-quality"),
                    style = DodoTheme.typography.bodySmall,
                    color = DodoTheme.colors.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
        corner()
    }
}

/** The way out for fingers. A remote has a key for it. */
@Composable
internal fun PlayerBackButton(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (LocalInputModeManager.current.inputMode != InputMode.Touch) return
    DodoBackButton(onBack, modifier.testTag("player-close"))
}

/** Follows the clock only while somebody sees it. [endsIn] is null for something without an end. */
@Composable
private fun TimeOfDay(
    clock: DodoPlayerClock,
    isShown: Boolean,
    endsIn: (() -> Long?)?,
) {
    val now by produceState(clock.now(), clock, isShown) {
        value = clock.now()
        while (isShown) {
            delay(MINUTE_MILLIS - value % MINUTE_MILLIS)
            value = clock.now()
        }
    }
    val end by remember(clock, endsIn) {
        derivedStateOf {
            // While the video is paused, its end moves on with the clock.
            val atLeast = now
            endsIn?.invoke()?.let { clock.format(maxOf(atLeast, clock.now()) + it) }
        }
    }
    Column(horizontalAlignment = Alignment.End) {
        DodoText(clock.format(now), Modifier.testTag("player-time"), style = DodoTheme.typography.title, maxLines = 1)
        end?.let {
            DodoText(
                stringResource(Res.string.player_ends_at, it),
                Modifier.testTag("player-ends-at"),
                style = DodoTheme.typography.body,
                color = DodoTheme.colors.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

private const val MINUTE_MILLIS = 60_000L

@Composable
private fun Bottom(
    state: DodoPlayerControlsState,
    seek: SeekState,
    live: DodoPlayerLive?,
    time: () -> DodoVideoTime,
    chapters: List<DodoVideoChapter>,
    buttons: @Composable (canSeek: Boolean) -> Unit,
) {
    val scrim = DodoTheme.colors.scrim
    val hasBar by remember(time) { derivedStateOf { time().durationMs != null } }
    Column(
        Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(scrim.copy(alpha = 0f), scrim.copy(alpha = SCRIM_ALPHA))))
            .windowInsetsPadding(WindowInsets.displayCutout)
            .padding(horizontal = gutter())
            .padding(top = DodoDimens.player.fade, bottom = DodoDimens.player.edge),
        verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.s),
    ) {
        if (hasBar) {
            DodoSeekBar(
                state = seek,
                time = time,
                contentDescription = stringResource(Res.string.player_position),
                trackModifier = Modifier.focusRequester(state.bar).focusProperties { down = state.play }.testTag("player-bar"),
                chapters = chapters,
                start = live?.let { { LiveClock(it, seek, time) } },
                end = live?.let { { LiveBadge(it) } },
            )
        } else {
            Row(
                Modifier.height(DodoDimens.player.seekBarHeight),
                horizontalArrangement = Arrangement.spacedBy(DodoDimens.components.controlGap),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (live != null) {
                    LiveBadge(live)
                    LiveClock(live, seek, time)
                } else {
                    // Its length is unknown, but how long it has been playing is not.
                    VideoTime { time().positionMs }
                }
            }
        }
        buttons(hasBar)
    }
}

/** Grey as long as the picture is behind. */
@Composable
private fun LiveBadge(live: DodoPlayerLive) =
    DodoBadge(
        stringResource(Res.string.player_live),
        Modifier.testTag("player-live"),
        tone = if (live.isBehind) DodoBadgeTone.Neutral else DodoBadgeTone.Accent,
    )

@Composable
private fun LiveClock(
    live: DodoPlayerLive,
    seek: SeekState,
    time: () -> DodoVideoTime,
) {
    // Reading the time also makes the text follow the clock of a stream that cannot be sought.
    val text by remember(live, seek, time) {
        derivedStateOf { live.clock(((time().durationMs ?: seek.shownMs) - seek.shownMs).coerceAtLeast(0)) }
    }
    DodoText(text, Modifier.testTag("player-clock"), style = DodoTheme.typography.bodySmall, maxLines = 1)
}

/** What a remote does. Keys for the visible controls go on to the control that has the focus. */
private class PlayerKeys(
    private val state: DodoPlayerControlsState,
    private val seek: SeekState,
    private val time: () -> DodoVideoTime,
    private val onTogglePlay: () -> Unit,
    private val hasSkip: () -> Boolean,
) {
    /** A key belongs to whatever was there when it went down. */
    private val taken = mutableSetOf<Key>()

    fun onKey(event: KeyEvent): Boolean {
        if (event.type == KeyEventType.KeyUp) return taken.remove(event.key)
        if (event.type != KeyEventType.KeyDown) return false
        val isTaken = if (event.isRepeat && event.key in taken) repeat(event.key) else press(event.key)
        if (isTaken) taken += event.key
        return isTaken
    }

    private fun press(key: Key): Boolean {
        when (key) {
            Key.MediaPlayPause, Key.MediaPlay, Key.MediaPause -> {
                onTogglePlay()
                state.show()
                return true
            }

            Key.MediaFastForward, Key.MediaRewind -> {
                look(forward = key == Key.MediaFastForward)
                return true
            }
        }
        if (state.isVisible) {
            // Not taken: this only keeps the controls there.
            if (key in ArrowKeys || key in ConfirmKeys) state.show()
            return false
        }
        when (key) {
            in ConfirmKeys -> {
                // Goes on to the button, which has the focus.
                if (hasSkip()) return false
                // Looking at the time must not stop the film: the next press does.
                showAt(state.play)
            }

            Key.DirectionLeft, Key.DirectionRight -> {
                if (time().durationMs == null) showAt(state.play) else look(forward = key == Key.DirectionRight)
            }

            Key.DirectionUp, Key.DirectionDown -> {
                showAt(state.play)
            }

            else -> {
                return false
            }
        }
        return true
    }

    /** Holding a key that opened the controls: only looking for a place goes on. */
    private fun repeat(key: Key): Boolean {
        val forward = key == Key.DirectionRight || key == Key.MediaFastForward
        if (forward || key == Key.DirectionLeft || key == Key.MediaRewind) look(forward)
        return true
    }

    private fun look(forward: Boolean) {
        seek.step(forward)
        showAt(if (time().durationMs == null) state.play else state.bar)
    }

    private fun showAt(target: FocusRequester) {
        state.show()
        try {
            val _ = target.requestFocus()
        } catch (_: IllegalStateException) {
            // The bar of a video whose length has only just become known.
        }
    }
}

private val ArrowKeys = setOf(Key.DirectionLeft, Key.DirectionRight, Key.DirectionUp, Key.DirectionDown)

private const val SCRIM_ALPHA = 0.8f
