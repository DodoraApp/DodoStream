package app.dodora.dodostream.core.model.chapters

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TimedPartTest {
    private val episode = 1_420_000L

    private fun part(
        kind: ChapterKind,
        start: Int,
        end: Int,
        length: Int = 1_420,
    ) = TimedPart(kind, start * 1_000L, end * 1_000L, length * 1_000L)

    private fun kinds(vararg parts: TimedPart) = parts.toList().chaptersFor(episode, emptyList()).map { it.kind }

    @Test
    fun `opening and ending can be skipped, and the story lies between them`() {
        val chapters =
            listOf(part(ChapterKind.Credits, 1_290, 1_380), part(ChapterKind.Intro, 57, 147)).chaptersFor(episode, emptyList())
        assertEquals(
            listOf(ChapterKind.Story, ChapterKind.Intro, ChapterKind.Story, ChapterKind.Credits, ChapterKind.Story),
            chapters.map { it.kind },
        )
        assertEquals(147_000, chapters.skippableAt(60_000)?.endMs)
        assertEquals(1_380_000, chapters.skippableAt(1_300_000)?.endMs)
        assertNull(chapters.skippableAt(700_000))
        assertNull(chapters.lastCreditsAtMs, "something follows the ending")
    }

    @Test
    fun `an ending at the very end leads to the next episode`() {
        val chapters = listOf(part(ChapterKind.Credits, 1_324, 1_415)).chaptersFor(episode, emptyList())
        assertEquals(1_324_000, chapters.lastCreditsAtMs)
        assertNull(chapters.skippableAt(1_330_000))
    }

    @Test
    fun `the times of another cut do not count`() {
        assertEquals(emptyList(), kinds(part(ChapterKind.Intro, 100, 190, length = 1_435)))
        assertEquals(
            listOf(ChapterKind.Story, ChapterKind.Intro, ChapterKind.Story),
            kinds(part(ChapterKind.Intro, 100, 190, length = 1_422)),
        )
    }

    @Test
    fun `times that make no sense do not count`() {
        assertEquals(emptyList(), kinds(part(ChapterKind.Intro, 900, 990)), "too late")
        assertEquals(emptyList(), kinds(part(ChapterKind.Intro, 0, 400)), "too long")
        assertEquals(emptyList(), kinds(part(ChapterKind.Intro, 90, 10)))
        assertEquals(emptyList(), kinds(part(ChapterKind.Recap, 700, 760)))
        assertEquals(emptyList(), kinds(part(ChapterKind.Credits, 300, 390)))
    }

    @Test
    fun `what the file says itself counts more`() {
        val own = listOf(Chapter(10_000, 100_000, "Opening", ChapterKind.Intro))
        val parts = listOf(part(ChapterKind.Intro, 57, 147), part(ChapterKind.Credits, 1_290, 1_380))
        assertEquals(
            listOf(ChapterKind.Story, ChapterKind.Credits, ChapterKind.Story),
            parts.chaptersFor(episode, own).map { it.kind },
        )
    }
}
