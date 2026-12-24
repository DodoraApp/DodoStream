package app.dodora.dodostream.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import app.dodora.dodostream.core.designsystem.setDodoContent
import app.dodora.dodostream.core.designsystem.theme.DodoColors
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class DodoLoadingTest {
    private val colors = DodoColors.Emerald

    @Test
    fun `the loading indicator announces its state`() =
        runComposeUiTest {
            mainClock.autoAdvance = false
            setDodoContent { LoadingIndicator(contentDescription = "Loading catalogs") }
            mainClock.advanceTimeBy(100)
            onNodeWithContentDescription("Loading catalogs").assertExists()
        }

    @Test
    fun `skeletons share one pulse that only changes their alpha`() =
        runComposeUiTest {
            mainClock.autoAdvance = false
            setDodoContent {
                ProvideSkeletonPulse {
                    Box(Modifier.testTag("holder").size(40.dp)) {
                        DodoSkeleton(Modifier.size(40.dp))
                    }
                }
            }
            mainClock.advanceTimeBy(16)
            val start = onNodeWithTag("holder").captureToImage().toPixelMap()[20, 20]
            mainClock.advanceTimeBy(900)
            val later = onNodeWithTag("holder").captureToImage().toPixelMap()[20, 20]

            // The pulse runs between the dimmest alpha over the canvas and the full surfaceContainerHighest.
            val dimmest = lerp(colors.background, colors.surfaceContainerHighest, 0.35f)
            assertTrue(distance(start, later) > 0.02f, "the skeleton should pulse, start=$start later=$later")
            assertTrue(distance(start, dimmest) < 0.08f, "the pulse starts near its dimmest alpha, was $start")
            assertTrue(
                distance(later, colors.surfaceContainerHighest) < distance(start, colors.surfaceContainerHighest),
                "the pulse brightens",
            )
        }

    private fun distance(
        a: Color,
        b: Color,
    ): Float = abs(a.red - b.red) + abs(a.green - b.green) + abs(a.blue - b.blue)
}
