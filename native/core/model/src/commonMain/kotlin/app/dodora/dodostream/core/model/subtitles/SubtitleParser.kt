package app.dodora.dodostream.core.model.subtitles

/**
 * Reads SRT and WebVTT. Files are written by hand and by many programs, so only a line with two times counts as the
 * beginning of a cue; numbers, order, empty lines and line ends may be wrong. An unreadable part is left out, and a text
 * without any cue gives an empty list.
 */
fun parseSubtitles(text: String): List<SubtitleCue> {
    val lines = text.removePrefix("\uFEFF").lineSequence().toList()
    // Only WebVTT has blocks of other content, and only there an empty line surely ends the text.
    val endsAtEmptyLine = lines.firstOrNull()?.trimStart()?.startsWith("WEBVTT") == true
    val cues = mutableListOf<SubtitleCue>()
    var times: Pair<Long, Long>? = null
    val content = mutableListOf<String>()

    fun finish() {
        val (start, end) = times ?: return
        val shown = plainLines(content)
        if (end > start && shown.isNotEmpty()) cues += SubtitleCue(start, end, shown)
        times = null
        content.clear()
    }

    for (line in lines) {
        val next = timesIn(line)
        when {
            next != null -> {
                // The number of this cue, unless an empty line says that it is text.
                if (content.lastOrNull().isNumber()) content.removeAt(content.lastIndex)
                finish()
                times = next
                content.clear()
            }

            line.isBlank() && endsAtEmptyLine -> {
                finish()
            }

            // The number of a cue whose time cannot be read.
            line.isNumber() && content.lastOrNull()?.isBlank() == true && content.any { it.isNotBlank() } -> {
                finish()
            }

            times != null -> {
                content += line
            }
        }
    }
    finish()
    return cues.sortedBy { it.startMs }
}

private fun String?.isNumber() = !isNullOrBlank() && trim().all { it in '0'..'9' }

private const val TIME = """(?:(\d{1,4})\s?:\s?)?(\d{1,2})\s?:\s?(\d{1,2})(?:\s?[.,:]\s?(\d{1,3}))?"""
private val timeLine = Regex("""\s*$TIME\s*-{1,2}>\s*$TIME.*""")

private fun timesIn(line: String): Pair<Long, Long>? {
    if ("->" !in line) return null
    val parts = timeLine.matchEntire(line)?.groupValues ?: return null

    fun time(first: Int): Long {
        fun part(index: Int) = parts[first + index].ifEmpty { "0" }.toLong()
        // `1,5` is half a second.
        val fraction = parts[first + 3].padEnd(3, '0').toLong()
        return ((part(0) * 60 + part(1)) * 60 + part(2)) * 1_000 + fraction
    }
    return time(1) to time(5)
}

/** Tags of HTML and WebVTT, times inside a cue, and the commands of ASS that many SRT files carry along. */
private val markup = Regex("""</?[a-zA-Z][^<>]*>|</>|<\d[\d:.]*>|\{\\[^\{\}]*\}""")
private val entity = Regex("""&(#\d{1,7}|#[xX][0-9a-fA-F]{1,6}|[a-zA-Z]{2,6});""")
private val lineBreak = Regex("""<br\s*/?>|\\N""", RegexOption.IGNORE_CASE)

private fun plainLines(content: List<String>): List<String> =
    // A tag may begin in one line and end in the next one.
    content
        .joinToString("\n")
        .replace(lineBreak, "\n")
        .replace(markup, "")
        .replace(entity) { found -> decoded(found.groupValues[1]) ?: found.value }
        .lineSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .toList()

private fun decoded(name: String): String? =
    when (name.lowercase()) {
        "amp" -> {
            "&"
        }

        "lt" -> {
            "<"
        }

        "gt" -> {
            ">"
        }

        "quot" -> {
            "\""
        }

        "apos" -> {
            "'"
        }

        "nbsp" -> {
            "\u00A0"
        }

        "lrm" -> {
            "\u200E"
        }

        "rlm" -> {
            "\u200F"
        }

        else -> {
            val number = name.removePrefix("#")
            val code =
                if (number ==
                    name
                ) {
                    null
                } else {
                    number.lowercase().let { if (it[0] == 'x') it.drop(1).toIntOrNull(16) else it.toIntOrNull() }
                }
            code?.let(::character)
        }
    }

private fun character(code: Int): String? =
    when (code) {
        in 0x20..0xD7FF, in 0xE000..0xFFFF -> code.toChar().toString()
        in 0x10000..0x10FFFF -> charArrayOf((0xD7C0 + (code shr 10)).toChar(), (0xDC00 + (code and 0x3FF)).toChar()).concatToString()
        else -> null
    }
