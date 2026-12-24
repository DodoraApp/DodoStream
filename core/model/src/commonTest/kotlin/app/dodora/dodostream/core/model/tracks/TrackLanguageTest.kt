package app.dodora.dodostream.core.model.tracks

import kotlin.test.Test
import kotlin.test.assertEquals

class TrackLanguageTest {
    @Test
    fun `reads what files and add-ons send`() {
        val cases =
            mapOf(
                "de" to "de",
                "deu" to "de",
                "ger" to "de",
                "GER" to "de",
                "de-AT" to "de",
                "de_CH" to "de",
                " eng " to "en",
                "en-US" to "en",
                "fra" to "fr",
                "fre" to "fr",
                "ell" to "el",
                "chi" to "zh",
                "zho" to "zh",
                "zh-Hans-CN" to "zh",
                "zh-TW" to "zh-Hant",
                "zht" to "zh-Hant",
                "yue" to "yue",
                "iw" to "he",
                "fil" to "tl",
                "nob" to "no",
                "scc" to "sr",
                "por" to "pt",
                "pt-PT" to "pt",
                "pt-BR" to "pt-BR",
                "pob" to "pt-BR",
                "pb" to "pt-BR",
                "es-ES" to "es",
                "es-419" to "es-419",
                "es-MX" to "es-419",
                "English" to "en",
                "English (SDH)" to "en",
                "French (forced)" to "fr",
                "Deutsch" to "de",
                "日本語" to "ja",
                "العربية" to "ar",
                "Português (Brasil)" to "pt-BR",
                "Brazilian" to "pt-BR",
                "Portuguese-BR" to "pt-BR",
                "Spanish (Latin America)" to "es-419",
                "Chinese (Traditional)" to "zh-Hant",
                "Chinese simplified" to "zh",
                "ENG 5.1" to "en",
                "und" to null,
                "mul" to null,
                "zxx" to null,
                "" to null,
                "  " to null,
                "Unknown" to null,
                "https://example.com" to null,
                null to null,
            )
        assertEquals(cases, cases.mapValues { (raw, _) -> TrackLanguage.of(raw)?.tag })
    }

    @Test
    fun `reading a stored language gives the same one`() {
        listOf("de", "pt-BR", "es-419", "zh-Hant", "yue", "no").forEach { assertEquals(it, TrackLanguage.of(it)?.tag) }
    }

    @Test
    fun `the variant does not belong to the code`() {
        assertEquals("pt", TrackLanguage("pt-BR").code)
        assertEquals("de", TrackLanguage("de").code)
    }
}
