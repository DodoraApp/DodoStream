package app.dodora.dodostream.shared.time

import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import java.util.Date
import java.util.TimeZone

internal actual fun localMillis(at: Long): Long = at + TimeZone.getDefault().getOffset(at)

/** Asks for the format each time: 12 or 24 hours and the time zone may change while the app is open. */
@Composable
internal actual fun rememberTimeFormat(): (at: Long) -> String {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    return remember(context, configuration) {
        { at -> DateFormat.getTimeFormat(context).format(Date(at)).withPlainSpaces() }
    }
}
