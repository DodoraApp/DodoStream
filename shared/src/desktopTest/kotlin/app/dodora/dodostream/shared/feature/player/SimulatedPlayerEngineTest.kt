package app.dodora.dodostream.shared.feature.player

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class SimulatedPlayerEngineTest {
    @Test
    fun `playback starts at the wanted place, pauses, and ends at its length`() =
        runTest {
            val engine =
                SimulatedPlayerEngine(CoroutineScope(backgroundScope.coroutineContext)) { SimulatedStream.Plays(durationMs = 10_000) }
            engine.open(PlaybackRequest(id = 1, url = "https://files.test/film", title = "Film", positionMs = 5_000))
            assertTrue(engine.state.value.isBuffering)
            advanceTimeBy(1_200)
            assertTrue(engine.state.value.isMoving)
            assertEquals(6_000, engine.clock.value.positionMs)

            engine.pause()
            advanceTimeBy(5_000)
            assertEquals(6_000, engine.clock.value.positionMs)

            engine.play()
            advanceTimeBy(5_000)
            assertEquals(10_000, engine.clock.value.positionMs)
            assertTrue(engine.state.value.hasEnded)

            engine.close()
            assertFalse(engine.state.value.hasPicture)
        }
}
