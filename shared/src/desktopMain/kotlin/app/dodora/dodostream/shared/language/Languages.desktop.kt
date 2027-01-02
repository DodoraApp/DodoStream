package app.dodora.dodostream.shared.language

import java.util.Locale

internal actual fun languageName(code: String): String {
    val locale = Locale.getDefault()
    return Locale.forLanguageTag(code).getDisplayName(locale).replaceFirstChar { it.titlecase(locale) }
}

internal actual fun isBrazilianDevice(): Boolean = DeviceLocale.language == "pt" && DeviceLocale.country == "BR"

internal actual fun platformLanguages(): List<String> = listOf(DeviceLocale.language)
