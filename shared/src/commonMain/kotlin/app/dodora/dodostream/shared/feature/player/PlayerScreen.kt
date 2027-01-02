package app.dodora.dodostream.shared.feature.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.roundToIntRect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import app.dodora.dodostream.core.data.platform.PlatformUi
import app.dodora.dodostream.core.data.platform.SmallVideo
import app.dodora.dodostream.core.data.platform.SmallWindow
import app.dodora.dodostream.core.data.settings.SettingsStore
import app.dodora.dodostream.core.designsystem.component.BackdropImage
import app.dodora.dodostream.core.designsystem.component.BackdropScaffold
import app.dodora.dodostream.core.designsystem.component.DodoButton
import app.dodora.dodostream.core.designsystem.component.DodoButtonVariant
import app.dodora.dodostream.core.designsystem.component.DodoCircularProgress
import app.dodora.dodostream.core.designsystem.component.DodoMenuItem
import app.dodora.dodostream.core.designsystem.component.DodoNextUp
import app.dodora.dodostream.core.designsystem.component.DodoPlayerAction
import app.dodora.dodostream.core.designsystem.component.DodoPlayerClock
import app.dodora.dodostream.core.designsystem.component.DodoPlayerControls
import app.dodora.dodostream.core.designsystem.component.DodoPlayerControlsState
import app.dodora.dodostream.core.designsystem.component.DodoPlayerLive
import app.dodora.dodostream.core.designsystem.component.DodoPlayerOpening
import app.dodora.dodostream.core.designsystem.component.DodoPlayerSkip
import app.dodora.dodostream.core.designsystem.component.DodoPlayerStage
import app.dodora.dodostream.core.designsystem.component.DodoSubtitles
import app.dodora.dodostream.core.designsystem.component.DodoVideoChapter
import app.dodora.dodostream.core.designsystem.component.DodoVideoTime
import app.dodora.dodostream.core.designsystem.component.returnsToFullSize
import app.dodora.dodostream.core.designsystem.focus.screenFocus
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.common_loading
import app.dodora.dodostream.core.designsystem.resources.common_try_again
import app.dodora.dodostream.core.designsystem.resources.details_episodes
import app.dodora.dodostream.core.designsystem.resources.player_external_none
import app.dodora.dodostream.core.designsystem.resources.player_label_next
import app.dodora.dodostream.core.designsystem.resources.player_label_play
import app.dodora.dodostream.core.designsystem.resources.player_label_streams
import app.dodora.dodostream.core.designsystem.resources.player_next_episode
import app.dodora.dodostream.core.designsystem.resources.player_offline
import app.dodora.dodostream.core.designsystem.resources.player_open_external
import app.dodora.dodostream.core.designsystem.resources.player_pause
import app.dodora.dodostream.core.designsystem.resources.player_picture_fill
import app.dodora.dodostream.core.designsystem.resources.player_picture_in_picture
import app.dodora.dodostream.core.designsystem.resources.player_picture_whole
import app.dodora.dodostream.core.designsystem.resources.player_skip_credits
import app.dodora.dodostream.core.designsystem.resources.player_skip_intro
import app.dodora.dodostream.core.designsystem.resources.player_skip_preview
import app.dodora.dodostream.core.designsystem.resources.player_skip_recap
import app.dodora.dodostream.core.designsystem.resources.player_stream
import app.dodora.dodostream.core.designsystem.resources.player_try_another
import app.dodora.dodostream.core.designsystem.resources.statistics_title
import app.dodora.dodostream.core.designsystem.resources.streams_choose
import app.dodora.dodostream.core.designsystem.resources.tracks_audio
import app.dodora.dodostream.core.designsystem.resources.tracks_subtitles
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import app.dodora.dodostream.core.model.attempts.AttemptPhase
import app.dodora.dodostream.core.model.chapters.ChapterKind
import app.dodora.dodostream.core.model.settings.SubtitleStyle
import app.dodora.dodostream.core.model.tracks.PictureFit
import app.dodora.dodostream.shared.feature.settings.look
import app.dodora.dodostream.shared.feature.tracks.TracksKind
import app.dodora.dodostream.shared.message.AppMessage
import app.dodora.dodostream.shared.message.AppMessages
import app.dodora.dodostream.shared.time.rememberTimeFormat
import app.dodora.dodostream.shared.title.PlayTarget
import app.dodora.dodostream.shared.title.episodeText
import com.composables.icons.lucide.AudioLines
import com.composables.icons.lucide.Captions
import com.composables.icons.lucide.ChartNoAxesColumn
import com.composables.icons.lucide.Expand
import com.composables.icons.lucide.ExternalLink
import com.composables.icons.lucide.GalleryVerticalEnd
import com.composables.icons.lucide.ListVideo
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.PictureInPicture2
import com.composables.icons.lucide.RefreshCw
import com.composables.icons.lucide.Shrink
import com.composables.icons.lucide.SkipForward
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/** The picture of the session, with the controls once it plays and with what is going on until then. */
@Composable
internal fun PlayerScreen(
    viewModel: PlayerViewModel,
    onChooseStream: (PlayTarget) -> Unit,
    onChooseTracks: (TracksKind) -> Unit,
    onChooseEpisode: () -> Unit,
    /** No stream is left to try, or the user wants to choose. */
    onListOpen: (PlayTarget) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    /** A panel lies over the player. */
    isCovered: Boolean = false,
) {
    val session = viewModel.session
    val state by session.state.collectAsStateWithLifecycle()
    val player by session.engine.state.collectAsStateWithLifecycle()
    val isOver = state.phase is AttemptPhase.ListOpen
    val currentOnListOpen by rememberUpdatedState(onListOpen)
    val currentOnBack by rememberUpdatedState(onBack)
    val smallWindow = koinInject<PlatformUi>().smallWindow
    val isSmall by smallWindow.isActive.collectAsStateWithLifecycle()
    LaunchedEffect(isOver, state.isFinished) {
        if (!isOver && !state.isFinished) return@LaunchedEffect
        // No page of the app belongs in the small window, so the player stays until that is gone.
        smallWindow.close()
        val _ = smallWindow.isActive.first { !it }
        // First, so the list knows what did not play.
        viewModel.close()
        if (isOver) currentOnListOpen(state.target) else currentOnBack()
    }
    // Nobody watches a film in the background.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { session.pause() }
    WindowForVideo(keepsScreenOn = player.wantsToPlay)
    val clock = session.engine.clock.collectAsStateWithLifecycle()
    val clockNow = remember(clock) { { clock.value } }
    // Read by the bar only, so nothing around it follows the time. The bar of a live stream ends at the live edge.
    val time =
        remember(clock) {
            {
                val now = clock.value
                val end = now.durationMs ?: now.liveEdgeMs
                DodoVideoTime(now.positionMs.coerceAtMost(end ?: now.positionMs), end, now.bufferedMs)
            }
        }
    Box(modifier.fillMaxSize().background(DodoTheme.colors.videoBackground).testTag("player")) {
        val controls = remember(state.target) { DodoPlayerControlsState() }
        val isPlaying = state.phase is AttemptPhase.Playing
        // Kept here, so they are still there after the small window.
        var showsStatistics by rememberSaveable { mutableStateOf(false) }
        var leavingForExternal by remember { mutableStateOf(false) }
        val pictureBounds = remember { mutableStateOf(IntRect.Zero) }
        OfferSmallVideo(
            session,
            smallWindow,
            isPlaying = isPlaying,
            wantsToPlay = player.wantsToPlay,
            mayEnter = !isCovered && !state.asksForAniSkip && !leavingForExternal,
            bounds = { pictureBounds.value },
        )
        // They would be open again at full size.
        LaunchedEffect(isSmall, controls) {
            if (!isSmall) return@LaunchedEffect
            controls.hide()
            controls.isHeld = false
        }
        // Not while somebody uses the controls.
        val next = state.next.takeIf { !isSmall && isPlaying && state.nextStartsAtMs != null && !controls.isVisible }
        DodoPlayerStage(
            picture = {
                val stay = if (next == null) null else session::stayToTheEnd
                val tracks by session.tracks.collectAsStateWithLifecycle()
                val fit by tracks.picture.collectAsStateWithLifecycle()
                session.engine.PlayerSurface(Modifier.fillMaxSize().returnsToFullSize(stay), fit) {
                    Box(Modifier.fillMaxSize().measuresPicture(pictureBounds)) {
                        Subtitles(session, isRaised = !isSmall && isPlaying && controls.isVisible)
                    }
                }
            },
            beside = next?.let { { NextUp(session, it, state.nextStartsAtMs, clockNow) } },
        )
        if (isSmall) {
            if (!isPlaying || player.isBuffering) {
                DodoCircularProgress(stringResource(Res.string.common_loading), Modifier.align(Alignment.Center))
            }
            return@Box
        }
        if (next != null) return@Box
        if (isPlaying) {
            val playback = koinInject<Playback>()
            val messages = koinInject<AppMessages>()
            val externalTitle = listOfNotNull(state.target.title.name, state.target.episodeText()).joinToString(" · ")
            Playing(
                session,
                state,
                player,
                time,
                controls,
                showsStatistics = showsStatistics,
                onStatisticsToggle = { showsStatistics = !showsStatistics },
                onChooseStream = { onChooseStream(state.target) },
                onChooseTracks,
                onChooseEpisode,
                onOpenExternal = {
                    val external = session.externalPlayback(externalTitle)
                    val opened =
                        external != null &&
                            playback.openExternal(session, external) {
                                leavingForExternal = true
                                viewModel.close()
                                currentOnListOpen(state.target)
                            }
                    if (!opened) {
                        messages.show(AppMessage(Res.string.player_external_none, isError = true))
                    }
                },
                currentOnBack,
            )
        } else {
            Opening(session, state, currentOnBack)
        }
        if (state.asksForAniSkip) AniSkipQuestion(onDecide = session::decideAniSkip)
    }
}

