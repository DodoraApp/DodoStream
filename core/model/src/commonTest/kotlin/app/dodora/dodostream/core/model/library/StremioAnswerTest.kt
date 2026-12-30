package app.dodora.dodostream.core.model.library

import app.dodora.dodostream.core.model.MetaDetail
import app.dodora.dodostream.core.model.MetaVideo
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class StremioAnswerTest {
    private fun MetaDetail.ownIds() = toTitleAnswer(TitleKind.Series).ownIds().filter { it.source != IdSource.Addon }

    @Test
    fun `the last part of a dotted type says the kind`() {
        mapOf(
            TitleKind.Series to listOf("series", "shop.series", "Shop.Series", "a.b.anime", "anime"),
            TitleKind.Movie to listOf("movie", "shop.movie", "shop.FILM", "shop.other", "series.movie", "shop."),
            TitleKind.Channel to listOf("tv", "channel", "shop.tv", "shop.Channel"),
        ).forEach { (kind, types) -> types.forEach { assertEquals(kind, titleKindOf(it), it) } }
    }

    @Test
    fun `the IDs of the list come before the single fields`() {
        val meta =
            MetaDetail(
                id = "shop:1",
                ids = mapOf("imdb" to "tt2", "trakt" to "5", "simkl" to "6", "addon" to "7", "other" to "8"),
                imdbId = "tt1",
                tmdbId = "3",
            )
        assertEquals(
            listOf(
                ExternalId(IdSource.Imdb, "tt2"),
                ExternalId(IdSource.Trakt, "5"),
                ExternalId(IdSource.Simkl, "6"),
                ExternalId(IdSource.Tmdb, "3"),
            ),
            meta.ownIds(),
        )
    }

    @Test
    fun `anime and show IDs of one list never merge`() {
        val ids = mapOf("imdb" to "tt2", "mal" to "7")
        assertEquals(listOf(ExternalId(IdSource.Mal, "7")), MetaDetail(id = "shop:1", ids = ids).ownIds())
        assertEquals(listOf(ExternalId(IdSource.Imdb, "tt9")), MetaDetail(id = "tt9", ids = ids).ownIds())
    }

    @Test
    fun `an ID that only anime have makes an anime, however it is named`() {
        assertTrue(MetaDetail(ids = mapOf("anilist" to "7")).isAnime)
        assertFalse(MetaDetail(ids = mapOf("imdb" to "tt1")).isAnime)
    }

    @Test
    fun `an episode brings its own IDs, but not one that others have too`() {
        fun video(
            number: Int,
            tvdb: String,
        ) = MetaVideo(id = "a:1:$number", season = 1, episode = number, ids = mapOf("tvdb" to tvdb, "imdb" to "tt9", "mal" to "3"))
        val answer = MetaDetail(id = "a", videos = listOf(video(1, "11"), video(2, "12"))).toTitleAnswer(TitleKind.Series)
        assertEquals(
            listOf(listOf(EpisodeRef(IdSource.Tvdb, externalId = "11")), listOf(EpisodeRef(IdSource.Tvdb, externalId = "12"))),
            answer.episodes.map { it.refs },
        )
    }
}
