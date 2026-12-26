package app.dodora.dodostream.core.designsystem.focus

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.boundingRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import app.dodora.dodostream.core.designsystem.theme.DodoColors
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class DodoFocusIndicationTest {
    private val colors = DodoColors.Emerald

    @Test
    fun `outline draws the ring just outside a focused control and nothing when unfocused`() =
        runComposeUiTest {
            setTarget { Modifier.clickable(interactionSource = null, indication = DodoFocusIndication.outline()) {} }

            assertColor(colors.background, OUTSIDE, "unfocused")
            onNodeWithTag(TARGET).requestFocus()
            waitForIdle()
            assertColor(colors.onSurface, OUTSIDE, "focused")
            assertColor(colors.background, INSIDE, "focused inner edge")
            assertColor(colors.background, CENTER, "focused content")
        }

    @Test
    fun `inset draws the ring just inside a focused control and nothing beyond its bounds`() =
        runComposeUiTest {
            setTarget { Modifier.clickable(interactionSource = null, indication = DodoFocusIndication.inset()) {} }

            assertColor(colors.background, INSIDE, "unfocused")
            onNodeWithTag(TARGET).requestFocus()
            waitForIdle()
            assertColor(colors.onSurface, INSIDE, "focused")
            assertColor(colors.background, OUTSIDE, "focused outside")
            // The row lifts faintly behind its ring.
            assertColor(lerp(colors.background, colors.onSurface, DodoDimens.focus.ROW_FILL_ALPHA), CENTER, "focused content")
        }

    @Test
    fun `a pressed custom control shows the press overlay but never the ring`() =
        runComposeUiTest {
            val source = MutableInteractionSource()
            setTarget { Modifier.indication(source, DodoFocusIndication.outline()) }
            val press = PressInteraction.Press(Offset.Zero)
            source.emit(press)
            waitForIdle()
            val pressed = lerp(colors.background, colors.onSurface, DodoDimens.focus.PRESSED_OVERLAY_ALPHA)
            assertColor(pressed, CENTER, "pressed")
            assertColor(colors.background, OUTSIDE, "pressed ring area")
            source.emit(PressInteraction.Release(press))
            waitForIdle()
            assertColor(colors.background, CENTER, "released")
        }

    @Test
    fun `dodoFocusRing adds only the ring so stock controls keep their own press feedback`() =
        runComposeUiTest {
            val source = MutableInteractionSource()
            setTarget { Modifier.dodoFocusRing(source, RoundedCornerShape(DodoDimens.borderRadii.l)) }
            val press = PressInteraction.Press(Offset.Zero)
            source.emit(press)
            waitForIdle()
            assertColor(colors.background, CENTER, "pressed")
            source.emit(PressInteraction.Release(press))
            source.emit(FocusInteraction.Focus())
            waitForIdle()
            assertColor(colors.onSurface, OUTSIDE, "focused")
        }

    /** A 50 dp focus target centered in a 100 dp `background` box. */
    @Test
    fun `the ring stays parallel to the control in its corners`() {
        val control = Outline.Rounded(RoundRect(Rect(0f, 0f, 100f, 40f), CornerRadius(12f)))
        val outside = assertIs<Outline.Rounded>(control.grownBy(4f)).roundRect
        assertEquals(Rect(-4f, -4f, 104f, 44f), outside.boundingRect)
        assertEquals(CornerRadius(16f), outside.topLeftCornerRadius)
        val inside = assertIs<Outline.Rounded>(control.grownBy(-2f)).roundRect
        assertEquals(Rect(2f, 2f, 98f, 38f), inside.boundingRect)
        assertEquals(CornerRadius(10f), inside.bottomRightCornerRadius)
    }

    private fun ComposeUiTest.setTarget(target: @Composable () -> Modifier) {
        setContent {
            DodoTheme {
                Box(
                    Modifier.size(100.dp).background(DodoTheme.colors.background).testTag(CONTAINER),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(Modifier.size(50.dp).testTag(TARGET).then(target()))
                }
            }
        }
    }

    private fun ComposeUiTest.assertColor(
        expected: Color,
        pointDp: Pair<Int, Int>,
        label: String,
    ) {
        val pixels = onNodeWithTag(CONTAINER).captureToImage().toPixelMap()
        val actual = pixels[(pointDp.first * density.density).roundToInt(), (pointDp.second * density.density).roundToInt()]
        val matches =
            listOf(actual.red to expected.red, actual.green to expected.green, actual.blue to expected.blue)
                .all { (a, e) -> abs(a - e) < 0.02f }
        assertTrue(matches, "$label: expected $expected, was $actual")
    }

    private companion object {
        const val CONTAINER = "container"
        const val TARGET = "target"

        // Points in dp around the 50 dp target, which starts at 25 dp. The focused target grows by 2 dp, then comes a
        // 2 dp gap, then the 3 dp ring.
        val OUTSIDE = 19 to 50
        val INSIDE = 26 to 50
        val CENTER = 50 to 50
    }
}
