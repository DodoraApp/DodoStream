package app.dodora.dodostream.core.model.tracks

import app.dodora.dodostream.core.model.AddonId
import app.dodora.dodostream.core.model.Subtitle
import app.dodora.dodostream.core.model.streams.fingerprint

/** One sound track of a file. */
data class AudioTrack(
    /** Finds the track in the engine; unique in one file. */
    val key: String,
    val language: TrackLanguage?,
    /** What the file says about it beyond the language. */
    val label: String? = null,
    val isDefault: Boolean = false,
    /** Commentary or audio description: never chosen automatically. */
    val isExtra: Boolean = false,
    val channels: Int? = null,
) {
    companion object {
        /** From what the engine reads in the file. Files often put into the [label] what belongs into a field. */
        fun of(
            key: String,
            language: String?,
            label: String? = null,
            isDefault: Boolean = false,
            isExtra: Boolean = false,
            channels: Int? = null,
        ) = AudioTrack(
            key = key,
            language = TrackLanguage.of(language) ?: label?.let(TrackLanguage::ofName),
            label = label?.beyond { channels != null && it in channelWords },
            isDefault = isDefault,
            isExtra = isExtra || words(label.orEmpty()).any { it in extraWords },
            channels = channels?.takeIf { it > 0 },
        )
    }
}

/** Where a subtitle file is. The address may hold a personal key, so it never gets into a log. */
data class SubtitleAddress(
    val url: String,
) {
    override fun toString() = "SubtitleAddress"
}

/** One choice of subtitles, from the file or from an add-on. */
data class SubtitleOption(
    /** Unique among all options of a stream, and the same after asking again. */
    val key: String,
    val language: TrackLanguage?,
    val source: Source,
    /** What the source says about it beyond the language. */
    val label: String? = null,
    /** Only the foreign parts of a film whose sound is in this language. */
    val isForced: Boolean = false,
    val isDefault: Boolean = false,
    /** Also describes sounds. */
    val isForHardOfHearing: Boolean = false,
    /** Brings its own fonts, colors and places, and so also translates signs where they are. */
    val isStyled: Boolean = false,
    /** Null if nothing says it. */
    val format: SubtitleFormat? = null,
) {
    sealed interface Source {
        /** A track of the file, which the engine draws or hands over. */
        data object File : Source

        data class Addon(
            val addon: AddonId,
            val name: String,
            val address: SubtitleAddress,
        ) : Source
    }

    companion object {
        /** From what the engine reads in the file. [id] finds the track in the engine. */
        fun inFile(
            id: String,
            language: String?,
            label: String? = null,
            isForced: Boolean = false,
            isDefault: Boolean = false,
            isForHardOfHearing: Boolean = false,
            isStyled: Boolean = false,
            format: SubtitleFormat? = null,
        ): SubtitleOption {
            val words = words(label.orEmpty())
            return SubtitleOption(
                key = "file:$id",
                language = TrackLanguage.of(language) ?: label?.let(TrackLanguage::ofName),
                source = Source.File,
                label = label?.beyond(::isMark),
                isForced = isForced || words.any { it in forcedWords },
                isDefault = isDefault,
                isForHardOfHearing = isForHardOfHearing || words.any { it in hardOfHearingWords },
                isStyled = isStyled,
                format = format,
            )
        }

        /** What [addon] sent, in its order: for a video, or together with a stream. Each file is there once. */
        fun fromAddon(
            addon: AddonId,
            name: String,
            subtitles: List<Subtitle>,
        ): List<SubtitleOption> {
            val ids = subtitles.groupingBy { it.id }.eachCount()
            return subtitles
                .filter { it.url.isNotBlank() }
                .distinctBy { it.url }
                .map { subtitle ->
                    val words = words(subtitle.lang)
                    // The ID may be an address as well, so neither of them goes into the key.
                    val unique = subtitle.id.takeIf { it.isNotBlank() && ids[it] == 1 } ?: subtitle.url
                    SubtitleOption(
                        key = "addon:${addon.value}:${fingerprint(unique)}",
                        language = TrackLanguage.of(subtitle.lang),
                        source = Source.Addon(addon, name, SubtitleAddress(subtitle.url)),
                        // A label of the add-on stands as sent, also if it only names what a badge says.
                        label = subtitle.label?.beyond { false } ?: subtitle.lang.beyond(::isMark),
                        isForced = subtitle.forced ?: words.any { it in forcedWords },
                        isForHardOfHearing = subtitle.hearingImpaired ?: words.any { it in hardOfHearingWords },
                        format = SubtitleFormat.ofAddress(subtitle.url),
                    )
                }.distinctBy { it.key }
        }
    }
}

/** The text, if it says more than the language and what [isKnown]. */
private inline fun String.beyond(isKnown: (String) -> Boolean): String? =
    trim().takeIf { text -> words(text).any { !TrackLanguage.isAboutLanguage(it) && !isKnown(it) } }

private fun isMark(word: String) = word in forcedWords || word in hardOfHearingWords || word in markFillers

private val forcedWords = setOf("forced", "erzwungen", "forcé", "forcés", "forzado", "forzados", "forçado", "forçada", "forçadas", "signs")
private val hardOfHearingWords = setOf("sdh", "cc", "hearing", "hörgeschädigte", "surdos", "sordos")
private val markFillers = setOf("songs", "for", "the", "hard", "deaf", "of", "impaired", "and", "für", "para", "only")

/** The channels say it already. */
private val channelWords = setOf("5", "7", "2", "1", "0", "mono", "stereo", "surround")
private val extraWords =
    setOf(
        "commentary",
        "kommentar",
        "audiokommentar",
        "comentario",
        "comentarios",
        "comentário",
        "comentários",
        "commentaire",
        "commentaires",
        "description",
        "descriptive",
        "described",
        "audiodescription",
        "audiodeskription",
        "audiodescrição",
        "audiodescripción",
        "descrição",
    )
