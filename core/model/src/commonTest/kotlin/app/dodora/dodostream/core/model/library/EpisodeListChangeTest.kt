package app.dodora.dodostream.core.model.library

import app.dodora.dodostream.core.model.EpisodeKey
import kotlin.test.Test
import kotlin.test.assertEquals

class EpisodeListChangeTest {
    private fun episode(
        season: Int,
        number: Int,
        name: String? = null,
        day: Int? = null,
        tvdb: String? = null,
        imdb: String? = null,
    ) = Episode(
        key = EpisodeKey.of(season, number),
        videoId = "x:$season:$number",
        season = season,
        number = number,
        name = name,
        releasedAt = day?.toLong(),
        refs =
            listOfNotNull(
                tvdb?.let { EpisodeRef(IdSource.Tvdb, externalId = it) },
                imdb?.let { EpisodeRef(IdSource.Imdb, externalId = it) },
            ),
    )

    private fun key(value: String) = EpisodeKey.stored(value)

    private fun moves(vararg pairs: Pair<String, String>) =
        EpisodeListChange.Renumbered(pairs.associate { (from, to) -> key(from) to key(to) })

    private fun compare(
        stored: List<Episode>,
        listed: List<Episode>,
        vararg inUse: String,
    ) = compareEpisodeLists(stored, listed, inUse.map(::key).toSet())

    @Test
    fun `two seasons become one by the ID of the episode`() =
        assertEquals(
            moves("s2e1" to "s1e3", "s1e1" to "s1e1", "s1e2" to "s1e2"),
            compare(
                listOf(episode(1, 1, tvdb = "a"), episode(1, 2, tvdb = "b"), episode(2, 1, tvdb = "c")),
                listOf(episode(1, 1, tvdb = "a"), episode(1, 2, tvdb = "b"), episode(1, 3, tvdb = "c")),
                "s2e1",
            ),
        )

    @Test
    fun `two seasons become one by the release date`() =
        assertEquals(
            moves("s1e1" to "s1e1", "s2e1" to "s1e2"),
            compare(
                listOf(episode(1, 1, day = 1), episode(2, 1, day = 9)),
                listOf(episode(1, 1, day = 1), episode(1, 2, day = 9)),
                "s1e1",
                "s2e1",
            ),
        )

    @Test
    fun `a date that occurs twice decides nothing`() {
        val stored = listOf(episode(1, 1, day = 1), episode(2, 1, day = 9), episode(2, 2, day = 9))
        val listed = listOf(episode(1, 1, day = 1), episode(1, 2, day = 9), episode(1, 3, day = 9))
        // Nothing in use was recognised elsewhere, so the list counts as an ordinary, shorter one.
        assertEquals(EpisodeListChange.SameNumbers, compare(stored, listed, "s2e1"))
    }

    @Test
    fun `one episode in use without a match blocks the new list`() =
        assertEquals(
            EpisodeListChange.Unclear,
            compare(
                listOf(episode(2, 1, tvdb = "c"), episode(2, 2)),
                listOf(episode(1, 3, tvdb = "c"), episode(1, 4)),
                "s2e1",
                "s2e2",
            ),
        )

    @Test
    fun `an episode that is not in use never blocks`() =
        assertEquals(
            moves("s2e1" to "s1e3"),
            compare(
                listOf(episode(2, 1, tvdb = "c"), episode(2, 2)),
                listOf(episode(1, 3, tvdb = "c"), episode(1, 4)),
                "s2e1",
            ),
        )

    @Test
    fun `databases that contradict each other block the new list`() =
        assertEquals(
            EpisodeListChange.Unclear,
            compare(
                listOf(episode(1, 1, tvdb = "a", imdb = "tt1"), episode(1, 2, tvdb = "b")),
                listOf(episode(1, 1, tvdb = "a"), episode(1, 2, imdb = "tt1"), episode(1, 3, tvdb = "b")),
                "s1e1",
                "s1e2",
            ),
        )

    @Test
    fun `another episode under the same number is noticed`() =
        assertEquals(
            EpisodeListChange.Unclear,
            compare(listOf(episode(1, 1, tvdb = "a")), listOf(episode(1, 1, tvdb = "b")), "s1e1"),
        )

    @Test
    fun `two episodes that become one block the new list`() =
        assertEquals(
            EpisodeListChange.Unclear,
            compare(
                listOf(episode(1, 1, tvdb = "a"), episode(1, 2, day = 5)),
                listOf(episode(1, 7, tvdb = "a", day = 5)),
                "s1e1",
                "s1e2",
            ),
        )

    @Test
    fun `a postponed episode does not move the one before it`() {
        val stored = listOf(episode(1, 7, "Low Tide", day = 1), episode(1, 8, "Fog", day = 8))
        val listed = listOf(episode(1, 7, "Low Tide", day = 8), episode(1, 8, "Fog", day = 15))
        assertEquals(EpisodeListChange.SameNumbers, compare(stored, listed, "s1e8"))
    }

    @Test
    fun `a finale moves into the specials`() =
        assertEquals(
            moves("s4e29" to "s0e36", "s4e28" to "s4e28"),
            compare(
                listOf(episode(4, 28, day = 3), episode(4, 29, tvdb = "z")),
                listOf(episode(4, 28, day = 3), episode(0, 36, tvdb = "z")),
                "s4e29",
            ),
        )

    @Test
    fun `a video without numbers is found by its ID`() {
        val video = Episode(EpisodeKey.ofVideo("x:1:5"), "x:1:5")
        assertEquals(moves("v:x:1:5" to "s1e5"), compare(listOf(video), listOf(episode(1, 5)), "v:x:1:5"))
    }
}
