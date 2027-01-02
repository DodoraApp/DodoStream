package app.dodora.dodostream.core.model.settings

/** The languages the app is translated into, in the order they are offered. */
enum class AppLanguage(
    /** ISO 639-1, with a region where the variants differ; also the text in the database. */
    val code: String,
) {
    English("en"),
    German("de"),
    BrazilianPortuguese("pt-BR"),
    Portuguese("pt-PT"),
    Spanish("es"),
    French("fr"),
    Italian("it"),
    Dutch("nl"),
    Polish("pl"),
    Turkish("tr"),
    Romanian("ro"),
    Czech("cs"),
    Hungarian("hu"),
    Swedish("sv"),
    Danish("da"),
    Norwegian("nb"),
    Finnish("fi"),
    Indonesian("id"),
    ;

    companion object {
        /** Null for the language of the device, also when this version does not know [code]. */
        fun stored(
            code: String?,
            isBrazilianDevice: Boolean,
        ): AppLanguage? =
            // Versions with one Portuguese wrote "pt", and people saw it as their device's region suggests.
            if (code == "pt") {
                if (isBrazilianDevice) BrazilianPortuguese else Portuguese
            } else {
                entries.firstOrNull { it.code == code }
            }
    }
}
