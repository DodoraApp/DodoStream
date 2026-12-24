package app.dodora.dodostream.shared

import androidx.compose.ui.input.key.Key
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
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.requestFocus
import app.dodora.dodostream.core.data.profile.ProfileStore
import app.dodora.dodostream.core.model.ProfileId
import org.koin.core.context.GlobalContext
import org.koin.core.context.stopKoin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The PIN of a profile, with the remote and with a finger. */
@OptIn(ExperimentalTestApi::class)
class ProfilePinTest : AppTest() {
    private val store get() = GlobalContext.get().get<ProfileStore>()
    private val active get() = store.profiles.value?.active

    /** The panel is a window of its own, so the key goes to whatever has the focus. */
    private fun ComposeUiTest.pressFocused(key: Key) {
        onAllNodes(isFocused()).onLast().performKeyInput {
            keyDown(key)
            advanceEventTime(KEY_PRESS_MILLIS)
            keyUp(key)
        }
        waitForIdle()
    }

    private fun ComposeUiTest.typePin(pin: String) = pin.forEach { pressFocused(NumberKeys.getValue(it)) }

    private fun ComposeUiTest.tap(tag: String) {
        onNodeWithTag(tag).performTouchInput { click() }
        waitForIdle()
    }

    private fun ComposeUiTest.tapPin(pin: String) = pin.forEach { tap("pin-$it") }

    private fun ComposeUiTest.waitFor(condition: () -> Boolean) {
        waitUntil(timeoutMillis = PATIENCE_MILLIS) { condition() }
        waitForIdle()
    }

    private fun ComposeUiTest.waitForNo(tag: String) = waitFor { onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isEmpty() }

    private fun ComposeUiTest.tapPerson(tag: String) {
        onNode((hasTestTag(tag) or hasAnyAncestor(hasTestTag(tag))) and hasClickAction()).performTouchInput { click() }
        waitForIdle()
    }

    @Test
    fun `with the remote a PIN is set, asked for at the next start, and removed`() {
        runApp(Tv) {
            useRemote()
            press("nav-settings")
            waitForTag("settings-profile")
            press("settings-profile")
            waitForTag("profile-pin")
            onNodeWithTag("profile-pin").requestFocus()
            pressFocused(Key.Enter)
            // The remote starts in the middle; the number keys work as well.
            waitUntilFocused("pin-5")
            repeat(2) { pressFocused(Key.Enter) }
            typePin("28")
            waitForText("Repeat the PIN")
            typePin("5529")
            waitForText("The PINs do not match. Choose one again.")
            repeat(2) {
                typePin("551")
                pressFocused(Key.Backspace)
                typePin("28")
            }
            waitForNo("pin-panel")
            assertEquals(true, active?.locked)
            waitUntilFocused("profile-pin")
        }
        stopKoin()
        runApp(Tv) {
            useRemote()
            waitForTag("profile-picker")
            assertNull(active)
            waitUntilFocused("profile-1")
            pressFocused(Key.Enter)
            waitUntilFocused("pin-5")
            typePin("1111")
            waitForText("Wrong PIN")
            typePin("5528")
            waitForTag("nav-settings")
            waitForNo("pin-panel")
            assertEquals("Mia", active?.name)

            press("nav-settings")
            waitForTag("settings-profile")
            press("settings-profile")
            waitForTag("profile-pin")
            onNodeWithTag("profile-pin").requestFocus()
            pressFocused(Key.Enter)
            // Nobody else changes it while the television is on.
            waitForText("PIN of Mia")
            waitUntilFocused("pin-5")
            typePin("5528")
            waitUntilFocused("pin-change")
            press("pin-remove")
            waitForNo("pin-panel")
            assertEquals(false, active?.locked)
            waitUntilFocused("profile-pin")
        }
    }

    @Test
    fun `with a finger the switcher asks for the PIN, and back leaves everything as it was`() {
        runApp(Phone, people = listOf("Mia", "Jonas")) { store.setPin(ProfileId(1), "5528") }
        stopKoin()
        runApp(Phone) {
            useTouch()
            tapPerson("profile-2")
            waitForTag("nav-profile")
            tapPerson("nav-profile")
            waitForTag("switch-1")
            tapPerson("switch-1")
            waitForTag("pin-panel")
            waitForNo("switch-1")
            tapPin("55")
            tap("pin-delete")
            pressBack()
            waitForNo("pin-panel")
            assertEquals("Jonas", active?.name)

            tapPerson("nav-profile")
            waitForTag("switch-1")
            tapPerson("switch-1")
            waitForTag("pin-panel")
            // What was typed before is gone.
            tapPin("5528")
            waitFor { active?.name == "Mia" }
            waitForNo("pin-panel")
            onNodeWithTag("tab-home").assertExists()
        }
    }

    @Test
    fun `after three wrong attempts the keys rest, also when the panel is opened again`() {
        runApp(Phone, people = listOf("Mia", "Jonas")) { store.setPin(ProfileId(1), "5528") }
        stopKoin()
        runApp(Phone) {
            useTouch()
            tapPerson("profile-1")
            waitForTag("pin-panel")
            repeat(2) {
                tapPin("1111")
                waitForText("Wrong PIN")
            }
            tapPin("1111")
            waitFor { onAllNodes(Pause).fetchSemanticsNodes().isNotEmpty() }
            pressBack()
            waitForNo("pin-panel")
            tapPerson("profile-1")
            waitForTag("pin-panel")
            waitFor { onAllNodes(Pause).fetchSemanticsNodes().isNotEmpty() }
            tapPin("5528")
            assertNull(active)

            repeat(35) { mainClock.advanceTimeBy(1_000) }
            waitFor { onAllNodes(Pause).fetchSemanticsNodes().isEmpty() }
            tapPin("5528")
            waitFor { active?.name == "Mia" }
        }
    }

    private companion object {
        val NumberKeys = mapOf('1' to Key.One, '2' to Key.Two, '5' to Key.Five, '8' to Key.Eight, '9' to Key.Nine)
        val Pause = hasText("Too many attempts", substring = true)
    }
}
