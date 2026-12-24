package app.dodora.dodostream.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteractionsProvider
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import app.dodora.dodostream.core.designsystem.setDodoContent
import app.dodora.dodostream.core.designsystem.theme.DodoSubtitleStyle
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class DodoSubtitlesTest {
    private val style = DodoSubtitleStyle(textHeight = 0.05f, bottom = 0.1f)

    /** The bounds of [line] over a video of [height]. */
    private fun bounds(
        line: String,
        height: Dp,
        fontScale: Float = 1f,
    ): DpRect {
        var bounds: DpRect? = null
        runComposeUiTest {
            show(listOf(line), height, fontScale)
            bounds = text(line).getBoundsInRoot()
        }
        return checkNotNull(bounds)
    }

    private fun ComposeUiTest.show(
        lines: List<String>,
        height: Dp,
        fontScale: Float = 1f,
    ) = setDodoContent {
        CompositionLocalProvider(LocalDensity provides Density(1f, fontScale)) {
            Box(Modifier.size(height * 16 / 9, height).testTag("video")) { DodoSubtitles(lines, style) }
        }
    }

    private fun SemanticsNodeInteractionsProvider.text(line: String) = onNode(hasText(line))

    private fun assertClose(
        expected: Dp,
        actual: Dp,
    ) = assertTrue(abs((expected - actual).value) <= 2f, "$actual instead of $expected")

    @Test
    fun `text takes the same share of every video, whatever font size the device has`() {
        val small = bounds("Hello", 200.dp)
        val large = bounds("Hello", 400.dp)
        assertClose(small.height * 2, large.height)
        assertClose(small.width * 2, large.width)
        assertEquals(large, bounds("Hello", 400.dp, fontScale = 2f))
    }

    @Test
    fun `text keeps its distance to the lower edge and its place in the middle`() {
        val text = bounds("Hello", 400.dp)
        assertTrue(text.bottom in 340.dp..360.dp, "${text.bottom}")
        assertClose(400.dp * 16 / 9 / 2, (text.left + text.right) / 2)
    }

    @Test
    fun `a long line wraps inside the picture`() {
        val one = bounds("Hello", 400.dp)
        val long = bounds("What a long sentence ".repeat(8).trim(), 400.dp)
        assertTrue(long.width <= 400.dp * 16 / 9 * 0.9f)
        assertTrue(long.height > one.height * 1.5f)
    }

    @Test
    fun `without lines there is nothing`() =
        runComposeUiTest {
            show(emptyList(), 400.dp)
            onNode(hasText("", substring = true)).assertDoesNotExist()
        }
}
