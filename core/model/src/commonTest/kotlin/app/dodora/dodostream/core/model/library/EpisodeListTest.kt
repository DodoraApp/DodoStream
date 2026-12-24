package app.dodora.dodostream.core.model.library

import app.dodora.dodostream.core.model.DodoJson
import app.dodora.dodostream.core.model.EpisodeKey
import app.dodora.dodostream.core.model.MetaDetail
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class EpisodeListTest {
    private fun video(
        season: Int?,
        number: Int?,
        name: String? = null,
        releasedAt: Long? = null,
        id: String = "x:$season:$number",
    ) = ListedVideo(id, season, number, name, releasedAt)

    private fun keys(videos: List<ListedVideo>) = episodeList("x", videos).map { it.key.value }

    @Test
    fun `episodes come in order with the specials last`() =
        assertEquals(
            listOf("s1e1", "s1e2", "s2e1", "s0e1"),
            keys(listOf(video(2, 1), video(0, 1), video(1, 2), video(1, 1))),
        )

    @Test
    fun `without numbers the order of the add-on counts`() =
        assertEquals(listOf("v:b", "s1e2", "v:a"), keys(listOf(video(null, null, id = "b"), video(1, 2), video(null, null, id = "a"))))

    @Test
    fun `a second video with the same numbers is kept and the same video is not`() =
        assertEquals(
            listOf("s1e1", "v:cut"),
            keys(listOf(video(1, 1), video(1, 1, id = "cut"), video(1, 1), video(1, 3, id = " "))),
        )

    @Test
    fun `more than a thousand episodes with placeholders at the end`() {
        val real = (1..1200).map { video(1, it, "Name of number $it", releasedAt = it.toLong()) }
        val placeholders = (1201..1421).map { video(1, it, "Episode $it", releasedAt = 5000) }
        val list = episodeList("x", real + placeholders)

        assertEquals(1421, list.size)
        assertEquals(1200, list.count { it.releasedAt != NOT_RELEASED_YET })
        assertTrue(list.drop(1200).all { it.releasedAt == NOT_RELEASED_YET })
    }

    @Test
    fun `real episodes are never taken for placeholders`() {
        fun released(videos: List<ListedVideo>) = episodeList("x", videos).none { it.releasedAt == NOT_RELEASED_YET }
        val first = video(1, 1, "Pilot", releasedAt = 1)
        // One short of the limit, a season with names, and a series without names that came out in one go.
        assertTrue(released(listOf(first) + (2..PLACEHOLDER_RUN).map { video(1, it, "Episode $it", 9) }))
        assertTrue(released(listOf(first) + (2..60).map { video(1, it, "The day of number $it", 9) }))
        assertTrue(released((1..60).map { video(1, it, "Episode $it", 9) }))
        assertFalse(released(listOf(first) + (2..PLACEHOLDER_RUN + 1).map { video(1, it, "Episode $it", 9) }))
    }

    @Test
    fun `a name that only repeats the number is no name`() {
        fun real(name: String?) = Episode(EpisodeKey.of(1, 4), "x", name = name).hasRealName
        listOf(null, " ", "Episode 4", "Folge 4", "S01E04", "S1 E4", "4", "第4話", "Episode #4").forEach { assertFalse(real(it), it) }
        listOf("Fog", "The Fourth", "Apollo 13 lands", "To You, in 2000 Years").forEach { assertTrue(real(it), it) }
    }

    @Test
    fun `an add-on that lists a show under its own ID names the places`() {
        val ref = EpisodeRef(IdSource.Tvdb, externalId = "77")
        val video = ListedVideo("tt9:3:13", season = 3, number = 13, refs = listOf(ref))

        assertEquals(
            listOf(ref, EpisodeRef(IdSource.Imdb, EpisodePlace("tt9", 3, 13))),
            episodeList("tt9", listOf(video)).single().refs,
        )
        // TMDB seasons under an IMDb ID: nobody said that the numbers are those of IMDb.
        assertEquals(listOf(ref), episodeList("tmdb:5", listOf(video)).single().refs)
    }

    @Test
    fun `the answers of Kitsu and Cinemeta are read with their references`() {
        val kitsu =
            answer(
                """{"id":"kitsu:41982","type":"series","name":"Attack on Titan Season 3 Part 2","kitsu_id":"41982","imdb_id":"tt2560140",
                "releaseInfo":"2019-2019","runtime":"24 min","videos":[{"id":"kitsu:41982:1","title":"The Town Where Everything Began",
                "released":"2019-04-28T15:00:00.000Z","season":1,"episode":1,"imdb_id":"tt2560140","imdbSeason":3,"imdbEpisode":13}]}""",
            )
        assertEquals(listOf(ExternalId(IdSource.Addon, "kitsu:41982"), ExternalId(IdSource.Kitsu, "41982")), kitsu.ownIds())
        assertEquals(listOf(EpisodeRef(IdSource.Imdb, EpisodePlace("tt2560140", 3, 13))), kitsu.episodes.single().refs)
        assertEquals(1_556_463_600_000, kitsu.episodes.single().releasedAt)
        assertEquals(TitleFields(name = "Attack on Titan Season 3 Part 2", year = 2019, runtimeMs = 1_440_000, ended = true), kitsu.fields)

        val cinemeta =
            answer(
                """{"id":"tt2560140","type":"series","name":"Attack on Titan","imdb_id":"tt2560140","moviedb_id":1429,"tvdb_id":0,
                "status":"Continuing","runtime":"1h 5min","videos":[{"id":"tt2560140:3:13","name":"","title":"A","season":3,"episode":13,"tvdb_id":7063991}]}""",
            )
        assertEquals(listOf(IdSource.Addon, IdSource.Imdb, IdSource.Tmdb), cinemeta.ownIds().map { it.source })
        assertEquals(
            listOf(
                EpisodeRef(IdSource.Tvdb, externalId = "7063991"),
                EpisodeRef(IdSource.Imdb, EpisodePlace("tt2560140", 3, 13)),
            ),
            cinemeta.episodes.single().refs,
        )
        assertEquals("A", cinemeta.episodes.single().name)
        assertEquals(false, cinemeta.fields.ended)
        assertEquals(3_900_000, cinemeta.fields.runtimeMs)
    }

    @Test
    fun `unreadable values count as missing`() {
        val fields = answer("""{"id":"x","name":"X","releaseInfo":"soon","runtime":"unknown","released":"next year"}""").fields
        assertEquals(TitleFields(name = "X"), fields)
        assertNull(answer("""{"id":"x","name":"X","releaseInfo":"2013"}""").fields.ended)
        assertEquals(false, answer("""{"id":"x","name":"X","releaseInfo":"2013–"}""").fields.ended)
    }

    private fun answer(json: String) = DodoJson.decodeFromString<MetaDetail>(json).toTitleAnswer(TitleKind.Series)
}
