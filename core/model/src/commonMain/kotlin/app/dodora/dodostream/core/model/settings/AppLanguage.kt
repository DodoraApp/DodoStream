package app.dodora.dodostream.core.model.settings

/** The languages the app is translated into, in the order they are offered. */
enum class AppLanguage(
    /** ISO 639-1, also the text in the database. */
    val code: String,
) {
    English("en"),
    German("de"),
    Portuguese("pt"),
    ;

    companion object {
        /** Null for the language of the device, also when this version does not know [code]. */
        fun stored(code: String?): AppLanguage? = entries.firstOrNull { it.code == code }
    }
}