/** Tells the small window which video it would show. On its own, so a new layout recomposes nothing else. */
@Composable
private fun OfferSmallVideo(
    session: PlaybackSession,
    smallWindow: SmallWindow,
    isPlaying: Boolean,
    wantsToPlay: Boolean,
    mayEnter: Boolean,
    bounds: () -> IntRect,
) {
    val owner = remember { Any() }
    val isSmall by smallWindow.isActive.collectAsStateWithLifecycle()
    val label = stringResource(if (wantsToPlay) Res.string.player_pause else Res.string.player_label_play)
    val toggle = remember(session) { session::togglePlay }
    val area = bounds()
    DisposableEffect(smallWindow) { onDispose { smallWindow.withdraw(owner) } }
    SideEffect {
        // In the small window the offer stays while the next episode opens. At full size, an opening page does not go small.
        if (isPlaying || isSmall) {
            smallWindow.offer(
                SmallVideo(
                    owner = owner,
                    isPlaying = wantsToPlay,
                    entersByItself = isPlaying && wantsToPlay && mayEnter,
                    left = area.left,
                    top = area.top,
                    right = area.right,
                    bottom = area.bottom,
                    toggleLabel = label,
                    onTogglePlay = toggle,
                ),
            )
        } else {
            smallWindow.withdraw(owner)
        }
    }
}

