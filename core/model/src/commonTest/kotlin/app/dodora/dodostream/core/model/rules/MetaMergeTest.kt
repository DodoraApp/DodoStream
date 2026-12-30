package app.dodora.dodostream.core.model.rules

import app.dodora.dodostream.core.model.AppExtras
import app.dodora.dodostream.core.model.CollectionBlock
import app.dodora.dodostream.core.model.DodoJson
import app.dodora.dodostream.core.model.MetaDetail
import app.dodora.dodostream.core.model.MetaPerson
import app.dodora.dodostream.core.model.MetaRating
import app.dodora.dodostream.core.model.MetaSeason
import app.dodora.dodostream.core.model.MetaVideo
import app.dodora.dodostream.core.model.PersonRole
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
    fun `an animated poster is filled like the poster`() {
        val merged =
            mergeMeta(listOf(MetaDetail(poster = "one"), MetaDetail(animatedPoster = "moving"), MetaDetail(animatedPoster = "other")))
        assertEquals("moving", merged?.animatedPoster)
    }

    @Test
    fun `season posters of a second add-on fill what the first does not say`() {
        val first = MetaDetail(seasons = listOf(MetaSeason(1, "One")), appExtras = AppExtras(certification = "12"))
        val second =
            MetaDetail(
                seasons = listOf(MetaSeason(1, poster = "other")),
                appExtras = AppExtras(certification = "16", seasonPosters = mapOf(1 to "one")),
            )
        val merged = mergeMeta(listOf(first, second))
        assertEquals(AppExtras(certification = "12", seasonPosters = mapOf(1 to "one")), merged?.appExtras)
        assertEquals("one", merged?.seasonPoster(1))
    }

    @Test
    fun theShapeStaysWithItsPoster() {
        val withPoster = MetaDetail(poster = "one")
        val landscape = MetaDetail(poster = "two", posterShape = "landscape")
        assertNull(mergeMeta(listOf(withPoster, landscape))?.posterShape)
        assertEquals("landscape", mergeMeta(listOf(MetaDetail(posterShape = "square"), landscape))?.posterShape)
    }

    @Test
    fun `people and season names come from the first add-on that has them, countries too`() {
        val without = MetaDetail(people = emptyList())
        val first =
            MetaDetail(
                people = listOf(MetaPerson("Ada", PersonRole.Actor)),
                seasons = listOf(MetaSeason(1, "One")),
                countries = listOf("Japan"),
            )
        val second =
            MetaDetail(
                people = listOf(MetaPerson("Bo", PersonRole.Director)),
                seasons = listOf(MetaSeason(1, "Other")),
                countries = listOf("France"),
            )
        val merged = checkNotNull(mergeMeta(listOf(without, first, second)))
        assertEquals(first.people, merged.people)
        assertEquals(first.seasons, merged.seasons)
        assertEquals(first.countries, merged.countries)
    }

    @Test
    fun episodesComeFromOneAddon() {
        val short = MetaDetail(videos = listOf(MetaVideo(id = "a:1:1")))
        val long = MetaDetail(videos = listOf(MetaVideo(id = "a:1:1"), MetaVideo(id = "a:1:2")))
        assertEquals(short.videos, mergeMeta(listOf(MetaDetail(videos = emptyList()), short, long))?.videos)
    }

    @Test
    fun `the first collection block wins even when it is empty`() {
        val empty = MetaDetail(collection = CollectionBlock())
        val other = MetaDetail(collection = CollectionBlock(showAll = false))
        assertEquals(empty.collection, mergeMeta(listOf(empty, other))?.collection)
        assertEquals(other.collection, mergeMeta(listOf(MetaDetail(), other))?.collection)
    }

    @Test
    fun `each field of an extended add-on is filled by the first that has it, and IDs add up`() {
        val first =
            MetaDetail(ids = mapOf("imdb" to "tt1"), originalTitle = " ", ratings = emptyList(), studios = emptyList())
        val second =
            MetaDetail(
                ids = mapOf("imdb" to "tt2", "tmdb" to "2"),
                originalTitle = "Original",
                tagline = "Line",
                certification = "PG",
                certificationLocal = "12",
                ratings = listOf(MetaRating("mal", 8.0)),
                criticRating = 90.0,
                studios = listOf("Studio"),
                networks = listOf("Network"),
                endDate = "2023-01-01",
                airDays = listOf("Monday"),
                airTime = "21:00",
            )
        val merged = mergeMeta(listOf(first, second))
        assertEquals(second.copy(ids = mapOf("imdb" to "tt1", "tmdb" to "2")), merged)
        assertEquals(second, mergeMeta(listOf(second, MetaDetail(originalTitle = "Other", criticRating = 1.0))))
    }

    @Test
    fun `trailers come from the first add-on that has any, as a whole`() {
        fun meta(fields: String) = DodoJson.decodeFromString<MetaDetail>("""{"id":"a"$fields}""")
        val second = meta(""","trailers":[{"source":"sample-0001"},{"source":"sample-0002"}]""")
        val third = meta(""","trailers":[{"source":"sample-0003"}]""")
        assertEquals(second.trailers, mergeMeta(listOf(meta(""), second, third))?.trailers)
        assertEquals(third.trailers, mergeMeta(listOf(third, second))?.trailers)
    }
}
