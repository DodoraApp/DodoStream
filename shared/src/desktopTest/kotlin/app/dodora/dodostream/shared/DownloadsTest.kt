package app.dodora.dodostream.shared

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import app.dodora.dodostream.core.data.profile.ProfileStore
import app.dodora.dodostream.core.data.testing.FakeFiles
import app.dodora.dodostream.core.data.testing.ScriptedAddons
import app.dodora.dodostream.core.data.testing.ServedFile
import app.dodora.dodostream.core.model.ProfileId
import org.koin.core.context.GlobalContext
import org.koin.core.context.stopKoin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** From the page of a title to a file on the device and back to the picture. */
@OptIn(ExperimentalTestApi::class)
class DownloadsTest : AppTest() {
    private val server = FakeFiles("1080" to ServedFile(ByteArray(FILE_BYTES)), "720" to ServedFile(ByteArray(FILE_BYTES)))
    private val reel =
        StreamAddons.addon("reel") {
            listOf(StreamAddons.stream("Reel", null, "live/index.m3u8"))
        }

    /** Two episodes of the second season are missing in its group. */
    private val tide =
        StreamAddons.addon("tide") { video ->
            val group = if (video.endsWith("2.2") || video.endsWith("2.3")) "ebb" else "tide"
            listOf(StreamAddons.stream("Tide\n$group", null, "1080", group))
        }
    override val addons = ScriptedAddons(listOf(Cinema.addon(hasStreams = { false }), StreamAddons.lantern(), reel, tide), files = server)

    private var isPrepared = false

    override suspend fun prepare() {
        if (isPrepared) return
        isPrepared = true
        val koin = GlobalContext.get()
        install(ProfileId(1), "cinema", "lantern", "reel", "tide")
        Cinema.watch(ProfileId(1), koin.get(), koin.get(), NOW_MILLIS)
    }

    @Test
    fun `a downloaded movie plays its file without a connection`() =
        onMovie(Phone) {
            press("details-download")
            choose("Lantern\n1080p")
            waitForText("Downloading Small Hours Ferry")
            waitForDownload(1)
            assertTrue(window.askedForNotifications)
            online.value = false
            waitForIdle()
            val asked = requests.size

            press("details-action")
            waitUntilPlaying()
            assertEquals("file://${downloads.directory / downloads.files.single()}", engines.last().opened.single().url)
            assertEquals(asked, requests.size)
            waitForTag("player-picture")
            onNodeWithTag("player-picture").performTouchInput { click(center) }
            waitForTag("player-more")
            onNodeWithTag("player-streams").assertDoesNotExist()
            // Back first hides the controls.
            pressBack()
            engines.last().seekTo(1_800_000)
            waitForIdle()
            pressBack()
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { engines.last().isReleased }

            press("details-action")
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { engines.size == 2 && engines.last().opened.isNotEmpty() }
            assertTrue((engines.last().opened.single().positionMs ?: 0) >= 1_800_000)
        }

    @Test
    fun `a removed download comes back with undo`() =
        onMovie(TabletLandscape) {
            press("details-download")
            choose("Lantern\n1080p")
            waitForDownload(1)
            press("details-download")
            click("Remove download")
            waitForText("Small Hours Ferry removed from Downloads")
            click("Undo")
            press("details-download")
            waitForText("Remove download")
            assertEquals(1, downloads.files.size)
        }

    @Test
    fun `what is no single file is refused at once`() =
        onMovie(Phone) {
            press("details-download")
            choose("Reel")
            waitForText("This stream cannot be downloaded.")
            waitForTag("streams")
            assertEquals(emptyList(), downloads.files)
        }

    @Test
    fun `an episode is downloaded from its menu`() =
        onSeries(TabletPortrait) {
            openEpisodeMenu("s2e5")
            click("Download")
            choose("Lantern\n720p")
            waitForDownload(1)
            onNodeWithTag("details").assertExists()
            waitForText("Downloaded", substring = true)
        }

    @Test
    fun `a download goes on when the app ended and when the connection was lost`() {
        server.files["1080"] = ServedFile(ByteArray(FILE_BYTES)).also { it.holdAt.value = FILE_BYTES / 2 }
        onMovie(Phone) {
            press("details-download")
            choose("Lantern\n1080p")
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { downloads.unfinishedBytes >= FILE_BYTES / 2 - 8 * 1024 }
            online.value = false
            waitForIdle()
            assertEquals(emptyList(), downloads.files)
        }
        server.files.getValue("1080").holdAt.value = null
        online.value = true
        stopKoin()
        runApp(Phone) {
            waitForTag("hero-action")
            waitForDownload(1)
            assertEquals(2, server.calls.size)
            assertTrue((server.calls.last().from ?: 0) > 0, "It goes on and does not begin anew")
        }
    }

