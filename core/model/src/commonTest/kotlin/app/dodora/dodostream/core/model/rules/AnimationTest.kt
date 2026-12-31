package app.dodora.dodostream.core.model.rules

import kotlin.test.Test
import kotlin.test.assertEquals

class AnimationTest {
    private val capable =
        DeviceFacts(sdk = 34, isLowRamDevice = false, totalMemoryBytes = 3_900_000_000, animatorScale = 1f, isPowerSaving = false)

    @Test
    fun `posters move only on a device that can afford it`() {
        listOf(
            capable to true,
            capable.copy(sdk = 28) to true,
            capable.copy(sdk = 27) to false,
            capable.copy(isLowRamDevice = true) to false,
            // A device sold with 2 GB, and one sold with 1.5 GB.
            capable.copy(totalMemoryBytes = 1_850_000_000) to true,
            capable.copy(totalMemoryBytes = 1_750_000_000) to true,
            capable.copy(totalMemoryBytes = 1_600_000_000) to false,
            capable.copy(animatorScale = 0f) to false,
            capable.copy(animatorScale = 0.5f) to true,
            capable.copy(isPowerSaving = true) to false,
        ).forEach { (facts, expected) -> assertEquals(expected, canAnimatePosters(facts), facts.toString()) }
    }
}
