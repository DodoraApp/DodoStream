package app.dodora.dodostream.shared.feature.details

import app.dodora.dodostream.core.model.DodoJson
import app.dodora.dodostream.core.model.MetaDetail
import app.dodora.dodostream.core.model.MetaPerson
import app.dodora.dodostream.core.model.PersonRole
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DetailsContentTest {
    @Test
    fun `people of an extended add-on replace the other sources, directors and creators first`() {
        val meta =
            MetaDetail(
                director = listOf("Old Director"),
                cast = listOf("Old Actor"),
                people =
                    listOf(
                        MetaPerson("Composer", PersonRole.Composer),
                        MetaPerson("Guest", PersonRole.GuestStar, "Visitor"),
                        MetaPerson("Actor", PersonRole.Actor, "Host", "photo", "7"),
                        MetaPerson("Producer", PersonRole.Producer),
                        MetaPerson("Creator", PersonRole.Creator),
                        MetaPerson("Writer", PersonRole.Writer),
                        MetaPerson("Director", PersonRole.Director),
                        MetaPerson("Director", PersonRole.Actor, "Cameo"),
                        MetaPerson("Second Actor", PersonRole.Actor),
                    ),
            )
        val people = meta.people()
        assertEquals(
            listOf("Creator", "Director", "Actor", "Second Actor", "Guest", "Writer", "Producer", "Composer"),
            people.map { it.name },
        )
        assertEquals(DetailsPerson("Actor", PersonRole.Actor, "Host", "photo", "7"), people[2])
        assertEquals(PersonRole.Director, people[1].role)
    }

    @Test
    fun `without them the sources are as before`() {
        val meta = MetaDetail(director = listOf("Ola"), cast = listOf("Ola", "Ada"))
        assertEquals(
            listOf(
                DetailsPerson("Ola", PersonRole.Director),
                DetailsPerson("Ola", PersonRole.Actor),
                DetailsPerson("Ada", PersonRole.Actor),
            ),
            meta.people(),
        )
    }

    @Test
    fun `trailers are read in both forms, and each video once`() {
        val meta =
            DodoJson.decodeFromString<MetaDetail>(
                """{"trailers":[
                    {"source":"sample-0001","type":"Trailer"},
                    {"source":"https://youtu.be/sample-0002?t=3","type":"teaser"},
                    {"source":"https://www.youtube.com/watch?v=sample-0003&t=3","name":"Second look","type":"Clip"},
                    {"ytId":"sample-0004","title":"By ID"},
                    {"url":"https://m.youtube.com/embed/sample-0005","name":"Embedded"},
                    {"externalUrl":"http://youtube.com/shorts/sample-0006"},
                    {"url":"https://videos.example/clip.mp4","title":"Own file"},
                    {"source":"https://youtu.be/sample-0001","name":"Again"},
                    {"source":"magnet:?xt=urn:btih:abc"},
                    {"url":"https://videos.example/clip.torrent"},
                    {"url":"ftp://videos.example/clip.mp4"},
                    {"url":"intent://videos.example/clip"},
                    {"source":"no such id!"},
                    {"infoHash":"abc"},
                    {"source":7},
                    "sample-0009"
                ],"trailerStreams":[
                    {"ytId":"sample-0001","title":"Again"},
                    {"ytId":"sample-0007","title":"Added"}
                ]}""",
            )
        val trailers = meta.trailers()
        assertEquals(
            listOf(
                "sample-0001" to null,
                "sample-0002" to "Teaser",
                "sample-0003" to "Second look",
                "sample-0004" to "By ID",
                "sample-0005" to "Embedded",
                "sample-0006" to null,
                null to "Own file",
                "sample-0007" to "Added",
            ),
            trailers.map { it.youTubeId to it.name },
        )
        assertEquals("https://www.youtube.com/watch?v=sample-0002", trailers[1].url)
        assertEquals("https://videos.example/clip.mp4", trailers[6].url)
        assertNull(trailers[6].imageUrl)
    }

    @Test
    fun `trailers of the wrong shape take nothing with them`() {
        val meta = DodoJson.decodeFromString<MetaDetail>("""{"name":"Salt","trailers":"sample-0001"}""")
        assertEquals("Salt" to emptyList<DetailsTrailer>(), meta.name to meta.trailers())
    }
}
