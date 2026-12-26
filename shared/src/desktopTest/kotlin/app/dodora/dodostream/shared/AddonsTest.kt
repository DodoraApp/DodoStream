package app.dodora.dodostream.shared

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.requestFocus
import app.dodora.dodostream.core.data.addons.AddonLinks
import app.dodora.dodostream.core.data.addons.AddonStore
import app.dodora.dodostream.core.data.profile.ProfileStore
import app.dodora.dodostream.core.data.testing.AddonReply
import app.dodora.dodostream.core.data.testing.LineUps
import app.dodora.dodostream.core.data.testing.ScriptedAddon
import app.dodora.dodostream.core.data.testing.ScriptedAddons
import app.dodora.dodostream.core.model.AddonId
import app.dodora.dodostream.core.model.DodoJson
import app.dodora.dodostream.core.model.ProfileId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.jsonObject
import org.koin.core.context.GlobalContext
import kotlin.test.Test
import kotlin.test.assertEquals

/** Installing add-ons for everybody, and choosing who uses them. */
@OptIn(ExperimentalTestApi::class)
class AddonsTest : AppTest() {
    override val addons =
        ScriptedAddons(listOf(LineUps.main(), LineUps.overlap(), LineUps.streams(), tunable(), bare(), pending(), p2p()))

    private fun tunable(): ScriptedAddon {
        val manifest =
            """{"id":"test.tunable","version":"1.0.0","name":"tunable","description":"","types":["movie"],"catalogs":[],
            "resources":["stream"],"idPrefixes":["tt"],"behaviorHints":{"configurable":true}}"""
        return ScriptedAddon("tunable", DodoJson.parseToJsonElement(manifest).jsonObject) { AddonReply.Json(manifest) }
    }

    /** It refuses to work before it has been set up on its own website. */
    private fun bare(): ScriptedAddon {
        val manifest =
            """{"id":"test.bare","version":"1.0.0","name":"bare","description":"","types":["movie"],"catalogs":[],
            "resources":["stream"],"behaviorHints":{"configurationRequired":true}}"""
        return ScriptedAddon("bare", DodoJson.parseToJsonElement(manifest).jsonObject) { AddonReply.Json(manifest) }
    }

    /** The manifest never answers, so the question of a link stays busy. */
    private fun pending(): ScriptedAddon {
        val manifest =
            """{"id":"test.pending","version":"1.0.0","name":"pending","description":"","types":["movie"],"catalogs":[],
            "resources":["stream"]}"""
        return ScriptedAddon("pending", DodoJson.parseToJsonElement(manifest).jsonObject) { AddonReply.Silence }
    }

    /** The manifest says it offers peer-to-peer streams, which the app refuses and warns about. */
    private fun p2p(): ScriptedAddon {
        val manifest =
            """{"id":"test.p2p","version":"1.0.0","name":"p2p","description":"","types":["movie"],"catalogs":[],
            "resources":["stream"],"behaviorHints":{"p2p":true}}"""
        return ScriptedAddon("p2p", DodoJson.parseToJsonElement(manifest).jsonObject) { AddonReply.Json(manifest) }
    }

    private val store get() = GlobalContext.get().get<AddonStore>()
    private val mia = ProfileId(1)
    private val jonas = ProfileId(2)

    /** Names and users in the order of the page. */
    private fun installed() = runBlocking { store.installed.first() }.map { it.manifest.name to it.users }

    private fun ComposeUiTest.openPage() {
        press(if (onAllNodes(hasTestTag("nav-settings")).fetchSemanticsNodes().isEmpty()) "tab-settings" else "nav-settings")
        waitForTag("settings-addons")
        press("settings-addons")
        waitForTag("addon-new")
    }

    private fun ComposeUiTest.waitForInstalled(vararg expected: Pair<String, Set<ProfileId>>) {
        waitUntil(timeoutMillis = PATIENCE_MILLIS) { installed() == expected.toList() }
        waitForIdle()
    }

    private fun ComposeUiTest.waitForOrder(vararg names: String) {
        waitUntil(timeoutMillis = PATIENCE_MILLIS) { installed().map { it.first } == names.toList() }
        waitForIdle()
    }

    @Test
    fun `an add-on that can be configured opens its page, and is asked anew when somebody comes back`() =
        runApp(Phone) {
            useTouch()
            install(mia, "main", "tunable")
            openPage()
            press("addon-1")
            waitForTag("addon-remove")
            onNodeWithTag("addon-setup").assertDoesNotExist()
            pressBack()
            waitForGone("addon-remove")
            press("addon-2")
            waitForTag("addon-setup")
            val before = asked()
            press("addon-setup")
            waitForIdle()
            assertEquals(listOf("https://tunable.test/configure"), opened)
            assertEquals(before, asked())
            leaveAndReturn()
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { asked() == before + 1 }
            onNodeWithTag("addon-remove").assertExists()
            // Only once: the next time nobody was on that page.
            leaveAndReturn()
            assertEquals(before + 1, asked())
        }

