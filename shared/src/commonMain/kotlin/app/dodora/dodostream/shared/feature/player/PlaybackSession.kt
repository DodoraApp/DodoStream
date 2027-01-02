package app.dodora.dodostream.shared.feature.player

import app.dodora.dodostream.core.data.cache.Cached
import app.dodora.dodostream.core.data.download.Downloads
import app.dodora.dodostream.core.data.intro.AniSkipStore
import app.dodora.dodostream.core.data.intro.AskedEpisode
import app.dodora.dodostream.core.data.intro.IntroStore
import app.dodora.dodostream.core.data.library.JournalRepository
import app.dodora.dodostream.core.data.playback.PlaybackEvent
import app.dodora.dodostream.core.data.playback.PlaybackRecorder
import app.dodora.dodostream.core.data.playback.PlayedItem
import app.dodora.dodostream.core.data.streams.AddonStreams
import app.dodora.dodostream.core.data.streams.StreamStore
import app.dodora.dodostream.core.data.streams.VideoRequest
import app.dodora.dodostream.core.data.subtitles.SubtitleRequest
import app.dodora.dodostream.core.model.AddonId
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.attempts.AttemptCommand
import app.dodora.dodostream.core.model.attempts.AttemptEvent
import app.dodora.dodostream.core.model.attempts.AttemptId
import app.dodora.dodostream.core.model.attempts.AttemptPhase
import app.dodora.dodostream.core.model.attempts.EngineChoice
import app.dodora.dodostream.core.model.attempts.StreamAttempts
import app.dodora.dodostream.core.model.attempts.StreamFailure
import app.dodora.dodostream.core.model.attempts.StreamKey
import app.dodora.dodostream.core.model.attempts.StreamLink
import app.dodora.dodostream.core.model.attempts.StreamOption
import app.dodora.dodostream.core.model.attempts.StreamSection
import app.dodora.dodostream.core.model.attempts.StreamStart
import app.dodora.dodostream.core.model.attempts.chooseStart
import app.dodora.dodostream.core.model.chapters.Chapter
import app.dodora.dodostream.core.model.chapters.ChapterKind
import app.dodora.dodostream.core.model.chapters.ChapterMark
import app.dodora.dodostream.core.model.chapters.IntroTimes
import app.dodora.dodostream.core.model.chapters.TimedPart
import app.dodora.dodostream.core.model.chapters.chaptersFor
import app.dodora.dodostream.core.model.chapters.chaptersOf
import app.dodora.dodostream.core.model.chapters.creditsAtMs
import app.dodora.dodostream.core.model.chapters.lastCreditsAtMs
import app.dodora.dodostream.core.model.chapters.skippableAt
import app.dodora.dodostream.core.model.library.PlaybackKind
import app.dodora.dodostream.core.model.library.TitleJournal
import app.dodora.dodostream.core.model.library.TitleKind
import app.dodora.dodostream.core.model.rules.episodeAfter
import app.dodora.dodostream.core.model.rules.nextEpisodeOfferMs
import app.dodora.dodostream.core.model.rules.nextEpisodeStartMs
import app.dodora.dodostream.core.model.streams.ListedStream
import app.dodora.dodostream.core.model.streams.StreamFilter
import app.dodora.dodostream.core.model.streams.listStreams
import app.dodora.dodostream.core.model.tracks.SubtitleOption
import app.dodora.dodostream.shared.title.PlayTarget
import app.dodora.dodostream.shared.title.playTarget
import co.touchlab.kermit.Logger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.takeWhile
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

private val log = Logger.withTag("Playback")

