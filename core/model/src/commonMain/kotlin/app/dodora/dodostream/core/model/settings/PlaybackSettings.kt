package app.dodora.dodostream.core.model.settings

/** How a profile wants to watch. Languages are ISO 639-1 codes, the most wanted one first. */
data class PlaybackSettings(
    /** Play starts the first stream instead of showing the list. */
    val startsFirstStream: Boolean = true,
    /** Empty while the languages of the device count. */
    val audioLanguages: List<String> = emptyList(),
    /** Empty while the languages of the device count, null for no subtitles. */
    val subtitleLanguages: List<String>? = emptyList(),
)
