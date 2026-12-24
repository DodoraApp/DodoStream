package app.dodora.dodostream.shared.feature.tracks

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import androidx.compose.ui.unit.Density
import app.dodora.dodostream.core.designsystem.component.DodoPanel
import app.dodora.dodostream.core.designsystem.focus.DodoScreenFocus
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import app.dodora.dodostream.core.model.AddonId
import app.dodora.dodostream.shared.assertScreenshot
import kotlin.test.Test
import kotlin.test.assertEquals

/** The panel with a small host in place of the player: it does what the callbacks say. */
@OptIn(ExperimentalTestApi::class)
class TracksPanelTest {
    private lateinit var focus: FocusManager
    private lateinit var inputMode: InputModeManager
    private var state by mutableStateOf(TracksCast.full)
    private val retried = mutableListOf<AddonId>()

    private fun run(
        initial: TracksState,
        size: Size = Tv,
        density: Float = 1f,
        kind: TracksKind = TracksKind.Subtitles,
        block: suspend SkikoComposeUiTest.() -> Unit,
    ) {
        state = initial
        runSkikoComposeUiTest(size * density, Density(density)) {
            setContent {
                inputMode = LocalInputModeManager.current
                DodoTheme {
                    DodoPanel(onDismissRequest = {}) {
                        focus = LocalFocusManager.current
                        DodoScreenFocus {
                            TracksPanel(
                                kind = kind,
                                state = state,
                                onAudioChange = { state = state.copy(audioKey = it.key) },
                                onSubtitlesChange = { state = state.copy(subtitleKey = it?.key) },
                                onDelayChange = { state = state.copy(subtitleDelayMs = it) },
                                onRetry = { retried += it },
                            )
                        }
                    }
                }
            }
            runOnIdle { inputMode.requestInputMode(if (size == Tv) InputMode.Keyboard else InputMode.Touch) }
            if (size != Tv) runOnIdle { focus.clearFocus() }
            waitForIdle()
            block()
        }
    }

    private fun SkikoComposeUiTest.move(direction: FocusDirection) {
        runOnIdle { focus.moveFocus(direction) }
        waitForIdle()
    }

    private fun SkikoComposeUiTest.press(tag: String) {
        onNodeWithTag(tag).performSemanticsAction(SemanticsActions.OnClick)
        waitForIdle()
    }

    private fun SkikoComposeUiTest.scrollTo(tag: String) = onNodeWithTag("tracks-list").performScrollToNode(hasTestTag(tag))

    @Test
    fun `the sound is a panel of its own and starts at the one that plays`() =
        run(TracksCast.full, kind = TracksKind.Audio) {
            onNodeWithTag("tracks-audio-en").assertIsFocused().assertIsSelected()
            onNodeWithTag("tracks-off").assertDoesNotExist()
            assertScreenshot("tv/tracks-audio")
        }

    @Test
    fun `the remote starts at off while subtitles are off`() =
        run(TracksCast.full) {
            onNodeWithTag("tracks-off").assertIsFocused().assertIsSelected()
            onNodeWithTag("tracks-audio-en").assertDoesNotExist()
            assertScreenshot("tv/tracks")
        }

    @Test
    fun `the remote starts at the subtitles that are on, however far down`() {
        val key = TracksCast.fromAddon("es")
        run(TracksCast.full.copy(subtitleKey = key)) {
            onNodeWithTag("tracks-subtitles-$key").assertIsFocused().assertIsSelected()
        }
    }

    @Test
    fun `choosing a language takes the best file, opens the language and keeps the focus`() =
        run(TracksCast.full) {
            move(FocusDirection.Down)
            onNodeWithTag("tracks-subtitles-file:de").assertIsFocused()
            press("tracks-subtitles-file:de")
            assertEquals("file:de", state.subtitleKey)
            onNodeWithTag("tracks-subtitles-file:de").assertIsFocused().assertIsSelected()
            move(FocusDirection.Down)
            onNodeWithTag("tracks-subtitles-${TracksCast.fromAddon("de")}").assertIsFocused()
            assertScreenshot("tv/tracks-language")
        }

    @Test
    fun `showing the rest goes on where the line was`() =
        run(TracksCast.full.copy(subtitleKey = "file:de")) {
            repeat(5) { move(FocusDirection.Down) }
            onNodeWithTag("tracks-more-de").assertIsFocused()
            press("tracks-more-de")
            onNodeWithTag("tracks-subtitles-${TracksCast.fromAddon("de", 4)}").assertIsFocused()
        }

    @Test
    fun `the timing moves in steps and disappears with the subtitles`() =
        run(TracksCast.full.copy(subtitleKey = "file:de")) {
            repeat(2) { move(FocusDirection.Up) }
            repeat(3) { press("tracks-later") }
            onNodeWithTag("tracks-delay").assertTextEquals("0.75 s later")
            repeat(5) { press("tracks-earlier") }
            onNodeWithTag("tracks-delay").assertTextEquals("0.5 s earlier")
            assertEquals(-500, state.subtitleDelayMs)
            assertScreenshot("tv/tracks-timing")
            press("tracks-off")
            assertEquals(null, state.subtitleKey)
            onNodeWithTag("tracks-delay").assertDoesNotExist()
        }

    @Test
    fun `the timing can be reached with the remote`() =
        run(TracksCast.full.copy(subtitleKey = "file:de")) {
            repeat(2) { move(FocusDirection.Up) }
            val buttons = listOf("tracks-earlier", "tracks-later")
            assertEquals(1, buttons.count { onAllNodes(hasTestTag(it) and isFocused()).fetchSemanticsNodes().size == 1 })
        }

    @Test
    fun `answers that arrive late do not move the focus`() =
        run(TracksCast.full.copy(addons = listOf(TracksCast.loading), subtitleKey = "file:de")) {
            onNodeWithTag("tracks-subtitles-file:de").assertIsFocused()
            runOnIdle { state = state.copy(addons = listOf(TracksCast.answer(2, "Slow Boat", "ger", "dut", "ara"))) }
            waitForIdle()
            onNodeWithTag("tracks-subtitles-file:de").assertIsFocused()
        }

    @Test
    fun `an add-on that failed is named and can be asked again`() =
        run(TracksCast.full) {
            scrollTo("tracks-failed-3")
            assertScreenshot("tv/tracks-end")
            onNodeWithText("Try again").performSemanticsAction(SemanticsActions.OnClick)
            assertEquals(listOf(AddonId(3)), retried)
        }

    @Test
    fun `on a phone it is a sheet`() {
        val key = TracksCast.fromAddon("de", 1)
        run(TracksCast.full.copy(subtitleKey = key, subtitleDelayMs = 500, failedSubtitles = setOf(key)), Phone, density = 2f) {
            assertScreenshot("phone/tracks")
        }
    }

    private companion object {
        val Tv = Size(960f, 540f)
        val Phone = Size(412f, 892f)
    }
}
