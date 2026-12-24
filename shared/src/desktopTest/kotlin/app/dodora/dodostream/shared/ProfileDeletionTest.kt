package app.dodora.dodostream.shared

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.requestFocus
import app.dodora.dodostream.core.data.profile.ProfileStore
import app.dodora.dodostream.core.model.ProfileId
import org.koin.core.context.GlobalContext
import org.koin.core.context.stopKoin
import kotlin.test.Test
import kotlin.test.assertEquals

/** Deleting a profile, with the remote and with a finger. */
@OptIn(ExperimentalTestApi::class)
class ProfileDeletionTest : AppTest() {
    private val store get() = GlobalContext.get().get<ProfileStore>()
    private val names get() = store.profiles.value?.all?.map { it.name }

    private fun ComposeUiTest.pressFocused(key: Key) {
        onAllNodes(isFocused()).onLast().performKeyInput {
            keyDown(key)
            advanceEventTime(KEY_PRESS_MILLIS)
            keyUp(key)
        }
        waitForIdle()
    }

    private fun ComposeUiTest.tap(tag: String) {
        onNodeWithTag(tag).performTouchInput { click() }
        waitForIdle()
    }

    private fun ComposeUiTest.pressPerson(tag: String) {
        onNode((hasTestTag(tag) or hasAnyAncestor(hasTestTag(tag))) and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick)
        waitForIdle()
    }

    private fun ComposeUiTest.waitFor(condition: () -> Boolean) {
        waitUntil(timeoutMillis = PATIENCE_MILLIS) { condition() }
        waitForIdle()
    }

    private fun ComposeUiTest.isThere(text: String) = onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()

    private fun ComposeUiTest.openProfile(tab: String) {
        waitForTag(tab)
        press(tab)
        waitForTag("settings-profile")
        press("settings-profile")
        waitForTag("profile-delete")
    }

    @Test
    fun `with the remote a stray press deletes nothing, and the one who is left goes on`() {
        runApp(Tv, people = listOf("Mia", "Jonas")) {
            useRemote()
            waitUntilFocused("profile-2")
            pressFocused(Key.Enter)
            openProfile("nav-settings")
            onNodeWithTag("profile-delete").requestFocus()
            pressFocused(Key.Enter)
            waitForText("Delete Jonas?")
            assertEquals(
                true,
                isThere(
                    "My List, History, started titles, recent searches and settings of this profile will be lost. This cannot be undone.",
                ),
            )
            // The focus is on "Cancel".
            pressFocused(Key.Enter)
            waitFor { !isThere("Delete Jonas?") }
            assertEquals(listOf("Mia", "Jonas"), names)
            waitUntilFocused("profile-delete")

            pressFocused(Key.Enter)
            waitForText("Delete Jonas?")
            click("Delete")
            waitFor { names == listOf("Mia") }
            waitForTag("nav-home")
            assertEquals("Mia", store.profiles.value?.active?.name)
            waitForText("Jonas deleted")
        }
    }

    @Test
    fun `with a finger the last profile goes, and the app starts from the beginning`() {
        runApp(Phone) {
            useTouch()
            openProfile("tab-settings")
            onNodeWithTag("profile-delete").performScrollTo()
            tap("profile-delete")
            waitForText("Delete Mia?")
            assertEquals(1, onAllNodes(hasText("all add-ons will be lost", substring = true)).fetchSemanticsNodes().size)
            onNode(hasClickAction() and hasText("Delete")).performTouchInput { click() }
            waitForTag("profile-form")
            assertEquals(emptyList(), names)
        }
        stopKoin()
        runApp(Phone, people = emptyList()) { waitForTag("profile-form") }
    }

    @Test
    fun `a profile with a PIN is only deleted by who knows it`() {
        runApp(Phone, people = listOf("Mia", "Jonas", "Lena")) {
            useTouch()
            store.choose(ProfileId(1))
            store.setPin(ProfileId(1), "5528")
            openProfile("tab-settings")
            tap("profile-delete")
            waitForTag("pin-panel")
            pressBack()
            waitFor { onAllNodes(hasTestTag("pin-panel")).fetchSemanticsNodes().isEmpty() }
            assertEquals(false, isThere("Delete Mia?"))

            tap("profile-delete")
            waitForTag("pin-panel")
            "5528".forEach { tap("pin-$it") }
            waitForText("Delete Mia?")
            assertEquals(3, names?.size)
            click("Delete")
            // Two are left, so the app asks.
            waitForTag("profile-picker")
            assertEquals(listOf("Jonas", "Lena"), names)
        }
    }

    @Test
    fun `who has no PIN deletes a profile whose PIN is forgotten, with the remote`() {
        runApp(Tv, people = listOf("Mia", "Jonas")) { store.setPin(ProfileId(1), "5528") }
        stopKoin()
        runApp(Tv) {
            useRemote()
            // Nobody is watching yet, so the picker does not offer it.
            pressPerson("profile-1")
            waitUntilFocused("pin-5")
            assertEquals(false, isThere("Delete profile"))
            pressBack()
            waitFor { onAllNodes(hasTestTag("pin-panel")).fetchSemanticsNodes().isEmpty() }
            pressPerson("profile-2")
            waitForTag("nav-profile")

            pressPerson("nav-profile")
            waitForTag("switch-1")
            pressPerson("switch-1")
            waitUntilFocused("pin-5")
            // The arrows only work in the window of the app here, not in a panel.
            onNodeWithTag("pin-delete-profile").requestFocus()
            waitUntilFocused("pin-delete-profile")
            pressFocused(Key.Enter)
            waitForText("Delete Mia?")
            waitFor { onAllNodes(hasTestTag("pin-panel")).fetchSemanticsNodes().isEmpty() }
            // The focus is on "Cancel".
            pressFocused(Key.Enter)
            waitFor { !isThere("Delete Mia?") }
            assertEquals(listOf("Mia", "Jonas"), names)

            pressPerson("nav-profile")
            waitForTag("switch-1")
            pressPerson("switch-1")
            waitForTag("pin-delete-profile")
            press("pin-delete-profile")
            waitForText("Delete Mia?")
            click("Delete")
            waitFor { names == listOf("Jonas") }
            waitForText("Mia deleted")
            assertEquals("Jonas", store.profiles.value?.active?.name)
        }
    }

    @Test
    fun `who has a PIN does not delete another profile without its PIN`() {
        runApp(Phone, people = listOf("Mia", "Jonas")) {
            useTouch()
            store.setPin(ProfileId(1), "5528")
            store.setPin(ProfileId(2), "1234")
            store.enter(ProfileId(2), "1234")
            waitForTag("nav-profile")
            pressPerson("nav-profile")
            waitForTag("switch-1")
            pressPerson("switch-1")
            waitForTag("pin-panel")
            assertEquals(false, isThere("Delete profile"))
        }
    }
}
