package app.dodora.dodostream.core.data.remote

import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.absoluteValue
import kotlin.time.Duration.Companion.minutes
import kotlin.uuid.Uuid

/** The phone that sets up this device. There is at most one. */
sealed interface RemotePhone {
    data object None : RemotePhone

    /** The phone that brings [code] is let in. */
    data class Invited(
        val code: String,
    ) : RemotePhone

    /** Somebody was guessing. Nobody gets in until the next invitation. */
    data object Blocked : RemotePhone

    data object Connected : RemotePhone
}

/** What a phone gets for the code it brings. */
internal sealed interface PairingAnswer {
    /** The phone shows [key] with everything it asks from now on. */
    data class Welcome(
        val key: String,
    ) : PairingAnswer

    data object Wrong : PairingAnswer

    data object Blocked : PairingAnswer
}

/**
 * Decides which phone may set up this device. A code is on screen for a few minutes and works once. It is short enough to
 * type, because a few wrong ones end the invitation; the key a phone gets for it cannot be guessed.
 */
internal class RemotePairing(
    private val elapsedMillis: () -> Long,
    private val newCode: () -> String = ::randomCode,
) {
    private sealed interface State {
        data object Closed : State

        data class Open(
            val code: String,
            val wrongOnes: Int = 0,
        ) : State

        data object Blocked : State

        data class Paired(
            val key: String,
            val seenAt: Long,
        ) : State
    }

    /** Asked by many requests at once, so every step is one exchange of the whole state. */
    private val state = MutableStateFlow<State>(State.Closed)

    val phone: Flow<RemotePhone> =
        state
            .map {
                when (it) {
                    State.Closed -> RemotePhone.None
                    is State.Open -> RemotePhone.Invited(it.code)
                    State.Blocked -> RemotePhone.Blocked
                    is State.Paired -> RemotePhone.Connected
                }
            }.distinctUntilChanged()

    /** Lets a phone in as long as this runs, and again after that phone has gone. A connected one stays when it ends. */
    suspend fun invite(): Nothing {
        try {
            while (true) {
                state.first { it !is State.Paired }
                state.update { if (it is State.Paired) it else State.Open(newCode()) }
                renewUntilUsed()
                if (state.value == State.Blocked) awaitCancellation()
            }
        } finally {
            state.update { if (it is State.Paired) it else State.Closed }
        }
    }

    /** A new code does not bring new guesses. */
    private suspend fun renewUntilUsed() {
        while (withTimeoutOrNull(CODE_LIFE) { state.first { it !is State.Open } } == null) {
            state.update { if (it is State.Open) it.copy(code = newCode()) else it }
        }
    }

    fun pair(code: String): PairingAnswer {
        while (true) {
            val now = state.value
            val (next, answer) =
                when {
                    now == State.Blocked -> return PairingAnswer.Blocked
                    now !is State.Open -> return PairingAnswer.Wrong
                    now.code == code -> Uuid.random().toHexString().let { State.Paired(it, elapsedMillis()) to PairingAnswer.Welcome(it) }
                    now.wrongOnes + 1 >= MOST_WRONG_ONES -> State.Blocked to PairingAnswer.Blocked
                    else -> now.copy(wrongOnes = now.wrongOnes + 1) to PairingAnswer.Wrong
                }
            if (state.compareAndSet(now, next)) return answer
        }
    }

    /** True if [key] belongs to the connected phone, which then counts as being there. */
    fun knows(key: String?): Boolean {
        while (true) {
            val now = state.value as? State.Paired ?: return false
            val time = elapsedMillis()
            if (now.key != key || time - now.seenAt >= AWAY_LIMIT.inWholeMilliseconds) return false
            if (state.compareAndSet(now, now.copy(seenAt = time))) return true
        }
    }

    fun disconnect() = state.update { if (it is State.Paired) State.Closed else it }

    /** Lets a phone go that has not asked for anything in a while. */
    suspend fun watch(): Nothing =
        state.collectLatest { now ->
            if (now is State.Paired) {
                delay(now.seenAt + AWAY_LIMIT.inWholeMilliseconds - elapsedMillis())
                state.compareAndSet(now, State.Closed)
            }
        }

    companion object {
        val CODE_LIFE = 5.minutes

        /** Long enough to set something up in another tab, such as the page of an add-on. */
        val AWAY_LIMIT = 10.minutes
        const val MOST_WRONG_ONES = 5
    }
}

private const val CODE_LENGTH = 6
private const val CODES = 1_000_000

/** From the secure random numbers behind [Uuid]. */
private fun randomCode(): String =
    Uuid
        .random()
        .toLongs { _, random -> random.toInt().toLong().absoluteValue % CODES }
        .toString()
        .padStart(CODE_LENGTH, '0')
