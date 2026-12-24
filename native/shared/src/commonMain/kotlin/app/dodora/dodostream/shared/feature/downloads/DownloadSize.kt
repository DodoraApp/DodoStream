package app.dodora.dodostream.shared.feature.downloads

import androidx.compose.runtime.Composable
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.downloads_gigabytes
import app.dodora.dodostream.core.designsystem.resources.downloads_megabytes
import app.dodora.dodostream.shared.feature.tracks.decimalText
import org.jetbrains.compose.resources.stringResource
import kotlin.math.ceil
import kotlin.math.round

/** "1.4 GB" or "980 MB", counted in thousands as the settings of Android do. [roundUp] is for space that is needed. */
@Composable
internal fun sizeText(
    bytes: Long,
    roundUp: Boolean = false,
): String {
    fun rounded(number: Double) = if (roundUp) ceil(number) else round(number)
    return if (bytes >= GIGABYTE) {
        stringResource(Res.string.downloads_gigabytes, decimalText(rounded(bytes / (GIGABYTE / 10)) / 10))
    } else {
        stringResource(Res.string.downloads_megabytes, rounded(bytes / MEGABYTE).toInt().coerceAtLeast(1))
    }
}

private const val GIGABYTE = 1_000_000_000.0
private const val MEGABYTE = 1_000_000.0
