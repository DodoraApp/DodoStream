package app.dodora.dodostream.core.designsystem.component

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class StageFadeTest {
    private var target by mutableStateOf("a")
    private lateinit var fade: StageFade<String>

    private fun runFade(
        awaitReady: Boolean = false,
        block: ComposeUiTest.() -> Unit,
    ) = runComposeUiTest {
        mainClock.autoAdvance = false
        setContent { fade = rememberStageFade(target, id = { it }, awaitReady = awaitReady) }
        mainClock.advanceTimeByFrame()
        block()
    }

    private fun ComposeUiTest.show(next: String) {
        target = next
        mainClock.advanceTimeByFrame()
    }

    @Test
    fun `an item that has left is invisible at once`() =
        runFade {
            show("b")
            mainClock.advanceTimeBy(200)
            assertTrue(fade.alpha("a") in 0.01f..0.99f)
            assertEquals(1f, fade.alpha("a") + fade.alpha("b"), 0.001f)
            mainClock.advanceTimeBy(400)
            assertEquals(1f, fade.alpha("b"))
            assertEquals(0f, fade.alpha("a"))
        }

    @Test
    fun `fast changes skip the titles in between and end at the last one`() =
        runFade {
            show("b")
            mainClock.advanceTimeBy(80)
            show("c")
            show("d")
            mainClock.advanceTimeBy(40)
            assertEquals("b", fade.incoming)
            mainClock.advanceTimeBy(1_000)
            assertEquals("d", fade.shown)
            assertNull(fade.incoming)
        }

    @Test
    fun `a picture is awaited for one second at most`() =
        runFade(awaitReady = true) {
            show("b")
            mainClock.advanceTimeBy(500)
            assertEquals(0f, fade.progress)
            mainClock.advanceTimeBy(1_200)
            assertEquals("b", fade.shown)
        }
}
