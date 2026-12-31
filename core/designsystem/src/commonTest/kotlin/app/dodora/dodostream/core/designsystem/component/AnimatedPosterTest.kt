package app.dodora.dodostream.core.designsystem.component

import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import app.dodora.dodostream.core.designsystem.setDodoContent
import coil3.ColorImage
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.Uri
import coil3.annotation.DelicateCoilApi
import coil3.decode.DataSource
import coil3.decode.DecodeResult
import coil3.decode.Decoder
import coil3.decode.ImageSource
import coil3.fetch.Fetcher
import coil3.fetch.ImageFetchResult
import coil3.fetch.SourceFetchResult
import okio.Buffer
import okio.FileSystem
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

private const val ANIMATION = "card-animation"
private const val REST = 600L

@OptIn(ExperimentalTestApi::class, DelicateCoilApi::class)
class AnimatedPosterTest {
    /** The animated pictures that were asked for, in order. */
    private val requests = mutableListOf<String>()
    private var isBroken = false
    private val pictures = AnimatedPictures()
    private lateinit var input: InputModeManager

    /** A green square for every animated picture, a red one for every still poster. */
    private val decoder =
        Decoder.Factory { _, _, _ ->
            Decoder {
                if (isBroken) error("broken file")
                DecodeResult(ColorImage(Color.Green.value(), width = 100, height = 150), isSampled = false)
            }
        }

    @BeforeTest
    fun installLoader() {
        pictures.decoder = decoder
        val fetcher =
            Fetcher.Factory<Uri> { data, options, _ ->
                Fetcher {
                    if (data.toString().endsWith(".webp")) {
                        requests += data.toString()
                        SourceFetchResult(
                            ImageSource(Buffer().writeUtf8("moving"), FileSystem.SYSTEM),
                            mimeType = null,
                            dataSource = DataSource.NETWORK,
                        )
                    } else {
                        ImageFetchResult(ColorImage(Color.Red.value(), width = 100, height = 150), false, DataSource.MEMORY)
                    }
                }
            }
        SingletonImageLoader.setUnsafe(
            ImageLoader
                .Builder(PlatformContext.INSTANCE)
                .components { add(fetcher) }
                .coroutineContext(EmptyCoroutineContext)
                .build(),
        )
    }

    @AfterTest
    fun removeLoader() = SingletonImageLoader.reset()

    private fun ComposeUiTest.show(content: @Composable () -> Unit) {
        setDodoContent {
            input = LocalInputModeManager.current
            CompositionLocalProvider(LocalAnimatedPictures provides pictures) { content() }
        }
        mainClock.autoAdvance = false
    }

    @Composable
    private fun Cards() {
        Row {
            listOf("a", "b", "c").forEach { name ->
                MediaCard(
                    imageUrl = "test:$name.png",
                    animatedUrl = "test:$name.webp",
                    title = name,
                    onClick = {},
                    modifier = Modifier.testTag(name),
                )
            }
        }
    }

    @OptIn(ExperimentalComposeUiApi::class)
    private fun ComposeUiTest.useKeys() {
        runOnIdle { input.requestInputMode(InputMode.Keyboard) }
    }

    private fun ComposeUiTest.focus(tag: String) {
        onNodeWithTag(tag).requestFocus()
        mainClock.advanceTimeByFrame()
    }

    private fun ComposeUiTest.rest(millis: Long = REST + 1_000) {
        mainClock.advanceTimeBy(millis)
        waitForIdle()
    }

    private fun ComposeUiTest.assertPlaying(count: Int) {
        onAllNodesWithTag(ANIMATION, useUnmergedTree = true).assertCountEquals(count)
    }

    private fun ComposeUiTest.middleOf(tag: String): Color {
        val pixels = onNodeWithTag(tag).captureToImage().toPixelMap()
        return pixels[pixels.width / 2, pixels.height / 2]
    }

    @Test
    fun `the focused card plays after it has rested and stops when focus leaves`() =
        runComposeUiTest {
            show { Cards() }
            useKeys()
            focus("a")
            rest(REST - 100)
            assertEquals(emptyList(), requests)
            assertPlaying(0)
            rest()
            assertEquals(listOf("test:a.webp"), requests)
            assertPlaying(1)
            assertEquals(Color.Green, middleOf("a"))

            focus("b")
            assertPlaying(0)
            rest()
            assertEquals(listOf("test:a.webp", "test:b.webp"), requests)
            assertPlaying(1)
        }

    @Test
    fun `cards that are passed on the way load nothing`() =
        runComposeUiTest {
            show { Cards() }
            useKeys()
            focus("a")
            rest(REST - 200)
            focus("b")
            rest(REST - 200)
            focus("c")
            rest()
            assertEquals(listOf("test:c.webp"), requests)
            assertPlaying(1)
        }

    @Test
    fun `focus after a touch plays nothing`() =
        runComposeUiTest {
            show { Cards() }
            runOnIdle { input.requestInputMode(InputMode.Touch) }
            focus("a")
            rest()
            assertEquals(InputMode.Touch, runOnIdle { input.inputMode })
            assertEquals(emptyList(), requests)
            assertPlaying(0)
        }

    @Test
    fun `without a decoder nothing is requested`() =
        runComposeUiTest {
            pictures.decoder = null
            show { Cards() }
            useKeys()
            focus("a")
            rest()
            assertEquals(emptyList(), requests)
            assertPlaying(0)
        }

    @Test
    fun `a file that cannot be shown leaves the still poster`() =
        runComposeUiTest {
            isBroken = true
            show { Cards() }
            useKeys()
            focus("a")
            rest()
            assertEquals(listOf("test:a.webp"), requests)
            assertEquals(Color.Red, middleOf("a"))
        }
}

private fun Color.value(): Int = ((0xFF shl 24) or ((red * 255).toInt() shl 16) or ((green * 255).toInt() shl 8) or (blue * 255).toInt())
