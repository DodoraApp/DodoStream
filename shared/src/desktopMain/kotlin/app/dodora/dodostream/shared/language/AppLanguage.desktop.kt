package app.dodora.dodostream.shared.language

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import java.util.Locale

/** Read before the app sets its own. */
internal val DeviceLocale: Locale = Locale.getDefault()

@Composable
internal actual fun UseLocale(code: String?) {
    remember(code) { Locale.setDefault(code?.let(Locale::forLanguageTag) ?: DeviceLocale) }
}
