package app.dodora.dodostream.shared

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.requestFocus
import app.dodora.dodostream.core.data.profile.ProfileStore
import app.dodora.dodostream.core.data.settings.SettingsStore
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.settings.PlaybackSettings
import app.dodora.dodostream.core.model.settings.SubtitlePosition
import app.dodora.dodostream.core.model.settings.SubtitlePreset
import app.dodora.dodostream.core.model.settings.SubtitleSize
import app.dodora.dodostream.core.model.settings.SubtitleStyle
import app.dodora.dodostream.core.model.settings.SubtitleTextColor
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.koin.core.context.GlobalContext
import kotlin.test.Test
import kotlin.test.assertEquals

/** The settings pages Playback and Subtitles, with the remote and with a finger. */
@OptIn(ExperimentalTestApi::class)
class SettingsTest : AppTest() {
    override val startsFirstStream = true
    private val settings get() = GlobalContext.get().get<SettingsStore>()

    private fun ComposeUiTest.waitForPlayback(expected: PlaybackSettings) {
        waitUntil(timeoutMillis = PATIENCE_MILLIS) { runBlocking { settings.playback.first() } == expected }
        waitForIdle()
    }

    private fun ComposeUiTest.waitForStyle(expected: SubtitleStyle) {
        waitUntil(timeoutMillis = PATIENCE_MILLIS) { runBlocking { settings.subtitleStyle.first() } == expected }
        waitForIdle()
    }

    private fun ComposeUiTest.pressAndWait(key: Key) {
        pressKey(key)
        waitForIdle()
    }

    private fun ComposeUiTest.tap(tag: String) {
        onNodeWithTag(tag).performTouchInput { click() }
        waitForIdle()
    }

    @Test
    fun `with the remote playback is set up from top to bottom`() =
        runApp(Tv) {
            useRemote()
            press("nav-settings")
            waitForTag("settings-playback")
            onNodeWithTag("settings-playback").requestFocus()
            pressKey(Key.Enter)
            waitUntilFocused("playback-first-stream")
            onNodeWithTag("playback-first-stream").assertIsOn()
            pressKey(Key.Enter)
            waitForPlayback(PlaybackSettings(startsFirstStream = false))
            onNodeWithTag("playback-first-stream").assertIsOff()

            pressAndWait(Key.DirectionDown)
            waitUntilFocused("playback-audio")
            pressKey(Key.Enter)
            waitUntilFocused("language-device")
            // Arrow keys reach only the page here, not the window of a panel.
            addLanguage("en")
            waitForPlayback(PlaybackSettings(false, audioLanguages = listOf("en")))
            waitUntilFocused("language-en")
            onNodeWithTag("language-device").assertIsNotSelected()
            addLanguage("ja")
            waitForPlayback(PlaybackSettings(false, audioLanguages = listOf("en", "ja")))
            waitUntilFocused("language-ja")
            pressBack()
            waitUntilFocused("playback-audio")
            waitForText("English, Japanese")

            pressAndWait(Key.DirectionDown)
            waitUntilFocused("playback-subtitles")
            pressBack()
            waitUntilFocused("settings-playback")
        }

    @Test
    fun `what belongs to the device stays the same for every profile`() =
        runApp(Tv, people = listOf("Mia")) {
            useRemote()
            press("nav-settings")
            waitForTag("settings-device-playback")
            onNodeWithTag("settings-device-playback").requestFocus()
            pressKey(Key.Enter)
            waitUntilFocused("playback-frame-rate")
            // A TV starts with it, a phone does not.
            waitForIdle()
            onNodeWithTag("playback-frame-rate").assertIsOn()
            pressKey(Key.Enter)
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { runBlocking { !settings.matchesFrameRate.first() } }
            pressAndWait(Key.DirectionDown)
            waitUntilFocused("playback-tunnel")
            pressBack()
            waitUntilFocused("settings-device-playback")
            pressAndWait(Key.DirectionDown)
            waitUntilFocused("settings-online")
            pressKey(Key.Enter)
            // This build cannot ask Trakt, so its switch is missing.
            waitUntilFocused("online-introdb")
            onNodeWithTag("online-introdb").assertIsOff()
            pressKey(Key.Enter)
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { runBlocking { settings.asksIntroDb.first() } }
            pressAndWait(Key.DirectionDown)
            waitUntilFocused("online-aniskip")
            onNodeWithTag("online-aniskip").assertIsOff()
            pressKey(Key.Enter)
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { runBlocking { settings.asksAniSkip.first() == true } }
            pressBack()
            waitUntilFocused("settings-online")
            pressAndWait(Key.DirectionDown)
            waitUntilFocused("settings-about")
        }