private fun Modifier.measuresPicture(bounds: MutableState<IntRect>): Modifier =
    onGloballyPositioned { bounds.value = it.boundsInWindow().roundToIntRect() }

@Composable
private fun Subtitles(
    session: PlaybackSession,
    isRaised: Boolean,
) {
    val tracks by session.tracks.collectAsStateWithLifecycle()
    val lines by tracks.lines.collectAsStateWithLifecycle()
    val settings = koinInject<SettingsStore>()
    val style by remember(settings) { settings.subtitleStyle }.collectAsStateWithLifecycle(SubtitleStyle())
    DodoSubtitles(lines, style.look, Modifier.testTag("player-subtitles"), isRaised)
}

@Composable
private fun WindowForVideo(keepsScreenOn: Boolean) {
    val window = koinInject<VideoWindow>()
    DisposableEffect(window) {
        window.wholeScreen.take()
        onDispose { window.wholeScreen.release() }
    }
    if (keepsScreenOn) {
        DisposableEffect(window) {
            window.screenOn.take()
            onDispose { window.screenOn.release() }
        }
    }
}

@Composable
private fun NextUp(
    session: PlaybackSession,
    next: PlayTarget,
    startsAtMs: Long?,
    clock: () -> PlayerClock,
) {
    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        onBackCompleted = session::stayToTheEnd,
    )
    DodoNextUp(
        title = next.episodeText() ?: next.title.name,
        imageUrl = next.episodeImage ?: next.title.backdropUrl,
        secondsLeft = remember(clock, startsAtMs) { { startsAtMs?.let { clock().secondsUntil(it) } } },
        onPlay = session::playNext,
        onStay = session::stayToTheEnd,
        onTogglePlay = session::togglePlay,
    )
}

