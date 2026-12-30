package app.dodora.dodostream.core.model

import app.dodora.dodostream.core.model.rules.seasonPoster
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The fields of an extended add-on: what has the wrong type is left out on its own. */
class ExtendedMetaTest {
    private fun read(fields: String) = DodoJson.decodeFromString<MetaDetail>("""{"id":"a","name":"Kept",$fields}""")

    @Test
    fun `every field is read`() {
        val meta =
            read(
                """"ids":{"imdb":"tt1","tmdb":42},"originalTitle":"Original","tagline":"Line","certification":"PG",
                "certificationLocal":"12","ratings":[{"source":"imdb","value":8.1},{"source":"mal","value":"7","scale":"10"}],
                "criticRating":"91","studios":["Studio"],"networks":["Network"],"endDate":"2023-05-01",
                "airDays":["Monday"],"airTime":"21:00"""",
            )
        assertEquals(mapOf("imdb" to "tt1", "tmdb" to "42"), meta.ids)
        assertEquals("Original", meta.originalTitle)
        assertEquals("Line", meta.tagline)
        assertEquals("PG", meta.certification)
        assertEquals("12", meta.certificationLocal)
        assertEquals(listOf(MetaRating("imdb", 8.1), MetaRating("mal", 7.0, 10.0)), meta.ratings)
        assertEquals(91.0, meta.criticRating)
        assertEquals(listOf("Studio"), meta.studios)
        assertEquals(listOf("Network"), meta.networks)
        assertEquals("2023-05-01", meta.endDate)
        assertEquals(listOf("Monday"), meta.airDays)
        assertEquals("21:00", meta.airTime)
    }

    @Test
    fun `wrong values are left out one by one`() {
        val meta =
            read(
                """"ids":{"imdb":"tt1","tmdb":{},"tvdb":"0","mal":true,"kitsu":""},"originalTitle":{},"tagline":3,
                "certification":[],"ratings":[7,{"source":"imdb"},{"value":3},{"source":"tmdb","value":"high"},
                {"source":"mal","value":8,"scale":{}}],"criticRating":"n/a","studios":["One",2,null," "],"networks":"Net",
                "airDays":[{},"Friday"],"airTime":21""",
            )
        assertEquals("Kept", meta.name)
        assertEquals(mapOf("imdb" to "tt1"), meta.ids)
        assertNull(meta.originalTitle)
        assertNull(meta.tagline)
        assertNull(meta.certification)
        assertEquals(listOf(MetaRating("mal", 8.0)), meta.ratings)
        assertNull(meta.criticRating)
        assertEquals(listOf("One"), meta.studios)
        assertNull(meta.networks)
        assertEquals(listOf("Friday"), meta.airDays)
        assertNull(meta.airTime)
    }

    @Test
    fun `people, seasons, countries and the facts of episodes are read`() {
        val meta =
            read(
                """"people":[{"name":"Ada","role":"actor","character":"Host","photo":"p","id":7},{"name":"Bo","role":"guestStar"}],
                "seasons":[{"season":1,"name":"One","overview":"About"},{"season":"2"}],"countries":["Japan"],
                "videos":[{"id":"e","rating":"8.4","filler":true,"recap":false,"ids":{"tvdb":5}}]""",
            )
        assertEquals(
            listOf(MetaPerson("Ada", PersonRole.Actor, "Host", "p", "7"), MetaPerson("Bo", PersonRole.GuestStar)),
            meta.people,
        )
        assertEquals(listOf(MetaSeason(1, "One", "About"), MetaSeason(2)), meta.seasons)
        assertEquals(listOf("Japan"), meta.countries)
        val video = meta.videos.orEmpty().single()
        assertEquals(8.4, video.rating)
        assertEquals(true, video.filler)
        assertEquals(false, video.recap)
        assertEquals(mapOf("tvdb" to "5"), video.ids)
        val preview = DodoJson.decodeFromString<MetaPreview>("""{"id":"a","landscapePoster":"wide"}""")
        assertEquals("wide", preview.landscapePoster)
    }