    private fun asked() = addons.requests.count { "tunable.test/manifest.json" in it }

    private fun ComposeUiTest.waitForGone(tag: String) {
        waitUntil(timeoutMillis = PATIENCE_MILLIS) { onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isEmpty() }
        waitForIdle()
    }

    @Test
    fun `with the remote an add-on is installed and given to somebody else without leaving the panel`() =
        runApp(Tv, people = listOf("Mia", "Jonas")) {
            choose(mia)
            useRemote()
            press("nav-settings")
            waitForTag("settings-addons")
            onNodeWithTag("settings-addons").requestFocus()
            waitUntilFocused("settings-addons")
            pressKey(Key.Enter)
            waitUntilFocused("addon-new")
            pressKey(Key.Enter)
            waitUntilFocused("setup-addon-address")
            field("setup-addon-address").performTextInput("main.test")
            // Arrow keys reach only the page here, not the window of a panel.
            onNodeWithTag("setup-addon-add").requestFocus()
            pressKey(Key.Enter)

            waitUntilFocused("addon-user-1")
            onNodeWithTag("addon-user-1").assertIsOn()
            onNodeWithTag("addon-user-2").assertIsOff()
            onNodeWithTag("addon-user-2").requestFocus()
            pressKey(Key.Enter)
            waitForInstalled("main" to setOf(mia, jonas))
            onNodeWithTag("addon-user-2").assertIsOn()
            pressBack()
            waitUntilFocused("addon-new")
            pressKey(Key.DirectionUp)
            waitUntilFocused("addon-1")
            pressBack()
            waitUntilFocused("settings-addons")
        }

    @Test
    fun `with the remote an add-on is carried to its new place, and back leaves it where it was`() =
        runApp(Tv) {
            install(mia, "main", "overlap", "streams")
            useRemote()
            openPage()
            waitUntilFocused("addon-1")

            fun carry() {
                pressKey(Key.Enter)
                waitForTag("addon-move")
                press("addon-move")
                waitUntil(timeoutMillis = PATIENCE_MILLIS) { onAllNodes(hasTestTag("addon-move")).fetchSemanticsNodes().isEmpty() }
                waitForIdle()
                waitUntilFocused("addon-1")
                repeat(3) {
                    pressKey(Key.DirectionDown)
                    waitForIdle()
                }
                waitUntilFocused("addon-1")
            }
            carry()
            assertEquals(listOf("main", "overlap", "streams"), installed().map { it.first })
            pressBack()
            waitUntilFocused("addon-1")
            pressKey(Key.DirectionDown)
            waitUntilFocused("addon-2")
            pressKey(Key.DirectionUp)

            carry()
            pressKey(Key.Enter)
            waitUntil(timeoutMillis = PATIENCE_MILLIS) {
                kotlinx.coroutines.runBlocking { installed() }.map { it.first } ==
                    listOf("overlap", "streams", "main")
            }
            waitForIdle()
            pressKey(Key.DirectionUp)
            waitUntilFocused("addon-3")
        }

    @Test
    fun `a finger drags an add-on by its handle`() =
        runApp(Phone) {
            install(mia, "main", "overlap", "streams")
            useTouch()
            openPage()
            onNodeWithTag("addon-handle-3", useUnmergedTree = true).performTouchInput {
                down(center)
                repeat(20) { moveBy(Offset(0f, -10f)) }
                up()
            }
            waitUntil(timeoutMillis = PATIENCE_MILLIS) {
                kotlinx.coroutines.runBlocking { installed() }.map { it.first } ==
                    listOf("streams", "main", "overlap")
            }
            press("addon-3")
            waitForTag("addon-remove")
            onNodeWithTag("addon-move").assertDoesNotExist()
        }

    @Test
    fun `alone it is a switch, and a removal can be undone after leaving the page`() =
        runApp(Phone) {
            install(mia, "main", "overlap")
            openPage()
            press("addon-1")
            waitForTag("addon-active")
            press("addon-active")
            waitForText("Off")
            assertEquals(listOf("main" to emptySet(), "overlap" to setOf(mia)), installed())
            press("addon-remove")
            waitForText("main uninstalled")
            assertEquals(listOf("overlap"), installed().map { it.first })
            pressBack()
            onNode(hasText("Undo")).performSemanticsAction(SemanticsActions.OnClick)
            waitUntil(timeoutMillis = PATIENCE_MILLIS) {
                kotlinx.coroutines.runBlocking { installed() } ==
                    listOf("main" to emptySet(), "overlap" to setOf(mia))
            }
        }

