package app.dodora.dodostream.core.data.streams

import app.dodora.dodostream.core.data.cache.Cached
import app.dodora.dodostream.core.model.AddonId
import app.dodora.dodostream.core.model.Stream
import app.dodora.dodostream.core.model.library.externalIdOf
import app.dodora.dodostream.core.model.streams.isPeerToPeer
import app.dodora.dodostream.core.model.streams.listStreams

// Lines for a bug report, which people hand over and post in public. So they say what kind of thing happened and never
// which: no title, no ID, no file name, no address and no name of an add-on. An add-on goes by its place on the Add-ons
// page, counted from 1, which only the user can turn into a name.

/** What is asked for, which add-ons are left out, and which the profile does not use. */
internal fun askedLine(
    video: VideoRequest,
    asked: List<Int>,
    skipped: List<Int>,
    off: List<Int>,
): String =
    "asking for ${kindOf(video.type)} with ${idKindOf(video.videoId)} ID; " +
        "add-ons asked: ${asked.numbers()}; without streams for it: ${skipped.numbers()}; " +
        "off for this profile: ${off.numbers()}"

/** How the add-on at [place] answered. Null while it has not. */
internal fun answerLine(
    place: Int,
    answer: Cached<List<Stream>>,
): String? {
    val outcome =
        when (answer) {
            Cached.Loading -> return null

            Cached.NothingFound -> "no streams"

            // The reason and a status code, see RequestError.
            is Cached.Failed -> "failed (${answer.error.message})"

            is Cached.Found -> found(answer.value)
        }
    return "add-on $place: $outcome"
}

private fun found(streams: List<Stream>): String {
    val listed = listStreams(NOBODY, streams)
    val playable = listed.count { it.option.link != null && !it.stream.isPeerToPeer }
    val external = listed.count { it.externalAddress != null }
    return "${streams.size} streams, $playable playable, $external for another app, ${streams.size - playable - external} unsupported"
}

private fun List<Int>.numbers() = if (isEmpty()) "none" else joinToString()

/** Only the types of the protocol; an add-on may make up its own, and name itself with it. */
private fun kindOf(type: String) = type.takeIf { it in KNOWN_TYPES } ?: "another type"

/** The database the ID belongs to, without the number. */
private fun idKindOf(videoId: String): String {
    val parts = videoId.split(':')
    val id = if (parts[0].startsWith("tt")) parts[0] else parts.take(2).joinToString(":")
    return externalIdOf(id)?.source?.key ?: "an add-on's own"
}

private val KNOWN_TYPES = setOf("movie", "series", "channel", "tv", "anime")
private val NOBODY = AddonId(0)
