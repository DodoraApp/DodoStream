package app.dodora.dodostream.core.model.settings

/** The languages one can choose for audio and subtitles, as ISO 639-1 codes. */
val SelectableLanguages: List<String> =
    (
        "af ar az be bg bn bs ca cs cy da de el en es et eu fa fi fr ga gl gu he hi hr hu hy id is it ja ka kk km kn ko ky lo lt lv mk " +
            "ml mn mr ms my ne nl no pa pl pt ro ru si sk sl sq sr sv sw ta te th tl tr uk ur uz vi zh zu"
    ).split(' ')

/** Codes that Java and Android still use for languages which have a newer one, and the two written forms of Norwegian. */
private val otherCodes = mapOf("iw" to "he", "in" to "id", "nb" to "no", "nn" to "no", "fil" to "tl")

/** The selectable language a code stands for, or null when there is none. */
fun selectableLanguage(code: String): String? =
    code
        .trim()
        .lowercase()
        .let { otherCodes[it] ?: it }
        .takeIf { it in SelectableLanguages }
