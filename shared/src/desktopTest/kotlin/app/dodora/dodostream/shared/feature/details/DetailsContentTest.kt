package app.dodora.dodostream.shared.feature.details

import app.dodora.dodostream.core.model.MetaDetail
import app.dodora.dodostream.core.model.MetaPerson
import app.dodora.dodostream.core.model.PersonRole
import kotlin.test.Test
import kotlin.test.assertEquals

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
}