    @Test
    fun `a new profile starts with the add-ons of whoever makes it, and can leave some out`() =
        runApp(Tv) {
            install(mia, "main", "overlap", "streams")
            store.setUsed(mia, AddonId(3), false)
            press("nav-profile")
            waitForTag("switch-add")
            press("switch-add")
            waitForTag("profile-form")
            field("profile-form-name").performTextInput("Jonas")
            press("profile-form-confirm")
            waitForTag("profile-addons")
            onNodeWithTag("profile-addon-1").assertIsOn()
            onNodeWithTag("profile-addon-3").assertIsOff()
            press("profile-addon-2")
            waitForIdle()
            press("profile-addons-done")
            waitUntil(timeoutMillis = PATIENCE_MILLIS) {
                GlobalContext.get().get<ProfileStore>().profiles.value?.active?.name == "Jonas"
            }
            waitForInstalled("main" to setOf(mia, jonas), "overlap" to setOf(mia), "streams" to emptySet())
        }

    private suspend fun ComposeUiTest.choose(profile: ProfileId) {
        val _ = GlobalContext.get().get<ProfileStore>().choose(profile)
        waitForTag("nav-profile")
    }

    @Test
    fun `the page shows what is missing and hides the places once titles and streams are there`() =
        runApp(Tv) {
            install(mia, "streams")
            openPage()
            waitForTag("addon-places")
            waitForText("Titles")
            waitForText("Streams")
            waitForText("Subtitles")
            onNodeWithText("Optional").assertExists()
            waitForText("Needed")
            install(mia, "main")
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { onAllNodes(hasTestTag("addon-places")).fetchSemanticsNodes().isEmpty() }
            waitForIdle()
        }

    @Test
    fun `the help opens over the new add-on panel, and back closes only the help`() =
        runApp(Tv) {
            useRemote()
            openPage()
            waitUntilFocused("addon-new")
            pressKey(Key.Enter)
            waitUntilFocused("setup-addon-address")
            onNodeWithTag("addon-help-open").requestFocus()
            waitUntilFocused("addon-help-open")
            pressKey(Key.Enter)
            waitForTag("addon-help")
            waitUntilFocused("addon-help-done")
            pressBack()
            waitForGone("addon-help")
            waitUntilFocused("addon-help-open")
            onNodeWithTag("addon-panel").assertExists()
        }

    @Test
    fun `a website link keeps the focus on install while the manifest loads, and can be cancelled`() =
        runApp(Tv) {
            useRemote()
            waitForTag("nav-home")
            val links = GlobalContext.get().get<AddonLinks>()
            links.open("stremio://pending.test/manifest.json")
            waitForTag("addon-link")
            waitUntilFocused("addon-link-install")
            assertEquals(emptyList<Pair<String, Set<ProfileId>>>(), installed())
            press("addon-link-cancel")
            waitForGone("addon-link")
            assertEquals(emptyList<Pair<String, Set<ProfileId>>>(), installed())
        }

    @Test
    fun `a website link asks before installing, and another kind of link only opens the app`() =
        runApp(Tv) {
            useRemote()
            waitForTag("nav-home")
            val links = GlobalContext.get().get<AddonLinks>()
            links.open("stremio://main.test/tt123")
            waitForIdle()
            onNodeWithTag("addon-link").assertDoesNotExist()
            links.open("stremio://main.test/manifest.json")
            waitForTag("addon-link")
            waitForText("Install main?")
            waitUntilFocused("addon-link-install")
            press("addon-link-install")
            waitForGone("addon-link")
            waitForText("main installed")
            waitForInstalled("main" to setOf(mia))
        }

    @Test
    fun `an add-on that offers peer-to-peer streams is marked on the page and warns in its panel`() =
        runApp(Phone) {
            useTouch()
            install(mia, "p2p")
            openPage()
            waitForText("Offers peer-to-peer streams")
            press("addon-1")
            waitForTag("addon-remove")
            waitForText(
                "DodoStream does not use peer-to-peer. Torrents and magnet links are refused, so these streams will not play. " +
                    "Uninstall the add-on if you do not want it here.",
            )
        }

    @Test
    fun `a website link warns before installing an add-on that offers peer-to-peer streams`() =
        runApp(Tv) {
            useRemote()
            waitForTag("nav-home")
            val links = GlobalContext.get().get<AddonLinks>()
            links.open("stremio://p2p.test/manifest.json")
            waitForTag("addon-link")
            waitForText(
                "This add-on offers peer-to-peer streams (torrents and magnet links), which DodoStream will not play. " +
                    "Install it only if that is fine for you.",
            )
            waitUntilFocused("addon-link-install")
            press("addon-link-cancel")
            waitForGone("addon-link")
            assertEquals(emptyList<Pair<String, Set<ProfileId>>>(), installed())
        }

    @Test
    fun `a website link that needs setup offers its page, with the focus on it`() =
        runApp(Tv) {
            useRemote()
            waitForTag("nav-home")
            GlobalContext.get().get<AddonLinks>().open("stremio://bare.test/manifest.json")
            waitForTag("addon-link")
            waitForText("on its website first", substring = true)
            waitUntilFocused("addon-website")
            press("addon-link-cancel")
            waitForGone("addon-link")
        }
}