/** What the loading screen says about the attempts, and how playback ended. */
internal data class SessionState(
    /** What plays, or is about to. The next episode replaces it. */
    val target: PlayTarget,
    /** Null until it is known what to play. */
    val phase: AttemptPhase? = null,
    val streamNumber: Int = 0,
    val streamTotal: Int? = null,
    /** The episode that follows, once it is known that there is one. */
    val next: PlayTarget? = null,
    /** There are others to choose from. */
    val hasEpisodes: Boolean = false,
    /** Another stream makes sense: not for the file on the device, and not without a connection. */
    val mayChooseStream: Boolean = true,
    /** The active stream is an HTTP(S) address without custom headers that can be handed to another player app. */
    val canOpenExternal: Boolean = false,
    /** The end is near, and [next] starts at this position unless the user stays. */
    val nextStartsAtMs: Long? = null,
    val chapters: List<Chapter> = emptyList(),
    /** The intro, recap or credits that play right now. */
    val skippable: Chapter? = null,
    /** Known once the first picture is there. */
    val isLive: Boolean = false,
    /** The picture waits until somebody decides whether AniSkip is asked. */
    val asksForAniSkip: Boolean = false,
    /** The video ran to its end, and nothing follows. */
    val isFinished: Boolean = false,
)

/** What another player app needs to open the active stream, and what is needed to save the position it returns. */
internal data class ExternalPlayback(
    val url: String,
    val title: String,
    val positionMs: Long? = null,
    val item: PlayedItem? = null,
    val durationMs: Long? = null,
    val creditsAtMs: Long? = null,
) {
    /** Addresses can contain personal keys, which must not reach a log. */
    override fun toString() = "ExternalPlayback"
}

/** The time of a clock that never jumps and rests while the device sleeps, the time of day for what is stored, and the one the device shows. */
internal class PlaybackTimes(
    val elapsedMillis: () -> Long,
    val nowMillis: () -> Long,
    val shownMillis: () -> Long,
)

/**
 * Plays one video, and the next episode after it: carries out what [StreamAttempts] decides, with [engine] and the add-ons, and tells the [recorder]
 * what happened. It lives longer than the screen that shows it and is used on the main thread only.
 */
