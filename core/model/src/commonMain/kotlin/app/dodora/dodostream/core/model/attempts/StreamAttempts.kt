package app.dodora.dodostream.core.model.attempts

import app.dodora.dodostream.core.model.AddonId

/**
 * Starts one video and keeps it playing: tries one stream after the other and decides what a failure means. It knows
 * neither a player nor a network. Whoever drives it carries out the commands and passes on what happened.
 *
 * Times come from a clock that never jumps and rests while the device sleeps, not from the time of day.
 */
class StreamAttempts(
    private val start: StreamStart,
    /** Every stream add-on in the user's order, also those that have not answered. */
    sections: List<StreamSection>,
    /** Where to start. Null for a channel. */
    positionMs: Long?,
    isOnline: Boolean = true,
    /** False if there is none, or the user fixed the engine. */
    private val hasOtherEngine: Boolean = true,
    /** Streams of this video that failed earlier in this session. Only a choice by hand tries them again. */
    private val failedEarlier: Set<StreamKey> = emptySet(),
    private val limits: AttemptLimits = AttemptLimits(),
    /** The last attempt of the video before, so that a late answer of the player is never taken for one of this video. */
    private var lastAttempt: AttemptId = AttemptId(0),
) {
    /** The stream that is being tried or played. */
    private class Current(
        var stream: StreamOption,
        val isRemembered: Boolean,
    ) {
        var engine = EngineChoice.Usual
        var openedLink: StreamLink? = null
        var hasPlayed = false

        // Each repair is tried once, until the stream has played steadily again.
        var isReconnected = false
        var isRefreshed = false
    }

    /** Waiting for a picture. */
    private class Silence(
        val since: Long,
    ) {
        var lastDataAt = since
    }

    init {
        require(start !is StreamStart.Chosen || start.stream.link != null) { "the player cannot open this stream" }
    }

    var phase: AttemptPhase = AttemptPhase.WaitingForStreams
        private set

    /** Where the picture was last. Null for live. */
    var positionMs: Long? = positionMs
        private set

    /** The marks in the list. */
    val failed: Map<StreamKey, StreamFailure> get() = failures.toMap()

    /** The 2 in "Stream 2 of 5". */
    var streamNumber = 0
        private set

    /** The 5 in "Stream 2 of 5". Null while the list is not known. */
    val streamTotal: Int?
        get() {
            val order = order(after = firstFailed ?: current?.stream?.key)
            val total = streamNumber + order.candidates().size
            return if (total >= limits.streams) limits.streams else total.takeIf { order.isComplete }
        }

    private var sections = sections
    private var isOnline = isOnline
    private var current: Current? = null
    private val failures = mutableMapOf<StreamKey, StreamFailure>()

    /** The first one since the last picture. */
    private var firstFailed: StreamKey? = null
    private var bingeGroup: String? = null
    private var isOpen = false
    private var isLive = false
    private var silence: Silence? = null
    private var playingSince: Long? = null
    private var refreshingSince: Long? = null

    /** Why the stream is requested again; null if its link was only too old. */
    private var refreshReason: StreamFailure? = null
    private var listRequestedAt: Long? = null
    private var mayWaitForEarlier = false
    private val commands = mutableListOf<AttemptCommand>()

    val isOver: Boolean get() = phase is AttemptPhase.ListOpen || phase == AttemptPhase.Cancelled

    /** When [AttemptEvent.TimePassed] is due, unless something else happens before. */
    val deadline: Long?
        get() =
            when (val phase = phase) {
                is AttemptPhase.Opening -> silence?.deadline(phase.isSlow)
                is AttemptPhase.Playing -> silence?.deadline(phase.isSlow)
                AttemptPhase.Refreshing -> refreshingSince?.plus(limits.silenceMs)
                AttemptPhase.WaitingForStreams -> listRequestedAt?.plus(limits.earlierAddonsMs)?.takeIf { mayWaitForEarlier }
                AttemptPhase.Offline, is AttemptPhase.ListOpen, AttemptPhase.Cancelled -> null
            }

    /** Call once, before any event. */
    fun begin(now: Long): List<AttemptCommand> =
        collect {
            when (start) {
                is StreamStart.Continue -> {
                    bingeGroup = start.stream.bingeGroup
                    current = Current(start.stream, isRemembered = true)
                }

                is StreamStart.Chosen -> {
                    bingeGroup = start.stream.bingeGroup
                    current = Current(start.stream, isRemembered = false)
                }

                is StreamStart.NextEpisode -> {
                    bingeGroup = start.bingeGroup
                }

                StreamStart.First -> {}
            }
            if (isOnline) resume(now) else phase = AttemptPhase.Offline
        }

    /** Events of closed attempts and events after the end change nothing. */
    fun on(
        event: AttemptEvent,
        now: Long,
    ): List<AttemptCommand> =
        collect {
            if (isOver) return@collect
            when (event) {
                is AttemptEvent.DataArrived -> ifCurrent(event.attempt) { silence?.lastDataAt = now }
                is AttemptEvent.FirstPicture -> ifCurrent(event.attempt) { showPicture(event.isLive) }
                is AttemptEvent.Progress -> ifPlaying(event.attempt) { advance(event.positionMs, now) }
                is AttemptEvent.Stalled -> ifPlaying(event.attempt) { stall(now) }
                is AttemptEvent.Paused -> ifPlaying(event.attempt) { rest() }
                is AttemptEvent.Seeked -> ifPlaying(event.attempt) { moveTo(event.positionMs) }
                is AttemptEvent.Failed -> ifCurrent(event.attempt) { fail(event.failure, now) }
                is AttemptEvent.AddonAnswered -> answer(event, now)
                is AttemptEvent.OnlineChanged -> changeOnline(event.isOnline)
                AttemptEvent.TimePassed -> passTime(now)
                AttemptEvent.TryAnother -> if (current != null && phase != AttemptPhase.Offline) giveUp(StreamFailure.Skipped, now)
                AttemptEvent.Rejoin -> if (isLive && phase is AttemptPhase.Playing) current?.let { open(it, now) }
                AttemptEvent.TryAgain -> if (phase == AttemptPhase.Offline && isOnline) resume(now)
                AttemptEvent.ChooseMyself -> openList()
                AttemptEvent.Cancel -> end(AttemptPhase.Cancelled)
            }
        }

    private inline fun collect(block: () -> Unit): List<AttemptCommand> {
        block()
        return commands.toList().also { commands.clear() }
    }

    private inline fun ifCurrent(
        attempt: AttemptId,
        block: () -> Unit,
    ) {
        if (isOpen && attempt == lastAttempt) block()
    }

    private inline fun ifPlaying(
        attempt: AttemptId,
        block: () -> Unit,
    ) {
        if (phase is AttemptPhase.Playing) ifCurrent(attempt, block)
    }

    // Playing

    private fun showPicture(isLive: Boolean) {
        val current = current ?: return
        // A request at the start does not use up the one in the middle.
        if (!current.hasPlayed) current.isRefreshed = false
        current.hasPlayed = true
        // From here on this stream is the one the user watches, so a later failure continues from it.
        bingeGroup = current.stream.bingeGroup
        firstFailed = null
        if (isLive) positionMs = null
        this.isLive = isLive
        rest()
    }

    private fun advance(
        newPositionMs: Long,
        now: Long,
    ) {
        moveTo(newPositionMs)
        val since = playingSince
        rest()
        playingSince = since ?: now
        if (now - (since ?: now) >= limits.steadyMs) {
            streamNumber = 1
            current?.isReconnected = false
            current?.isRefreshed = false
        }
    }

    private fun stall(now: Long) {
        if (!isOnline) {
            goOffline()
        } else if (silence == null) {
            playingSince = null
            silence = Silence(now)
        }
    }

    /** Playing or paused, but not waiting for data. */
    private fun rest() {
        playingSince = null
        silence = null
        current?.let { phase = AttemptPhase.Playing(it.stream.key) }
    }

    private fun moveTo(newPositionMs: Long) {
        if (!isLive) positionMs = newPositionMs
    }

    // Failures

    private fun fail(
        failure: StreamFailure,
        now: Long,
    ) {
        val current = current ?: return
        val canRefresh = (current.hasPlayed || current.isRemembered) && !current.isRefreshed && isInstalled(current.stream.key.addon)
        when {
            // Nothing is known about the stream then.
            !isOnline -> {
                goOffline()
            }

            failure == StreamFailure.Decoder -> {
                if (hasOtherEngine && current.engine == EngineChoice.Usual) {
                    current.engine = EngineChoice.Other
                    open(current, now)
                } else {
                    giveUp(failure, now)
                }
            }

            current.hasPlayed && isLive && !current.isReconnected -> {
                current.isReconnected = true
                open(current, now)
            }

            canRefresh -> {
                refresh(current, failure, now)
            }

            else -> {
                giveUp(failure, now)
            }
        }
    }

    private fun refresh(
        current: Current,
        reason: StreamFailure?,
        now: Long,
    ) {
        close()
        current.isRefreshed = true
        refreshReason = reason
        refreshingSince = now
        phase = AttemptPhase.Refreshing
        commands += AttemptCommand.RequestAgain(current.stream.key.addon)
    }

    private fun answer(
        event: AttemptEvent.AddonAnswered,
        now: Long,
    ) {
        if (event.streams == null && (!isOnline || phase == AttemptPhase.Offline)) {
            // A request that fails without a network says nothing about the add-on, so it is asked again when it is needed.
            listRequestedAt = null
            return
        }
        sections =
            sections.map { section ->
                if (section.addon == event.addon) section.copy(streams = event.streams ?: section.streams.orEmpty()) else section
            }
        val current = current
        if (phase == AttemptPhase.Refreshing && event.isFresh && current?.stream?.key?.addon == event.addon) {
            reopen(current, event.streams?.sameStreamAs(current.stream), now)
        } else if (phase == AttemptPhase.WaitingForStreams) {
            openNext(now)
        }
    }

    private fun reopen(
        current: Current,
        fresh: StreamOption?,
        now: Long,
    ) {
        // The same link that never showed a picture would only fail again. In the middle it is worth another try, because a
        // lost connection fails the same way.
        val isWorthTrying = fresh?.link != null && (fresh.link != current.openedLink || (current.hasPlayed && !current.isReconnected))
        if (fresh != null && isWorthTrying) {
            current.stream = fresh
            open(current, now)
        } else {
            giveUp(refreshReason, now)
        }
    }

    /** [reason] is null if the stream was never opened, which is not a failure to show. */
    private fun giveUp(
        reason: StreamFailure?,
        now: Long,
    ) {
        val key = current?.stream?.key
        close()
        if (key != null && reason != null) {
            failures[key] = reason
            firstFailed = firstFailed ?: key
        }
        current = null
        openNext(now)
    }

    // Opening

    private fun resume(now: Long) {
        val current = current
        when {
            current == null -> {
                openNext(now)
            }

            // Also after an interrupted request for it: the link may have failed only because the network was going away.
            current.stream.link != null -> {
                open(current, now)
            }

            isInstalled(current.stream.key.addon) -> {
                refresh(current, reason = null, now)
            }

            else -> {
                giveUp(reason = null, now)
            }
        }
    }

    private fun openNext(now: Long) {
        if (streamNumber >= limits.streams) return openList()
        phase = AttemptPhase.WaitingForStreams
        val requestedAt = listRequestedAt ?: now
        mayWaitForEarlier = now - requestedAt < limits.earlierAddonsMs
        if (listRequestedAt == null) {
            listRequestedAt = now
            val missing = sections.filter { it.streams == null }.map { it.addon }
            if (missing.isNotEmpty()) commands += AttemptCommand.LoadStreams(missing)
        }
        when (val next = order(firstFailed).next(mayWaitForEarlier)) {
            is NextStream.Found -> {
                open(Current(next.stream, isRemembered = false).also { current = it }, now)
            }

            NextStream.Wait -> {}

            NextStream.None -> {
                openList()
            }
        }
    }

    private fun open(
        stream: Current,
        now: Long,
    ) {
        val link = stream.stream.link ?: return giveUp(reason = null, now)
        close()
        if (stream.openedLink == null) streamNumber++
        stream.openedLink = link
        lastAttempt = AttemptId(lastAttempt.value + 1)
        isOpen = true
        silence = Silence(now)
        phase = AttemptPhase.Opening(stream.stream.key)
        commands += AttemptCommand.Open(lastAttempt, stream.stream.key, link, stream.engine, positionMs)
    }

    private fun close() {
        silence = null
        playingSince = null
        refreshingSince = null
        if (isOpen) commands += AttemptCommand.Close(lastAttempt)
        isOpen = false
    }

    // Time, network, end

    private fun passTime(now: Long) {
        if (now < (deadline ?: return)) return
        when (phase) {
            is AttemptPhase.Opening, is AttemptPhase.Playing -> {
                val silence = silence ?: return
                if (now - silence.lastDataAt >= limits.silenceMs) {
                    fail(StreamFailure.Silent, now)
                } else {
                    phase = phase.slow()
                }
            }

            AttemptPhase.Refreshing -> {
                giveUp(refreshReason, now)
            }

            AttemptPhase.WaitingForStreams -> {
                openNext(now)
            }

            else -> {}
        }
    }

    private fun changeOnline(isOnline: Boolean) {
        this.isOnline = isOnline
        // What is in the buffer still plays.
        val needsNetwork = phase !is AttemptPhase.Playing || silence != null
        if (!isOnline && needsNetwork) goOffline()
    }

    private fun goOffline() {
        close()
        // Requests that ran without a network may have failed; ask again afterwards.
        listRequestedAt = null
        if (phase == AttemptPhase.Refreshing) current?.isRefreshed = false
        phase = AttemptPhase.Offline
    }

    private fun openList() {
        val streams = sections.flatMap { it.streams.orEmpty() }
        end(AttemptPhase.ListOpen(streams.find { it.link != null && it.passesFilters && it.key !in tried }?.key))
    }

    private fun end(phase: AttemptPhase) {
        close()
        this.phase = phase
    }

    private val tried: Set<StreamKey> get() = failedEarlier + failures.keys + setOfNotNull(current?.stream?.key)

    private fun order(after: StreamKey?) = StreamOrder(sections, bingeGroup, after, tried)

    private fun isInstalled(addon: AddonId) = sections.any { it.addon == addon }

    /** Slow is reported once; after that only silence counts. */
    private fun Silence.deadline(isSlow: Boolean): Long = (if (isSlow) lastDataAt else since) + limits.silenceMs

    private fun AttemptPhase.slow() =
        when (this) {
            is AttemptPhase.Opening -> copy(isSlow = true)
            is AttemptPhase.Playing -> copy(isSlow = true)
            else -> this
        }
}
