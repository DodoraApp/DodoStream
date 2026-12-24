package app.dodora.dodostream.core.model.profile

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

class PinTest {
    @Test
    fun `two slips are free and then the pause doubles up to its longest`() {
        assertEquals(
            listOf(Duration.ZERO, Duration.ZERO, Duration.ZERO, 30.seconds, 1.minutes, 2.minutes, 4.minutes, 8.minutes, 15.minutes),
            (0..8).map(Pin::pauseAfter),
        )
        assertEquals(15.minutes, Pin.pauseAfter(Int.MAX_VALUE))
    }
}