    @Test
    fun `offline the library opens on the downloads and plays them`() =
        onMovie(Phone) {
            press("details-download")
            choose("Lantern\n1080p")
            waitForDownload(1)
            pressBack()
            online.value = false
            waitForIdle()
            press("tab-library")
            waitForTag("downloads")
            waitForText("1 MB")
            onNodeWithTag("downloads-hint").assertDoesNotExist()

            click("My List")
            press("tab-home")
            press("tab-library")
            onNodeWithTag("downloads").assertDoesNotExist()

            click("Downloads")
            click("Small Hours Ferry")
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { engines.isNotEmpty() && engines.last().opened.isNotEmpty() }
            assertEquals("file://${downloads.directory / downloads.files.single()}", engines.last().opened.single().url)
        }

    @Test
    fun `a download waits for Wi-Fi until mobile data is allowed`() {
        unmetered.value = false
        onMovie(TabletPortrait) {
            press("details-download")
            choose("Lantern\n1080p")
            openDownloads()
            waitForText("Waiting for Wi-Fi")
            assertEquals(emptyList(), server.calls)
            click("Use mobile data")
            waitForDownload(1)
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { onAllNodesWithText("Waiting for Wi-Fi").fetchSemanticsNodes().isEmpty() }
        }
    }

    @Test
    fun `a full device says how much is missing and the download goes on after making space`() {
        server.files["1080"] = ServedFile(ByteArray(FILE_BYTES)).also { it.holdAt.value = FILE_BYTES / 2 }
        onMovie(Phone) {
            press("details-download")
            choose("Lantern\n1080p")
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { downloads.unfinishedBytes > 0 }
            downloads.free = 0
            // It looks for space once a second.
            mainClock.advanceTimeBy(1_000)
            server.files.getValue("1080").holdAt.value = null
            waitForText("· Not enough space", substring = true)
            openDownloads()
            waitForText("more space needed", substring = true)
            assertEquals(emptyList(), downloads.files)

            downloads.free = 64_000_000_000
            leaveAndReturn()
            waitForDownload(1)
            onNodeWithTag("downloads-hint").assertDoesNotExist()
        }
    }

    @Test
    fun `the page of downloads pauses goes on and removes`() {
        server.files["1080"] = ServedFile(ByteArray(FILE_BYTES)).also { it.holdAt.value = FILE_BYTES / 2 }
        onMovie(Phone) {
            press("details-download")
            choose("Lantern\n1080p")
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { downloads.unfinishedBytes > 0 }
            openDownloads()
            click("Small Hours Ferry")
            click("Pause")
            waitForText("Paused")
            server.files.getValue("1080").holdAt.value = null
            click("Small Hours Ferry")
            click("Resume")
            waitForDownload(1)

            onAllNodes(hasText("Small Hours Ferry") and hasClickAction()).onLast().performSemanticsAction(SemanticsActions.OnLongClick)
            click("Remove download")
            waitForText("No downloads yet")
            click("Undo")
            waitForTag("downloads")
        }
    }

    @Test
    fun `a season follows the first choice and asks once for the rest`() =
        onSeries(TabletPortrait) {
            press("details-download")
            click("Download season")
            choose("Tide\ntide")
            waitForTag("download-no-match")
            waitForText("Salt & Static · 2 episodes")
            val found = server.calls.size
            waitForDownload(found)
            click("Choose stream")
            choose("Tide\nebb")
            waitForDownload(found + 2)
            onNodeWithTag("download-no-match").assertDoesNotExist()
        }

    @Test
    fun `whoever is asked for the rest later finds it in the Library`() =
        onSeries(Phone) {
            press("details-download")
            click("Download season")
            choose("Tide\ntide")
            waitForTag("download-no-match")
            click("Later")
            pressBack()
            onNodeWithTag("download-no-match").assertDoesNotExist()
            press("tab-library")
            click("Downloads")
            waitForText("Choose stream")
        }

    @Test
    fun `after watching it asks and deletes`() =
        onMovie(Phone) {
            downloadAndWatch()
            waitForText("Delete the download?")
            click("Delete")
            waitForText("Small Hours Ferry removed from Downloads")
            mainClock.advanceTimeBy(31_000)
            waitForDownload(0)
            onNodeWithTag("download-watched").assertDoesNotExist()
        }

    @Test
    fun `a download that shall stay is not asked about again`() =
        onMovie(TabletLandscape) {
            downloadAndWatch()
            waitForText("Delete the download?")
            click("Keep")
            pressBack()
            waitForIdle()
            onNodeWithTag("download-watched").assertDoesNotExist()
            assertEquals(1, downloads.files.size)
        }

    @Test
    fun `the settings let a watched download go by itself`() =
        onMovie(Phone) {
            pressBack()
            press("tab-settings")
            press("settings-downloads")
            press("downloads-after-watching")
            click("Delete")
            pressBack()
            press("tab-home")
            openPage("home-continue-ferry")
            waitForTag("details-action")
            downloadAndWatch()
            waitForText("Small Hours Ferry removed from Downloads")
            onNodeWithTag("download-watched").assertDoesNotExist()
            click("Undo")
            press("details-download")
            waitForText("Remove download")
        }

