package app.dodora.dodostream.core.model.tracks

import kotlin.test.Test
import kotlin.test.assertEquals

class SubtitleFormatTest {
    @Test
    fun `the end of the file name says the format`() {
        listOf(
            "https://texts.test/film.srt" to SubtitleFormat.Srt,
            "https://texts.test/film.en.VTT?token=a.ass" to SubtitleFormat.Vtt,
            "https://texts.test/film.ssa#part" to SubtitleFormat.Ass,
            "https://texts.test/film.zip" to null,
            "https://texts.test/download/12345" to null,
            "https://texts.srt" to null,
            "" to null,
        ).forEach { (url, format) -> assertEquals(format, SubtitleFormat.ofAddress(url), url) }
    }
}
