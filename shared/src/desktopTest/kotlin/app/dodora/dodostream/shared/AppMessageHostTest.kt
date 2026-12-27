package app.dodora.dodostream.shared

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import app.dodora.dodostream.shared.message.AppMessage
import app.dodora.dodostream.shared.message.AppMessageHost
import app.dodora.dodostream.shared.message.AppMessages
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertNull
import kotlin.test.assertSame

@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class AppMessageHostTest {
    private val messages = AppMessages()

    // Collecting with the lifecycle needs a main dispatcher, which the JVM does not have.
    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `a message stays when the one before it ends in the same moment`() =
        runComposeUiTest {
            val owner =
                object : LifecycleOwner {
                    override val lifecycle = LifecycleRegistry.createUnsafe(this).also { it.currentState = Lifecycle.State.RESUMED }
                }
            setContent {
                CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                    DodoTheme { AppMessageHost(messages, overTabBar = false) {} }
                }
            }
            waitForIdle()
            mainClock.autoAdvance = false
            // The next message comes a frame later each time, so that one of them meets the end of the first.
            for (frame in 0 until FRAMES) {
                messages.show(AppMessage("Started"))
                mainClock.advanceTimeBy(BEFORE_THE_END + frame * FRAME_MILLIS)
                val next = AppMessage("Removed", undo = {})
                messages.show(next)
                mainClock.advanceTimeBy(SHORTLY_AFTER)
                assertSame(next, messages.current.value, "frame $frame")
                mainClock.advanceTimeBy(LONG_AFTER)
                assertNull(messages.current.value)
            }
        }

    private companion object {
        /** A message without an action stays for three seconds. */
        const val BEFORE_THE_END = 2_900L
        const val FRAME_MILLIS = 16L
        const val FRAMES = 14
        const val SHORTLY_AFTER = 500L
        const val LONG_AFTER = 10_000L
    }
}
