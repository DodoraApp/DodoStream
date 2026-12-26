package app.dodora.dodostream.shared

import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasRequestFocusAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.requestFocus
import app.dodora.dodostream.core.data.library.ListRepository
import app.dodora.dodostream.core.data.library.TitleStore
import app.dodora.dodostream.core.data.profile.ProfileStore
import app.dodora.dodostream.core.data.testing.AddonReply
import app.dodora.dodostream.core.data.testing.LineUps
import app.dodora.dodostream.core.data.testing.ScriptedAddon
import app.dodora.dodostream.core.data.testing.ScriptedAddons
import app.dodora.dodostream.core.model.library.TitleAnswer
import app.dodora.dodostream.core.model.library.TitleKind
import app.dodora.dodostream.core.model.library.TitleSource
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonObject
import org.koin.core.context.GlobalContext
import org.koin.core.context.stopKoin
import kotlin.test.Test
import kotlin.test.assertEquals

/** The first start, who is watching, and changing over. */
@OptIn(ExperimentalTestApi::class)
class ProfilesTest : AppTest() {
    private val bareManifest =
        """{"id":"bare","name":"Bare","version":"1.0.0","types":["movie"],"resources":["stream"],"behaviorHints":{"configurationRequired":true}}"""
    override val addons =
        ScriptedAddons(LineUps.normal().addons + ScriptedAddon("bare", JsonObject(emptyMap())) { AddonReply.Json(bareManifest) })
    private val store get() = GlobalContext.get().get<ProfileStore>()
    private val active get() = store.profiles.value?.active

    @Test
    fun `a name and a skipped add-on lead to Home, on TV and phone, without a request`() {
        listOf(Tv to "nav", Phone to "tab").forEach { (size, chrome) ->
            runApp(size, people = emptyList()) {
                waitForTag("profile-form")
                onNodeWithTag("profile-form-confirm").assertIsNotEnabled()
                field("profile-form-name").performTextInput("  Mia ")
                press("profile-form-confirm")
                waitForTag("setup-addon")
                assertEquals(emptyList(), store.profiles.value?.all)

                press("setup-addon-skip")
                waitForTag("$chrome-home")
                assertEquals("Mia", active?.name)
                assertEquals(emptyList(), requests)
            }
            forgetEverything()
        }
    }

    @Test
    fun `the setup works with the remote alone and asks only once`() {
        runApp(Tv, people = emptyList()) {
            waitForTag("profile-form")
            useRemote()
            waitUntilFocused("profile-form-name")
            field("profile-form-name").performTextInput("Mia")
            field("profile-form-name").performImeAction()
            waitUntilFocused("setup-addon-address")
            field("setup-addon-address").performTextInput("main.test/manifest.json")
            move(FocusDirection.Down)
            waitUntilFocused("setup-addon-add")
            move(FocusDirection.Right)
            waitUntilFocused("setup-addon-skip")
            move(FocusDirection.Left)
            pressKey(Key.Enter)
            waitForTag("nav-home")
        }
        stopKoin()
        runApp(Tv) {
            onNodeWithTag("profile-form").assertDoesNotExist()
            onNodeWithTag("nav-home").assertIsSelected()
        }
    }

    @Test
    fun `back in the setup keeps the name, and leaves the app on the first page`() =
        runApp(Phone, people = emptyList()) {
            waitForTag("profile-form")
            field("profile-form-name").performTextInput("Mia")
            press("profile-form-confirm")
            waitForTag("setup-addon")

            pressBack()
            waitForTag("profile-form")
            onNodeWithTag("setup-addon").assertDoesNotExist()
            field("profile-form-name").assertTextContains("Mia")
            onNodeWithTag("profile-form-confirm").assertIsEnabled()
            assertEquals(0, exits)

            pressBack()
            assertEquals(1, exits)
            assertEquals(emptyList(), store.profiles.value?.all)
        }