    @Test
    fun `a person, season or episode with wrong values loses only those`() {
        val meta =
            read(
                """"people":[7,{"name":"No role"},{"role":"actor"},{"name":"X","role":"grip"},
                {"name":"Ada","role":"actor","character":{},"photo":3,"id":[]}],
                "seasons":[{"name":"No number"},{"season":1.5},{"season":2,"name":4,"overview":[]},null],"countries":"Japan",
                "videos":[{"id":"e","rating":"good","filler":"true","recap":1,"ids":[]}]""",
            )
        assertEquals(listOf(MetaPerson("Ada", PersonRole.Actor)), meta.people)
        assertEquals(listOf(MetaSeason(2)), meta.seasons)
        assertNull(meta.countries)
        assertEquals(listOf(MetaVideo(id = "e")), meta.videos)
        val preview = DodoJson.decodeFromString<MetaPreview>("""{"id":"a","landscapePoster":{}}""")
        assertNull(preview.landscapePoster)
    }

    @Test
    fun `the posters of seasons are read from an object, and a wrong entry is left out`() {
        val meta = read(""""app_extras":{"seasonPosters":{"0":"zero","1":"one","two":"b","3":4,"4":" ","5":{}}}""")
        assertEquals("Kept", meta.name)
        assertEquals(mapOf(0 to "zero", 1 to "one"), meta.appExtras?.seasonPosters)
    }

    @Test
    fun `a list of season posters is accepted and ignored`() {
        val meta = read(""""app_extras":{"seasonPosters":["a","b"],"certification":"12"}""")
        assertEquals("12", meta.appExtras?.certification)
        assertNull(meta.appExtras?.seasonPosters)
    }

    @Test
    fun `nothing in app_extras takes the title along`() {
        listOf("7", "\"text\"", "[]", "null", "{}", """{"seasonPosters":"a"}""").forEach {
            val meta = read(""""app_extras":$it""")
            assertEquals("Kept", meta.name)
            assertNull(meta.appExtras, it)
        }
        val mixed =
            read(
                """"app_extras":{"cast":[{"name":"Ada","character":{},"photo":"p"},7,{"character":"x"}],"directors":"Bo",
                "writers":{},"certification":[],"seasonPosters":{"1":"one"}}""",
            )
        assertEquals(AppExtras(cast = listOf(CastMember("Ada", photo = "p")), seasonPosters = mapOf(1 to "one")), mixed.appExtras)
    }

    @Test
    fun `the poster of a season comes from seasons first and then from app_extras`() {
        val meta =
            read(
                """"seasons":[{"season":1,"poster":"own"},{"season":2,"poster":7}],
                "app_extras":{"seasonPosters":{"1":"other","2":"second"}}""",
            )
        assertEquals("own", meta.seasonPoster(1))
        assertEquals("second", meta.seasonPoster(2))
        assertNull(meta.seasonPoster(3))
        assertNull(meta.seasonPoster(null))
    }

    @Test
    fun `wrong containers are absent`() {
        val meta = read(""""ids":[],"ratings":{},"studios":{},"airDays":null""")
        assertNull(meta.ids)
        assertNull(meta.ratings)
        assertNull(meta.studios)
        assertNull(meta.airDays)
    }

    @Test
    fun `the animated poster is read from a preview and the details, and a wrong value is left out`() {
        val preview = DodoJson.decodeFromString<MetaPreview>("""{"id":"a","animatedPoster":"moving"}""")
        assertEquals("moving", preview.animatedPoster)
        assertNull(DodoJson.decodeFromString<MetaPreview>("""{"id":"a","animatedPoster":["moving"]}""").animatedPoster)
        assertEquals("moving", DodoJson.decodeFromString<MetaDetail>("""{"animatedPoster":"moving"}""").toPreview().animatedPoster)
    }
}