internal class PlaybackSession(
    private val profile: ProfileId,
    first: PlayTarget,
    /** Picked by hand. Null: whatever played last, or its sibling. */
    chosen: StreamKey?,
    private val failed: FailedStreams,
    val engine: PlayerEngine,
    internal val recorder: PlaybackRecorder,
    private val streams: StreamStore,
    private val journal: JournalRepository,
    private val sources: TrackSources,
    private val intros: IntroStore,
    private val aniSkip: AniSkipStore,
    private val downloads: Downloads,
    private val online: Flow<Boolean>,
    private val times: PlaybackTimes,
    private val scope: CoroutineScope,
    /** A video that is on the device was watched and left. */
    private val onDownloadWatched: (PlayTarget) -> Unit,
) {
    private val _state = MutableStateFlow(SessionState(first))
    val state: StateFlow<SessionState> = _state.asStateFlow()

    /** One video of the session, with all that must not reach the next one. */
    private inner class Video(
        val target: PlayTarget,
        val chosen: StreamKey?,
        val isNextEpisode: Boolean,
    ) {
        val request = VideoRequest(profile, target.title.type, target.videoId)
        val failedEarlier = failed[target]

        /** Ends with the video, so a late answer of an add-on cannot reach the next one. */
        val scope = CoroutineScope(this@PlaybackSession.scope.coroutineContext + Job(this@PlaybackSession.scope.coroutineContext.job))
        val tracks = PlaybackTracks(target.library, engine, sources, scope)
        var attempts: StreamAttempts? = null
        var currentLink: StreamLink? = null
        var filter = StreamFilter()

        /** What the add-ons sent, to name a stream and to remember it. */
        val listed = mutableMapOf<StreamKey, ListedStream>()

        /** What the add-ons are called. */
        val names = mutableMapOf<AddonId, String>()

        /** What played last. The list may never be asked for if it still plays. */
        var remembered: StreamOption? = null
        var listJob: Job? = null

        /** The file on the device, which always comes before the add-ons. */
        var local: StreamOption? = null
        val playsLocal: Boolean
            get() {
                val phase = attempts?.phase
                val stream = (phase as? AttemptPhase.Opening)?.stream ?: (phase as? AttemptPhase.Playing)?.stream
                return local != null && stream == Downloads.LocalKey
            }
        var hasPlayed = false

        /** Where the current stream was told to begin. */
        var openedAtMs = 0L

        /** The user would rather see the end. */
        var staysToTheEnd = false

        // How the device plays, asked for once.
        var matchesFrameRate = false
        var tunnels = false

        /** From what the chapters were made. */
        var divided: Pair<List<ChapterMark>, Long>? = null

        /** From IntroDB, for a file that does not say where its intro is. */
        var intro: IntroTimes? = null

        /** From AniSkip, for what the file does not say, and what of it fits the file. */
        var parts: List<TimedPart> = emptyList()
        var timed: List<Chapter> = emptyList()
        var partsJob: Job? = null

        /** Nobody is asked before somebody waits for it. */
        val isAnime =
            scope.async(start = CoroutineStart.LAZY) {
                target.title.kind == TitleKind.Series && aniSkip.isAnime(profile, target.title.type, target.title.id, target.library)
            }

        fun end() {
            failed[target] = failedEarlier + attempts?.failed.orEmpty()
            scope.cancel()
        }
    }

    private var video = Video(first, chosen, isNextEpisode = false)
    private val _tracks = MutableStateFlow(video.tracks)

    /** Sound and subtitles of the video that plays. */
    val tracks: StateFlow<PlaybackTracks> = _tracks.asStateFlow()
    private val attempts get() = video.attempts

    /** The video and stream that the text at the start was for. */
    private var announced: Pair<String, StreamKey>? = null
    private var lastAttempt = AttemptId(0)
    private var isOnline = true
    private var isClosed = false

    // What was told last, so that a state that comes twice is told once.
    private var seen = PlayerState()
    private var seenBytes = 0L

    init {
        scope.launch {
            isOnline = online.first()
            begin(video)
            launch { online.collect(::changeOnline) }
            launch { engine.state.collect(::follow) }
            while (true) {
                delay(TICK_MILLIS)
                tick()
            }
        }
    }

    /** True the first time it is asked for the stream that plays, also after it was opened again. */
    fun takeStartInfo(): Boolean {
        val stream = (_state.value.phase as? AttemptPhase.Playing)?.stream ?: return false
        val playing = video.target.videoId to stream
        if (playing == announced) return false
        announced = playing
        return true
    }

    fun togglePlay() =
        when {
            engine.state.value.wantsToPlay -> engine.pause()
            _state.value.isLive && engine.clock.value.liveEdgeMs == null -> tell(AttemptEvent.Rejoin)
            else -> engine.play()
        }

    fun goLive() {
        engine.seekToLive()
        engine.play()
    }

    /** The time of day as the device shows it. */
    fun now(): Long = times.shownMillis()

    /** When a picture that far behind the live edge was on air, in the time of day. */
    fun onAirAt(behindMs: Long): Long = times.shownMillis() - behindMs

    fun pause() = engine.pause()

    fun seekTo(positionMs: Long) {
        val attempt = seen.id?.takeIf { seen.hasPicture } ?: return
        engine.clock.value.liveEdgeMs?.let { edge ->
            // The window has moved on since the place was chosen, and its beginning is just about to leave it.
            if (positionMs >= edge - LIVE_MARGIN_MILLIS) {
                engine.seekToLive()
            } else {
                engine.seekTo(positionMs.coerceAtLeast(LIVE_MARGIN_MILLIS))
            }
            return
        }
        val end = engine.clock.value.durationMs ?: return
        // The very end would close the player at once.
        val position = positionMs.coerceIn(0, (end - END_MARGIN_MILLIS).coerceAtLeast(0))
        engine.seekTo(position)
        tell(AttemptEvent.Seeked(AttemptId(attempt), position))
        record(PlaybackEvent.Seeked(position))
    }

    /** To the end of what is offered to skip. */
    fun skip() {
        val chapter = _state.value.skippable ?: return
        _state.value = _state.value.copy(skippable = null)
        seekTo(chapter.endMs)
    }

    fun tryAnother() = tell(AttemptEvent.TryAnother)

    fun tryAgain() = tell(AttemptEvent.TryAgain)

    fun chooseMyself() {
        if (attempts == null) _state.value = _state.value.copy(phase = AttemptPhase.ListOpen(null)) else tell(AttemptEvent.ChooseMyself)
    }

    /** What another player app needs for the active stream, or null for a local file, headers or before opening. */
    fun externalPlayback(title: String): ExternalPlayback? {
        val link = video.currentLink ?: return null
        if (!link.canOpenExternal() || video.playsLocal) return null
        val isLive = _state.value.isLive
        val durationMs = if (isLive) null else engine.clock.value.durationMs
        val positionMs =
            when {
                isLive -> null
                seen.hasPicture -> engine.clock.value.positionMs
                else -> attempts?.positionMs
            }
        val item = if (isLive) null else PlayedItem(video.target.library, video.target.episode, stream = null)
        val creditsAtMs = if (isLive) null else _state.value.chapters.creditsAtMs ?: video.timed.creditsAtMs
        return ExternalPlayback(link.url, title, positionMs, item, durationMs, creditsAtMs)
    }

    /** Leaves this episode where it is and starts the one that follows. */
    fun playNext() {
        _state.value.next?.let(::playEpisode)
    }

    /** Leaves this episode where it is and starts [target] of the same series, with a stream like the one before. */
    fun playEpisode(target: PlayTarget) {
        if (isClosed || target.episode == video.target.episode) return
        // The recorder finishes this episode before it hears of the other one.
        if (video.hasPlayed) {
            val left = video
            val position = engine.clock.value.positionMs
            scope.launch { leave(left, position) }
        }
        video.end()
        engine.close()
        seen = PlayerState()
        val started = Video(target, chosen = null, isNextEpisode = true)
        video = started
        _tracks.value = started.tracks
        _state.value = SessionState(target)
        started.scope.launch { begin(started) }
    }

    /** The end plays to its last second, and nothing follows. */
    fun stayToTheEnd() {
        video.staysToTheEnd = true
        _state.value = _state.value.copy(nextStartsAtMs = null)
    }

    /** Ends playback. The last position is still saved. Closing twice does nothing. */
    fun close() {
        if (isClosed) return
        // Not the clock of the engine, which begins anew with every stream.
        val position = if (seen.hasPicture) engine.clock.value.positionMs else attempts?.positionMs ?: 0
        tell(AttemptEvent.Cancel)
        isClosed = true
        engine.release()
        video.end()
        val last = if (video.hasPlayed) scope.launch { leave(video, position) } else null
        if (last == null) scope.cancel() else last.invokeOnCompletion { scope.cancel() }
    }

    private suspend fun leave(
        video: Video,
        positionMs: Long,
    ) {
        recorder.onEvent(PlaybackEvent.Left(positionMs))
        val target = video.target
        // Also if the last seconds came from the net: what was watched is watched.
        if (video.local != null && recorder.hasWatched(target.library, target.episode)) onDownloadWatched(target)
    }

    private suspend fun begin(video: Video) {
        log.i { "playback: starting" }
        val target = video.target
        video.filter = streams.filter(target.library).first()
        video.tracks.prepare()
        video.matchesFrameRate = sources.settings.matchesFrameRate.first()
        video.tunnels = sources.settings.tunnelsVideo.first()
        // Early, so that a question comes with the first picture and not in the middle of a scene.
        if (sources.settings.asksAniSkip.first() != false) video.isAnime.start()
        val start = start(video)
        if (start == null) {
            _state.value = _state.value.copy(phase = AttemptPhase.ListOpen(null))
            return
        }
        val known = if (video.chosen == null) emptyMap() else video.listed.values.groupBy { it.key.addon }
        val attempts =
            StreamAttempts(
                start = start,
                sections =
                    streams.addons(video.request).map { addon ->
                        StreamSection(addon, known[addon]?.map { it.option })
                    },
                positionMs = if (target.title.kind == TitleKind.Channel) null else streams.position(target.library, target.episode),
                // A file on the device needs no network.
                isOnline = isOnline || video.local != null,
                failedEarlier = video.failedEarlier.keys,
                lastAttempt = lastAttempt,
            )
        video.attempts = attempts
        carryOut(attempts.begin(times.elapsedMillis()))
    }

    private suspend fun start(video: Video): StreamStart? {
        val target = video.target
        val chosen = video.chosen
        if (chosen != null) {
            // The list was just open, so what was chosen there is still known and costs no request.
            streams.lastAnswers(video.request).forEach(::list)
            if (chosen !in video.listed) {
                // Android ended the app in between.
                val answer =
                    streams.streams(video.request).first { list ->
                        list.find { it.addon == chosen.addon }?.answer?.settled ?: true
                    }
                answer.forEach(::list)
            }
            return video.listed[chosen]?.option?.takeIf { it.link != null }?.let(StreamStart::Chosen)
        }
        downloads.localStream(target.library, target.episode)?.let {
            video.local = it
            return StreamStart.Chosen(it)
        }
        val remembered = streams.remembered(target.library, target.episode)
        video.remembered = remembered.forVideo?.stream
        // Like the episode before, whatever this one was played with some other time.
        if (video.isNextEpisode) return StreamStart.NextEpisode(remembered.forSeries?.stream?.bingeGroup)
        return chooseStart(
            remembered.forVideo,
            remembered.forSeries,
            sources.settings.playback.first().startsFirstStream,
            times.nowMillis(),
        )
    }

    // The rules

    private fun tell(event: AttemptEvent) {
        val attempts = attempts ?: return
        if (isClosed) return
        if (event is AttemptEvent.Failed) log.i { "playback: attempt ${event.attempt.value} failed: ${event.failure}" }
        carryOut(attempts.on(event, times.elapsedMillis()))
    }

    private fun carryOut(commands: List<AttemptCommand>) {
        commands.forEach { command ->
            when (command) {
                is AttemptCommand.Close -> {
                    video.currentLink = null
                    video.tracks.close()
                    engine.close()
                }

                is AttemptCommand.Open -> {
                    lastAttempt = command.attempt
                    video.currentLink = command.link
                    video.openedAtMs = command.positionMs ?: 0
                    log.i { "playback: opening attempt ${command.attempt.value}" }
                    engine.open(
                        PlaybackRequest(
                            id = command.attempt.value,
                            url = command.link.url,
                            title = video.target.title.name,
                            headers = command.link.headers,
                            positionMs = command.positionMs,
                            audioLanguages = video.tracks.wantedAudio,
                            decodesItself = command.engine == EngineChoice.Other,
                            matchesFrameRate = video.matchesFrameRate,
                            isTunneled = video.tunnels,
                        ),
                    )
                    openTracks(command)
                }

                is AttemptCommand.RequestAgain -> {
                    video.scope.launch { requestAgain(command.addon) }
                }

                is AttemptCommand.LoadStreams -> {
                    loadStreams()
                }
            }
        }
        show()
    }

    private fun openTracks(command: AttemptCommand.Open) {
        val listed = video.listed[command.stream]
        val hints = listed?.stream?.behaviorHints
        val file = listed?.option?.file ?: video.remembered?.takeIf { it.key == command.stream }?.file
        val addon = command.stream.addon
        video.tracks.open(
            id = command.attempt.value,
            request =
                SubtitleRequest(
                    video = video.request,
                    videoHash = hints?.videoHash,
                    videoSize = hints?.videoSize ?: file?.size,
                    filename = file?.name,
                ),
            withStream = SubtitleOption.fromAddon(addon, video.names[addon].orEmpty(), listed?.stream?.subtitles.orEmpty()),
        )
    }

    private suspend fun requestAgain(addon: AddonId) {
        val fresh = streams.renewed(video.request, addon)?.let { listStreams(addon, it, video.filter, times.nowMillis()) }
        fresh?.forEach { video.listed[it.key] = it }
        tell(AttemptEvent.AddonAnswered(addon, fresh?.map { it.option }, isFresh = true))
    }

    /** Each answer counts once, and nobody listens any longer than the last add-on needs. */
    private fun loadStreams() {
        val video = video
        video.listJob?.cancel()
        video.listJob =
            video.scope.launch {
                val told = mutableSetOf<AddonId>()
                streams
                    .streams(video.request)
                    .takeWhile { sections ->
                        sections.filter { it.answer.settled && told.add(it.addon) }.forEach { section ->
                            tell(AttemptEvent.AddonAnswered(section.addon, list(section)?.map { it.option }))
                        }
                        sections.any { !it.answer.settled }
                    }.collect {}
            }
    }

    /** Null if the add-on did not answer. */
    private fun list(section: AddonStreams): List<ListedStream>? {
        video.names[section.addon] = section.name
        return when (val answer = section.answer) {
            is Cached.Found -> {
                listStreams(
                    section.addon,
                    answer.value,
                    video.filter,
                    times.nowMillis(),
                ).onEach { video.listed[it.key] = it }
            }

            Cached.NothingFound -> {
                emptyList()
            }

            is Cached.Failed, Cached.Loading -> {
                null
            }
        }
    }

    private fun changeOnline(isOnline: Boolean) {
        this.isOnline = isOnline
        if (isOnline || !video.playsLocal) tell(AttemptEvent.OnlineChanged(isOnline))
        show()
    }

    private fun show() {
        val attempts = attempts
        _state.value =
            _state.value.copy(
                phase = attempts?.phase ?: _state.value.phase,
                streamNumber = attempts?.streamNumber ?: 0,
                streamTotal = attempts?.streamTotal,
                mayChooseStream = isOnline && !video.playsLocal,
                canOpenExternal = video.currentLink?.canOpenExternal() == true && !video.playsLocal,
            )
    }

    // The engine

    private suspend fun follow(now: PlayerState) {
        val before = seen
        seen = now
        val attempt = AttemptId(now.id ?: return)
        val isSame = before.id == now.id
        val clock = engine.clock.value
        // A notice instead of the film, or a sample. Its end must not count as the end of the film.
        val duration = clock.durationMs
        if (duration != null && video.openedAtMs >= duration && (now.hasPicture || now.hasEnded)) {
            tell(AttemptEvent.Failed(attempt, StreamFailure.Refused))
            return
        }
        if (now.hasPicture && !(isSame && before.hasPicture)) {
            // A channel with a length is a film that its add-on lists there.
            val isLive = now.isLive || (video.target.title.seemsLive && duration == null)
            _state.value = _state.value.copy(isLive = isLive)
            tell(AttemptEvent.FirstPicture(attempt, isLive))
            showPicture(now, clock)
        }
        if (now.failure != null && !(isSame && before.failure != null)) {
            // Without a network every host fails, which says nothing about the stream.
            isOnline = online.first()
            tell(AttemptEvent.OnlineChanged(isOnline))
            tell(AttemptEvent.Failed(attempt, now.failure))
            return
        }
        if (!now.hasPicture) return
        if (now.hasEnded && !(isSame && before.hasEnded)) return end(attempt, clock)
        val hadPaused = isSame && before.hasPicture && !before.wantsToPlay
        if (!now.wantsToPlay && !hadPaused) {
            tell(AttemptEvent.Paused(attempt))
            record(PlaybackEvent.Paused(clock.positionMs))
        }
        val stalls = now.wantsToPlay && now.isBuffering
        val stalled = isSame && before.hasPicture && before.wantsToPlay && before.isBuffering
        if (stalls && !stalled) tell(AttemptEvent.Stalled(attempt))
    }

    private suspend fun showPicture(
        now: PlayerState,
        clock: PlayerClock,
    ) {
        val video = video
        val target = video.target
        video.hasPlayed = true
        val playing = (attempts?.phase as? AttemptPhase.Playing)?.stream
        val played = video.listed[playing]?.let { streams.played(video.request, it, times.nowMillis()) }
        // Before the recorder writes this viewing, which would make every episode a repeat.
        val known =
            if (target.title.kind == TitleKind.Series &&
                !_state.value.isLive
            ) {
                journal.journal(profile, target.library).first()
            } else {
                null
            }
        val next = _state.value.next ?: known?.let { next(target, it) }
        if (video !== this.video || isClosed) return
        _state.value = _state.value.copy(next = next, hasEpisodes = known != null && known.episodes.size > 1)
        recorder.onEvent(
            PlaybackEvent.FirstPicture(
                item = PlayedItem(target.library, target.episode, played),
                kind = PlaybackKind.of(isLive = _state.value.isLive, durationMs = clock.durationMs),
                positionMs = clock.positionMs,
            ),
        )
        divide()
        video.scope.launch { askForAniSkip(video) }
    }

    /** Once, at the first anime: what AniSkip learns is for the user to decide. The picture waits meanwhile. */
    private suspend fun askForAniSkip(video: Video) {
        if (_state.value.isLive || !isOnline || sources.settings.asksAniSkip.first() != null) return
        if (withTimeoutOrNull(LONGEST_WAIT_MILLIS) { video.isAnime.await() } != true) return
        engine.pause()
        _state.value = _state.value.copy(asksForAniSkip = true)
    }

    /** The answer to the question. It counts from this episode on, for every profile of the device. */
    fun decideAniSkip(isWanted: Boolean) {
        if (!_state.value.asksForAniSkip) return
        _state.value = _state.value.copy(asksForAniSkip = false)
        engine.play()
        scope.launch {
            sources.settings.setAsksAniSkip(isWanted)
            if (isWanted) lookForParts()
        }
    }

    /** The bar and the offers follow the chapters. The length of a video may change while it loads. */
    private fun divide() {
        val duration = engine.clock.value.durationMs ?: return
        val marks = engine.tracks.value?.chapters ?: return
        if (!seen.hasPicture || _state.value.isLive || video.divided == marks to duration) return
        video.divided = marks to duration
        val chapters = chaptersOf(marks, duration)
        _state.value = _state.value.copy(chapters = chapters)
        chapters.creditsAtMs?.let { record(PlaybackEvent.CreditsFound(it)) }
        if (video.partsJob == null) lookForParts() else fitParts()
    }

    /** What the file does not say: for an anime from AniSkip, and the intro from IntroDB if that knows none. */
    private fun lookForParts() {
        val video = video
        val target = video.target
        val duration = engine.clock.value.durationMs ?: return
        if (_state.value.isLive || target.title.kind != TitleKind.Series) return
        video.partsJob?.cancel()
        video.partsJob =
            video.scope.launch {
                if (sources.settings.asksAniSkip.first() == true && video.isAnime.await()) {
                    val asked =
                        AskedEpisode(target.library, target.episode, target.title.id, target.videoId, target.season, target.number)
                    video.parts = aniSkip.parts(asked, duration)
                    fitParts()
                }
                if ((_state.value.chapters + video.timed).any { it.kind == ChapterKind.Intro }) return@launch
                if (!sources.settings.asksIntroDb.first()) return@launch
                video.intro = intros.intro(target.library, target.episode, target.title.id, target.videoId)
            }
    }

    private fun fitParts() {
        if (video.parts.isEmpty()) return
        val chapters = _state.value.chapters
        video.timed = video.parts.chaptersFor(engine.clock.value.durationMs ?: return, chapters)
        if (chapters.creditsAtMs == null) video.timed.creditsAtMs?.let { record(PlaybackEvent.CreditsFound(it)) }
    }

    private fun offerSkip() {
        val skippable = if (seen.hasPicture) skippableAt(engine.clock.value) else null
        if (skippable != _state.value.skippable) _state.value = _state.value.copy(skippable = skippable)
    }

    private fun skippableAt(clock: PlayerClock): Chapter? {
        val chapters = _state.value.chapters
        val own = chapters.skippableAt(clock.positionMs) ?: video.timed.skippableAt(clock.positionMs)
        val duration = clock.durationMs
        if (own != null || duration == null || (chapters + video.timed).any { it.kind == ChapterKind.Intro }) return own
        return video.intro?.skippableAt(clock.positionMs, duration)
    }

    private fun next(
        target: PlayTarget,
        known: TitleJournal,
    ): PlayTarget? =
        known.episodeAfter(target.episode, times.nowMillis())?.let {
            playTarget(target.title, target.library, defaultVideoId = null, it)
        }

    /** Follows the position, so seeking back takes the offer away again. */
    private fun offerNext() {
        val state = _state.value
        val duration = engine.clock.value.durationMs ?: return
        val position = engine.clock.value.positionMs
        val credits = state.chapters.lastCreditsAtMs ?: video.timed.lastCreditsAtMs
        val isDue = position >= nextEpisodeOfferMs(duration, credits)
        val isOffered = state.next != null && isDue && seen.hasPicture && !video.staysToTheEnd
        val startsAt = state.nextStartsAtMs
        when {
            isOffered && startsAt == null -> {
                _state.value = state.copy(nextStartsAtMs = nextEpisodeStartMs(duration, credits, offeredAtMs = position))
                // The add-ons get the time until then to answer, and are not asked before anybody comes this far.
                video.scope.launch { askAhead(state.next) }
            }

            !isOffered && startsAt != null -> {
                _state.value = state.copy(nextStartsAtMs = null)
            }

            // The end itself is told by the engine.
            startsAt != null && startsAt < duration && position >= startsAt -> {
                playNext()
            }
        }
    }

    private suspend fun askAhead(next: PlayTarget) {
        val request = VideoRequest(profile, next.title.type, next.videoId)
        val _ = streams.streams(request).first { list -> list.all { it.answer.settled } }
    }

    private suspend fun end(
        attempt: AttemptId,
        clock: PlayerClock,
    ) {
        if (_state.value.isLive) {
            // A channel has no end; the server closed the connection.
            tell(AttemptEvent.Failed(attempt, StreamFailure.Unreachable))
            return
        }
        recorder.onEvent(PlaybackEvent.Progress(clock.durationMs ?: clock.positionMs))
        if (_state.value.next != null && !video.staysToTheEnd) playNext() else _state.value = _state.value.copy(isFinished = true)
    }

    private fun tick() {
        val attempts = attempts ?: return
        val now = engine.state.value
        val bytes = engine.receivedBytes
        if (now.id != null && bytes != seenBytes) tell(AttemptEvent.DataArrived(AttemptId(now.id)))
        seenBytes = bytes
        if (now.id != null && now.isMoving) {
            val position = engine.clock.value.positionMs
            tell(AttemptEvent.Progress(AttemptId(now.id), position))
            record(PlaybackEvent.Progress(position))
        }
        divide()
        offerSkip()
        offerNext()
        val deadline = attempts.deadline ?: return
        if (times.elapsedMillis() >= deadline) tell(AttemptEvent.TimePassed)
    }

    private fun record(event: PlaybackEvent) {
        if (!isClosed) scope.launch { recorder.onEvent(event) }
    }

    private companion object {
        const val TICK_MILLIS = 500L
        const val END_MARGIN_MILLIS = 1_000L
        const val LIVE_MARGIN_MILLIS = 3_000L

        /** A later question would interrupt the story. */
        const val LONGEST_WAIT_MILLIS = 3_000L
    }
}

private fun StreamLink.canOpenExternal(): Boolean = url.isHttpUrl() && headers.isEmpty()

private fun String.isHttpUrl(): Boolean = startsWith("http://", ignoreCase = true) || startsWith("https://", ignoreCase = true)
