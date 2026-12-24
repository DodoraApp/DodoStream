package app.dodora.dodostream.core.model.rules

import app.dodora.dodostream.core.model.TitleId
import app.dodora.dodostream.core.model.library.ContinueItem
import app.dodora.dodostream.core.model.library.JournalTitle
import app.dodora.dodostream.core.model.library.ListEntry
import app.dodora.dodostream.core.model.library.TitleKind
import kotlin.test.Test
import kotlin.test.assertEquals

class MyListTest {
    private fun title(
        id: Long,
        name: String,
        kind: TitleKind = TitleKind.Series,
        year: Int? = null,
        isStarted: Boolean = false,
        /** The time at which something new came out. */
        newAt: Long? = null,
        isCaughtUp: Boolean = false,
    ): ListedTitle {
        val title = JournalTitle(TitleId(id), kind, kind.key, "tt$id", name = name, year = year)
        val next = newAt?.let { ContinueItem(title, episode = null, position = null, activeAt = it, isNewEpisode = true) }
        return ListedTitle(ListEntry(title, addedAt = id, isStarted = isStarted), next, isCaughtUp)
    }

    // A higher number was added later.
    private val list =
        listOf(
            title(1, "Zenith", year = 2020, isStarted = true, newAt = 500),
            title(2, "Élan", TitleKind.Movie, year = 2024),
            title(3, "eclipse", TitleKind.Movie, isStarted = true, isCaughtUp = true),
            title(4, "Meridian", year = 2024, isStarted = true, newAt = 900),
            title(5, "Harbor", year = 2021),
        )

    private fun List<ListedTitle>.ids() = map { it.id.value.toInt() }

    @Test
    fun `new episodes come first and everything else by the time it was added`() {
        assertEquals(listOf(4, 1, 5, 3, 2), list.sortedBy(ListOrder.Automatic).ids())
        assertEquals(listOf(5, 4, 3, 2, 1), list.sortedBy(ListOrder.RecentlyAdded).ids())
    }

    @Test
    fun `names are compared without case and accents and unknown years come last`() {
        assertEquals(listOf(3, 2, 5, 4, 1), list.sortedBy(ListOrder.Title).ids())
        assertEquals(listOf(4, 2, 5, 1, 3), list.sortedBy(ListOrder.Year).ids())
    }

    @Test
    fun `filters work together`() {
        val cases =
            mapOf(
                ListFilter() to listOf(1, 2, 3, 4, 5),
                ListFilter(kind = TitleKind.Movie) to listOf(2, 3),
                ListFilter(progress = ListProgress.Unwatched) to listOf(2, 5),
                // What is watched to the end is no longer in progress.
                ListFilter(progress = ListProgress.Started) to listOf(1, 4),
                ListFilter(name = " ELAN ") to listOf(2),
                ListFilter(name = "e", kind = TitleKind.Series, progress = ListProgress.Started) to listOf(1, 4),
            )
        cases.forEach { (filter, expected) -> assertEquals(expected, list.filteredBy(filter).ids(), "$filter") }
    }
}
