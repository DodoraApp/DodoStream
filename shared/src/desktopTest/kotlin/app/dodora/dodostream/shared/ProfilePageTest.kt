package app.dodora.dodostream.shared

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.requestFocus
import app.dodora.dodostream.core.data.profile.ProfileStore
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.navigation_settings
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.settings.AppLanguage
import app.dodora.dodostream.shared.language.DeviceLocale
import app.dodora.dodostream.shared.language.setLocale
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.getString
import org.koin.core.context.GlobalContext
import org.koin.core.context.stopKoin
import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** The page Profile in the settings, with the remote and with a finger. */
@OptIn(ExperimentalTestApi::class)
class ProfilePageTest : AppTest() {
    private val store get() = GlobalContext.get().get<ProfileStore>()
    private val active get() = store.profiles.value?.active

    @AfterTest
    fun restoreLocale() = Locale.setDefault(DeviceLocale)

    private fun ComposeUiTest.pressAndWait(key: Key) {
        pressKey(key)
        waitForIdle()
    }

    private fun ComposeUiTest.tap(tag: String) {
        onNodeWithTag(tag).performTouchInput { click() }
        waitForIdle()
    }

    private fun ComposeUiTest.waitFor(condition: () -> Boolean) {
        waitUntil(timeoutMillis = PATIENCE_MILLIS) { condition() }
        waitForIdle()
    }

    private fun ComposeUiTest.openWithRemote() {
        useRemote()
        press("nav-settings")
        waitForTag("settings-profile")
        onNodeWithTag("settings-profile").requestFocus()
        pressKey(Key.Enter)
        waitUntilFocused("profile-edit")
    }

    private fun ComposeUiTest.openWithFinger() {
        useTouch()
        tap("tab-settings")
        waitForTag("settings-profile")
        tap("settings-profile")
        waitForTag("profile-edit")
    }

    @Test
    fun `with the remote name, avatar, theme and language are changed`() {
        runApp(Tv) {
            openWithRemote()
            pressKey(Key.Enter)
            waitUntilFocused("profile-form-name")
            field("profile-form-name").assertTextContains("Mia")
            field("profile-form-name").performTextReplacement("Mia Maria")
            onNode(hasAnyAncestor(hasTestTag("profile-form-avatar")) and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick)
            waitForTag("avatar-symbol-rocket")
            press("avatar-symbol-rocket")
            pressBack()
            press("profile-form-confirm")
            waitUntilFocused("profile-edit")
            assertEquals("Mia Maria" to "rocket:green", active?.name to active?.avatar?.key)

            pressAndWait(Key.DirectionDown)
            waitUntilFocused("profile-theme")
            pressKey(Key.Enter)
            waitUntilFocused("profile-theme-0")
            // Arrow keys reach only the page here, not the window of a panel.
            press("profile-theme-1")
            waitFor { active?.theme == "sapphire" }
            // The panel closes with the choice, and focus is back on its row.
            waitUntilFocused("profile-theme")
            onNodeWithTag("profile-theme").assertTextContains("Sapphire")

            pressAndWait(Key.DirectionDown)
            waitUntilFocused("profile-language")
            pressKey(Key.Enter)
            waitUntilFocused("profile-language-0")
            press("profile-language-2")
            waitForText("Farbschema")
            waitUntilFocused("profile-language")
            onNodeWithTag("profile-language").assertTextContains("Deutsch")
            pressBack()
            waitUntilFocused("settings-profile")
            waitForText("Einstellungen")
        }
        stopKoin()
        runApp(Tv) {
            openWithRemote()
            waitForText("Farbschema")
            onNodeWithTag("profile-theme").assertTextContains("Saphir")
            press("profile-language")
            waitUntilFocused("profile-language-2")
            onNodeWithTag("profile-language-2").assertIsSelected()
        }
    }

    @Test
    fun `the last of the many languages is in view when the choice opens`() =
        runApp(Tv) {
            store.setLanguage(ProfileId(1), AppLanguage.entries.last())
            openWithRemote()
            onNodeWithTag("profile-language").requestFocus()
            pressKey(Key.Enter)
            waitUntilFocused("profile-language-${AppLanguage.entries.size}")
            onNodeWithTag("profile-language-${AppLanguage.entries.size}").assertIsDisplayed().assertIsSelected()
            // Back leaves everything as it was.
            pressBack()
            waitUntilFocused("profile-language")
            assertEquals(AppLanguage.entries.last(), active?.language)
        }

    private fun ComposeUiTest.choose(
        row: String,
        index: Int,
    ) {
        tap(row)
        waitForTag("$row-options")
        onNodeWithTag("$row-options").performScrollToIndex(index)
        tap("$row-$index")
        waitUntil(timeoutMillis = PATIENCE_MILLIS) { onAllNodes(hasTestTag("$row-options")).fetchSemanticsNodes().isEmpty() }
    }

    @Test
    fun `with a finger, and leaving the editor keeps the old name`() =
        runApp(Phone) {
            openWithFinger()
            tap("profile-edit")
            waitForTag("profile-form")
            field("profile-form-name").performTextReplacement("Nobody")
            pressBack()
            waitForTag("profile-edit")
            assertEquals("Mia", active?.name)
            choose("profile-theme", 3)
            waitFor { active?.theme == "ember" }
            // The default is not stored.
            choose("profile-theme", 0)
            waitFor { active?.theme == null }
            choose("profile-language", 3)
            waitForText("Excluir perfil")
            choose("profile-language", 4)
            waitForText("Eliminar perfil")
            choose("profile-language", 0)
            waitForText("Language")
            assertEquals(null, active?.language)
        }

    @Test
    fun `each Portuguese region gets its texts, from the device and from the choice in the profile`() {
        fun settings() = runBlocking { getString(Res.string.navigation_settings) }
        for ((region, expected) in listOf("pt-BR" to "Configurações", "pt-PT" to "Definições", "pt-AO" to "Definições")) {
            Locale.setDefault(Locale.forLanguageTag(region))
            assertEquals(expected, settings(), "device in $region")
        }
        for ((language, expected) in listOf(AppLanguage.BrazilianPortuguese to "Configurações", AppLanguage.Portuguese to "Definições")) {
            setLocale(language.code)
            assertEquals(expected, settings(), "chosen ${language.code}")
        }
    }

    @Test
    fun `theme and language belong to one person, and the picker has those of the last one`() {
        runApp(Phone, people = listOf("Mia", "Jonas")) {
            store.setLanguage(ProfileId(2), AppLanguage.German)
            waitForText("Wer schaut?")
            store.choose(ProfileId(1))
            waitForTag("tab-settings")
            tap("tab-settings")
            waitForText("Settings")
            store.choose(ProfileId(2))
            waitFor { active?.id == ProfileId(2) }
            tap("tab-settings")
            waitForText("Einstellungen")
        }
        stopKoin()
        runApp(Phone) {
            waitForText("Wer schaut?")
            onNode(hasTestTag("profile-picker")).assertExists()
        }
    }
}
