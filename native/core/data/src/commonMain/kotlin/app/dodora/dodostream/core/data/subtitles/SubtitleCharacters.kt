package app.dodora.dodostream.core.data.subtitles

import app.dodora.dodostream.core.model.tracks.TrackLanguage
import io.ktor.utils.io.charsets.Charsets
import io.ktor.utils.io.charsets.decode
import io.ktor.utils.io.charsets.forName
import io.ktor.utils.io.core.buildPacket
import kotlinx.io.write

/**
 * The text of a subtitle file. The bytes count more than [named], which servers often send without knowing: a mark at the
 * start, then UTF-8 if it makes sense, then [named], and in the end what was usual for the [language] before UTF-8.
 */
internal fun decodeSubtitles(
    bytes: ByteArray,
    named: String?,
    language: TrackLanguage?,
): String {
    wideCharset(bytes)?.let { bytes.decode(it) }?.let { return it }
    val text = bytes.decodeToString().removePrefix("\uFEFF")
    val foreign = text.count { it.code > ASCII_END }
    // A few damaged places do not make another character set of it.
    if (text.count { it == REPLACEMENT } * DAMAGED_SHARE <= foreign) return text
    val names = listOfNotNull(named?.takeUnless { it.startsWith("utf", ignoreCase = true) }, usualCharset(language), "windows-1252")
    // Latin-1 has a character for every byte.
    return names.firstNotNullOfOrNull(bytes::decode) ?: bytes.joinToString("") { (it.toInt() and 0xff).toChar().toString() }
}

/** UTF-16, with a mark or recognized by the zeros between Latin letters and digits, which every time stamp has. */
private fun wideCharset(bytes: ByteArray): String? {
    if (bytes.size < 4) return null
    val start = bytes[0].toInt() and 0xff to (bytes[1].toInt() and 0xff)
    val sample = minOf(bytes.size, SAMPLE)
    val zeros = (0 until sample).filter { bytes[it] == 0.toByte() }
    return when {
        start == 0xff to 0xfe -> "UTF-16LE"
        start == 0xfe to 0xff -> "UTF-16BE"
        zeros.size < sample / 8 -> null
        zeros.count { it % 2 == 1 } > zeros.size / 2 -> "UTF-16LE"
        else -> "UTF-16BE"
    }
}

/** What Windows used, where most of the old files were made. */
private fun usualCharset(language: TrackLanguage?): String? =
    when (language?.tag) {
        "zh-Hant" -> {
            "Big5"
        }

        else -> {
            when (language?.code) {
                "ru", "uk", "be", "bg", "mk" -> "windows-1251"
                "pl", "cs", "sk", "hu", "sl", "hr", "bs", "sr", "ro", "sq" -> "windows-1250"
                "el" -> "windows-1253"
                "tr", "az" -> "windows-1254"
                "he", "yi" -> "windows-1255"
                "ar", "fa", "ur" -> "windows-1256"
                "et", "lv", "lt" -> "windows-1257"
                "vi" -> "windows-1258"
                "th" -> "windows-874"
                "ja" -> "Shift_JIS"
                "ko" -> "EUC-KR"
                "zh" -> "GB18030"
                else -> null
            }
        }
    }

/** Null if the device does not know the character set, or if the bytes make no sense in it. */
private fun ByteArray.decode(charset: String): String? =
    runCatching {
        Charsets
            .forName(charset)
            .newDecoder()
            .decode(buildPacket { write(this@decode) })
            .removePrefix("\uFEFF")
    }.getOrNull()

private const val REPLACEMENT = '\uFFFD'
private const val ASCII_END = 127
private const val DAMAGED_SHARE = 10
private const val SAMPLE = 1_000
