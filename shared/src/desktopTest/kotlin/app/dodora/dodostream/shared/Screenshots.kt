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
 */
@OptIn(ExperimentalTestApi::class)
internal fun SkikoComposeUiTest.assertScreenshot(name: String) {
    waitForIdle()
    val actual = captureToImage().toAwtImage()
    val expectedFile = File(System.getProperty("dodo.screenshotDir"), "$name.png")
    if (System.getProperty("dodo.recordScreenshots").toBoolean()) {
        actual.writeTo(expectedFile)
        return
    }
    val problem =
        when {
            !expectedFile.exists() -> "has no reviewed image"
            else -> difference(ImageIO.read(expectedFile), actual)
        } ?: return
    val actualFile = File(System.getProperty("dodo.screenshotOutput"), "$name.png")
    actual.writeTo(actualFile)
    fail("$name $problem. Current image: $actualFile. If the change is intended, record with -Pdodo.recordScreenshots=true.")
}

/** What differs, or `null` when the images look the same. Tiny differences come from anti-aliasing. */
internal fun difference(
    expected: BufferedImage,
    actual: BufferedImage,
): String? {
    if (expected.width != actual.width || expected.height != actual.height) {
        return "is ${actual.width}x${actual.height} instead of ${expected.width}x${expected.height}"
    }
    var changed = 0
    for (y in 0 until actual.height) {
        for (x in 0 until actual.width) {
            if (!similar(expected.getRGB(x, y), actual.getRGB(x, y))) changed++
        }
    }
    return if (changed > actual.width * actual.height * ALLOWED_SHARE) "differs in $changed pixels" else null
}

private fun similar(
    first: Int,
    second: Int,
) = listOf(0, 8, 16).all { shift -> abs((first shr shift and 0xFF) - (second shr shift and 0xFF)) <= ALLOWED_STEP }

private fun BufferedImage.writeTo(file: File) {
    file.parentFile.mkdirs()
    ImageIO.write(this, "png", file)
}

private const val ALLOWED_STEP = 12

/** Small enough that a moved line of text or a missing focus ring fails. */
private const val ALLOWED_SHARE = 0.0002
