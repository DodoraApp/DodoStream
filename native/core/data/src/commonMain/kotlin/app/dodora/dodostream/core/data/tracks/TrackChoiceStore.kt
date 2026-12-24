package app.dodora.dodostream.core.data.tracks

import app.dodora.dodostream.core.data.db.UserStore
import app.dodora.dodostream.core.model.TitleId
import app.dodora.dodostream.core.model.tracks.PictureFit
import app.dodora.dodostream.core.model.tracks.RememberedTracks
import app.dodora.dodostream.core.model.tracks.SubtitleChoice
import app.dodora.dodostream.core.model.tracks.TrackLanguage

/** The languages, the delay and the picture fit that somebody chose for a series or a movie. Only a choice by hand belongs here. */
class TrackChoiceStore(
    private val store: UserStore,
) {
    suspend fun remembered(title: TitleId): RememberedTracks =
        store.read {
            val row = trackQueriesQueries.trackChoice(title.value).executeAsOneOrNull() ?: return@read RememberedTracks()
            RememberedTracks(
                audio = TrackLanguage.of(row.audio_language),
                subtitles = row.subtitle_language?.let(::readChoice),
                subtitleDelayMs = row.subtitle_delay_ms ?: 0,
                picture = if (row.picture_fit == FILL) PictureFit.Fill else PictureFit.Whole,
            )
        }

    suspend fun rememberAudio(
        title: TitleId,
        language: TrackLanguage,
    ) = store.write<Unit> { trackQueriesQueries.setAudioLanguage(title = title.value, language = language.tag) }

    suspend fun rememberSubtitles(
        title: TitleId,
        choice: SubtitleChoice,
    ) = store.write<Unit> { trackQueriesQueries.setSubtitleLanguage(title = title.value, language = choice.stored()) }

    suspend fun rememberDelay(
        title: TitleId,
        delayMs: Long,
    ) = store.write<Unit> { trackQueriesQueries.setSubtitleDelay(title = title.value, delayMs = delayMs.takeIf { it != 0L }) }

    suspend fun rememberPicture(
        title: TitleId,
        fit: PictureFit,
    ) = store.write<Unit> { trackQueriesQueries.setPictureFit(title = title.value, fit = FILL.takeIf { fit == PictureFit.Fill }) }
}

private const val FILL = "fill"
private const val OFF = "none"
private const val FORCED = " forced"

/** `none`, `de`, or `de forced` for only the foreign parts. */
private fun SubtitleChoice.stored(): String =
    when (this) {
        SubtitleChoice.Off -> OFF
        is SubtitleChoice.Language -> language.tag + if (isForced) FORCED else ""
    }

private fun readChoice(stored: String): SubtitleChoice? =
    if (stored == OFF) {
        SubtitleChoice.Off
    } else {
        TrackLanguage.of(stored.removeSuffix(FORCED))?.let { SubtitleChoice.Language(it, stored.endsWith(FORCED)) }
    }
