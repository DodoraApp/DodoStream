package app.dodora.dodostream.shared.language

import android.os.LocaleList
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import java.util.Locale

/** Android's own language per app needs version 13, and would be the same for every profile. */
@Composable
internal actual fun UseLocale(code: String?) {
    // Android sets its own languages again whenever the configuration changes, such as the orientation.
    val configuration = LocalConfiguration.current
    remember(code, configuration) {
        setLocale(code)
    }
}

internal actual fun setLocale(code: String?) {
    val device = deviceLocales()
    val chosen =
        code?.let { tag ->
            val wanted = Locale.forLanguageTag(tag)
            // The device's own locale keeps its region, unless the code names another one.
            device.firstOrNull { it.language == wanted.language && (wanted.country.isEmpty() || it.country == wanted.country) } ?: wanted
        }
    LocaleList.setDefault(LocaleList(*(listOfNotNull(chosen) + device).distinct().toTypedArray()))
}
