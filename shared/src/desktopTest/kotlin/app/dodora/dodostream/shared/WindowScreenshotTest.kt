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

/** Shows the app on TV, tablet and phone and compares each with its reviewed image. */
@OptIn(ExperimentalTestApi::class)
abstract class WindowScreenshotTest : AppTest() {
    @AfterTest
    fun restoreLocale() = Locale.setDefault(DeviceLocale)

    protected val collectionFixture = CollectionFixture()

    override val addons by lazy {
        ScriptedAddons(
            listOf(
                LineUps.main(),
                LineUps.overlap(),
                LineUps.streams(),
                Cinema.addon(
                    isAnime = withAnime,
                    hasImdbIds = withTrakt,
                    isRich = withRich,
                    isExtended = { withExtended },
                    seasonPosters = { seasonPosters },
                ),
                Cinema.trakt(),
                Cinema.similar(),
            ) +
                StreamAddons.all() + StreamAddons.chorus() + StreamAddons.reef(NOW_MILLIS) + listOf(collectionFixture.addon),
        )
    }

    protected var withCollection = false

    /** Home has something to show; everywhere else it only stands behind what the picture is about. */
    protected var withCinema = false
    protected var withStreams = false

    /** With [withStreams], an add-on that says enough about its streams for every filter. */
    protected var withExtendedStreams = false

    /** A series of the cinema says all an extended add-on can. */
    protected var withRich = false

    /** It has named seasons, people with roles and facts about episodes. */
    protected var withExtended = false

    /** The series of the cinema has posters of its seasons. */
    protected var seasonPosters = Cinema.SeasonPosters.None

    /** Another add-on lists similar titles. */
    protected var withSimilar = false

    /** The series of the cinema are anime, so the player asks about AniSkip. */
    protected var withAnime = false
    protected var withSubtitles = false

    /** Titles have an IMDb ID, so the page of a title offers more from Trakt. */
    protected var withTrakt = false
    protected var asksTrakt: Boolean? = null
    override val traktClientId: String? get() = if (withTrakt) "app" else null
    protected var withMyList = false
    protected var withHistory = false
    protected var withDownloads = false

    override suspend fun prepare() {
        useScriptedPhone()
        if (withCollection) install(ProfileId(1), "collection")
        if (!withCinema) return
        val koin = GlobalContext.get()
        install(ProfileId(1), "cinema")
        if (withSimilar) install(ProfileId(1), "likes")
        asksTrakt?.let { koin.get<SettingsStore>().setAsksTrakt(it) }
        if (withStreams) install(ProfileId(1), *StreamAddons.all().map { it.name }.toTypedArray())
        if (withExtendedStreams) install(ProfileId(1), "reef")
        if (withSubtitles) {
            install(ProfileId(1), "chorus")
            koin.get<ProfileStore>().load()
            koin.get<SettingsStore>().changePlayback {
                PlaybackSettings(startsFirstStream = false, audioLanguages = listOf("en"), subtitleLanguages = listOf("en"))
            }
        }
        if (withDownloads) Cinema.fillDownloads(ProfileId(1), koin.get(), koin.get(), downloads.directory)
        if (withHistory) {
            Cinema.fillHistory(ProfileId(1), koin.get(), koin.get(), NOW_MILLIS)
        } else if (withMyList) {
            Cinema.fillMyList(ProfileId(1), koin.get(), koin.get(), NOW_MILLIS)
        } else {
            Cinema.watch(ProfileId(1), koin.get(), koin.get(), NOW_MILLIS)
        }
    }

    protected fun SkikoComposeUiTest.openSettings(
        window: Window,
        page: String,
    ) {
        if (window.touch) useTouch() else useRemote()
        press("${window.chrome}-settings")
        waitForTag("settings-$page")
        press("settings-$page")
        waitForTag("settings-$page-page")
    }

    /** From Home to the first anime, where the picture waits for the answer. */
    protected fun SkikoComposeUiTest.openAniSkipQuestion(size: Size) {
        waitForTag("hero-action")
        if (size == Tv) useRemote() else useTouch()
        openCard(if (size == Tv) "hero-details" else "hero-action-1")
        waitForText("Resume S2 E4 · 18 min left")
        press("details-action")
        waitForText("Lantern\n4K HDR")
        click("Lantern\n4K HDR")
        waitForTag("aniskip-question")
        rest()
    }

    protected fun onEveryWindow(
        name: String,
        channel: AppChannel = AppChannel.Dev,
        people: List<String> = listOf("Mia"),
        touch: Boolean = true,
        prepare: suspend SkikoComposeUiTest.(window: Window) -> Unit,
    ) = onWindows(Windows.filter { touch || !it.touch }, name, channel, people, prepare)

    /** Without the TV, which has no downloads. */
    protected fun onTravellingWindows(
        name: String,
        prepare: suspend SkikoComposeUiTest.(window: Window) -> Unit,
    ) = onWindows(Windows.filter { it.size != Tv }, name, prepare = prepare)

    protected fun onWindows(
        windows: List<Window>,
        name: String,
        channel: AppChannel = AppChannel.Dev,
        people: List<String> = listOf("Mia"),
        prepare: suspend SkikoComposeUiTest.(window: Window) -> Unit,
    ) {
        windows.forEach { window ->
            runApp(window.size, channel, density = SCREENSHOT_DENSITY, people = people) {
                prepare(window)
                assertScreenshot("${window.name}/$name")
            }
            forgetEverything()
        }
    }

    protected fun SkikoComposeUiTest.pressKeys(
        key: Key,
        times: Int = 1,
    ) = repeat(times) {
        pressKey(key)
        waitForIdle()
    }

    /** Long enough on one card for the stage to show it. */
    protected fun SkikoComposeUiTest.rest() {
        mainClock.advanceTimeBy(2_000)
        waitForIdle()
    }

    protected class Window(
        val name: String,
        val size: Size,
        val chrome: String,
    ) {
        val touch get() = size == Phone
    }

    protected companion object {
        const val SCREENSHOT_DENSITY = 2f
        val Windows = listOf(Window("tv", Tv, "nav"), Window("tablet", TabletLandscape, "nav"), Window("phone", Phone, "tab"))
    }
}
