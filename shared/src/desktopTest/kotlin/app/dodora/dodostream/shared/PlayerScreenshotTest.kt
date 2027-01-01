package app.dodora.dodostream.shared

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasRequestFocusAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.swipeLeft
import app.dodora.dodostream.core.data.addons.AddonStore
import app.dodora.dodostream.core.data.db.UserStore
import app.dodora.dodostream.core.data.home.HomeLayoutStore
import app.dodora.dodostream.core.data.library.JournalRepository
import app.dodora.dodostream.core.data.platform.AppChannel
import app.dodora.dodostream.core.data.profile.ProfileStore
import app.dodora.dodostream.core.data.settings.SettingsStore
import app.dodora.dodostream.core.data.testing.LineUps
import app.dodora.dodostream.core.data.testing.ScriptedAddons
import app.dodora.dodostream.core.model.AddonId
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.attempts.StreamFailure
import app.dodora.dodostream.core.model.chapters.ChapterMark
import app.dodora.dodostream.core.model.rules.HomeRowId
import app.dodora.dodostream.core.model.settings.AppLanguage
import app.dodora.dodostream.core.model.settings.PlaybackSettings
import app.dodora.dodostream.core.model.tracks.AudioTrack
import app.dodora.dodostream.core.model.tracks.DynamicRange
import app.dodora.dodostream.core.model.tracks.PictureFormat
import app.dodora.dodostream.core.model.tracks.SubtitleOption
import app.dodora.dodostream.shared.feature.player.SimulatedStream
import app.dodora.dodostream.shared.language.DeviceLocale
import kotlinx.coroutines.flow.first
import org.koin.core.context.GlobalContext
import org.koin.core.context.stopKoin
import java.awt.image.BufferedImage
import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** How the player looks. */
@OptIn(ExperimentalTestApi::class)
class PlayerScreenshotTest : WindowScreenshotTest() {
    @Test
    fun `the player with its controls and while it looks for a stream that plays`() {
        // The player shows the time of day.
        stoppedAt = NOW_MILLIS
        withCinema = true
        withStreams = true
        videos["https://files.test/2160"] = SimulatedStream.Fails(StreamFailure.Refused)
        videos["https://files.test/1080"] =
            SimulatedStream.Plays(
                pictureAfterMs = 3_000,
                chapters =
                    listOf("Intro" to 0L, "The Signal" to 90L, "Low Water" to 1_100L, "The Longest Wave" to 3_600L, "Credits" to 6_900L)
                        .map { (title, second) -> ChapterMark(second * 1_000, title = title) },
            )
        listOf("tv" to Tv, "phone" to PhoneLandscape).forEach { (name, size) ->
            forgetEverything()
            engines.clear()
            runApp(size, density = SCREENSHOT_DENSITY) {
                waitForTag("hero-action")
                if (name == "tv") useRemote() else useTouch()
                openCard(if (name == "tv") "hero-details" else "hero-action-1")
                waitForText("Resume S2 E4 · 18 min left")
                press("details-action")
                waitForText("Lantern\n4K HDR")
                click("Lantern\n4K HDR")
                waitUntil(timeoutMillis = PATIENCE_MILLIS) { engines.lastOrNull()?.opened?.size == 2 }
                waitForText("Stream 2")
                assertScreenshot("$name/player-opening")
                waitUntil(timeoutMillis = PATIENCE_MILLIS) {
                    engines
                        .last()
                        .state.value.isMoving
                }
                val engine = engines.last()
                // In this order, because pausing saves the position.
                engine.seekTo(1_234_000)
                engine.pause()
                waitForTag("player-picture")
                if (name == "tv") {
                    waitUntilFocused("player-picture")
                    pressKey(Key.DirectionUp)
                } else {
                    onNodeWithTag("player-picture").performTouchInput { click(center) }
                }
                waitForTag("player-bar")
                rest()
                if (name == "tv") {
                    pressKey(Key.DirectionUp)
                    waitUntilFocused("player-bar")
                    rest()
                }
                assertScreenshot("$name/player-controls")
                if (name == "tv") {
                    for (button in listOf("captions", "back", "play", "forward", "episodes", "next", "streams", "more")) {
                        onNode(hasClickAction() and (hasTestTag("player-$button") or hasAnyAncestor(hasTestTag("player-$button"))))
                            .requestFocus()
                        rest()
                        assertScreenshot("$name/player-focus-$button")
                    }
                }
                onNode(hasClickAction() and hasAnyAncestor(hasTestTag("player-more"))).performSemanticsAction(SemanticsActions.OnClick)
                waitForText("Fill screen")
                rest()
                assertScreenshot("$name/player-more")
                click("Fill screen")
                rest()
                assertScreenshot("$name/player-fill")
                chooseMore("Show whole picture")
                chooseMore("Statistics")
                waitForTag("player-statistics-values")
                rest()
                assertScreenshot("$name/player-statistics")
                chooseMore("Statistics")
                rest()
                press("player-episodes")
                waitForTag("episodes-list")
                if (name == "tv") waitUntilFocused("episodes-s2e4")
                // The position is saved beside the picture.
                waitForText("1 h 40 min left")
                rest()
                assertScreenshot("$name/player-episodes")
                pressBack()
                pressBack()
                engine.seekTo(20_000)
                waitForTag("player-skip")
                if (name == "tv") waitUntilFocused("player-skip")
                rest()
                assertScreenshot("$name/player-skip")
                engine.seekTo(6_902_000)
                waitForTag("player-next-now")
                if (name == "tv") waitUntilFocused("player-next-now")
                rest()
                assertScreenshot("$name/player-next")
            }
        }
    }