    @Test
    fun `subtitles can be off, and a language turns them on again`() =
        runApp(Phone) {
            useTouch()
            tap("tab-settings")
            waitForTag("settings-playback")
            tap("settings-playback")
            waitForTag("playback-subtitles")
            onNodeWithTag("playback-subtitles").performScrollTo()
            tap("playback-subtitles")
            waitForTag("language-off")
            tap("language-off")
            waitForPlayback(PlaybackSettings(subtitleLanguages = null))
            onNodeWithTag("language-off").assertIsSelected()
            addLanguage("en")
            waitForPlayback(PlaybackSettings(subtitleLanguages = listOf("en")))
            onNodeWithTag("language-off").assertIsNotSelected()
            // Without any language the device decides again.
            tap("language-en")
            chooseItem("Remove")
            waitForPlayback(PlaybackSettings())
            onNodeWithTag("language-device").assertIsSelected()
        }

    @Test
    fun `the languages show their order, which a finger and the menu change`() =
        runApp(Phone) {
            useTouch()
            tap("tab-settings")
            waitForTag("settings-playback")
            tap("settings-playback")
            waitForTag("playback-audio")
            tap("playback-audio")
            waitForTag("language-add")
            listOf("en", "ja", "de").forEach {
                addLanguage(it)
                waitForTag("language-$it")
            }
            waitForPlayback(PlaybackSettings(audioLanguages = listOf("en", "ja", "de")))
            onNodeWithTag("language-handle-de", useUnmergedTree = true).performTouchInput {
                down(center)
                repeat(20) { moveBy(Offset(0f, -12f)) }
                up()
            }
            waitForPlayback(PlaybackSettings(audioLanguages = listOf("de", "en", "ja")))
            tap("language-en")
            chooseItem("Remove")
            waitForPlayback(PlaybackSettings(audioLanguages = listOf("de", "ja")))
        }

    private fun ComposeUiTest.addLanguage(code: String) {
        press("language-add")
        waitForTag("more-languages")
        onNodeWithTag("more-languages").performScrollToNode(hasTestTag("add-language-$code"))
        press("add-language-$code")
        waitForTag("language-$code")
        waitForIdle()
    }

    private fun ComposeUiTest.chooseItem(text: String) {
        waitForText(text)
        click(text)
    }

    @Test
    fun `with the remote subtitles get another look, and a preset takes it back`() =
        runApp(Tv) {
            useRemote()
            press("nav-settings")
            waitForTag("settings-subtitles")
            onNodeWithTag("settings-subtitles").requestFocus()
            pressKey(Key.Enter)
            waitUntilFocused("subtitles-preset-0")
            pressAndWait(Key.DirectionRight)
            pressKey(Key.Enter)
            waitForStyle(SubtitleStyle(SubtitlePreset.Box))
            pressAndWait(Key.DirectionDown)
            // Focus enters on what is chosen, not on what happens to lie below.
            waitUntilFocused("subtitles-size-1")
            pressAndWait(Key.DirectionRight)
            pressKey(Key.Enter)
            waitForStyle(SubtitleStyle(SubtitlePreset.Box, SubtitleSize.Large))
            pressAndWait(Key.DirectionDown)
            waitUntilFocused("subtitles-advanced")
            pressAndWait(Key.Enter)
            pressAndWait(Key.DirectionDown)
            waitUntilFocused("subtitles-position-1")
            pressAndWait(Key.DirectionDown)
            waitUntilFocused("subtitles-font-0")
            pressAndWait(Key.DirectionDown)
            waitUntilFocused("subtitles-text-color-0")
            repeat(2) { pressAndWait(Key.DirectionRight) }
            pressKey(Key.Enter)
            waitForStyle(SubtitleStyle(SubtitlePreset.Box, SubtitleSize.Large).copy(textColor = SubtitleTextColor.Yellow))
            onNodeWithTag("subtitles-preset-1").assertIsNotSelected()

            repeat(5) { pressAndWait(Key.DirectionUp) }
            waitUntilFocused("subtitles-preset-1")
            pressKey(Key.Enter)
            waitForStyle(SubtitleStyle(SubtitlePreset.Box, SubtitleSize.Large))
            onNodeWithTag("subtitles-preset-1").assertIsSelected()
            pressBack()
            waitUntilFocused("settings-subtitles")
        }

    @Test
    fun `a finger changes the look for one profile only`() =
        runApp(Phone, people = listOf("Mia", "Jonas")) {
            val profiles = GlobalContext.get().get<ProfileStore>()
            runBlocking { profiles.choose(ProfileId(1)) }
            waitForTag("tab-settings")
            useTouch()
            tap("tab-settings")
            waitForTag("settings-subtitles")
            tap("settings-subtitles")
            waitForTag("subtitles-preset-3")
            tap("subtitles-preset-3")
            tap("subtitles-advanced")
            onNodeWithTag("subtitles-position-2").performScrollTo()
            tap("subtitles-position-2")
            waitForStyle(SubtitleStyle(SubtitlePreset.Cinema, position = SubtitlePosition.High))
            onNodeWithTag("subtitles-background-color-0").assertDoesNotExist()
            runBlocking { profiles.choose(ProfileId(2)) }
            assertEquals(SubtitleStyle(), runBlocking { settings.subtitleStyle.first() })
        }
}
