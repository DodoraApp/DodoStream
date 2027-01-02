package app.dodora.dodostream.shared.language

import app.dodora.dodostream.core.model.settings.selectableLanguage

/**
 * The name of a language in the language of the app, such as "German" or "Alemão". [code] is ISO 639, with a region or script where it
 * matters (`pt-BR`).
 */
internal expect fun languageName(code: String): String

/** The languages set on the device, the most wanted one first. */
internal fun deviceLanguages(): List<String> = platformLanguages().mapNotNull(::selectableLanguage).distinct()

/** Whether the first Portuguese among the languages of the device is that of Brazil. */
internal expect fun isBrazilianDevice(): Boolean

/** The language codes the platform names, which may be old ones. */
internal expect fun platformLanguages(): List<String>
