package app.dodora.dodostream

import android.os.SystemClock
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.test.platform.app.InstrumentationRegistry
import app.dodora.dodostream.core.data.db.UserStore
import app.dodora.dodostream.core.data.library.TitleRepository
import app.dodora.dodostream.core.data.playback.PlaybackEvent
import app.dodora.dodostream.core.data.playback.PlaybackRecorder
import app.dodora.dodostream.core.data.playback.PlaybackReporter
import app.dodora.dodostream.core.data.playback.PlayedItem
import app.dodora.dodostream.core.data.profile.ProfileStore
import app.dodora.dodostream.core.model.EpisodeKey
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.TitleId
import app.dodora.dodostream.core.model.library.PlaybackKind
import app.dodora.dodostream.core.model.library.TitleAnswer
import app.dodora.dodostream.core.model.library.TitleFields
import app.dodora.dodostream.core.model.library.TitleKind
import app.dodora.dodostream.core.model.library.TitleSource
import app.dodora.dodostream.core.model.profile.Avatar
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.Koin
import org.koin.core.context.GlobalContext
import org.koin.core.context.stopKoin
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowChoreographer
import org.robolectric.shadows.ShadowLooper
import java.time.Duration
import java.util.concurrent.TimeUnit

/** The real activity on a TV, used with the keys of a remote as Android sends them. */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
abstract class RemoteTest {
    private var downAt = 0L

    @Before
    fun setUp() {
        // One frame every 16 ms of the test's clock; otherwise a running animation never lets the looper rest.
        ShadowChoreographer.setPaused(true)
        ShadowChoreographer.setFrameDelay(Duration.ofMillis(16))
    }

    @After
    fun tearDown() = stopKoin()

    /** [prepare] fills the database of the only profile; without one the app would open its setup. */
    protected fun onTv(
        prepare: suspend (Koin) -> Unit,
        block: () -> Unit,
    ) {
        // A TV is never in touch mode.
        InstrumentationRegistry.getInstrumentation().setInTouchMode(false)
        runBlocking {
            val koin = GlobalContext.get()
            koin.get<ProfileStore>().create("Mia", Avatar.stored("cat:green"))
            prepare(koin)
        }
        Robolectric.buildActivity(MainActivity::class.java).use { controller ->
            controller.setup()
            // The window gets focus with its first frame, which waits for the settings.
            waitFor("the frame of the app") { "nav-home" in tags() }
            controller.windowFocusChanged(true)
            block()
        }
    }

    /** A movie of 100 minutes, watched until [minutes]. */
    protected suspend fun watch(
        koin: Koin,
        id: String,
        name: String,
        minutes: Int,
    ): TitleId {
        val answer = TitleAnswer(TitleKind.Movie, "movie", id, fields = TitleFields(name = name))
        val title = koin.get<TitleRepository>().ensure(ProfileId(1), TitleSource.Hint(answer))
        val recorder =
            PlaybackRecorder(koin.get<UserStore>(), PlaybackReporter.None, "test-$id", System::currentTimeMillis, onSaveFailed = {})
        val item = PlayedItem(title, EpisodeKey.Title, stream = null)
        recorder.onEvent(PlaybackEvent.FirstPicture(item, PlaybackKind.OnDemand(6_000_000), minutes * 60_000L))
        recorder.onEvent(PlaybackEvent.Left(minutes * 60_000L))
        return title
    }

    protected fun press(
        key: Int,
        repeats: Int = 0,
    ) {
        downAt = SystemClock.uptimeMillis()
        send(KeyEvent.ACTION_DOWN, key, 0)
        repeat(repeats) {
            pass(if (it == 0) 600 else 50)
            send(KeyEvent.ACTION_DOWN, key, it + 1)
        }
        pass(50)
        send(KeyEvent.ACTION_UP, key, 0)
        pass(500)
    }

    /** Android sends every key to the window on top, also the rest of a press that began in another one. */
    private fun send(
        action: Int,
        key: Int,
        repeat: Int,
    ) {
        windows().last().dispatchKeyEvent(KeyEvent(downAt, SystemClock.uptimeMillis(), action, key, repeat))
        ShadowLooper.idleMainLooper()
    }

    /** Compose times a long press by the real clock, and animations by the one of the test. */
    private fun pass(millis: Long) {
        Thread.sleep(millis)
        ShadowLooper.idleMainLooper(millis, TimeUnit.MILLISECONDS)
        // Android would draw now, and Compose measure before that. Robolectric draws nothing after the first frame.
        windows().flatMap(::composeRoots).forEach { it.measureAndLayoutForTest() }
    }

    protected fun waitFor(
        what: String,
        condition: () -> Boolean,
    ) {
        val end = System.currentTimeMillis() + 10_000
        while (!condition()) {
            assertTrue("$what did not come, focus is on ${focusedTags()} of ${tags()}", System.currentTimeMillis() < end)
            pass(20)
        }
    }

    protected fun texts(): List<String> = nodes().flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }.map { it.text }

    protected fun tags(): List<String> = nodes().mapNotNull { it.config.getOrNull(SemanticsProperties.TestTag) }

    /** The tag of a card is on the frame around the part that takes focus. */
    protected fun focusedTags(): List<String> =
        nodes()
            .filter { it.config.getOrNull(SemanticsProperties.Focused) == true }
            .flatMap { node -> generateSequence(node) { it.parent } }
            .mapNotNull { it.config.getOrNull(SemanticsProperties.TestTag) }

    private fun nodes(): List<SemanticsNode> =
        windows().flatMap(::composeRoots).flatMap { root -> root.semanticsOwner.rootSemanticsNode.withDescendants() }

    private fun SemanticsNode.withDescendants(): List<SemanticsNode> = listOf(this) + children.flatMap { it.withDescendants() }

    private fun composeRoots(view: View): List<RootForTest> =
        listOfNotNull(view as? RootForTest) +
            (view as? ViewGroup)?.let { group -> (0 until group.childCount).flatMap { composeRoots(group.getChildAt(it)) } }.orEmpty()

    /** The activity and the popups over it, the top one last. There is no public list of them. */
    private fun windows(): List<View> {
        val type = Class.forName("android.view.WindowManagerGlobal")
        val global = type.getMethod("getInstance").invoke(null)
        val views = type.getDeclaredField("mViews").apply { isAccessible = true }.get(global) as List<*>
        return views.filterIsInstance<View>()
    }
}
