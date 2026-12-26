package app.dodora.dodostream.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class DodoLoadingFadeTest {
    private var isLoading by mutableStateOf(true)

    private fun onFade(block: ComposeUiTest.() -> Unit) =
        runComposeUiTest {
            mainClock.autoAdvance = false
            setContent {
                Column(Modifier.testTag("page").background(Color.Black)) {
                    DodoLoadingFade(
                        isLoading = isLoading,
                        placeholder = { Box(Modifier.size(80.dp, 40.dp).background(Color.Red).testTag("placeholder")) },
                        waits = false,
                    ) { Box(Modifier.size(80.dp, 60.dp).background(Color.Green).testTag("content")) }
                    Box(Modifier.size(80.dp, 10.dp).testTag("below"))
                }
            }
            block()
        }

    private fun ComposeUiTest.color(): Color = onNodeWithTag("page").captureToImage().toPixelMap()[10, 10]

    @Test
    fun `the placeholder melts into the content, which has its place at once`() =
        onFade {
            assertEquals(Color.Red, color())
            isLoading = false
            repeat(3) { mainClock.advanceTimeByFrame() }
            assertEquals(60.dp, onNodeWithTag("below").getUnclippedBoundsInRoot().top)
            onNodeWithTag("placeholder").assertDoesNotExist()

            mainClock.advanceTimeBy(50)
            val between = color()
            assertTrue(between.red in 0.05f..0.95f && between.green in 0.05f..0.95f, "$between")

            mainClock.advanceTimeBy(1_000)
            assertEquals(Color.Green, color())
        }

    @Test
    fun `content that is there from the start does not fade`() {
        isLoading = false
        onFade { assertEquals(Color.Green, color()) }
    }
}
