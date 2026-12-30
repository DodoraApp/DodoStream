package app.dodora.dodostream.shared

import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeCanvas
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.IdlingResource
import androidx.compose.ui.test.InternalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.unit.Density
import org.jetbrains.skia.Rect
import org.jetbrains.skia.Surface
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.test.fail

/**
 * Runs a test whose window is laid out and drawn as always, but whose pixels are only computed by [assertScreenshot].
 *
 * Compose paints the whole window for every 16 ms of the test clock, on the processor. That was three quarters of the
 * time of the tests, for images nobody looks at.
 *
 * The window only counts as idle when [background] is, too.
 */
@OptIn(ExperimentalTestApi::class)
internal fun runWindowTest(
    size: Size,
    density: Density = Density(1f),
    background: IdlingResource? = null,
    block: suspend SkikoComposeUiTest.() -> Unit,
) {
    val test =
        DesktopComposeUiTest(
            width = size.width.roundToInt(),
            height = size.height.roundToInt(),
            density = density,
            useStandardTestDispatcherForComposition = true,
        )
    background?.let(test::registerIdlingResource)
    test.runTest {
        // Everything still draws, so nothing behaves differently; Skia only skips what lies outside of the clip.
        surface.canvas.clipRect(Rect.makeWH(0f, 0f))
        block()
    }
}

/** What the window shows now. */
@OptIn(ExperimentalTestApi::class, InternalTestApi::class, InternalComposeUiApi::class)
internal fun SkikoComposeUiTest.paint(): ImageBitmap =
    runOnUiThread {
        Surface.makeRasterN32Premul(surface.width, surface.height).use { picture ->
            scene.draw(picture.canvas.asComposeCanvas())
            picture.makeImageSnapshot().toComposeImageBitmap()
        }
    }

/** Compose offers no way to it. If an update renames it, the tests fail here and not by becoming slow. */
@OptIn(ExperimentalTestApi::class)
private val SkikoComposeUiTest.surface: Surface
    get() =
        SkikoComposeUiTest::class.java
            .getDeclaredMethod("getSurface")
            .apply { isAccessible = true }
            .invoke(this) as Surface

/**
 * Compares the whole window, dialogs included, with the image [name] in the repository. A missing or different image
 * fails and leaves the current one in `build/screenshots`, for a different one also the expected image and the
 * difference. Recording replaces only the images that differ.
 *
 * The CI draws the images, on Linux. Other systems draw letters differently, so nothing is compared there, and the
 * current image is only left in `build/screenshots` to look at.
 */
@OptIn(ExperimentalTestApi::class)
internal fun SkikoComposeUiTest.assertScreenshot(name: String) {
    waitForIdle()
    val actual = paint().toAwtImage()
    val actualFile = File(System.getProperty("dodo.screenshotOutput"), "$name.png")
    val record = System.getProperty("dodo.recordScreenshots").toBoolean()
    if (!drawsReference) {
        check(!record) { "Only the CI records: other systems draw letters differently." }
        actual.writeTo(actualFile)
        return
    }
    val expectedFile = File(System.getProperty("dodo.screenshotDir"), "$name.png")
    val expected = expectedFile.takeIf(File::exists)?.let(ImageIO::read)
    val problem = if (expected == null) "has no image" else difference(expected, actual) ?: return
    if (record) {
        actual.writeTo(expectedFile)
        return
    }
    actual.writeTo(actualFile)
    if (expected != null) {
        expected.writeTo(File(actualFile.parentFile, "${actualFile.nameWithoutExtension}-expected.png"))
        differenceImage(expected, actual).writeTo(File(actualFile.parentFile, "${actualFile.nameWithoutExtension}-difference.png"))
    }
    fail("$name $problem. Current image: $actualFile.")
}

/** What differs, or `null` when the images look the same. Tiny differences come from anti-aliasing. */
internal fun difference(
    expected: BufferedImage,
    actual: BufferedImage,
): String? {
    sizeDifference(expected, actual)?.let { return it }
    var changed = 0
    for (y in 0 until actual.height) {
        for (x in 0 until actual.width) {
            if (!similar(expected.getRGB(x, y), actual.getRGB(x, y))) changed++
        }
    }
    return if (changed > actual.width * actual.height * ALLOWED_SHARE) "differs in $changed pixels" else null
}

/** The current image, faded, with every differing pixel in red. What only one of the two images covers differs. */
internal fun differenceImage(
    expected: BufferedImage,
    actual: BufferedImage,
): BufferedImage {
    val width = maxOf(expected.width, actual.width)
    val height = maxOf(expected.height, actual.height)
    val result = BufferedImage(width, height, BufferedImage.TYPE_INT_RGB)
    for (y in 0 until height) {
        for (x in 0 until width) {
            val inBoth = x < minOf(expected.width, actual.width) && y < minOf(expected.height, actual.height)
            val same = inBoth && similar(expected.getRGB(x, y), actual.getRGB(x, y))
            result.setRGB(x, y, if (same) faded(actual.getRGB(x, y)) else DIFFERENCE_RGB)
        }
    }
    return result
}

/** A quarter of the brightness, so that the red stands out. */
private fun faded(pixel: Int) = pixel shr 2 and 0x3F3F3F

private fun sizeDifference(
    expected: BufferedImage,
    actual: BufferedImage,
) = if (expected.width != actual.width || expected.height != actual.height) {
    "is ${actual.width}x${actual.height} instead of ${expected.width}x${expected.height}"
} else {
    null
}

private fun similar(
    first: Int,
    second: Int,
) = Channels.all { shift -> abs(first.channel(shift) - second.channel(shift)) <= ALLOWED_STEP }

private fun Int.channel(shift: Int) = this shr shift and 0xFF

private fun BufferedImage.writeTo(file: File) {
    file.parentFile.mkdirs()
    ImageIO.write(this, "png", file)
}

private const val ALLOWED_STEP = 12

private const val DIFFERENCE_RGB = 0xFF0000

/** Small enough that a moved line of text or a missing focus ring fails. */
private const val ALLOWED_SHARE = 0.0002

private val Channels = listOf(0, 8, 16)

/** The machine whose images are in the repository: a Linux runner of the CI. */
private val drawsReference = System.getProperty("os.name") == "Linux" && System.getenv("CI") != null
