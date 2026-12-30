package app.dodora.dodostream.core.model.tracks

import app.dodora.dodostream.core.model.AddonId
import app.dodora.dodostream.core.model.DodoJson
import app.dodora.dodostream.core.model.Subtitle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TracksTest {
    private fun sent(vararg subtitles: Subtitle) = SubtitleOption.fromAddon(AddonId(3), "Texts", subtitles.toList())

    @Test
    fun `a label counts only if it says more than the language`() {
        fun audio(label: String) = AudioTrack.of("1", "eng", label, channels = 6)
        listOf("English", "eng", "English 5.1", "Surround 5.1", "").forEach { assertNull(audio(it).label, it) }
        assertEquals("Director's cut", audio("Director's cut").label)
        assertNull(SubtitleOption.inFile("1", "en", "English (SDH)").label)
        assertEquals("Fansub", SubtitleOption.inFile("1", "en", "Fansub").label)
    }

    @Test
    fun `the label stands in for fields that files leave empty`() {
        assertEquals("ja", AudioTrack.of("1", "und", "Japanese Stereo").language?.tag)
        // "The" is no language although `the` could be a code.
        assertNull(AudioTrack.of("1", null, "The original").language)
        listOf("Commentary with the director", "Audiokommentar", "Audio Description").forEach {
            assertTrue(AudioTrack.of("1", "eng", it).isExtra, it)
        }
        assertFalse(AudioTrack.of("1", "eng", "Original").isExtra)
        assertTrue(SubtitleOption.inFile("1", "eng", "Signs & Songs").isForced)
        assertTrue(SubtitleOption.inFile("1", "eng", "English CC").isForHardOfHearing)
    }

    @Test
    fun `subtitles of an add-on keep their order and odd names are read`() {
        val options =
            sent(
                Subtitle("a", "https://texts.test/a.srt", "eng"),
                Subtitle("b", "https://texts.test/b.srt", "English (SDH)"),
                Subtitle("c", "https://texts.test/c.srt", "French (forced)"),
                Subtitle("d", "https://texts.test/d.srt", "klingon"),
            )
        assertEquals(listOf("en", "en", "fr", null), options.map { it.language?.tag })
        assertEquals(listOf(false, true, false, false), options.map { it.isForHardOfHearing })
        assertEquals(listOf(false, false, true, false), options.map { it.isForced })
        assertEquals(listOf(null, null, null, "klingon"), options.map { it.label })
    }

    @Test
    fun `what an add-on says about its subtitles beats the guess from the language`() {
        fun read(fields: String) = sent(DodoJson.decodeFromString<Subtitle>("""{"url":"https://subs.test/a.srt",$fields}""")).single()
        val named = read(""""lang":"eng","label":"Fansub","forced":true,"hearingImpaired":true""")
        assertEquals("Fansub", named.label)
        assertTrue(named.isForced && named.isForHardOfHearing)
        val denied = read(""""lang":"eng forced sdh","forced":false,"hearingImpaired":false""")
        assertFalse(denied.isForced || denied.isForHardOfHearing)
        // Each field on its own.
        val half = read(""""lang":"eng forced sdh","forced":false""")
        assertFalse(half.isForced)
        assertTrue(half.isForHardOfHearing)
        // A label that only names the language says nothing more than today.
        assertEquals("eng Fansub", read(""""lang":"eng Fansub","label":"English"""").label)
        assertEquals("Forced", read(""""lang":"eng","label":"Forced"""").label)
        val wrong = read(""""lang":"eng forced","label":7,"forced":"false","hearingImpaired":1""")
        assertNull(wrong.label)
        assertTrue(wrong.isForced)
        assertEquals(read(""""lang":"eng"""").key, named.key)
    }

    @Test
    fun `keys are unique and stay when an address changes`() {
        val first = sent(Subtitle("a", "https://texts.test/a?token=1", "eng"), Subtitle("b", "https://texts.test/b", "eng"))
        val again = sent(Subtitle("b", "https://texts.test/b", "eng"), Subtitle("a", "https://texts.test/a?token=2", "eng"))
        assertEquals(first.map { it.key }.toSet(), again.map { it.key }.toSet())
        // Many add-ons send the same ID, or none, for everything.
        val careless =
            sent(
                Subtitle("1", "https://texts.test/a", "eng"),
                Subtitle("1", "https://texts.test/b", "eng"),
                Subtitle("", "https://texts.test/c", "eng"),
                Subtitle("", "https://texts.test/c", "eng"),
                Subtitle("2", "", "eng"),
            )
        assertEquals(3, careless.map { it.key }.toSet().size)
        assertEquals(3, careless.size)
    }

    @Test
    fun `no address in a text that may reach a log`() {
        val option = sent(Subtitle("https://texts.test/key/1", "https://texts.test/key/1", "eng")).single()
        assertFalse("texts.test" in option.toString())
    }
}
