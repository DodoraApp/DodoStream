package app.dodora.dodostream.core.data.legacy

/** What the old app (up to 0.12) left on this device. It is only read: nothing here changes or deletes it. */
fun interface LegacyStorage {
    fun read(): LegacyContent
}

sealed interface LegacyContent {
    /** The app was never on this device. */
    data object None : LegacyContent

    /** There is something, but it cannot be read. */
    data object Unreadable : LegacyContent

    /** The JSON of its two stores, each null when the app never wrote it. */
    class Found(
        val profiles: String?,
        val addons: String?,
    ) : LegacyContent
}
