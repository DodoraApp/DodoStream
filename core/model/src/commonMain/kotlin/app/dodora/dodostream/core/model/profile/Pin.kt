package app.dodora.dodostream.core.model.profile

import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** The rules of a PIN. It keeps the people of a household apart and is no encryption. */
object Pin {
    const val LENGTH = 4

    /** How long nobody can try again after this many wrong attempts in a row. It doubles each time. All start values. */
    fun pauseAfter(failures: Int): Duration {
        if (failures < FREE_ATTEMPTS) return Duration.ZERO
        val doublings = (failures - FREE_ATTEMPTS).coerceAtMost(MOST_DOUBLINGS)
        return (SHORTEST_PAUSE * (1 shl doublings)).coerceAtMost(LONGEST_PAUSE)
    }

    private const val FREE_ATTEMPTS = 3
    private const val MOST_DOUBLINGS = 10
    private val SHORTEST_PAUSE = 30.seconds
    private val LONGEST_PAUSE = 15.minutes
}

sealed interface PinCheck {
    data object Right : PinCheck

    /** The next attempt counts only after the [pause]. */
    data class Wrong(
        val pause: Duration,
    ) : PinCheck
}
