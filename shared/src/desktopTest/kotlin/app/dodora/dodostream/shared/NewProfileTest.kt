package app.dodora.dodostream.shared

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTextInput
import app.dodora.dodostream.core.data.testing.LineUps
import app.dodora.dodostream.core.model.ProfileId
import kotlin.test.Test
import kotlin.test.assertEquals

/** The pages of one more profile, by touch. */
@OptIn(ExperimentalTestApi::class)
class NewProfileTest : AppTest() {
    override val addons = LineUps.normal()

    override suspend fun prepare() = install(ProfileId(1), "main")

    @Test
    fun `back leads out of both pages of a new profile`() =
        runApp(Phone) {
            useTouch()
            waitForTag("nav-profile")
            press("nav-profile")
            waitForTag("switch-add")
            press("switch-add")
            waitForTag("profile-form")
            field("profile-form-name").performTextInput("Jonas")
            press("profile-form-confirm")
            waitForTag("profile-addons")
            pressBack()
            waitForTag("profile-form")
            onNodeWithTag("profile-addons").assertDoesNotExist()
            pressBack()
            waitForTag("switch-add")
            onNodeWithTag("profile-form").assertDoesNotExist()
            pressBack()
            waitUntil(timeoutMillis = 5_000) { onAllNodes(hasTestTag("switch-add")).fetchSemanticsNodes().isEmpty() }
            assertEquals(0, exits)
        }

    @Test
    fun `the arrow leads out of both pages of a new profile`() =
        runApp(Phone) {
            useTouch()
            waitForTag("nav-profile")
            press("nav-profile")
            waitForTag("switch-add")
            press("switch-add")
            waitForTag("form-back")
            field("profile-form-name").performTextInput("Jonas")
            press("profile-form-confirm")
            waitForTag("profile-addons")
            press("form-back")
            waitForTag("profile-form")
            waitUntil(timeoutMillis = 5_000) { onAllNodes(hasTestTag("form-back")).fetchSemanticsNodes().size == 1 }
            press("form-back")
            waitUntil(timeoutMillis = 5_000) { onAllNodes(hasTestTag("form-back")).fetchSemanticsNodes().isEmpty() }
            assertEquals(0, exits)
        }
}