    @Test
    fun `the question about AniSkip at the first anime`() {
        stoppedAt = NOW_MILLIS
        withCinema = true
        withStreams = true
        withAnime = true
        listOf("tv" to Tv, "phone" to PhoneLandscape).forEach { (name, size) ->
            forgetEverything()
            runApp(size, density = SCREENSHOT_DENSITY) {
                openAniSkipQuestion(size)
                assertScreenshot("$name/player-aniskip")
            }
        }
    }

    @Test
    fun `sound and subtitles over the player`() {
        stoppedAt = NOW_MILLIS
        withCinema = true
        withStreams = true
        withSubtitles = true
        videos["https://files.test/2160"] =
            SimulatedStream.Plays(
                audio =
                    listOf(
                        AudioTrack.of("de", "ger", "Surround 5.1", isDefault = true, channels = 6),
                        AudioTrack.of("fr", "fre", channels = 2),
                    ),
                subtitles = listOf(SubtitleOption.inFile("de", "ger")),
                // The television shows nothing of it.
                format = PictureFormat(3840, 1600, DynamicRange.DolbyVision),
            )
        listOf("tv" to Tv, "phone-landscape" to PhoneLandscape, "phone" to Phone).forEach { (name, size) ->
            forgetEverything()
            engines.clear()
            runApp(size, density = SCREENSHOT_DENSITY) {
                waitForTag("hero-action")
                if (name == "tv") useRemote() else useTouch()
                openCard(if (name == "tv") "hero-details" else "hero-action-1")
                waitForText("Resume S2 E4 · 18 min left")
                press("details-action")
                waitForText("Lantern\n4K HDR")
                click("Lantern\n4K HDR")
                waitForText("The sea was calm that night.")
                engines.last().pause()
                if (name == "phone-landscape") {
                    waitForTag("player-start-info")
                    rest()
                    assertScreenshot("$name/player-start-info")
                }
                if (name == "tv") {
                    waitUntilFocused("player-picture")
                    pressKey(Key.DirectionUp)
                } else {
                    onNodeWithTag("player-picture").performTouchInput { click(center) }
                }
                waitForTag("player-bar")
                rest()
                assertScreenshot("$name/player-subtitles")
                press("player-captions")
                waitForTag("tracks-list")
                rest()
                assertScreenshot("$name/player-tracks")
                pressBack()
                press("player-audio")
                waitForTag("tracks-list")
                rest()
                assertScreenshot("$name/player-audio")
            }
        }
    }
}
