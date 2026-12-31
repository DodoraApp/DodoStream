package app.dodora.dodostream.core.model.streams

import app.dodora.dodostream.core.model.Stream
import app.dodora.dodostream.core.model.library.parseTime

/** What a stream says about itself, in the fields of extended add-ons or in its text. Everything may be unknown. */
data class StreamFacts(
    /** In lines, such as 1080. */
    val resolution: Int? = null,
    val bytes: Long? = null,
    /** False: the service has to fetch it first. */
    val cached: Boolean? = null,
    val service: String? = null,
    val source: String? = null,
    val publishedMillis: Long? = null,
    val durationSeconds: Double? = null,
) {
    /** Bits per second, if both the size and the duration are known. */
    val bitsPerSecond: Long?
        get() = if (bytes == null || durationSeconds == null) null else (bytes * BITS_PER_BYTE / durationSeconds).toLong()
}

fun Stream.facts(): StreamFacts {
    // The name is the label of the add-on. The file comes last, because packs are named after their best episode.
    val texts = listOfNotNull(name, title, description, behaviorHints?.filename)
    // Nothing of a peer-to-peer stream is filtered by what it claims, so it is always counted.
    val hints = behaviorHints.takeUnless { isPeerToPeer }
    return StreamFacts(
        resolution = (texts + listOfNotNull(behaviorHints?.folderName)).firstNotNullOfOrNull(::resolutionIn),
        bytes = behaviorHints?.videoSize?.takeIf { it > 0 } ?: texts.firstNotNullOfOrNull(::bytesIn),
        cached = hints?.cached,
        service = hints?.service,
        source = hints?.indexer,
        publishedMillis = parseTime(hints?.publishDate),
        durationSeconds = hints?.duration?.takeIf { it > 0 },
    )
}

private fun resolutionIn(text: String): Int? =
    RESOLUTION.find(text)?.let { match ->
        match.groupValues[1].toIntOrNull() ?: if (match.value.equals("fhd", ignoreCase = true)) FULL_HD else ULTRA_HD
    }

private fun bytesIn(text: String): Long? =
    SIZE.find(text)?.let { match ->
        val (number, unit) = match.destructured
        val bytes = number.replace(',', '.').toDouble() * if (unit.startsWith("g", ignoreCase = true)) GIGABYTE else MEGABYTE
        bytes.toLong().takeIf { it > 0 }
    }

const val GIGABYTE = 1024L * 1024 * 1024
private const val BITS_PER_BYTE = 8.0
private const val MEGABYTE = 1024L * 1024
private const val FULL_HD = 1080
private const val ULTRA_HD = 2160

private val RESOLUTION =
    Regex("""(?<![\p{L}\d])(?:(2160|1440|1080|720|576|480|360)[pi]|4k|uhd|fhd)(?![\p{L}\d])""", RegexOption.IGNORE_CASE)

/** Not a speed, such as "25 MB/s". */
private val SIZE = Regex("""(?<![\d.,])(\d+(?:[.,]\d+)?)\s*(Gi?B|Mi?B)(?![\p{L}\d/])""", RegexOption.IGNORE_CASE)