    @Test
    fun `an address without an add-on says so, keeps the text, and typing clears the error`() =
        runApp(Phone, people = emptyList()) {
            openAddonPage()
            for (address in listOf("https://nothing.invalid/manifest.json", "not an address")) {
                field("setup-addon-address").performTextReplacement(address)
                press("setup-addon-add")
                waitUntil(timeoutMillis = PATIENCE_MILLIS) { onAllNodes(AddonError).fetchSemanticsNodes().isNotEmpty() }
                field("setup-addon-address").assertTextContains(address)
                assertEquals(emptyList(), store.profiles.value?.all)

                field("setup-addon-address").performTextInput("x")
                waitForIdle()
                onNode(AddonError).assertDoesNotExist()
            }
            press("setup-addon-skip")
            waitForTag("tab-home")
        }

    @Test
    fun `color and symbol are chosen in a panel, which gives the focus back`() =
        runApp(Tv, people = emptyList()) {
            waitForTag("profile-form")
            useRemote()
            field("profile-form-name").performTextInput("Mia")
            onNode(hasAnyAncestor(hasTestTag("profile-form-avatar")) and hasRequestFocusAction()).requestFocus()
            pressKey(Key.Enter)
            waitUntilFocused("avatar-symbol-cat")
            press("avatar-color-violet")
            press("avatar-symbol-rocket")
            waitForIdle()
            onNodeWithTag("avatar-color-violet").assertIsSelected()
            onNodeWithTag("avatar-symbol-rocket").assertIsSelected()

            pressBack()
            waitUntilFocused("profile-form-avatar")
            onNodeWithTag("avatar-done").assertDoesNotExist()
            press("profile-form-confirm")
            waitForTag("setup-addon")
            press("setup-addon-skip")
            waitForTag("nav-home")
            assertEquals("rocket:violet", active?.avatar?.key)
        }

    @Test
    fun `several people are asked who is watching, and ok takes the last one`() =
        runApp(Tv, people = listOf("Mia", "Jonas", "Lena")) {
            useRemote()
            onNodeWithTag("profile-picker").assertExists()
            onNodeWithTag("nav-home").assertDoesNotExist()
            waitUntilFocused("profile-3")
            move(FocusDirection.Left)
            waitUntilFocused("profile-2")

            pressKey(Key.Enter)
            waitForTag("nav-home")
            assertEquals("Jonas", active?.name)
        }

    @Test
    fun `back on the question who is watching leaves the app`() =
        runApp(Phone, people = listOf("Mia", "Jonas")) {
            onNodeWithTag("profile-picker").assertExists()
            pressBack()
            assertEquals(1, exits)
        }

    @Test
    fun `two presses change over to who watched before, and everybody starts at Home`() =
        runApp(Tv, people = listOf("Mia", "Jonas")) {
            useRemote()
            waitUntilFocused("profile-2")
            pressKey(Key.Enter)
            waitForTag("nav-library")
            press("nav-library")
            onNodeWithTag("nav-library").assertIsSelected()

            onNodeWithTag("nav-profile").requestFocus()
            pressKey(Key.Enter)
            waitUntilFocused("switch-1")
            onNodeWithTag("switch-2").assertIsSelected()
            pressKey(Key.Enter)
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { active?.name == "Mia" }
            waitForIdle()
            onNodeWithTag("switch-1").assertDoesNotExist()
            onNodeWithTag("nav-home").assertIsSelected()
        }

    @Test
    fun `the switcher closes with back and with a press on whoever is watching`() =
        runApp(Phone, people = listOf("Mia")) {
            repeat(2) { round ->
                press("nav-profile")
                waitForTag("switch-1")
                if (round == 0) pressBack() else press("switch-1")
                waitUntil(timeoutMillis = PATIENCE_MILLIS) { onAllNodes(hasTestTag("switch-1")).fetchSemanticsNodes().isEmpty() }
                assertEquals("Mia", active?.name)
                assertEquals(0, exits)
            }
        }

    @Test
    fun `a new profile is made on one page and is watching at once`() =
        runApp(Tv, people = listOf("Mia")) {
            useRemote()
            waitUntilFocused("home-install")
            onNodeWithTag("nav-profile").requestFocus()
            pressKey(Key.Enter)
            waitUntilFocused("switch-add")
            pressKey(Key.Enter)
            waitUntilFocused("profile-form-name")
            pressBack()
            waitUntilFocused("switch-add")
            pressKey(Key.Enter)
            waitUntilFocused("profile-form-name")
            field("profile-form-name").performTextInput("Jonas")
            press("profile-form-confirm")
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { active?.name == "Jonas" }
            waitForTag("nav-home")
            // Nobody has to change the avatar to be told apart.
            assertEquals("dog:teal", active?.avatar?.key)
        }

