package app.dodora.dodostream.shared

import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.abs
import kotlin.test.fail

/**
 * Compares the whole window, dialogs included, with the reviewed image [name]. A missing or different image fails and
 * leaves the current one in `build/screenshots`.
 *
 * The images come from macOS. Other systems smooth the edges of letters differently, so there [difference] looks at the
 * neighbours too, and an image with a font of the system is only checked for its size.
 */
@OptIn(ExperimentalTestApi::class)
internal fun SkikoComposeUiTest.assertScreenshot(name: String) {
    waitForIdle()
    val actual = captureToImage().toAwtImage()
    val expectedFile = File(System.getProperty("dodo.screenshotDir"), "$name.png")
    if (System.getProperty("dodo.recordScreenshots").toBoolean()) {
        check(onMac) { "Record on macOS: the letters of other systems differ from the rest of the images." }
        actual.writeTo(expectedFile)
        return
    }
    val problem =
        when {
            !expectedFile.exists() -> "has no reviewed image"
            !onMac && name.substringAfter('/') in WithSystemFont -> sizeDifference(ImageIO.read(expectedFile), actual)
            else -> difference(ImageIO.read(expectedFile), actual, sameLetters = onMac)
        } ?: return
    val actualFile = File(System.getProperty("dodo.screenshotOutput"), "$name.png")
    actual.writeTo(actualFile)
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
            val same =
                similar(expected.getRGB(x, y), actual.getRGB(x, y)) ||
                    (!sameLetters && actual.fitsInto(expected, x, y) && expected.fitsInto(actual, x, y))
            if (!same) changed++
        }
    }
    return if (changed > actual.width * actual.height * ALLOWED_SHARE) "differs in $changed pixels" else null
}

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

/** Small enough that a moved line of text or a missing focus ring fails. */
private const val ALLOWED_SHARE = 0.0002

private val Channels = listOf(0, 8, 16)

private val onMac = System.getProperty("os.name").startsWith("Mac")

/** Subtitles use the fonts of the device, and add-ons write emojis into the names of their streams. */
private val WithSystemFont =
    setOf("streams", "settings-subtitles", "settings-subtitles-advanced", "player-subtitles", "player-tracks", "player-audio")
