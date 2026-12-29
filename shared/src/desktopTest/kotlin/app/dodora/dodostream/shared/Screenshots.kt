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
 * Compares the whole window, dialogs included, with the reviewed image [name]. A missing or different image fails and
 * leaves the current one in `build/screenshots`, for a different one also the expected image and the difference.
 *
 * The images come from macOS. Other systems smooth the edges of letters differently, so there [difference] looks at the
 * neighbours too, and an image with a font of the system is only checked for its size.
 */
@OptIn(ExperimentalTestApi::class)
internal fun SkikoComposeUiTest.assertScreenshot(name: String) {
    waitForIdle()
    val actual = paint().toAwtImage()
    val expectedFile = File(System.getProperty("dodo.screenshotDir"), "$name.png")
    if (System.getProperty("dodo.recordScreenshots").toBoolean()) {
        check(onMac) { "Record on macOS: the letters of other systems differ from the rest of the images." }
        actual.writeTo(expectedFile)
        return
    }
    val expected = expectedFile.takeIf(File::exists)?.let(ImageIO::read)
    val problem =
        when {
            expected == null -> "has no reviewed image"
            !onMac && name.substringAfter('/') in WithSystemFont -> sizeDifference(expected, actual)
            else -> difference(expected, actual, sameLetters = onMac)
        } ?: return
    val output = System.getProperty("dodo.screenshotOutput")
    val actualFile = File(output, "$name.png")
    actual.writeTo(actualFile)
    if (expected != null) {
        expected.writeTo(File(output, "$name-expected.png"))
        differenceImage(expected, actual, sameLetters = onMac).writeTo(File(output, "$name-difference.png"))
    }
    fail("$name $problem. Current image: $actualFile. If the change is intended, record with -Pdodo.recordScreenshots=true.")
}

/**
 * What differs, or `null` when the images look the same. Tiny differences come from anti-aliasing. Without [sameLetters] a
 * pixel may also have any value between those of its direct neighbours in the other image: the edge of a letter does, a
 * missing ring or a text that moved does not.
 */
internal fun difference(
    expected: BufferedImage,
    actual: BufferedImage,
    sameLetters: Boolean = true,
): String? {
    sizeDifference(expected, actual)?.let { return it }
    var changed = 0
    for (y in 0 until actual.height) {
        for (x in 0 until actual.width) {
            if (!samePixel(expected, actual, x, y, sameLetters)) changed++
        }
    }
    return if (changed > actual.width * actual.height * ALLOWED_SHARE) "differs in $changed pixels" else null
}

/** The current image, faded, with every differing pixel in red. What only one of the two images covers differs. */
internal fun differenceImage(
    expected: BufferedImage,
    actual: BufferedImage,
    sameLetters: Boolean = true,
): BufferedImage {
    val width = maxOf(expected.width, actual.width)
    val height = maxOf(expected.height, actual.height)
    val result = BufferedImage(width, height, BufferedImage.TYPE_INT_RGB)
    for (y in 0 until height) {
        for (x in 0 until width) {
            val inBoth = x < minOf(expected.width, actual.width) && y < minOf(expected.height, actual.height)
            val same = inBoth && samePixel(expected, actual, x, y, sameLetters)
            result.setRGB(x, y, if (same) faded(actual.getRGB(x, y)) else DIFFERENCE_RGB)
        }
    }
    return result
}

/** A quarter of the brightness, so that the red stands out. */
private fun faded(pixel: Int) = pixel shr 2 and 0x3F3F3F

private fun samePixel(
    expected: BufferedImage,
    actual: BufferedImage,
    x: Int,
    y: Int,
    sameLetters: Boolean,
) = similar(expected.getRGB(x, y), actual.getRGB(x, y)) ||
    (!sameLetters && actual.fitsInto(expected, x, y) && expected.fitsInto(actual, x, y))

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

/** Whether the pixel lies between the darkest and the lightest one around it in [other]. */
private fun BufferedImage.fitsInto(
    other: BufferedImage,
    x: Int,
    y: Int,
): Boolean {
    val around =
        (maxOf(y - 1, 0)..minOf(y + 1, height - 1)).flatMap { row ->
            (maxOf(x - 1, 0)..minOf(x + 1, width - 1)).map { column -> other.getRGB(column, row) }
        }
    val pixel = getRGB(x, y)
    return Channels.all { shift ->
        pixel.channel(shift) in
            around.minOf { it.channel(shift) } - ALLOWED_STEP..around.maxOf { it.channel(shift) } + ALLOWED_STEP
    }
}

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

private val onMac = System.getProperty("os.name").startsWith("Mac")

/** Subtitles use the fonts of the device, and add-ons write emojis into the names of their streams. */
private val WithSystemFont =
    setOf("streams", "settings-subtitles", "settings-subtitles-advanced", "player-subtitles", "player-tracks", "player-audio")
