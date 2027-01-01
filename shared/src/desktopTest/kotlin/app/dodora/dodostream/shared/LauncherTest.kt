package app.dodora.dodostream.shared

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.requestFocus
import app.dodora.dodostream.core.data.home.HomeLayoutStore
import app.dodora.dodostream.core.data.profile.ProfileStore
import app.dodora.dodostream.core.data.testing.LineUps
import app.dodora.dodostream.core.data.testing.ScriptedAddons
import app.dodora.dodostream.core.model.AddonId
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.rules.HomeRowId
import app.dodora.dodostream.core.model.rules.HomeRowKeys
import app.dodora.dodostream.shared.launcher.LauncherLinks
import app.dodora.dodostream.shared.launcher.LauncherRow
import app.dodora.dodostream.shared.launcher.LauncherRowId
import app.dodora.dodostream.shared.launcher.LauncherRows
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.koin.core.context.GlobalContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The rows of Home on the home screen of the TV, and what a press on their cards opens. */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class LauncherTest : AppTest() {
    override val addons = ScriptedAddons(listOf(Cinema.addon(), LineUps.streams()))
    private val mia = ProfileId(1)
    private val jonas = ProfileId(2)
    private val two = listOf("Mia", "Jonas")

    override suspend fun prepare() {
        val koin = GlobalContext.get()
        install(mia, "cinema")
        Cinema.watch(mia, koin.get(), koin.get(), NOW_MILLIS)
    }

    private val profiles get() = GlobalContext.get().get<ProfileStore>()
    private val layouts get() = GlobalContext.get().get<HomeLayoutStore>()
    private val links get() = GlobalContext.get().get<LauncherLinks>()

    private fun layout() = runBlocking { layouts.layout(mia).first() }

    /** What the app does when it closes. */
    private fun ComposeUiTest.write(renew: Boolean = false): Boolean {
        val rows = GlobalContext.get().get<LauncherRows>()
        val written = CoroutineScope(Dispatchers.Default).async { rows.write(renew) }
        waitUntil(timeoutMillis = PATIENCE_MILLIS) { written.isCompleted }
        return written.getCompleted()
    }

    private fun choose(
        profile: ProfileId,
        key: String,
    ) = runBlocking {
        val addon = AddonId(1).takeIf { key != HomeRowKeys.CONTINUE && key != HomeRowKeys.MY_LIST }
        val _ = layouts.showOnLauncher(profile, HomeRowId(key, addon), isShown = true)
    }

    private fun lock(profile: ProfileId) = runBlocking { profiles.setPin(profile, PIN) }

    private val names get() = launcher.rows.map { it.name }

    private fun row(
        profile: ProfileId,
        key: String,
    ): LauncherRow = launcher.rows.first { it.id == LauncherRowId(profile, key) }

    private fun onTv(
        people: List<String> = listOf("Mia"),
        block: suspend SkikoComposeUiTest.() -> Unit,
    ) {
        launcher.isSupported = true
        runApp(Tv, people = people) {
            useRemote()
            block()
        }
    }

    @Test
    fun `without a choice only Continue Watching is written`() =
        onTv {
            write()
            assertEquals(listOf("Continue Watching"), names)
            assertEquals("Moth Season", launcher.rows.single().cards?.first()?.name)
        }

    @Test
    fun `with several profiles a row says whose it is`() =
        onTv(two) {
            write()
            assertEquals(listOf("Mia · Continue Watching"), names)
        }

    @Test
    fun `the automatic row is not from a profile with a PIN`() =
        onTv(two) {
            lock(mia)
            write()
            assertEquals(listOf("Jonas · Continue Watching"), names)
        }

    @Test
    fun `nothing is written by itself when every profile has a PIN`() =
        onTv(two) {
            lock(mia)
            lock(jonas)
            write()
            assertEquals(emptyList(), names)
        }

    @Test
    fun `writing at once asks no add-on`() =
        onTv(two) {
            choose(mia, Cinema.SERIES)
            val before = requests.size
            assertTrue(write(renew = false))
            assertEquals(before, requests.size)
            assertNull(row(mia, Cinema.SERIES).cards)
        }

    @Test
    fun `renewing asks only the chosen catalogs`() =
        onTv(two) {
            choose(mia, Cinema.SERIES)
            val before = requests.size
            assertTrue(write(renew = true))
            val asked = requests.drop(before)
            assertEquals(1, asked.size, "$asked")
            assertTrue("/catalog/series/" in asked.single(), asked.single())
            assertEquals("Salt & Static", row(mia, Cinema.SERIES).cards?.first()?.name)
        }

    @Test
    fun `without a chosen catalog there is nothing to renew later`() =
        onTv(two) {
            choose(mia, HomeRowKeys.MY_LIST)
            assertFalse(write(renew = true))
        }

    @Test
    fun `a catalog and My List chosen in Edit Home are rows of the TV under their names`() =
        onTv(two) {
            runBlocking { layouts.rename(mia, HomeRowId(Cinema.MOVIES, AddonId(1)), "Films") }
            watchAsMia()
            openEditor()
            listOf(Cinema.SERIES, Cinema.MOVIES, HomeRowKeys.MY_LIST).forEach { key ->
                openMenu(key)
                chooseEntry(ADD)
                waitForState(key, isOn = true)
            }
            assertEquals(
                setOf("Mia · Continue Watching", "Mia · My List", "Mia · Popular series", "Mia · Films"),
                names.toSet(),
            )
            assertEquals(launcher.rows.map { it.id }.toSet(), launcher.visibleRows)
        }

    @Test
    fun `a chosen row is taken off again from its menu`() =
        onTv {
            waitUntilFocused("hero-action")
            openEditor()
            openMenu(Cinema.SERIES)
            chooseEntry(ADD)
            waitForState(Cinema.SERIES, isOn = true)
            openMenu(Cinema.SERIES)
            onNode(hasText(ADD)).assertDoesNotExist()
            chooseEntry(REMOVE)
            waitForState(Cinema.SERIES, isOn = false)
            assertEquals(listOf("Continue Watching"), names)
            openMenu(Cinema.SERIES)
            onNode(hasText(REMOVE)).assertDoesNotExist()
        }

    @Test
    fun `an automatic Home does not take a row off the TV`() =
        onTv {
            runBlocking { layouts.rename(mia, HomeRowId(Cinema.SERIES, AddonId(1)), "Shows") }
            waitUntilFocused("hero-action")
            openEditor()
            openMenu(Cinema.SERIES)
            chooseEntry(ADD)
            waitForState(Cinema.SERIES, isOn = true)
            onNodeWithTag("edit-reset").requestFocus()
            pressKey(Key.Enter)
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { layout().name(Cinema.SERIES) == null }
            waitForState(Cinema.SERIES, isOn = true)
            write()
            assertEquals(listOf("Continue Watching", "Popular series"), names)
        }

    @Test
    fun `a no to the question leaves the row off and the choice as before`() =
        onTv {
            launcher.answer = false
            waitUntilFocused("hero-action")
            openEditor()
            openMenu(Cinema.SERIES)
            chooseEntry(ADD)
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { launcher.questions.isNotEmpty() && names == listOf("Continue Watching") }
            waitForIdle()
            assertNull(layout().changes[Cinema.SERIES])
            waitForState(Cinema.SERIES, isOn = false)
        }

    @Test
    fun `without a home screen for rows the menu does not offer it`() =
        runApp(Tv) {
            useRemote()
            waitUntilFocused("hero-action")
            openEditor()
            openMenu(Cinema.SERIES)
            waitForText("Hide")
            onNode(hasText(ADD)).assertDoesNotExist()
        }

    @Test
    fun `a card of Continue Watching opens the streams of its episode`() =
        onTv {
            waitUntilFocused("hero-action")
            write()
            open(cardLink(mia, HomeRowKeys.CONTINUE, "Salt & Static"))
            waitForTag("streams")
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { requests.any { "/stream/series/salt:2:4.json" in it } }
        }

    @Test
    fun `a card of a catalog opens the page of its title`() =
        onTv {
            waitUntilFocused("hero-action")
            choose(mia, Cinema.SERIES)
            write(renew = true)
            open(cardLink(mia, Cinema.SERIES, "Moth Season"))
            waitForTag("details")
            waitForText("Three sisters", substring = true)
        }

    @Test
    fun `a card of another profile switches to it`() =
        onTv(two) {
            val link = jonasCard()
            watchAsMia()
            open(link)
            waitForTag("details")
            assertEquals(jonas, activeProfile())
        }

    @Test
    fun `a card of a profile with a PIN opens after the PIN`() =
        onTv(two) {
            val link = jonasCard()
            lock(jonas)
            watchAsMia()
            open(link)
            waitForTag("pin-panel")
            onNode(hasTestTag("details")).assertDoesNotExist()
            assertEquals(mia, activeProfile())
            typePin()
            waitForTag("details")
            assertEquals(jonas, activeProfile())
        }

    @Test
    fun `closing the PIN panel drops the card`() =
        onTv(two) {
            val link = jonasCard()
            lock(jonas)
            watchAsMia()
            open(link)
            waitForTag("pin-panel")
            pressBack()
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { onAllNodes(hasTestTag("pin-panel")).fetchSemanticsNodes().isEmpty() }
            assertNull(links.waiting.value)
            // Not even once the profile is open later.
            runBlocking { profiles.enter(jonas, PIN) }
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { activeProfile() == jonas }
            waitForTag("nav-settings")
            onNode(hasTestTag("details")).assertDoesNotExist()
        }

    @Test
    fun `a card of a deleted profile does nothing`() =
        onTv(two) {
            val link = jonasCard()
            runBlocking { profiles.delete(jonas) }
            waitUntilFocused("hero-action")
            open(link)
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { links.waiting.value == null }
            waitForIdle()
            onNode(hasTestTag("details")).assertDoesNotExist()
            assertEquals(mia, activeProfile())
        }

    @Test
    fun `a link that makes no sense does nothing`() =
        onTv {
            waitUntilFocused("hero-action")
            listOf("", "nonsense", "{}", """{"profile":1}""").forEach { open(it) }
            assertNull(links.waiting.value)
            onNodeWithTag("hero-action").assertExists()
        }

    @Test
    fun `a card leaves the page that is open`() =
        onTv {
            waitUntilFocused("hero-action")
            choose(mia, Cinema.SERIES)
            write(renew = true)
            press("nav-settings")
            waitForTag("settings-home")
            press("settings-home")
            waitForTag("edit-home")
            open(cardLink(mia, Cinema.SERIES, "Moth Season"))
            waitForTag("details")
            pressBack()
            waitForTag("settings-home")
            onNode(hasTestTag("edit-home")).assertDoesNotExist()
        }

    private fun cardLink(
        profile: ProfileId,
        row: String,
        name: String,
    ) = checkNotNull(row(profile, row).cards).first { it.name == name }.link

    /** A card of a catalog that Jonas put on the TV. */
    private suspend fun ComposeUiTest.jonasCard(): String {
        install(jonas, "cinema")
        choose(jonas, Cinema.SERIES)
        write(renew = true)
        return cardLink(jonas, Cinema.SERIES, "Moth Season")
    }

    private fun ComposeUiTest.open(link: String) {
        runOnIdle { links.open(link) }
        waitForIdle()
    }

    private fun activeProfile() = profiles.profiles.value?.active?.id

    /** With two profiles the app asks who is watching. */
    private fun ComposeUiTest.watchAsMia() {
        waitForTag("profile-picker")
        // Jonas was created last, so he has the focus.
        onNode((hasTestTag("profile-1") or hasAnyAncestor(hasTestTag("profile-1"))) and hasClickAction()).requestFocus()
        waitUntilFocused("profile-1")
        pressFocused(Key.Enter)
        waitUntilFocused("hero-action")
    }

    /** The panel is a window of its own, so the key goes to whatever has the focus. */
    private fun ComposeUiTest.pressFocused(key: Key) {
        onAllNodes(isFocused()).onLast().performKeyInput {
            keyDown(key)
            advanceEventTime(KEY_PRESS_MILLIS)
            keyUp(key)
        }
        waitForIdle()
    }

    private fun ComposeUiTest.typePin() {
        waitUntilFocused("pin-5")
        listOf(Key.Five, Key.Five, Key.Two, Key.Eight).forEach { pressFocused(it) }
    }

    private fun ComposeUiTest.openEditor() {
        press("nav-settings")
        waitForTag("settings-home")
        press("settings-home")
        waitForTag("edit-home")
    }

    private fun ComposeUiTest.openMenu(key: String) {
        onNodeWithTag("edit-row-$key").requestFocus()
        waitUntilFocused("edit-row-$key")
        pressKey(Key.Enter)
        waitForText("Rename")
    }

    /** The last one: a menu lies over the page. */
    private fun ComposeUiTest.chooseEntry(text: String) {
        waitForText(text)
        val matches = onAllNodes(hasClickAction() and (hasText(text) or hasAnyDescendant(hasText(text))))
        matches[matches.fetchSemanticsNodes().lastIndex].performSemanticsAction(SemanticsActions.OnClick)
        waitForIdle()
    }

    /** Whether the row in "Edit Home" says that it is on the TV. */
    private fun ComposeUiTest.waitForState(
        key: String,
        isOn: Boolean,
    ) {
        val text = hasText("On TV home screen", substring = true)
        val row = hasTestTag("edit-row-$key") and (text or hasAnyDescendant(text))
        waitUntil(timeoutMillis = PATIENCE_MILLIS) { onAllNodes(row).fetchSemanticsNodes().isNotEmpty() == isOn }
        waitForIdle()
    }

    private companion object {
        const val PIN = "5528"
        const val ADD = "Show on TV home screen"
        const val REMOVE = "Remove from TV home screen"
    }
}
