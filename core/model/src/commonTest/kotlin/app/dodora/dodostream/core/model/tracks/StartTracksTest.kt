package app.dodora.dodostream.core.model.tracks

import app.dodora.dodostream.core.model.AddonId
import app.dodora.dodostream.core.model.Subtitle
import kotlin.test.Test
import kotlin.test.assertEquals

class StartTracksTest {
    private fun audio(
        text: String,
        isDefault: Boolean = false,
    ) = AudioTrack.of(key = text, language = text.substringBefore(' '), label = text.substringAfter(' ', ""), isDefault = isDefault)

    private class AudioCase(
        val name: String,
        val tracks: List<AudioTrack>,
        val remembered: String? = null,
        val languages: List<String> = emptyList(),
        val expected: String?,
    )

    @Test
    fun `the sound at the start`() {
        val file = listOf(audio("en"), audio("de"), audio("ja", isDefault = true))
        listOf(
            AudioCase("the title goes before the profile", file, "en", listOf("de"), "en"),
            AudioCase("first language of the profile", file, null, listOf("de", "en"), "de"),
            AudioCase("second language of the profile", file, null, listOf("fr", "en"), "en"),
            AudioCase("what was remembered is not there", file, "fr", listOf("de"), "de"),
            AudioCase("nothing fits, the file decides", file, "fr", listOf("it"), "ja"),
            AudioCase("no language at all", file, null, emptyList(), "ja"),
            AudioCase("without a default the first one", listOf(audio("en"), audio("de")), expected = "en"),
            AudioCase("no commentary", listOf(audio("de Audiokommentar"), audio("de")), null, listOf("de"), "de"),
            AudioCase("no commentary by default", listOf(audio("en Commentary", isDefault = true), audio("de")), expected = "de"),
            AudioCase("only a commentary", listOf(audio("en Commentary")), expected = "en Commentary"),
            AudioCase("the default among several", listOf(audio("en"), audio("en Remaster", true)), null, listOf("en"), "en Remaster"),
            AudioCase("the variant", listOf(audio("pt"), audio("pt-BR")), "pt-BR", emptyList(), "pt-BR"),
            AudioCase("another variant is better than none", listOf(audio("en"), audio("pt")), "pt-BR", emptyList(), "pt"),
            AudioCase("codes in every form", listOf(audio("eng"), audio("ger")), null, listOf("de"), "ger"),
            AudioCase("nothing there", emptyList(), "en", listOf("de"), null),
        ).forEach {
            assertEquals(it.expected, startAudio(it.tracks, it.remembered?.let(::TrackLanguage), it.languages)?.key, it.name)
        }
    }

    private fun file(vararg texts: String) =
        texts.map {
            SubtitleOption.inFile(it, it.substringBefore(' '), label = it.substringAfter(' ', ""), isStyled = it.endsWith("ASS"))
        }

    private fun addon(vararg languages: String) =
        SubtitleOption.fromAddon(AddonId(1), "Texts", languages.map { Subtitle(it, "https://texts.test/$it", it) })

    private fun language(
        tag: String,
        isForced: Boolean = false,
    ) = SubtitleChoice.Language(TrackLanguage(tag), isForced)

    private class TextCase(
        val name: String,
        val options: List<SubtitleOption>,
        val audio: String?,
        val remembered: SubtitleChoice? = null,
        val languages: List<String> = emptyList(),
        val isComplete: Boolean = true,
        /** The key of the option, `off` or `ask`. */
        val expected: String,
    )

