package app.dodora.dodostream.shared

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.requestFocus
import androidx.lifecycle.Lifecycle
import app.dodora.dodostream.core.data.profile.ProfileStore
import app.dodora.dodostream.core.model.ProfileId
import org.koin.core.context.GlobalContext
import java.io.IOException
import java.net.CookieManager
import java.net.HttpURLConnection
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The page that lets a phone set up the device, asked by a real request on this computer. */
@OptIn(ExperimentalTestApi::class)
class RemoteTest : AppTest() {
    private fun ComposeUiTest.openRemote() {
        useRemote()
        press("nav-settings")
        waitForTag("settings-remote")
        onNodeWithTag("settings-remote").requestFocus()
        pressKey(Key.Enter)
        waitForTag("settings-remote-page")
    }

    private fun ComposeUiTest.address(): String {
        waitForTag("remote-address")
        return onNodeWithTag("remote-address").fetchSemanticsNode().config[SemanticsProperties.Text].single().text
    }

    private fun answers(address: String): Boolean =
        try {
            (URI("http://$address/").toURL().openConnection() as HttpURLConnection).responseCode == 200
        } catch (_: IOException) {
            false
        }

    private fun ComposeUiTest.waitUntilSilent(address: String) = waitUntil(timeoutMillis = PATIENCE_MILLIS) { !answers(address) }

    @Test
    fun `a phone reaches the device only while the page is open`() =
        runApp(Tv) {
            openRemote()
            val address = address()
            assertEquals(true, answers(address))
            pressBack()
            waitUntilFocused("settings-remote")
            waitUntilSilent(address)
        }

    private val phone = HttpClient.newBuilder().cookieHandler(CookieManager()).build()

    /** What the page on the phone asks, with the cookie it got. */
    private fun ask(
        address: String,
        path: String,
        body: String? = null,
    ): HttpResponse<String> {
        val request = HttpRequest.newBuilder(URI("http://$address$path"))
        if (body != null) request.header("Origin", "http://$address").POST(HttpRequest.BodyPublishers.ofString(body))
        return phone.send(request.build(), HttpResponse.BodyHandlers.ofString())
    }

    private fun ComposeUiTest.code(): String {
        waitForTag("remote-code-text")
        return onNodeWithTag("remote-code-text")
            .fetchSemanticsNode()
            .config[SemanticsProperties.Text]
            .single()
            .text
            .takeLast(6)
    }

    @Test
    fun `a phone connects, stays connected on other pages, and is sent away`() =
        runApp(Tv) {
            openRemote()
            val address = address()
            assertEquals(204, ask(address, "/api/pair", code()).statusCode())
            waitUntilFocused("remote-disconnect")
            assertTrue("Connected to Living room" in ask(address, "/api/screen").body())
            pressBack()
            waitForText("A phone is connected")
            assertTrue(window.staysOn)
            assertEquals(200, ask(address, "/api/screen").statusCode())
            press("settings-remote")
            waitForTag("remote-disconnect")
            press("remote-disconnect")
            waitForTag("remote-code")
            assertEquals(401, ask(address, "/api/screen").statusCode())
            assertFalse(window.staysOn)
            pressBack()
            waitUntilSilent(address)
        }

    @Test
    fun `the phone leaves, and nobody reaches the device any more`() =
        runApp(Tv) {
            openRemote()
            val address = address()
            val _ = ask(address, "/api/pair", code())
            waitForTag("remote-disconnect")
            pressBack()
            waitForText("A phone is connected")
            try {
                val _ = ask(address, "/api/leave", "")
            } catch (_: IOException) {
                // The server may be gone before it has answered.
            }
            waitUntilSilent(address)
        }

    @Test
    fun `five wrong codes end the invitation`() =
        runApp(Tv) {
            openRemote()
            val address = address()
            val answers = List(5) { ask(address, "/api/pair", "wrong").statusCode() }
            assertEquals(listOf(403, 403, 403, 403, 429), answers)
            waitForText("too many wrong codes", substring = true)
        }

    @Test
    fun `nobody reaches it while another app is in front, and the address stays`() =
        runApp(Tv) {
            openRemote()
            val address = address()
            moveTo(Lifecycle.State.CREATED)
            waitUntilSilent(address)
            moveTo(Lifecycle.State.RESUMED)
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { answers(address) }
            assertEquals(address, address())
        }

    @Test
    fun `the page says what is missing`() =
        runApp(Tv) {
            homeAddress.value = null
            openRemote()
            waitForText("Connect this device", substring = true)
            homeAddress.value = "127.0.0.1"
            waitForTag("remote-code")
            pressBack()
            window.allowsHomeNetwork = false
            press("settings-remote")
            waitForText("Allow DodoStream", substring = true)
        }

