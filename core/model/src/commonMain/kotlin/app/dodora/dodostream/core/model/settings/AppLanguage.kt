package app.dodora.dodostream.core.model.settings

/** The languages the app is translated into, in the order they are offered. */
enum class AppLanguage(
    /** ISO 639-1, also the text in the database. */
    val code: String,
) {
    English("en"),
    German("de"),
    Portuguese("pt"),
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
        fun stored(code: String?): AppLanguage? = entries.firstOrNull { it.code == code }
    }
}
