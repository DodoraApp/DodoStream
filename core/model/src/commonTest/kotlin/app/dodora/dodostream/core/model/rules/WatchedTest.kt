package app.dodora.dodostream.core.model.rules

import app.dodora.dodostream.core.model.EpisodeKey
import app.dodora.dodostream.core.model.library.JournalEpisode
import app.dodora.dodostream.core.model.library.MarkScope
import app.dodora.dodostream.core.model.library.PlaybackKind
import kotlin.test.Test
import kotlin.test.assertEquals

class WatchedTest {
    @Test
    fun `the watched mark is at the credits or at 90 percent`() {
        val length = 2_400_000L
        val cases =
            mapOf(
                null to 2_160_000L,
                // A chapter named credits in the first part belongs to the opening.
                90_000L to 2_160_000L,
                1_920_000L to 2_160_000L,
                1_920_001L to 1_920_001L,
                2_300_000L to 2_300_000L,
                // Nobody could ever reach these.
                2_400_000L to 2_160_000L,
                9_000_000L to 2_160_000L,
            )
        assertEquals(cases, cases.mapValues { (credits, _) -> watchedMarkMs(length, credits) })
    }

    @Test
    fun `a short look inside is not worth resuming`() {
        val cases =
            mapOf(
                (29_999L to 2_400_000L) to false,
                (30_000L to 2_400_000L) to true,
                // A short video counts from 3 %, which comes first.
                (17_999L to 600_000L) to false,
                (18_000L to 600_000L) to true,
                (0L to 20L) to false,
            )
        assertEquals(cases, cases.mapValues { (case, _) -> isWorthResuming(case.first, case.second) })
    }

    @Test
    fun `marking covers released episodes without a viewing`() {
        val episodes =
            listOf(
                episode(1, 1),
                episode(1, 2),
                episode(1, 3, releasedAt = null),
                episode(2, 1),
                episode(2, 2, releasedAt = NOW + 1),
                JournalEpisode(EpisodeKey.ofVideo("extra"), releasedAt = 1),
                episode(0, 1),
            )
        val watched = setOf(EpisodeKey.of(1, 1))
        val cases =
            mapOf(
                MarkScope.WholeTitle to listOf("s1e2", "s1e3", "s2e1", "v:extra"),
                MarkScope.Season(1) to listOf("s1e2", "s1e3"),
                MarkScope.Season(0) to listOf("s0e1"),
                MarkScope.Season(null) to listOf("v:extra"),
                MarkScope.Episode(EpisodeKey.of(0, 1)) to listOf("s0e1"),
                MarkScope.Episode(EpisodeKey.of(1, 1)) to emptyList(),
                MarkScope.Episode(EpisodeKey.of(2, 2)) to emptyList(),
            )
        assertEquals(cases, cases.mapValues { (scope, _) -> episodesToMark(episodes, watched, scope, NOW).map { it.key.value } })
    }

    @Test
    fun `a live stream stays live even if its window has a length`() {
        assertEquals(PlaybackKind.Live, PlaybackKind.of(isLive = true, durationMs = 7_200_000))
        assertEquals(PlaybackKind.OnDemand(7_200_000), PlaybackKind.of(isLive = false, durationMs = 7_200_000))
        listOf(null, 0L, -1L).forEach { assertEquals(PlaybackKind.UnknownLength, PlaybackKind.of(isLive = false, durationMs = it)) }
    }

    private fun episode(
        season: Int,
        number: Int,
        releasedAt: Long? = 1,
    ) = JournalEpisode(EpisodeKey.of(season, number), season, number, releasedAt = releasedAt)

    private companion object {
        const val NOW = 1_000L
    }
}
