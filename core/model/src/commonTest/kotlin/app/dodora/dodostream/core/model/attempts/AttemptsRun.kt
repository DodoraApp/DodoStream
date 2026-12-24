package app.dodora.dodostream.core.model.attempts

import app.dodora.dodostream.core.model.AddonId

/** What the simulated engine does with one link. Times count from opening it. */
sealed interface Behaviour {
    data class Fails(
        val failure: StreamFailure,
        val afterMs: Long = 100,
    ) : Behaviour

    data object Silent : Behaviour

    /** Data every second, the picture after [pictureAfterMs]. */
    data class Slow(
        val pictureAfterMs: Long,
    ) : Behaviour

    /** The usual engine cannot decode it; the other one does [otherwise]. */
    data class NeedsOtherEngine(
        val otherwise: Behaviour,
    ) : Behaviour

    /** Plays for [forMs]; then [thenFails], or with null the data stops while the connection stays open. */
    data class Plays(
        val forMs: Long = 5_000,
        val thenFails: StreamFailure? = null,
        val thenStalls: Boolean = false,
        val isLive: Boolean = false,
    ) : Behaviour
}

/**
 * Drives [StreamAttempts] with an engine and add-ons that follow a script. Time is virtual: it jumps to the next event,
 * so hours cost nothing. Fails if two engines are open at once or if the attempts never end.
 */
class AttemptsRun(
    private val attempts: StreamAttempts,
    /** Per address, one entry for each time it is opened; the last one stays. */
    private val behaviours: Map<String, List<Behaviour>>,
    /** What an add-on answers, and after how long. An add-on that is missing never answers. */
    private val answers: Map<AddonId, Answer> = emptyMap(),
    private val freshAnswers: Map<AddonId, Answer> = answers,
) {
    data class Answer(
        val streams: List<StreamOption>?,
        val afterMs: Long = 100,
    )

    data class Opened(
        val atMs: Long,
        val url: String,
        val positionMs: Long?,
        val engine: EngineChoice,
    )

    private class Planned(
        val atMs: Long,
        val order: Int,
        val event: () -> AttemptEvent?,
    )

    val opened = mutableListOf<Opened>()
    val phases = mutableListOf<AttemptPhase>()
    val requests = mutableListOf<AttemptCommand>()

    /** The numbers on the loading screen, once per opened link. */
    val shownNumbers = mutableListOf<Pair<Int, Int?>>()
    val urls get() = opened.map { it.url }
    var nowMs = 0L
        private set
    private var isOnline = true
    private var openAttempt: AttemptId? = null
    private val planned = mutableListOf<Planned>()
    private var plannedCount = 0

    /** Something the user or the device does at [atMs]. */
    fun at(
        atMs: Long,
        event: AttemptEvent,
    ) = plan(atMs) {
        if (event is AttemptEvent.OnlineChanged) isOnline = event.isOnline
        event
    }

    /** Something that names the attempt that is open at that time. */
    fun atOpen(
        atMs: Long,
        event: (AttemptId) -> AttemptEvent,
    ) = plan(atMs) { openAttempt?.let(event) }

    /** Runs until nothing happens any more. */
    fun run(): AttemptsRun {
        carryOut(attempts.begin(nowMs))
        var steps = 0
        while (true) {
            check(++steps < 100_000) { "the attempts never end: $urls" }
            val next = planned.minWithOrNull(compareBy(Planned::atMs, Planned::order))
            val deadline = attempts.deadline
            if (deadline != null && (next == null || deadline < next.atMs)) {
                check(deadline >= nowMs) { "the deadline is over: ${attempts.phase}" }
                nowMs = deadline
                send(AttemptEvent.TimePassed)
                check(attempts.deadline != deadline) { "time passes without effect: ${attempts.phase}" }
            } else if (next != null) {
                planned -= next
                nowMs = next.atMs
                next.event()?.let(::send)
            } else {
                return this
            }
        }
    }

    private fun plan(
        atMs: Long,
        event: () -> AttemptEvent?,
    ) {
        planned += Planned(atMs, plannedCount++, event)
    }

    private fun send(event: AttemptEvent) = carryOut(attempts.on(event, nowMs))

    private fun carryOut(commands: List<AttemptCommand>) {
        for (command in commands) {
            when (command) {
                is AttemptCommand.Open -> {
                    open(command)
                }

                is AttemptCommand.Close -> {
                    check(openAttempt == command.attempt) { "closes an engine that is not open" }
                    openAttempt = null
                }

                is AttemptCommand.RequestAgain -> {
                    requests += command
                    answer(command.addon, freshAnswers, isFresh = true)
                }

                is AttemptCommand.LoadStreams -> {
                    requests += command
                    command.addons.forEach { answer(it, answers, isFresh = false) }
                }
            }
        }
        if (phases.lastOrNull() != attempts.phase) phases += attempts.phase
    }

    private fun answer(
        addon: AddonId,
        from: Map<AddonId, Answer>,
        isFresh: Boolean,
    ) {
        val answer = from[addon] ?: return
        plan(nowMs + answer.afterMs) { AttemptEvent.AddonAnswered(addon, answer.streams.takeIf { isOnline }, isFresh) }
    }

    private fun open(command: AttemptCommand.Open) {
        check(openAttempt == null) { "two engines at once" }
        openAttempt = command.attempt
        val url = command.link.url
        val count = opened.count { it.url == url && it.engine == command.engine }
        opened += Opened(nowMs, url, command.positionMs, command.engine)
        shownNumbers += attempts.streamNumber to attempts.streamTotal
        val script = behaviours.getValue(url)
        play(command, script[count.coerceAtMost(script.lastIndex)])
    }

    /** A closed engine is not silenced here: the attempts must ignore it themselves. */
    private fun play(
        command: AttemptCommand.Open,
        behaviour: Behaviour,
    ) {
        val id = command.attempt

        fun after(
            millis: Long,
            event: AttemptEvent,
        ) = plan(nowMs + millis) { event.takeIf { isOnline || event is AttemptEvent.Progress } }

        when (behaviour) {
            is Behaviour.Fails -> {
                after(behaviour.afterMs, AttemptEvent.Failed(id, behaviour.failure))
            }

            Behaviour.Silent -> {}

            is Behaviour.Slow -> {
                for (millis in 1_000..behaviour.pictureAfterMs step 1_000) after(millis, AttemptEvent.DataArrived(id))
                after(behaviour.pictureAfterMs, AttemptEvent.FirstPicture(id))
            }

            is Behaviour.NeedsOtherEngine -> {
                if (command.engine == EngineChoice.Usual) {
                    after(100, AttemptEvent.Failed(id, StreamFailure.Decoder))
                } else {
                    play(command, behaviour.otherwise)
                }
            }

            is Behaviour.Plays -> {
                val from = command.positionMs ?: 0
                after(500, AttemptEvent.FirstPicture(id, behaviour.isLive))
                for (millis in 1_000..behaviour.forMs step 1_000) after(500 + millis, AttemptEvent.Progress(id, from + millis))
                val end = 500 + behaviour.forMs
                behaviour.thenFails?.let { after(end, AttemptEvent.Failed(id, it)) }
                if (behaviour.thenStalls) after(end, AttemptEvent.Stalled(id))
            }
        }
    }
}