/** A started second counts, so the last one is not "0". */
private fun PlayerClock.secondsUntil(startsAtMs: Long): Int = ((startsAtMs - positionMs + 999) / 1_000).coerceAtLeast(0).toInt()

private val ChapterKind.skipText: StringResource
    get() =
        when (this) {
            ChapterKind.Recap -> Res.string.player_skip_recap
            ChapterKind.Preview -> Res.string.player_skip_preview
            ChapterKind.Credits -> Res.string.player_skip_credits
            else -> Res.string.player_skip_intro
        }

@Composable
private fun Playing(
    session: PlaybackSession,
    state: SessionState,
    player: PlayerState,
    time: () -> DodoVideoTime,
    controls: DodoPlayerControlsState,
    showsStatistics: Boolean,
    onStatisticsToggle: () -> Unit,
    onChooseStream: () -> Unit,
    onChooseTracks: (TracksKind) -> Unit,
    onChooseEpisode: () -> Unit,
    onOpenExternal: () -> Unit,
    onBack: () -> Unit,
) {
    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = controls.isVisible,
        onBackCompleted = controls::hide,
    )
    val timeFormat = rememberTimeFormat()
    val playing = rememberPlaying(session)
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        DodoPlayerControls(
            state = controls,
            title = state.target.title.name,
            subtitle = state.target.episodeText(),
            quality = playing.qualityLine(),
            isPlaying = player.wantsToPlay,
            live = if (state.isLive) live(session) else null,
            time = time,
            onTogglePlay = remember(session) { session::togglePlay },
            onSeek = remember(session) { session::seekTo },
            onBack = onBack,
            chapters = remember(state.chapters) { state.chapters.map { DodoVideoChapter(it.startMs, it.title) } },
            skip = state.skippable?.let { DodoPlayerSkip(stringResource(it.kind.skipText), session::skip) },
            clock = remember(session, timeFormat) { DodoPlayerClock(session::now, timeFormat) },
            leading = trackActions(playing, onChooseTracks),
            trailing = videoActions(session, state, onChooseEpisode, onChooseStream),
            more = moreItems(session, state, onStatisticsToggle, onOpenExternal),
            levels = koinInject<VideoWindow>().levels,
        )
        StartInfo(session, state, controls, playing, Modifier.align(Alignment.TopStart))
        if (showsStatistics) {
            val edge = DodoDimens.player.edge
            // Clear of the time of day, which comes and goes above it.
            PlayerStatistics(
                session.engine,
                Modifier.align(Alignment.TopEnd).padding(start = edge, top = DodoDimens.player.belowHeading, end = edge),
            )
        }
        if (player.isBuffering) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.m),
            ) {
                DodoCircularProgress(stringResource(Res.string.common_loading))
                if ((state.phase as? AttemptPhase.Playing)?.isSlow == true) TryAnother(session)
            }
        }
    }
}

/** Subtitles come first, so that they keep their place: one sound is no choice, and how many there are shows only later. */
@Composable
private fun trackActions(
    playing: PlayingNow,
    onChoose: (TracksKind) -> Unit,
): List<DodoPlayerAction> =
    listOfNotNull(
        DodoPlayerAction(
            id = "captions",
            icon = Lucide.Captions,
            label = stringResource(Res.string.tracks_subtitles),
            onClick = { onChoose(TracksKind.Subtitles) },
            badge = playing.subtitles?.badge(),
        ),
        DodoPlayerAction(
            id = "audio",
            icon = Lucide.AudioLines,
            label = stringResource(Res.string.tracks_audio),
            onClick = { onChoose(TracksKind.Audio) },
            badge = playing.audio?.language?.badge(),
        ).takeIf { playing.sounds > 1 },
    )

@Composable
private fun videoActions(
    session: PlaybackSession,
    state: SessionState,
    onChooseEpisode: () -> Unit,
    onChooseStream: () -> Unit,
): List<DodoPlayerAction> =
    listOfNotNull(
        DodoPlayerAction("episodes", Lucide.GalleryVerticalEnd, stringResource(Res.string.details_episodes), onChooseEpisode)
            .takeIf { state.hasEpisodes },
        DodoPlayerAction(
            id = "next",
            icon = Lucide.SkipForward,
            label = stringResource(Res.string.player_label_next),
            onClick = session::playNext,
            description = stringResource(Res.string.player_next_episode),
        ).takeIf { state.next != null },
        DodoPlayerAction(
            id = "streams",
            icon = Lucide.ListVideo,
            label = stringResource(Res.string.player_label_streams),
            onClick = onChooseStream,
            description = stringResource(Res.string.streams_choose),
        ).takeIf { state.mayChooseStream },
    )

