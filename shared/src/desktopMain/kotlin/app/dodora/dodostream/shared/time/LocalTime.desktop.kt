package app.dodora.dodostream.shared.time

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import java.text.DateFormat
import java.util.Date
import java.util.TimeZone

internal actual fun localMillis(at: Long): Long = at + TimeZone.getDefault().getOffset(at)

@Composable
internal actual fun rememberTimeFormat(): (at: Long) -> String =
    remember {
        val format = DateFormat.getTimeInstance(DateFormat.SHORT)
        return@remember { at -> format.format(Date(at)).withPlainSpaces() }
    }
