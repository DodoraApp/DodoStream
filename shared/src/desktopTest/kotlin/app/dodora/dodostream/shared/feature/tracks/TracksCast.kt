package app.dodora.dodostream.shared.feature.tracks

import app.dodora.dodostream.core.data.cache.Cached
import app.dodora.dodostream.core.data.request.RequestError
import app.dodora.dodostream.core.data.subtitles.AddonSubtitles
import app.dodora.dodostream.core.model.AddonId
import app.dodora.dodostream.core.model.Subtitle
import app.dodora.dodostream.core.model.tracks.AudioTrack
import app.dodora.dodostream.core.model.tracks.SubtitleFormat
import app.dodora.dodostream.core.model.tracks.SubtitleOption

/** A file with three sound tracks and three subtitles, and add-ons in every state. */
internal object TracksCast {
    val sound =
        listOf(
            AudioTrack.of("en", "eng", "Surround 5.1", isDefault = true, channels = 6),
            AudioTrack.of("de", "ger", "Deutsch", channels = 2),
            AudioTrack.of("extra", "eng", "Director's commentary", channels = 2),
        )
    val inFile =
        listOf(
            SubtitleOption.inFile("de", "ger", isStyled = true, format = SubtitleFormat.Ass),
            SubtitleOption.inFile("de-forced", "ger", "German (forced)", isForced = true, format = SubtitleFormat.Pgs),
            SubtitleOption.inFile("en", "eng", "English SDH", format = SubtitleFormat.Srt),
        )

    fun answer(
        id: Long,
        name: String,
        vararg languages: String,
    ) = AddonSubtitles(
        AddonId(id),
        name,
        Cached.Found(
            SubtitleOption.fromAddon(AddonId(id), name, languages.mapIndexed { i, it -> Subtitle("$i", "https://$id.test/$i.srt", it) }),
        ),
    )

    /** As the large sources answer: every language many times. */
    val dozens = answer(1, "Lantern Row", *Array(48) { listOf("eng", "ger", "fre", "pob", "spa", "jpn", "ara", "tlh")[it % 8] })
    val loading = AddonSubtitles(AddonId(2), "Slow Boat", Cached.Loading)
    val failed = AddonSubtitles(AddonId(3), "Dead Letter", Cached.Failed(RequestError(RequestError.Reason.TooSlow)))

    val full =
        TracksState(
            audio = sound,
            audioKey = "en",
            subtitles = inFile,
            addons = listOf(dozens, loading, failed),
            languages = listOf("de", "en"),
        )

    /** The key of the option at [index] among those that Lantern Row has for [language]. */
    fun fromAddon(
        language: String,
        index: Int = 0,
    ) = dozens.options.filter { it.language?.tag == language }[index].key
}
