package app.dodora.dodostream.core.model.download

import app.dodora.dodostream.core.model.EpisodeKey
import app.dodora.dodostream.core.model.library.JournalEpisode
import app.dodora.dodostream.core.model.library.JournalTitle
import kotlin.jvm.JvmInline

@JvmInline
value class DownloadId(
    val value: Long,
)

enum class DownloadState(
    /** The text in the database. */
    val key: String,
) {
    /** An episode of a season for which the user has to choose a stream. */
    NeedsStream("needs_stream"),
    Queued("queued"),
    Running("running"),
    Paused("paused"),
    Failed("failed"),
    Done("done"),
    ;

    companion object {
        fun stored(key: String): DownloadState = entries.first { it.key == key }
    }
}

enum class DownloadFailure(
    /** The text in the database. */
    val key: String,
) {
    /** The device is full. Nothing else starts until there is space again. */
    Storage("storage"),

    /** The link is dead and the add-on has no new one. */
    Gone("gone"),

    /** A playlist of many parts, or a file whose end nobody tells. */
    NotSavable("not_savable"),

    /** The server does not answer or breaks off again and again. */
    Connection("connection"),
    ;

    companion object {
        /** A text of a newer version reads as the failure that can simply be tried again. */
        fun stored(key: String): DownloadFailure = entries.firstOrNull { it.key == key } ?: Connection
    }
}

/** A title or an episode on its way to the device, or already there. */
data class Download(
    val id: DownloadId,
    val title: JournalTitle,
    /** Null for a movie. */
    val episode: JournalEpisode?,
    val state: DownloadState,
    val failure: DownloadFailure? = null,
    val bytesDone: Long = 0,
    /** Null until the server has told it. */
    val bytesTotal: Long? = null,
) {
    val episodeKey: EpisodeKey get() = episode?.key ?: EpisodeKey.Title

    /** From 0 to 1, or null while the size is unknown. */
    val progress: Float?
        get() = bytesTotal?.takeIf { it > 0 }?.let { (bytesDone.toFloat() / it).coerceIn(0f, 1f) }
}

/** What happens to a file once it was watched. */
enum class AfterWatching(
    /** The text in the database. */
    val key: String,
) {
    Ask("ask"),
    Delete("delete"),
    Keep("keep"),
}
