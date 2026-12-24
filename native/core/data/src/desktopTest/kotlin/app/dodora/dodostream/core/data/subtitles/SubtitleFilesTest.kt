package app.dodora.dodostream.core.data.subtitles

import app.dodora.dodostream.core.data.network.createDodoHttpClient
import app.dodora.dodostream.core.data.request.RequestError
import app.dodora.dodostream.core.data.request.RequestError.Reason
import app.dodora.dodostream.core.model.tracks.SubtitleAddress
import app.dodora.dodostream.core.model.tracks.TrackLanguage
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockEngineConfig
import io.ktor.client.engine.mock.MockRequestHandler
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.respondError
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import java.io.IOException
import java.nio.charset.Charset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse

@OptIn(ExperimentalCoroutinesApi::class)
class SubtitleFilesTest {
    private var requests = 0
    private val address = SubtitleAddress("https://texts.test/secret-key/1.srt")

    private fun test(
        handler: MockRequestHandler,
        block: suspend (SubtitleFiles) -> Unit,
    ) = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val engine =
            MockEngine(
                MockEngineConfig().apply {
                    this.dispatcher = dispatcher
                    addHandler { request ->
                        requests++
                        handler(request)
                    }
                },
            )
        block(SubtitleFiles(createDodoHttpClient(engine), dispatcher))
    }

    private fun srt(text: String) = "1\r\n00:00:01,000 --> 00:00:02,000\r\n$text\r\n"

    private suspend fun SubtitleFiles.reason(): Reason {
        val error = assertFailsWith<RequestError> { load(address) }
        assertFalse("secret" in error.message.orEmpty())
        return error.reason
    }

    @Test
    fun `loads a file and says what to show`() =
        test({ respond(srt("Hello")) }) { files ->
            assertEquals(listOf("Hello"), files.load(address).linesAt(1_500))
        }

    @Test
    fun `finds the character set`() {
        class Case(
            val text: String,
            val written: String,
            val named: String? = null,
            val language: String? = null,
            val mark: List<Int> = emptyList(),
        )
        listOf(
            Case("Grüße", "UTF-8"),
            Case("Grüße", "UTF-8", named = "ISO-8859-1"),
            Case("Grüße", "UTF-8", mark = listOf(0xEF, 0xBB, 0xBF)),
            Case("Grüße – “so”", "windows-1252"),
            Case("Grüße", "windows-1252", named = "utf-8", language = "de"),
            Case("Привет, как дела", "windows-1251", language = "ru"),
            Case("Привет", "KOI8-R", named = "KOI8-R", language = "ru"),
            Case("Zażółć gęślą jaźń", "windows-1250", language = "pl"),
            Case("مرحبا", "windows-1256", language = "ar"),
            Case("誰か聞こえますか", "Shift_JIS", language = "ja"),
            Case("繁體中文", "Big5", language = "zh-Hant"),
            Case("Grüße", "UTF-16LE", mark = listOf(0xFF, 0xFE)),
            Case("Grüße", "UTF-16BE", mark = listOf(0xFE, 0xFF)),
            Case("Grüße, all together", "UTF-16LE"),
            Case("Grüße, all together", "UTF-16BE", named = "utf-8"),
        ).forEach { case ->
            val bytes = case.mark.map { it.toByte() }.toByteArray() + srt(case.text).toByteArray(Charset.forName(case.written))
            val name = "${case.text} in ${case.written}, named ${case.named}"
            assertEquals(srt(case.text), decodeSubtitles(bytes, case.named, case.language?.let(::TrackLanguage)), name)
        }
    }

    @Test
    fun `one damaged place does not change the character set`() {
        val bytes = srt("Grüße aus Köln, schöne Frühlingstage für Bären, Vögel, Mäuse, Hühner").toByteArray() + 0xC3.toByte()
        assertEquals(true, "schöne Frühlingstage" in decodeSubtitles(bytes, null, null))
    }

    @Test
    fun `a server that names the character set`() =
        test({
            respond(
                srt("Привет").toByteArray(Charset.forName("KOI8-R")),
                headers = headersOf(HttpHeaders.ContentType, "text/plain; charset=KOI8-R"),
            )
        }) {
            assertEquals(listOf("Привет"), it.load(address).linesAt(1_500))
        }

    @Test
    fun `a file that is too large is not read to the end`() {
        val large = ByteArray(SubtitleFiles.LIMIT_BYTES.toInt() + 1) { 'a'.code.toByte() }
        test({ respond(large) }) { assertEquals(Reason.Unreadable, it.reason()) }
        test({
            respond(large, headers = headersOf(HttpHeaders.ContentLength, large.size.toString()))
        }) { assertEquals(Reason.Unreadable, it.reason()) }
    }

    @Test
    fun `a page instead of subtitles`() = test({ respond("<html>Sign in</html>") }) { assertEquals(Reason.Unreadable, it.reason()) }

    @Test
    fun `a file that is gone is asked for once`() =
        test({ respondError(HttpStatusCode.NotFound) }) {
            assertEquals(Reason.Refused, it.reason())
            assertEquals(1, requests)
        }

    @Test
    fun `a lost connection gets a second try`() =
        test({ if (requests == 1) throw IOException("https://texts.test/secret-key") else respond(srt("Again")) }) {
            assertEquals(listOf("Again"), it.load(address).linesAt(1_500))
        }

    @Test
    fun `a server that stays away`() =
        test({ throw IOException("https://texts.test/secret-key") }) {
            assertEquals(Reason.NoConnection, it.reason())
            assertEquals(2, requests)
        }

    @Test
    fun `a server that never answers`() = test({ awaitCancellation() }) { assertEquals(Reason.TooSlow, it.reason()) }

    @Test
    fun `an address that is none`() =
        test({ respond("") }) { files ->
            assertEquals(Reason.BadAddress, assertFailsWith<RequestError> { files.load(SubtitleAddress("file:///data/x.srt")) }.reason)
            assertEquals(0, requests)
        }
}