    @Test
    fun `an add-on that cannot be added says why`() =
        runApp(Phone, people = emptyList()) {
            openAddonPage()
            field("setup-addon-address").performTextInput("bare.test")
            press("setup-addon-add")
            waitUntil(
                timeoutMillis = PATIENCE_MILLIS,
            ) { onAllNodes(hasText("on its website first", substring = true)).fetchSemanticsNodes().isNotEmpty() }

            online.value = false
            field("setup-addon-address").performTextReplacement("main.test")
            press("setup-addon-add")
            waitUntil(
                timeoutMillis = PATIENCE_MILLIS,
            ) { onAllNodes(hasText("Connect and try again", substring = true)).fetchSemanticsNodes().isNotEmpty() }
            assertEquals(emptyList(), store.profiles.value?.all)
        }

    @Test
    fun `the first add-on is installed, and the library fills from it`() =
        runApp(Phone, people = emptyList()) {
            openAddonPage()
            field("setup-addon-address").performTextInput("main.test")
            press("setup-addon-add")
            waitForTag("tab-home")
            val profile = checkNotNull(active).id
            val koin = GlobalContext.get()
            val movie = TitleAnswer(TitleKind.Movie, "movie", LineUps.movieId(1))
            val title =
                runBlocking { koin.get<TitleStore>().ensure(profile, TitleSource.Hint(movie)).also { koin.get<ListRepository>().add(it) } }
            waitUntil(timeoutMillis = PATIENCE_MILLIS) {
                mainClock.advanceTimeBy(100)
                runBlocking { koin.get<TitleStore>().title(title).first() }?.fields?.name == "Movie 1"
            }
            // The add-on, the two rows of Home, and what the library wanted to know.
            assertEquals(
                setOf("/manifest.json", "/catalog/movie/top.json", "/catalog/series/top.json", "/meta/movie/${LineUps.movieId(1)}.json"),
                requests.map { it.substringAfter(".test") }.toSet(),
            )
            assertEquals(requests.distinct(), requests)
        }

    @Test
    fun `the setup shows the places of add-ons, and its help opens over the page`() {
        runApp(Tv, people = emptyList()) {
            waitForTag("profile-form")
            field("profile-form-name").performTextInput("Mia")
            press("profile-form-confirm")
            waitForTag("setup-addon")
            waitForTag("addon-places")
            waitForText("Titles")
            waitForText("Needed")
            waitForText("Optional")
            useRemote()
            waitUntilFocused("setup-addon-address")
            field("setup-addon-address").performTextInput("main.test/manifest.json")
            move(FocusDirection.Down)
            waitUntilFocused("setup-addon-add")
            move(FocusDirection.Right)
            waitUntilFocused("setup-addon-skip")
            move(FocusDirection.Down)
            waitUntilFocused("addon-help-open")
            pressKey(Key.Enter)
            waitForTag("addon-help")
            waitUntilFocused("addon-help-done")
            pressBack()
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { onAllNodes(hasTestTag("addon-help")).fetchSemanticsNodes().isEmpty() }
            waitForIdle()
            waitUntilFocused("addon-help-open")
        }
        forgetEverything()
        runApp(Phone, people = emptyList()) {
            openAddonPage()
            waitForTag("addon-places")
            press("addon-help-open")
            waitForTag("addon-help")
            press("addon-help-done")
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { onAllNodes(hasTestTag("addon-help")).fetchSemanticsNodes().isEmpty() }
            waitForIdle()
        }
    }

    private fun ComposeUiTest.openAddonPage() {
        waitForTag("profile-form")
        field("profile-form-name").performTextInput("Mia")
        press("profile-form-confirm")
        waitForTag("setup-addon")
    }

    private fun SkikoComposeUiTest.move(direction: FocusDirection) {
        runOnIdle { focusManager.moveFocus(direction) }
        waitForIdle()
    }

    private companion object {
        val AddonError = hasText("No add-on answers", substring = true)
    }
}
