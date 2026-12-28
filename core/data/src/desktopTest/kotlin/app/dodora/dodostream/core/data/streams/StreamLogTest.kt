package app.dodora.dodostream.core.data.streams

import app.dodora.dodostream.core.data.cache.Cached
import app.dodora.dodostream.core.data.request.RequestError
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.Stream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class StreamLogTest {
    private fun asked(
        type: String,
        id: String,
    ) = askedLine(VideoRequest(ProfileId(1), type, id), asked = listOf(1, 3), skipped = emptyList(), off = listOf(2))

    @Test
    fun `the request is named by its type and the kind of its ID`() {
        val rest = "; add-ons asked: 1, 3; without streams for it: none; off for this profile: 2"
        assertEquals("asking for movie with imdb ID$rest", asked("movie", "tt0000001"))
        assertEquals("asking for series with imdb ID$rest", asked("series", "tt0000001:2:3"))
        assertEquals("asking for series with tmdb ID$rest", asked("series", "tmdb:12:2:3"))
        assertEquals("asking for another type with an add-on's own ID$rest", asked("secretsource", "secretsource:post:12"))
    }

    @Test
    fun `an answer is counted and never quoted`() {
        val streams =
            listOf(
                Stream(url = "https://files.test/Some.Film.mkv", name = "Some source"),
                Stream(externalUrl = "https://page.test/film"),
                Stream(infoHash = "abc"),
            )
        assertEquals("add-on 2: 3 streams, 1 playable, 1 for another app, 1 unsupported", answerLine(2, Cached.Found(streams)))
        assertEquals("add-on 2: no streams", answerLine(2, Cached.NothingFound))
        val refused = Cached.Failed(RequestError(RequestError.Reason.Refused, detail = "403"))
        assertEquals("add-on 2: failed (Refused: 403)", answerLine(2, refused))
        assertNull(answerLine(2, Cached.Loading))
    }
}
