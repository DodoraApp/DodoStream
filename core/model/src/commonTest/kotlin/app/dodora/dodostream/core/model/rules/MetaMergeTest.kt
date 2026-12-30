package app.dodora.dodostream.core.model.rules

import app.dodora.dodostream.core.model.MetaDetail
import app.dodora.dodostream.core.model.MetaVideo
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MetaMergeTest {
    @Test
    fun nobodyKnowsTheTitle() = assertNull(mergeMeta(emptyList()))

    @Test
    fun theFirstAddonThatSaysSomethingWins() {
        val merged =
            mergeMeta(
                listOf(
                    MetaDetail(id = "a", name = "First", description = " ", genres = emptyList()),
                    MetaDetail(id = "a", name = "Second", description = "Text", genres = listOf("Drama")),
                    MetaDetail(id = "a", name = "Third", description = "Other", logo = "logo"),
                ),
            )
        assertEquals(MetaDetail(id = "a", name = "First", description = "Text", genres = listOf("Drama"), logo = "logo"), merged)
    }

    @Test
    fun theShapeStaysWithItsPoster() {
        val withPoster = MetaDetail(poster = "one")
        val landscape = MetaDetail(poster = "two", posterShape = "landscape")
        assertNull(mergeMeta(listOf(withPoster, landscape))?.posterShape)
        assertEquals("landscape", mergeMeta(listOf(MetaDetail(posterShape = "square"), landscape))?.posterShape)
    }

    @Test
    fun episodesComeFromOneAddon() {
        val short = MetaDetail(videos = listOf(MetaVideo(id = "a:1:1")))
        val long = MetaDetail(videos = listOf(MetaVideo(id = "a:1:1"), MetaVideo(id = "a:1:2")))
        assertEquals(short.videos, mergeMeta(listOf(MetaDetail(videos = emptyList()), short, long))?.videos)
    }

    @Test
    fun `provider IDs keep the first value and fill missing providers`() {
        val first = MetaDetail(ids = mapOf("imdb" to "tt900001", "tmdb" to "64123"))
        val second = MetaDetail(ids = mapOf("imdb" to "tt900002", "tvdb" to "90001"))
        assertEquals(
            mapOf("imdb" to "tt900001", "tmdb" to "64123", "tvdb" to "90001"),
            mergeMeta(listOf(first, second))?.ids,
        )
    }

    @Test
    fun `matching episodes keep the first rating and fill missing values`() {
        val first =
            MetaDetail(
                videos =
                    listOf(
                        MetaVideo(id = "tt900001:1:1", ids = mapOf("imdb" to "tt900001"), rating = null),
                    ),
            )
        val second =
            MetaDetail(
                videos =
                    listOf(
                        MetaVideo(
                            id = "tt900001:1:1",
                            ids = mapOf("imdb" to "tt900002", "tmdb" to "64123"),
                            rating = 8.4,
                        ),
                        MetaVideo(id = "tt900001:1:2", rating = 7.2),
                    ),
            )
        assertEquals(
            listOf(MetaVideo(id = "tt900001:1:1", ids = mapOf("imdb" to "tt900001", "tmdb" to "64123"), rating = 8.4)),
            mergeMeta(listOf(first, second))?.videos,
        )
        val ratedFirst = first.copy(videos = first.videos.orEmpty().map { it.copy(rating = 7.9) })
        assertEquals(7.9, mergeMeta(listOf(ratedFirst, second))?.videos?.first()?.rating)
    }
}