@Composable
private fun moreItems(
    session: PlaybackSession,
    state: SessionState,
    onStatisticsToggle: () -> Unit,
    onOpenExternal: () -> Unit,
): List<DodoMenuItem> {
    val tracks by session.tracks.collectAsStateWithLifecycle()
    val fit by tracks.picture.collectAsStateWithLifecycle()
    val picture =
        if (fit == PictureFit.Fill) {
            DodoMenuItem(stringResource(Res.string.player_picture_whole), { tracks.changePicture(PictureFit.Whole) }, Lucide.Shrink)
        } else {
            DodoMenuItem(stringResource(Res.string.player_picture_fill), { tracks.changePicture(PictureFit.Fill) }, Lucide.Expand)
        }
    val smallWindow = koinInject<PlatformUi>().smallWindow
    val small =
        DodoMenuItem(stringResource(Res.string.player_picture_in_picture), smallWindow::enter, Lucide.PictureInPicture2)
            .takeIf { smallWindow.isAvailable() }
    return listOfNotNull(
        picture,
        small,
        DodoMenuItem(stringResource(Res.string.statistics_title), onStatisticsToggle, Lucide.ChartNoAxesColumn),
        DodoMenuItem(stringResource(Res.string.player_open_external), onOpenExternal, Lucide.ExternalLink)
            .takeIf { state.canOpenExternal },
    )
}

@Composable
private fun live(session: PlaybackSession): DodoPlayerLive {
    val format = rememberTimeFormat()
    val clock = session.engine.clock.collectAsStateWithLifecycle()
    val isBehind by remember(clock) { derivedStateOf { clock.value.behindMs >= BEHIND_MILLIS } }
    return remember(session, format, isBehind) {
        DodoPlayerLive(clock = { format(session.onAirAt(it)) }, isBehind = isBehind, onGoLive = session::goLive)
    }
}

/** Less than a step back, and more than a live stream is behind by itself. */
private const val BEHIND_MILLIS = 8_000L

/** Until the first picture: what is being opened, and a way out of it. The title stands where a page of a title has it. */
@Composable
private fun Opening(
    session: PlaybackSession,
    state: SessionState,
    onBack: () -> Unit,
) {
    val target = state.target
    BackdropScaffold(
        backdrop = { BackdropImage(target.episodeImage ?: target.title.backdropUrl) },
        modifier = Modifier.background(DodoTheme.colors.videoBackground).testTag("player-opening"),
    ) {
        val isOffline = state.phase == AttemptPhase.Offline
        DodoPlayerOpening(
            title = target.title.name,
            subtitle = target.episodeText(),
            note = if (isOffline) stringResource(Res.string.player_offline) else attemptText(state),
            isLoading = !isOffline,
            onBack = onBack,
            actions =
                buildList {
                    if (isOffline) {
                        val again = stringResource(Res.string.common_try_again)
                        add(DodoPlayerAction("try-again", Lucide.RefreshCw, again, session::tryAgain, isFirst = true))
                    } else {
                        if ((state.phase as? AttemptPhase.Opening)?.isSlow == true) {
                            val another = stringResource(Res.string.player_try_another)
                            add(DodoPlayerAction("try-another", Lucide.SkipForward, another, session::tryAnother))
                        }
                        if (state.mayChooseStream) {
                            val choose = stringResource(Res.string.streams_choose)
                            add(DodoPlayerAction("choose-stream", Lucide.ListVideo, choose, session::chooseMyself, isFirst = true))
                        }
                    }
                },
        )
    }
}

/** Out of waiting. */
@Composable
private fun TryAnother(session: PlaybackSession) =
    DodoButton(
        text = stringResource(Res.string.player_try_another),
        onClick = session::tryAnother,
        variant = DodoButtonVariant.Secondary,
        icon = Lucide.SkipForward,
        modifier = Modifier.screenFocus("try-another").testTag("player-try-another"),
    )

/** Which attempt this is. Nothing about the first one as long as it goes well. */
@Composable
private fun attemptText(state: SessionState): String? {
    if (state.streamNumber < 2) return null
    return stringResource(Res.string.player_stream, listOfNotNull(state.streamNumber, state.streamTotal).joinToString(" / "))
}
