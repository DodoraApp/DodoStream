package app.dodora.dodostream.core.model.rules

import app.dodora.dodostream.core.model.EpisodeKey
import app.dodora.dodostream.core.model.library.JournalEpisode
import app.dodora.dodostream.core.model.library.TitleJournal
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class NextEpisodeTest {
    private val now = 1_000L

    private fun episode(
        season: Int,
        number: Int,
        releasedAt: Long? = null,
    ) = JournalEpisode(EpisodeKey.of(season, number), season, number, releasedAt = releasedAt)

    private val episodes =
        listOf(episode(1, 1), episode(1, 2), episode(2, 1), episode(2, 2, releasedAt = 2_000), episode(0, 1), episode(0, 2))

    private fun after(
        season: Int,
        number: Int,
        watched: Set<EpisodeKey> = emptySet(),
    ) = TitleJournal(episodes, watched).episodeAfter(EpisodeKey.of(season, number), now)?.key

    @Test
    fun `the following episode comes next, also across seasons`() {
        assertEquals(EpisodeKey.of(1, 2), after(1, 1))
        assertEquals(EpisodeKey.of(2, 1), after(1, 2))
    }

    @Test
    fun `seen episodes are skipped unless the current one is a repeat`() {
        assertEquals(EpisodeKey.of(2, 1), after(1, 1, setOf(EpisodeKey.of(1, 2))))
        assertEquals(EpisodeKey.of(1, 2), after(1, 1, setOf(EpisodeKey.of(1, 1), EpisodeKey.of(1, 2))))
    }

    @Test
    fun `nothing follows the last released episode, and specials follow only specials`() {
        assertNull(after(2, 1))
        assertEquals(EpisodeKey.of(0, 2), after(0, 1))
        assertNull(after(0, 2))
    }

    @Test
    fun `nothing follows an episode the list does not know`() = assertNull(after(7, 1))

    @Test
    fun `the offer comes 30 seconds before the end, for short videos later`() {
        assertEquals(2_670_000, nextEpisodeOfferMs(2_700_000))
        assertEquals(81_000, nextEpisodeOfferMs(90_000))
    }

    @Test
    fun `credits bring the offer forward, unless they are too early to be the end`() {
        assertEquals(2_500_000, nextEpisodeOfferMs(2_700_000, creditsAtMs = 2_500_000))
        assertEquals(2_430_000, nextEpisodeOfferMs(2_700_000, creditsAtMs = 2_000_000))
    }

    @Test
    fun `during the credits the next episode waits 15 seconds, without them it waits for the end`() {
        assertEquals(2_515_000, nextEpisodeStartMs(2_700_000, creditsAtMs = 2_500_000, offeredAtMs = 2_500_000))
        assertEquals(2_700_000, nextEpisodeStartMs(2_700_000, creditsAtMs = 2_500_000, offeredAtMs = 2_690_000))
        assertEquals(2_700_000, nextEpisodeStartMs(2_700_000, creditsAtMs = null, offeredAtMs = 2_670_000))
    }
}
