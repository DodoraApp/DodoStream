package app.dodora.dodostream.core.model.tracks

/** What somebody chose for the subtitles of a title. */
sealed interface SubtitleChoice {
    data object Off : SubtitleChoice

    data class Language(
        val language: TrackLanguage,
        /** Only the foreign parts. */
        val isForced: Boolean = false,
    ) : SubtitleChoice

    companion object {
        /** What to remember of [option], or null if it says no language and nothing can be found again. */
        fun of(option: SubtitleOption?): SubtitleChoice? =
            if (option == null) Off else option.language?.let { Language(it, option.isForced) }
    }
}

/** What stays with a title. Null means that nobody ever chose. */
data class RememberedTracks(
    val audio: TrackLanguage? = null,
    val subtitles: SubtitleChoice? = null,
    /** Positive: the subtitles come later. */
    val subtitleDelayMs: Long = 0,
    val picture: PictureFit = PictureFit.Whole,
)

/**
 * The sound a file starts with: the [remembered] language of the title, then the [languages] of the profile, then the
 * default track of the file. Null only without [tracks].
 */
fun startAudio(
    tracks: List<AudioTrack>,
    remembered: TrackLanguage?,
    languages: List<String>,
): AudioTrack? {
    val candidates = tracks.filter { !it.isExtra }.ifEmpty { tracks }
    for (wanted in listOfNotNull(remembered) + languages.mapNotNull(TrackLanguage::of)) {
        val best =
            candidates.filter { it.language?.code == wanted.code }.minWithOrNull(
                compareBy({ it.language != wanted }, { !it.isDefault }),
            )
        if (best != null) return best
    }
    return candidates.find { it.isDefault } ?: candidates.firstOrNull()
}

/** The subtitles a file starts with, as far as it can be said. */
sealed interface StartSubtitles {
    data class Show(
        val option: SubtitleOption,
    ) : StartSubtitles

    data object Off : StartSubtitles

    /** Only an add-on can have what is wanted: ask them, and decide again with every answer. */
    data object AskAddons : StartSubtitles
}

/**
 * Decides with the [options] that are known: the ones in the file and in the stream at first, later also those of the
 * add-ons. [isComplete] says that no more will come. Stop asking after the first [StartSubtitles.Show] or
 * [StartSubtitles.Off]: whoever reads already must not lose the text to a later answer.
 *
 * - The choice in this title counts first, also "off".
 * - Whoever hears one of their [languages] sees only the foreign parts. Sound that names no language counts as understood.
 * - Otherwise the first of the [languages]. What is in the file goes before the add-ons, because it fits and costs nothing.
 */
fun startSubtitles(
    options: List<SubtitleOption>,
    audio: AudioTrack?,
    remembered: SubtitleChoice?,
    languages: List<String>,
    isComplete: Boolean,
): StartSubtitles {
    if (remembered == SubtitleChoice.Off) return StartSubtitles.Off
    if (remembered is SubtitleChoice.Language) {
        val found = options.best(remembered.language, remembered.isForced)
        if (found != null) return StartSubtitles.Show(found)
        // Foreign parts are worth no request: hardly any add-on says which file has only those.
        if (!isComplete && !remembered.isForced) return StartSubtitles.AskAddons
    }
    val wanted = languages.mapNotNull(TrackLanguage::of)
    val heard = audio?.language
    if (heard == null || wanted.isEmpty() || wanted.any { it.code == heard.code }) {
        val forced = (heard ?: wanted.firstOrNull())?.let { options.best(it, isForced = true) }
        return if (forced == null) StartSubtitles.Off else StartSubtitles.Show(forced)
    }
    val inFile = options.filter { it.source == SubtitleOption.Source.File }
    wanted.firstNotNullOfOrNull { inFile.best(it) }?.let { return StartSubtitles.Show(it) }
    // While answers are missing, only the first language is certain to be the best one.
    val certain = if (isComplete) wanted else wanted.take(1)
    certain.firstNotNullOfOrNull { options.best(it) }?.let { return StartSubtitles.Show(it) }
    return if (isComplete) StartSubtitles.Off else StartSubtitles.AskAddons
}

/**
 * Which options of one language to take first: full subtitles, then what is in the file, then without descriptions of
 * sounds, then those with their own look. Otherwise the order of the file and of the add-ons stays.
 */
val RecommendedOrder: Comparator<SubtitleOption> =
    compareBy({ it.isForced }, { it.source != SubtitleOption.Source.File }, { it.isForHardOfHearing }, { !it.isStyled })

private fun List<SubtitleOption>.best(
    language: TrackLanguage,
    isForced: Boolean = false,
): SubtitleOption? {
    val same = filter { it.isForced == isForced && it.language?.code == language.code }
    return same.filter { it.language == language }.minWithOrNull(RecommendedOrder) ?: same.minWithOrNull(RecommendedOrder)
}
