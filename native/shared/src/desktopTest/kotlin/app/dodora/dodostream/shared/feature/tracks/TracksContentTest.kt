package app.dodora.dodostream.shared.feature.tracks

import app.dodora.dodostream.shared.language.languageName
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TracksContentTest {
    private fun entries(
        state: TracksState,
        open: Set<String> = emptySet(),
        kind: TracksKind = TracksKind.Subtitles,
    ) = tracksEntries(kind, state, open) { languageName(it.tag) }

    private fun List<TracksEntry>.subtitles() = filterIsInstance<TracksEntry.Subtitles>()

    @Test
    fun `a closed language is one line that takes the best option`() {
        val lines = entries(TracksCast.full).subtitles()
        assertEquals(
            listOf("de", "en", "ar", "fr", "ja", "pt-BR", "es", null),
            lines.map { it.option.language?.tag },
        )
        assertEquals(listOf("file:de", "file:en"), lines.take(2).map { it.option.key })
        assertEquals(listOf(2, 2, 1), lines.take(3).map { it.sources.size })
    }

    @Test
    fun `the language that is on lies open, shortened, and its line keeps the key`() {
        val state = TracksCast.full.copy(subtitleKey = "file:de")
        val before = entries(TracksCast.full).subtitles().first()
        val open = entries(state)
        assertEquals(before.key, open.start())
        val german = open.subtitles().filter { it.option.language?.tag == "de" }
        assertEquals(listOf("file:de") + List(4) { TracksCast.fromAddon("de", it) }, german.map { it.option.key })
        assertEquals(listOf(null, 1, 2, 3, 4), german.map { it.number })
        assertEquals(TracksEntry.More("de", 3), open.filterIsInstance<TracksEntry.More>().single())
        assertEquals(8, entries(state, setOf("de")).subtitles().count { it.option.language?.tag == "de" })
    }

    @Test
    fun `the current option is never among the hidden ones`() {
        val current = TracksCast.fromAddon("de", 5)
        val lines = entries(TracksCast.full.copy(subtitleKey = current))
        assertEquals(current, lines.subtitles().single { it.isCurrent }.option.key)
        assertEquals("subtitles-$current", lines.start())
    }

    @Test
    fun `many sound tracks are shortened`() {
        val many = List(12) { TracksCast.sound[0].copy(key = "$it", language = null) } + TracksCast.sound[1]
        val lines = entries(TracksCast.full.copy(audio = many, audioKey = "9"), kind = TracksKind.Audio)
        // First the language of the profile, then the file, and always the current one.
        assertEquals(listOf("de", "0", "1", "2", "3", "9"), lines.filterIsInstance<TracksEntry.Audio>().map { it.track.key })
        assertEquals(TracksEntry.More("audio", 7), lines.filterIsInstance<TracksEntry.More>().single())
    }

    @Test
    fun `where the panel starts`() {
        assertEquals("audio-en", entries(TracksCast.full, kind = TracksKind.Audio).start())
        assertEquals("off", entries(TracksCast.full).start())
        assertEquals("off", entries(TracksState()).start())
        assertEquals(null, entries(TracksState(), kind = TracksKind.Audio).start())
    }

    @Test
    fun `every line has its own key`() {
        val same = TracksCast.full.copy(subtitles = TracksCast.inFile + TracksCast.dozens.options.take(3), subtitleKey = "file:de")
        val keys = entries(same, setOf("de")).map { it.key }
        assertEquals(keys.toSet().size, keys.size)
        assertTrue("loading" in keys && "failed-3" in keys && "timing" in keys)
    }
}
