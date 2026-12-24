package app.dodora.dodostream.shared

import app.dodora.dodostream.core.model.TitleId
import app.dodora.dodostream.core.model.library.ContinueItem
import app.dodora.dodostream.core.model.library.JournalTitle
import app.dodora.dodostream.core.model.library.TitleKind
import app.dodora.dodostream.core.model.rules.ContinueRow
import app.dodora.dodostream.shared.feature.home.RemovedTitle
import app.dodora.dodostream.shared.feature.home.follow
import kotlin.test.Test
import kotlin.test.assertEquals

/** The list of titles that were taken out of Continue Watching, while somebody works in it. */
class RemovedTitlesTest {
    private fun item(id: Long) =
        ContinueItem(
            JournalTitle(TitleId(id), TitleKind.Movie, "movie", "tt$id", name = "Title $id"),
            episode = null,
            position = null,
            activeAt = id,
            isNewEpisode = false,
        )

    private fun row(
        shown: List<Long>,
        hidden: List<Long>,
    ) = ContinueRow(shown.map(::item), hidden.map(::item))

    private fun List<RemovedTitle>.ids() = map { it.card.item.title.id.value to it.isBack }

    @Test
    fun `it lists what is removed and nothing else`() =
        assertEquals(listOf(3L to false, 1L to false), follow(emptyList(), row(shown = listOf(2), hidden = listOf(3, 1))).ids())

    @Test
    fun `a title that is back keeps its place, also when it is removed again`() {
        val start = follow(emptyList(), row(shown = listOf(4), hidden = listOf(3, 2, 1)))
        val back = follow(start, row(shown = listOf(4, 2), hidden = listOf(3, 1)))
        assertEquals(listOf(3L to false, 2L to true, 1L to false), back.ids())
        assertEquals(start.ids(), follow(back, row(shown = listOf(4), hidden = listOf(2, 3, 1))).ids())
    }

    @Test
    fun `a title without anything to continue leaves, and a newly removed one comes last`() {
        val start = follow(emptyList(), row(shown = listOf(4), hidden = listOf(3, 1)))
        assertEquals(listOf(1L to false, 4L to false), follow(start, row(shown = emptyList(), hidden = listOf(4, 1))).ids())
    }
}