    @Test
    fun `a phone does not offer it`() =
        runApp(Phone) {
            press("tab-settings")
            waitForTag("settings-about")
            assertEquals(0, onAllNodes(hasTestTag("settings-remote")).fetchSemanticsNodes().size)
        }

    @Test
    fun `the page comes with its texts, its fonts and the colors of the app`() =
        runApp(Tv) {
            openRemote()
            val address = address()
            assertTrue("Enter the code" in ask(address, "/start.json").body())
            assertTrue("--primary:#" in ask(address, "/theme.css").body())
            val page = ask(address, "/").body()
            assertTrue("id=\"addons-help\"" in page)
            assertTrue("id=\"profiles\"" in page)
            assertTrue("id=\"tabs\"" in page)
            listOf("/page.js", "/page.css", "/outfit_semibold.ttf", "/poppins_regular.ttf").forEach {
                assertEquals(200, ask(address, it).statusCode())
            }
            assertEquals(404, ask(address, "/strings.xml").statusCode())
        }

    private val store get() = GlobalContext.get().get<ProfileStore>()

    @Test
    fun `the first start offers the phone, which gives the name and goes on with the profiles`() =
        runApp(Tv, people = emptyList()) {
            useRemote()
            waitUntilFocused("profile-form-name")
            val address = address()
            assertEquals(204, ask(address, "/api/pair", code()).statusCode())
            waitForTag("remote-connected")
            val name = ask(address, "/api/screen").body()
            assertTrue("Create your first profile" in name)
            assertTrue("\"groups\":[" in name)
            assertTrue("Color" in name)
            assertTrue("Symbol" in name)
            assertTrue("\"help\":" !in name)
            assertEquals(404, ask(address, "/api/act/name", " ").statusCode())
            assertEquals(200, ask(address, "/api/act/color/violet", "").statusCode())
            assertEquals(200, ask(address, "/api/act/symbol/rocket", "").statusCode())
            assertEquals(200, ask(address, "/api/act/name", " Mia ").statusCode())
            waitForTag("nav-home")
            assertEquals(
                "Mia",
                store.profiles.value
                    ?.active
                    ?.name,
            )
            assertEquals("rocket:violet", store.profiles.value?.active?.avatar?.key)
            val profiles = ask(address, "/api/screen").body()
            assertTrue("\"kind\":\"list\"" in profiles)
            assertTrue("Mia" in profiles)
            assertTrue("\"places\":[" in profiles)
            assertTrue("\"action\":\"tab/profiles\",\"isSelected\":true" in profiles)
            assertTrue(profiles.indexOf("\"action\":\"tab/profiles\"") < profiles.indexOf("\"action\":\"tab/addons\""))
            assertEquals(200, ask(address, "/api/act/tab/addons", "").statusCode())
            val addons = ask(address, "/api/screen").body()
            assertTrue("Add-on address" in addons)
            assertTrue("\"places\":" !in addons)
            assertTrue("\"checkIcon\":" in addons)
            assertTrue("What are add-ons?" in addons)
            assertTrue("You need one add-on for titles" in addons)
            assertTrue("Stremio add-ons" in addons)
            assertEquals(404, ask(address, "/api/act/name", "Jonas").statusCode())
        }

    @Test
    fun `a phone that comes after the name goes straight on with the profiles`() =
        runApp(Tv, people = emptyList()) {
            useRemote()
            waitUntilFocused("profile-form-name")
            field("profile-form-name").performTextInput("Mia")
            press("profile-form-confirm")
            waitForTag("setup-addon")
            val address = address()
            assertEquals(204, ask(address, "/api/pair", code()).statusCode())
            waitForTag("nav-home")
            val profiles = ask(address, "/api/screen").body()
            assertTrue("\"kind\":\"list\"" in profiles)
            assertTrue("Mia" in profiles)
        }

