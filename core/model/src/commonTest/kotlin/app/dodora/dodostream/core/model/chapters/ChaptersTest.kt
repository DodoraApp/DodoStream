package app.dodora.dodostream.core.model.chapters

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ChaptersTest {
    private val episode = 1_440_000L

    private fun marks(vararg marks: Pair<Int, String?>) = marks.map { (second, title) -> ChapterMark(second * 1_000L, title = title) }

    private fun kinds(vararg marks: Pair<Int, String?>) = chaptersOf(marks(*marks), episode).map { it.kind }

    @Test
    fun `a chapter without an end lasts until the next one or the end of the video`() {
        val chapters = chaptersOf(listOf(ChapterMark(600_000), ChapterMark(0, endMs = 590_000, title = " One ")), episode)
        assertEquals(listOf(0L to 590_000L, 600_000L to episode), chapters.map { it.startMs to it.endMs })
        assertEquals(listOf("One", null), chapters.map { it.title })
    }

    @Test
    fun `one chapter divides nothing, and marks behind the end do not count`() {
        assertEquals(emptyList(), chaptersOf(marks(0 to "Film"), episode))
        assertEquals(emptyList(), chaptersOf(marks(0 to "Film", 1_500 to "Bonus"), episode))
    }

    @Test
    fun `names say what a chapter is`() {
        assertEquals(
            listOf(ChapterKind.Recap, ChapterKind.Intro, ChapterKind.Story, ChapterKind.Credits, ChapterKind.Preview),
            kinds(0 to "Previously on", 60 to "Opening", 150 to "Part A", 1_300 to "Ending", 1_400 to "Preview"),
        )
        assertEquals(listOf(ChapterKind.Intro, ChapterKind.Story, ChapterKind.Credits), kinds(0 to "OP", 90 to null, 1_300 to "ED1"))
        assertEquals(ChapterKind.Intro, kinds(0 to "Opening Credits", 90 to "A").first())
    }

    @Test
    fun `a name in the wrong place or of the wrong length is a scene`() {
        val story = listOf(ChapterKind.Story, ChapterKind.Story)
        assertEquals(story, kinds(0 to "Intro", 600 to "Part A"), "ten minutes")
        assertEquals(story, kinds(0 to "Part A", 1_200 to "Intro"), "at the end")
        assertEquals(story, kinds(0 to "Credits", 100 to "Part A"), "at the start")
        assertEquals(story, kinds(0 to "The Opening of the Gate", 100 to "Happy Ending"))
        assertEquals(story, kinds(0 to "Introducing Ada", 100 to "Edited"))
    }

    @Test
    fun `an intro can be skipped while enough of it is left`() {
        val chapters = chaptersOf(marks(0 to "Part A", 100 to "Intro", 190 to "Part B", 1_300 to "Credits"), episode)
        assertNull(chapters.skippableAt(99_000))
        assertEquals("Intro", chapters.skippableAt(100_000)?.title)
        assertEquals("Intro", chapters.skippableAt(187_000)?.title)
        assertNull(chapters.skippableAt(188_000))
        assertNull(chapters.skippableAt(1_310_000), "the credits lead to the next episode instead")
        assertNull(chaptersOf(marks(0 to "Intro", 5 to "Part A"), episode).skippableAt(0), "too short")
    }

    @Test
    fun `an intro from elsewhere counts only if it can belong to this file`() {
        val times = IntroTimes(100_000, 190_000)
        assertNull(times.skippableAt(99_000, episode))
        assertEquals(Chapter(100_000, 190_000, null, ChapterKind.Intro), times.skippableAt(100_000, episode))
        assertNull(times.skippableAt(188_000, episode), "hardly anything is left of it")
        assertNull(times.skippableAt(100_000, durationMs = 180_000), "the file is over before")
        assertNull(IntroTimes(900_000, 990_000).skippableAt(900_000, episode), "too late for an intro")
        assertNull(IntroTimes(0, 400_000).skippableAt(0, episode), "too long")
        assertNull(IntroTimes(0, 5_000).skippableAt(0, episode), "too short")
        assertNull(IntroTimes(90_000, 10_000).skippableAt(50_000, episode))
    }

    @Test
    fun `a preview of the next episode is not skipped into the end`() {
        assertNull(chaptersOf(marks(0 to "Part A", 1_380 to "Preview"), episode).skippableAt(1_381_000))
    }

    @Test
    fun `a scene after the credits is not missed`() {
        val withScene = chaptersOf(marks(0 to "Part A", 1_300 to "Credits", 1_400 to "Epilogue"), episode)
        assertEquals(1_300_000, withScene.creditsAtMs)
        assertNull(withScene.lastCreditsAtMs)
        assertEquals(ChapterKind.Credits, withScene.skippableAt(1_300_000)?.kind)
        val withPreview = chaptersOf(marks(0 to "Part A", 1_300 to "Credits", 1_400 to "Preview"), episode)
        assertEquals(1_300_000, withPreview.lastCreditsAtMs)
    }

    @Test
    fun `the chapter at a place is the last one that has begun`() {
        val chapters = chaptersOf(marks(10 to "One", 100 to "Two"), episode)
        assertNull(chapters.at(5_000))
        assertEquals("One", chapters.at(99_999)?.title)
        assertEquals("Two", chapters.at(100_000)?.title)
    }
}
