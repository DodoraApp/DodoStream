package app.dodora.dodostream.core.model.streams

import app.dodora.dodostream.core.model.Stream

/** What the text of a stream says about it. The protocol has no fields for it, so both may be unknown. */
data class StreamFacts(
    /** In lines, such as 1080. */
    val resolution: Int? = null,
    val bytes: Long? = null,
)

fun Stream.facts(): StreamFacts {
    // The name is the label of the add-on. The file comes last, because packs are named after their best episode.
    val texts = listOfNotNull(name, title, description, behaviorHints?.filename)
    return StreamFacts(
        resolution = texts.firstNotNullOfOrNull(::resolutionIn),
        bytes = behaviorHints?.videoSize?.takeIf { it > 0 } ?: texts.firstNotNullOfOrNull(::bytesIn),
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
private const val MEGABYTE = 1024L * 1024
private const val FULL_HD = 1080
private const val ULTRA_HD = 2160

private val RESOLUTION =
    Regex("""(?<![\p{L}\d])(?:(2160|1440|1080|720|576|480|360)[pi]|4k|uhd|fhd)(?![\p{L}\d])""", RegexOption.IGNORE_CASE)

/** Not a speed, such as "25 MB/s". */
private val SIZE = Regex("""(?<![\d.,])(\d+(?:[.,]\d+)?)\s*(Gi?B|Mi?B)(?![\p{L}\d/])""", RegexOption.IGNORE_CASE)
