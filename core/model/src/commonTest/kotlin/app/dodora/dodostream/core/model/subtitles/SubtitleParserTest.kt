package app.dodora.dodostream.core.model.subtitles

import kotlin.test.Test
import kotlin.test.assertEquals

class SubtitleParserTest {
    private fun cue(
        start: Long,
        end: Long,
        vararg lines: String,
    ) = SubtitleCue(start, end, lines.toList())

    private val two = listOf(cue(1_000, 2_500, "One", "more"), cue(3_000, 4_000, "Two"))

    @Test
    fun `files that say the same in good and bad form`() {
        mapOf(
            "good SRT" to "1\n00:00:01,000 --> 00:00:02,500\nOne\nmore\n\n2\n00:00:03,000 --> 00:00:04,000\nTwo\n",
            "Windows line ends and a mark at the start" to
                "\uFEFF1\r\n00:00:01,000 --> 00:00:02,500\r\nOne\r\nmore\r\n\r\n2\r\n00:00:03,000 --> 00:00:04,000\r\nTwo\r\n",
            "old line ends" to "1\r00:00:01,000 --> 00:00:02,500\rOne\rmore\r\r2\r00:00:03,000 --> 00:00:04,000\rTwo",
            "no numbers" to "00:00:01,000 --> 00:00:02,500\nOne\nmore\n\n00:00:03,000 --> 00:00:04,000\nTwo",
            "no empty line" to "1\n00:00:01,000 --> 00:00:02,500\nOne\nmore\n2\n00:00:03,000 --> 00:00:04,000\nTwo",
            "too many empty lines" to "1\n\n00:00:01,000 --> 00:00:02,500\n\nOne\n\nmore\n\n\n\n2\n00:00:03,000 --> 00:00:04,000\nTwo",
            "short times" to "1\n0:0:1.0 -> 0:0:2,5\nOne\nmore\n\n2\n 00 : 00 : 03 , 000-->00:04\nTwo",
            "wrong order" to "2\n00:00:03,000 --> 00:00:04,000\nTwo\n\n1\n00:00:01,000 --> 00:00:02,500\nOne\nmore",
            "junk around it" to
                "Hello\n\n1\n00:00:01,000 --> 00:00:02,500 X1:40 X2:600\nOne\nmore\n\n2\n00:00:03,000 --> 00:00:04,000\nTwo\n\n3\n00:00:0",
            "good WebVTT" to
                "WEBVTT - Title\nKind: captions\n\nSTYLE\n::cue { color: red }\n\nNOTE one\ntwo\n\n" +
                "intro\n00:01.000 --> 00:02.500 line:0 align:start\n" +
                "One\nmore\n\nNOTE between\n\n00:00:03.000 --> 00:00:04.000\nTwo\n\nNOTE end",
        ).forEach { (name, text) -> assertEquals(two, parseSubtitles(text), name) }
    }

    @Test
    fun `only plain text is left`() {
        mapOf(
            "<i>Slanted</i> and <font color=\"#ff0000\">red</font>" to listOf("Slanted and red"),
            "{\\an8}Above" to listOf("Above"),
            "<v Ada>Hello <c.yellow>you</c> <00:00:01.500>there" to listOf("Hello you there"),
            "<i>over\ntwo lines</i>" to listOf("over", "two lines"),
            "one<br/>two\\Nthree" to listOf("one", "two", "three"),
            "Q&amp;A &lt;b&gt; &#233;&#x1F600; &unknown;" to listOf("Q&A <b> é😀 &unknown;"),
            "I <3 you, 2 < 3 > 1 {really}" to listOf("I <3 you, 2 < 3 > 1 {really}"),
            "  spaces  " to listOf("spaces"),
        ).forEach { (text, lines) ->
            assertEquals(listOf(SubtitleCue(1_000, 2_000, lines)), parseSubtitles("1\n00:00:01,000 --> 00:00:02,000\n$text"), text)
        }
    }

    @Test
    fun `a number can be the text`() {
        val text = "1\n00:00:01,000 --> 00:00:02,000\n42\n\n2\n00:00:03,000 --> 00:00:04,000\n7"
        assertEquals(listOf(cue(1_000, 2_000, "42"), cue(3_000, 4_000, "7")), parseSubtitles(text))
    }

    @Test
    fun `what makes no sense is left out`() {
        val text =
            "1\n00:00:05,000 --> 00:00:04,000\nBackwards\n\n2\n00:00:06,000 --> 00:00:07,000\n<i></i>\n\n" +
                "3\n00:00:08,000 --> 00:00:09,000\nGood"
        assertEquals(listOf(cue(8_000, 9_000, "Good")), parseSubtitles(text))
        listOf(
            "",
            "WEBVTT",
            "<!doctype html><title>502</title>",
            "a --> b",
            "-->",
        ).forEach { assertEquals(emptyList(), parseSubtitles(it), it) }
    }
}