    @Test
    fun `the phone opens the profiles tab, creates one and edits name and avatar`() =
        runApp(Tv, people = listOf("Mia", "Jonas")) {
            store.choose(ProfileId(1))
            waitForTag("nav-home")
            openRemote()
            val address = address()
            assertEquals(204, ask(address, "/api/pair", code()).statusCode())
            waitForTag("remote-disconnect")
            val start = ask(address, "/api/screen").body()
            assertTrue("\"tabs\":[" in start)
            assertTrue("\"action\":\"tab/profiles\",\"isSelected\":true" in start)
            assertTrue(start.indexOf("\"action\":\"tab/profiles\"") < start.indexOf("\"action\":\"tab/addons\""))
            assertEquals(200, ask(address, "/api/act/tab/addons", "").statusCode())
            assertTrue("Add-on address" in ask(address, "/api/screen").body())
            assertEquals(200, ask(address, "/api/act/tab/profiles", "").statusCode())
            val profiles = ask(address, "/api/screen").body()
            assertTrue("\"kind\":\"list\"" in profiles)
            assertTrue("Mia" in profiles)
            assertTrue("Jonas" in profiles)
            assertTrue("\"places\":[" in profiles)
            assertTrue("\"field\":" !in profiles)

            assertEquals(200, ask(address, "/api/act/edit/1", "").statusCode())
            val edit = ask(address, "/api/screen").body()
            assertTrue("\"kind\":\"edit\"" in edit)
            assertTrue("\"value\":\"Mia\"" in edit)
            assertTrue("\"isPin\":true" !in edit)
            assertEquals(200, ask(address, "/api/act/color/violet", "").statusCode())
            assertEquals(200, ask(address, "/api/act/symbol/rocket", "").statusCode())
            assertEquals(200, ask(address, "/api/act/save", "Mia Maria").statusCode())
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { store.profiles.value?.all?.firstOrNull()?.name == "Mia Maria" }
            assertEquals("rocket:violet", store.profiles.value?.all?.firstOrNull()?.avatar?.key)

            assertEquals(200, ask(address, "/api/act/add", "").statusCode())
            assertTrue("\"kind\":\"edit\"" in ask(address, "/api/screen").body())
            assertEquals(200, ask(address, "/api/act/save", "Lena").statusCode())
            waitUntil(timeoutMillis = PATIENCE_MILLIS) {
                store.profiles.value?.all?.map { it.name } == listOf("Mia Maria", "Jonas", "Lena")
            }
            assertEquals("Mia Maria", store.profiles.value?.active?.name)
            assertEquals(200, ask(address, "/api/act/tab/addons", "").statusCode())
            assertTrue("Add-on address" in ask(address, "/api/screen").body())
        }

    @Test
    fun `a profile with a PIN asks for it on the phone before it is changed`() =
        runApp(Tv) {
            openRemote()
            val address = address()
            assertEquals(204, ask(address, "/api/pair", code()).statusCode())
            waitForTag("remote-disconnect")
            store.setPin(ProfileId(1), "5528")
            assertEquals(200, ask(address, "/api/act/tab/profiles", "").statusCode())
            assertEquals(200, ask(address, "/api/act/edit/1", "").statusCode())
            assertTrue("PIN of Mia" in ask(address, "/api/screen").body())
            val wrong = ask(address, "/api/act/pin", "1234")
            assertEquals(200, wrong.statusCode())
            assertTrue("Wrong PIN" in wrong.body())
            assertEquals(200, ask(address, "/api/act/pin", "5528").statusCode())
            val edit = ask(address, "/api/screen").body()
            assertTrue("\"value\":\"Mia\"" in edit)
            assertEquals(200, ask(address, "/api/act/save", "Mia B").statusCode())
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { store.profiles.value?.all?.firstOrNull()?.name == "Mia B" }
        }

    @Test
    fun `a new phone starts on the profiles again`() =
        runApp(Tv) {
            openRemote()
            val address = address()
            assertEquals(204, ask(address, "/api/pair", code()).statusCode())
            waitForTag("remote-disconnect")
            assertEquals(200, ask(address, "/api/act/tab/addons", "").statusCode())
            assertTrue("Add-on address" in ask(address, "/api/screen").body())
            val _ = ask(address, "/api/leave", "")
            waitForTag("remote-code")
            assertEquals(204, ask(address, "/api/pair", code()).statusCode())
            waitForTag("remote-disconnect")
            val screen = ask(address, "/api/screen").body()
            assertTrue("\"kind\":\"list\"" in screen)
            assertTrue("\"action\":\"tab/profiles\",\"isSelected\":true" in screen)
        }

    @Test
    fun `the setup of a phone offers no other one, and without a home network the TV does not either`() {
        runApp(Phone, people = emptyList()) {
            waitForTag("profile-form")
            onNodeWithTag("setup-phone").assertDoesNotExist()
        }
        forgetEverything()
        homeAddress.value = null
        runApp(Tv, people = emptyList()) {
            useRemote()
            waitUntilFocused("profile-form-name")
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { onAllNodes(hasTestTag("setup-phone")).fetchSemanticsNodes().isEmpty() }
        }
    }
}