    @Test
    fun `a deleted profile takes its files along`() =
        runApp(Phone, people = listOf("Mia", "Jonas")) {
            useTouch()
            GlobalContext.get().get<ProfileStore>().choose(ProfileId(1))
            waitForTag("hero-action")
            openPage("home-continue-ferry")
            press("details-download")
            choose("Lantern\n1080p")
            waitForDownload(1)
            GlobalContext.get().get<ProfileStore>().delete(ProfileId(1))
            waitForDownload(0)
        }

    @Test
    fun `a very large tablet offers downloads too`() =
        onMovie(Size(1366f, 1024f)) {
            waitForTag("details-download")
            pressBack()
            press("nav-library")
            waitForText("Downloads")
            press("nav-settings")
            waitForTag("settings-downloads")
        }

    @Test
    fun `a TV offers no download anywhere`() {
        onMovie(Tv) {
            useRemote()
            waitForTag("details-more")
            onNodeWithTag("details-download").assertDoesNotExist()
            pressBack()
            press("nav-library")
            waitForText("History")
            onAllNodesWithText("Downloads").fetchSemanticsNodes().let { assertTrue(it.isEmpty()) }
            press("nav-settings")
            waitForTag("settings-playback")
            onNodeWithTag("settings-downloads").assertDoesNotExist()
        }
        forgetEverything()
        isPrepared = false
        onSeries(Tv) {
            onNodeWithTag("details-download").assertDoesNotExist()
            openEpisodeMenu("s2e5")
            waitForText("Choose stream")
            onAllNodesWithText("Download", substring = true).fetchSemanticsNodes().let { assertTrue(it.isEmpty()) }
        }
    }

    private fun SkikoComposeUiTest.downloadAndWatch() {
        press("details-download")
        choose("Lantern\n1080p")
        waitForDownload(1)
        press("details-action")
        waitUntilPlaying()
        engines.last().seekTo(WATCHED_MILLIS)
        waitForIdle()
        pressBack()
        waitUntil(timeoutMillis = PATIENCE_MILLIS) { engines.last().isReleased }
    }

    private fun SkikoComposeUiTest.openDownloads() {
        pressBack()
        press("tab-library")
        click("Downloads")
        waitForTag("downloads")
    }

    private fun SkikoComposeUiTest.openEpisodeMenu(key: String) {
        val tag = "details-episode-$key"
        scrollPageTo("details-episodes")
        // The seasons scroll too, above the episodes.
        onAllNodes(hasAnyAncestor(hasTestTag("details-episodes")) and hasScrollToNodeAction()).onLast().performScrollToNode(hasTestTag(tag))
        onNode((hasTestTag(tag) or hasAnyAncestor(hasTestTag(tag))) and hasClickAction())
            .performSemanticsAction(SemanticsActions.OnLongClick)
        waitForIdle()
    }

    private fun SkikoComposeUiTest.scrollPageTo(tag: String) {
        if (onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()) return
        onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(hasTestTag(tag))
    }

    private fun SkikoComposeUiTest.press(tag: String) {
        waitForTag(tag)
        onNode((hasTestTag(tag) or hasAnyAncestor(hasTestTag(tag))) and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick)
        waitForIdle()
    }

    private fun SkikoComposeUiTest.choose(stream: String) {
        waitForTag("streams-list")
        waitUntil(timeoutMillis = PATIENCE_MILLIS) {
            runCatching { onNodeWithTag("streams-list").performScrollToNode(hasText(stream)) }.isSuccess
        }
        onAllNodes(hasText(stream) and hasClickAction()).onLast().performSemanticsAction(SemanticsActions.OnClick)
        waitForIdle()
    }

    private fun SkikoComposeUiTest.waitForDownload(count: Int) {
        waitUntil(timeoutMillis = PATIENCE_MILLIS) { downloads.files.size == count }
        waitForIdle()
    }

    private fun onMovie(
        size: Size,
        block: suspend SkikoComposeUiTest.() -> Unit,
    ) = onTitle({ openPage("home-continue-ferry") }, size, block)

    private fun onSeries(
        size: Size,
        block: suspend SkikoComposeUiTest.() -> Unit,
    ) = onTitle({ openCard(if (size == Tv || size == TabletLandscape) "hero-details" else "hero-action-1") }, size, block)

    private fun onTitle(
        open: SkikoComposeUiTest.() -> Unit,
        size: Size,
        block: suspend SkikoComposeUiTest.() -> Unit,
    ) = runApp(size) {
        waitForTag("hero-action")
        if (size != Tv) useTouch()
        open()
        waitForTag("details-action")
        block()
    }

    private companion object {
        const val FILE_BYTES = 300_000
        const val WATCHED_MILLIS = 7_000_000L
    }
}
