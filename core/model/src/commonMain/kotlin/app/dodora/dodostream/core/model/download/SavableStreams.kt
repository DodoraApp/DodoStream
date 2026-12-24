package app.dodora.dodostream.core.model.download

import app.dodora.dodostream.core.model.attempts.StreamKey
import app.dodora.dodostream.core.model.attempts.StreamLink
import app.dodora.dodostream.core.model.attempts.StreamOption

private val PLAYLIST_NAMES = listOf(".m3u8", ".m3u", ".mpd", ".ism", ".ism/manifest")
private val PLAYLIST_TYPES = listOf("mpegurl", "dash+xml", "vnd.ms-sstr")
private val PLAYLIST_STARTS = listOf("#EXTM3U", "<MPD", "<SmoothStreamingMedia")
private val PAGE_TYPES = listOf("text/html", "application/json", "text/plain", "application/xml", "text/xml")

/** Whether the address already says that it leads to a playlist and not to one file. The answer of the server decides. */
val StreamLink.isPlaylist: Boolean
    get() {
        val path = url.substringBefore('#').substringBefore('?').lowercase()
        return PLAYLIST_NAMES.any(path::endsWith)
    }

/** What a server sends instead of the file that was asked for. */
enum class NoFile { Playlist, Page }

/** Null if an answer with this [contentType] that begins with [start] is a file. */
fun noFile(
    contentType: String?,
    start: ByteArray,
): NoFile? {
    val type = contentType?.lowercase().orEmpty()
    val text = start.decodeToString(0, minOf(start.size, LOOK_AT_BYTES)).trimStart('\uFEFF', ' ', '\n', '\r', '\t')
    val looksLikeText = text.startsWith("<") || text.startsWith("{") || text.startsWith("[")
    return when {
        PLAYLIST_TYPES.any { it in type } || PLAYLIST_STARTS.any { text.contains(it, ignoreCase = true) } -> NoFile.Playlist

        // Some servers call every file a text, so the first bytes have to agree.
        PAGE_TYPES.any { it in type } && (looksLikeText || "html" in type) -> NoFile.Page

        text.startsWith("<!doctype html", ignoreCase = true) || text.startsWith("<html", ignoreCase = true) -> NoFile.Page

        else -> null
    }
}

/**
 * The stream that was chosen for a download in a fresh list. Its key can hold an address that changes with every request;
 * then another one of the same group is the closest there is, and the file itself tells whether it is the same.
 */
fun List<StreamOption>.chosenBefore(
    key: StreamKey?,
    bingeGroup: String?,
): StreamOption? {
    val savable = filter { it.link?.isPlaylist == false }
    return savable.find { it.key == key }
        ?: bingeGroup?.let { group ->
            savable.filter { it.bingeGroup == group }.let { same -> same.find { it.key.addon == key?.addon } ?: same.firstOrNull() }
        }
}

private const val LOOK_AT_BYTES = 512
