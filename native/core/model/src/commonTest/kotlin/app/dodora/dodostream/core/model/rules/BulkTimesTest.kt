package app.dodora.dodostream.core.model.rules

import app.dodora.dodostream.core.model.EpisodeKey
import app.dodora.dodostream.core.model.library.TimeKind.Bulk
import app.dodora.dodostream.core.model.library.TimeKind.Exact
import app.dodora.dodostream.core.model.library.TimeKind.Unknown
import kotlin.test.Test
import kotlin.test.assertEquals

class BulkTimesTest {
    private fun kinds(vararg plays: Pair<Int, Long?>) = timeKinds(plays.map { (number, at) -> ReportedPlay(EpisodeKey.of(1, number), at) })

    @Test
    fun `three episodes at the same moment were filled in by the service`() {
        assertEquals(listOf(Bulk, Exact, Bulk, Bulk), kinds(1 to 500, 2 to 501, 3 to 500, 4 to 500))
        assertEquals(listOf(Exact, Exact), kinds(1 to 500, 2 to 500))
    }

    @Test
    fun `the same episode reported three times is not a bulk mark`() =
        assertEquals(
            listOf(Exact, Exact, Exact),
            kinds(
                1 to 500,
                1 to 500,
                1 to 500,
            ),
        )

    @Test
    fun `a missing time or a placeholder is unknown, however many there are`() =
        assertEquals(listOf(Unknown, Unknown, Unknown, Unknown), kinds(1 to null, 2 to 0, 3 to 0, 4 to 0))
}