    @Test
    fun `the subtitles at the start`() {
        val french = addon("fra").single().key
        val german = addon("ger").single().key
        val english = addon("eng").single().key
        listOf(
            TextCase("off in this title", file("de", "de forced"), "ja", SubtitleChoice.Off, listOf("de"), false, "off"),
            TextCase("chosen in this title", file("de", "en"), "de", language("en"), listOf("de"), expected = "file:en"),
            TextCase("chosen, and only an add-on has it", file("de"), "de", language("fr"), listOf("de"), false, "ask"),
            TextCase("chosen, and an add-on answered", file("de") + addon("fra"), "de", language("fr"), listOf("de"), false, french),
            TextCase("chosen, and nobody has it", file("de", "de forced"), "de", language("fr"), listOf("de"), true, "file:de forced"),
            TextCase(
                "only foreign parts chosen",
                file("de", "de forced"),
                "en",
                language("de", true),
                emptyList(),
                expected = "file:de forced",
            ),
            TextCase("foreign parts are worth no request", file("en"), "de", language("de", true), listOf("de"), false, "off"),
            TextCase("understood", file("de", "en"), "de", null, listOf("de"), false, "off"),
            TextCase("understood as second language", file("de", "en"), "en", null, listOf("de", "en"), false, "off"),
            TextCase(
                "foreign parts of a dubbed film",
                file("de", "de forced", "en forced"),
                "de",
                null,
                listOf("de"),
                expected = "file:de forced",
            ),
            TextCase("foreign parts without any profile language", file("en", "en forced"), "en", expected = "file:en forced"),
            TextCase("sound without a language", file("de"), null, null, listOf("de"), false, "off"),
            TextCase("not understood", file("en", "de"), "ja", null, listOf("de", "en"), expected = "file:de"),
            TextCase("the file goes before the add-ons", file("en"), "ja", null, listOf("de", "en"), false, "file:en"),
            TextCase("not understood, nothing in the file", file("fr"), "ja", null, listOf("de"), false, "ask"),
            TextCase("second language while the first may come", addon("eng"), "ja", null, listOf("de", "en"), false, "ask"),
            TextCase("first language while others are missing", addon("eng", "ger"), "ja", null, listOf("de", "en"), false, german),
            TextCase("second language in the end", addon("eng"), "ja", null, listOf("de", "en"), true, english),
            TextCase("nobody has anything", file("fr"), "ja", null, listOf("de"), true, "off"),
            TextCase("full ones for foreign sound", file("de forced", "de"), "ja", null, listOf("de"), expected = "file:de"),
            TextCase("no profile languages", file("de"), "ja", expected = "off"),
            TextCase("without descriptions of sounds", file("de SDH", "de"), "ja", null, listOf("de"), expected = "file:de"),
            TextCase("with them if there is nothing else", file("de SDH"), "ja", null, listOf("de"), expected = "file:de SDH"),
            TextCase("those with their own look", file("de", "de ASS"), "ja", null, listOf("de"), expected = "file:de ASS"),
            TextCase("also after a choice", file("de", "de ASS"), "ja", language("de"), expected = "file:de ASS"),
            TextCase("the language counts more", file("en ASS", "de"), "ja", null, listOf("de", "en"), expected = "file:de"),
            TextCase("never only the signs", file("de Signs ASS", "de"), "ja", null, listOf("de"), expected = "file:de"),
            TextCase("no sounds for the look", file("de SDH ASS", "de"), "ja", null, listOf("de"), expected = "file:de"),
            TextCase("understood, whatever the look", file("de ASS"), "de", null, listOf("de"), expected = "off"),
            TextCase("an unknown language is never chosen", file("und"), "ja", null, listOf("de"), expected = "off"),
            TextCase("the variant", file("pt", "pt-BR"), "ja", language("pt-BR"), expected = "file:pt-BR"),
        ).forEach {
            val start = startSubtitles(it.options, it.audio?.let(::audio), it.remembered, it.languages, it.isComplete)
            val actual =
                when (start) {
                    is StartSubtitles.Show -> start.option.key
                    StartSubtitles.Off -> "off"
                    StartSubtitles.AskAddons -> "ask"
                }
            assertEquals(it.expected, actual, it.name)
        }
    }

    @Test
    fun `what a choice leaves behind`() {
        assertEquals(SubtitleChoice.Off, SubtitleChoice.of(null))
        assertEquals(language("de", isForced = true), SubtitleChoice.of(file("de forced").single()))
        assertEquals(null, SubtitleChoice.of(file("und").single()))
    }
}
