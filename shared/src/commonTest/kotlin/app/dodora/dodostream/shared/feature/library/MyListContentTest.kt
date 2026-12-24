package app.dodora.dodostream.shared.feature.library

import app.dodora.dodostream.core.model.TitleId
import app.dodora.dodostream.core.model.library.JournalTitle
import app.dodora.dodostream.core.model.library.ListEntry
import app.dodora.dodostream.core.model.library.TitleKind
import app.dodora.dodostream.core.model.rules.ListFilter
import app.dodora.dodostream.core.model.rules.ListOrder
import app.dodora.dodostream.core.model.rules.ListProgress
import app.dodora.dodostream.core.model.rules.ListedTitle
import kotlin.test.Test
import kotlin.test.assertEquals

class MyListContentTest {
    private fun title(
        id: Long,
        kind: TitleKind = TitleKind.Movie,
        isFinished: Boolean = false,
    ) = ListedTitle(
        ListEntry(JournalTitle(TitleId(id), kind, kind.key, "tt$id", name = "Title $id"), addedAt = id, isStarted = isFinished),
        isCaughtUp = isFinished,
        isFinished = isFinished,
    )

    private fun order(
        shown: List<Long>,
        vararg titles: Long,
    ) = keepOrder(shown.map(::TitleId), titles.map { title(it) }, ListOrder.Automatic).map { it.value }

    @Test
    fun `the order is chosen once and later additions follow at the end`() {
        assertEquals(listOf(3L, 2L, 1L), order(emptyList(), 1, 2, 3))
        assertEquals(listOf(2L, 1L, 4L, 3L), order(listOf(2L, 1L), 1, 2, 3, 4))
    }

    @Test
    fun `a removed title keeps its place for undo`() {
        assertEquals(listOf(3L, 2L, 1L), order(listOf(3L, 2L, 1L), 1, 3))
    }

    @Test
    fun `only filters that separate something are offered`() {
        val movies = listOf(title(1), title(2))
        val state = myListState(movies, ListFilter(), ListOrder.Automatic)
        assertEquals(emptyList(), state.kinds)
        assertEquals(emptyList(), state.progresses)
        val mixed = myListState(movies + title(3, TitleKind.Series, isFinished = true), ListFilter(), ListOrder.Automatic)
        assertEquals(listOf(TitleKind.Movie, TitleKind.Series), mixed.kinds)
        assertEquals(listOf(ListProgress.Unwatched), mixed.progresses)
    }

    @Test
    fun `a chosen filter stays there to be taken back`() {
        val filter = ListFilter(TitleKind.Series, ListProgress.Started)
        val state = myListState(listOf(title(1)), filter, ListOrder.Automatic)
        assertEquals(listOf(TitleKind.Series), state.kinds)
        assertEquals(listOf(ListProgress.Started), state.progresses)
        assertEquals(false, state.isEmpty)
        assertEquals(emptyList(), state.cards)
    }

    @Test
    fun `clearing up is offered from three watched titles on and not while filtering`() {
        fun offered(
            count: Int,
            filter: ListFilter = ListFilter(),
        ) = myListState((1L..count).map { title(it, isFinished = true) }, filter, ListOrder.Automatic).watchedTitles
        assertEquals(0, offered(2))
        assertEquals(3, offered(3))
        assertEquals(0, offered(3, ListFilter(name = "title")))
    }
}
