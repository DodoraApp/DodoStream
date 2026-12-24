package app.dodora.dodostream.core.model.library

private val plainLetters: Map<Char, String> =
    listOf(
        "a" to "àáâãäåāăąǎ",
        "ae" to "æ",
        "c" to "çćĉċč",
        "d" to "ďđð",
        "e" to "èéêëēĕėęě",
        "g" to "ĝğġģ",
        "h" to "ĥħ",
        "i" to "ìíîïĩīĭįı",
        "j" to "ĵ",
        "k" to "ķ",
        "l" to "ĺļľŀł",
        "n" to "ñńņňŉ",
        "o" to "òóôõöøōŏőǒ",
        "oe" to "œ",
        "r" to "ŕŗř",
        "s" to "śŝşšș",
        "ss" to "ß",
        "t" to "ţťŧț",
        "th" to "þ",
        "u" to "ùúûüũūŭůűųǔ",
        "w" to "ŵ",
        "y" to "ýÿŷ",
        "z" to "źżž",
    ).flatMap { (plain, letters) -> letters.map { it to plain } }.toMap()

private val combiningMarks = '\u0300'..'\u036f'

/** Lower case and without accents, for names in the library and for what the user types to find them. */
fun searchName(name: String): String =
    buildString {
        name.trim().lowercase().forEach { letter -> if (letter !in combiningMarks) append(plainLetters[letter] ?: letter) }
    }
