package app.dodora.dodostream.core.data.remote

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.net.URI
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** With real sockets, on this computer only. */
class RemoteServerTest {
    private val address = MutableStateFlow<String?>(HERE)
    private var isAllowed = true
    private val content =
        object : RemoteContent {
            override suspend fun file(name: String) = "page".encodeToByteArray().takeIf { name == "index.html" }

            override suspend fun screen() = """{"title":"Add-ons"}"""

            override suspend fun act(
                action: List<String>,
                value: String,
            ) = if (action.first() == "use") """{"notice":"${action.drop(1)} $value"}""" else null
        }
    private val server =
        RemoteServer(address, { isAllowed }, { 0 }, Dispatchers.IO, content)

    private fun CoroutineScope.run(): Job = launch { server.run() }

    private suspend fun url() = server.state.filterIsInstance<RemoteState.Ready>().first().url

    private suspend fun Job.end() = cancelAndJoin()

    /** The system may take connections for a moment longer, but nobody gets an answer any more. */
    private suspend fun assertGone(url: String) =
        withTimeout(10.seconds) {
            while (true) {
                try {
                    assertEquals("", ask(url, URI(url).authority))
                } catch (_: IOException) {
                    break
                }
                delay(10.milliseconds)
            }
        }

    @Test
    fun `it serves the page as long as it runs`() =
        runBlocking {
            val run = run()
            val url = url()
            val answer = ask(url, URI(url).authority)
            assertContains(answer, "200 OK")
            assertContains(answer, "text/html")
            assertContains(ask(url, line = "GET /other.js"), "404 ")
            run.end()
            assertGone(url)
        }

    @Test
    fun `it has the same address after a break`() =
        runBlocking {
            val first = run()
            val url = url()
            first.end()
            val second = run()
            assertEquals(url, url())
            second.end()
        }

    @Test
    fun `it takes another port when somebody has the last one`() =
        runBlocking {
            val first = run()
            val url = url()
            first.end()
            ServerSocket(URI(url).port, 1, InetAddress.getByName(HERE)).use {
                val second = run()
                assertNotEquals(url, url())
                second.end()
            }
        }

    @Test
    fun `it comes and goes with the network`() =
        runBlocking {
            address.value = null
            val run = run()
            val _ = server.state.first { it == RemoteState.NoNetwork }
            address.value = HERE
            val url = url()
            address.value = null
            val _ = server.state.first { it == RemoteState.NoNetwork }
            assertGone(url)
            run.end()
        }

    @Test
    fun `an address that is not here counts as no network`() =
        runBlocking {
            // Reserved for documentation, so no computer has it.
            address.value = "192.0.2.1"
            val run = run()
            val _ = server.state.first { it == RemoteState.NoNetwork }
            run.end()
        }

    @Test
    fun `nothing starts without the permission`() =
        runBlocking {
            isAllowed = false
            val run = run()
            assertEquals(RemoteState.Forbidden, server.state.first { it != null })
            run.end()
        }

    @Test
    fun `a name that leads here is refused`() =
        runBlocking {
            val run = run()
            val url = url()
            assertContains(ask(url, "evil.test:${URI(url).port}"), "403 Forbidden")
            run.end()
        }

    @Test
    fun `only the phone with the key gets answers`() =
        runBlocking {
            val run = run()
            val invitation = launch { server.invite() }
            val url = url()
            val code = server.phone.filterIsInstance<RemotePhone.Invited>().first().code
            assertContains(ask(url, line = "GET /api/screen"), "401 Unauthorized")
            val welcome = ask(url, line = "POST /api/pair", headers = "Origin: $url\r\n", body = code)
            assertContains(welcome, "HttpOnly")
            assertContains(welcome, "SameSite=Strict")
            val key = welcome.substringAfter("dodo=").substringBefore(';')
            assertContains(ask(url, line = "GET /api/screen", headers = "Cookie: dodo=$key\r\n"), """{"title":"Add-ons"}""")
            assertContains(ask(url, line = "GET /api/screen", headers = "Cookie: dodo=other\r\n"), "401 Unauthorized")
            val ours = "Origin: $url\r\nCookie: dodo=$key\r\n"
            assertContains(ask(url, line = "POST /api/act/use/3/1", headers = ours, body = "text"), """{"notice":"[3, 1] text"}""")
            assertContains(ask(url, line = "POST /api/act/other", headers = ours), "404 ")
            assertContains(ask(url, line = "POST /api/act/use", headers = ours, body = "a".repeat(70_000)), "413 ")
            assertContains(ask(url, line = "POST /api/act/use/3/1", headers = "Origin: $url\r\n"), "401 Unauthorized")
            invitation.end()
            run.end()
        }

    @Test
    fun `another page cannot change anything`() =
        runBlocking {
            val run = run()
            val url = url()
            assertContains(ask(url, line = "POST /api/leave", headers = "Origin: http://evil.test\r\n"), "403 Forbidden")
            assertContains(ask(url, line = "POST /api/pair", body = "123456"), "403 Forbidden")
            run.end()
        }
}
