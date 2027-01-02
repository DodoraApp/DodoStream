package app.dodora.dodostream.shared.language

import android.content.res.Resources
import java.util.Locale

internal actual fun languageName(code: String): String {
    val locale = Locale.getDefault()
    return Locale.forLanguageTag(code).getDisplayName(locale).replaceFirstChar { it.titlecase(locale) }
}

internal actual fun platformLanguages(): List<String> = deviceLocales().map { it.language }

internal actual fun isBrazilianDevice(): Boolean = deviceLocales().firstOrNull { it.language == "pt" }?.country == "BR"

/** What is set on the device, whatever language the app has. */
internal fun deviceLocales(): List<Locale> = Resources.getSystem().configuration.locales.let { list -> List(list.size()) { list[it] } }
