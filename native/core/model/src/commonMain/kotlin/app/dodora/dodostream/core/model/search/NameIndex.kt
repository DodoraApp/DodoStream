package app.dodora.dodostream.core.model.search

import app.dodora.dodostream.core.model.library.searchName

/**
 * Names on the device, ready to be searched with every letter somebody types. Each typed word has to begin a word of the
 * name, in any order: "static sa" finds "Salt & Static". Names that begin with the text come first; otherwise the order
 * of [entries] stays.
 */
class NameIndex<T>(
    entries: List<T>,
    name: (T) -> String,
) {
    private class Entry<T>(
        val value: T,
        val name: String,
        val words: List<String>,
    )

    private val entries = entries.map { entry -> searchKey(name(entry)).let { Entry(entry, it, it.words()) } }

    fun find(
        text: String,
        limit: Int,
    ): List<T> {
        val key = searchKey(text)
        val typed = key.words()
        if (typed.isEmpty()) return emptyList()
        return entries
            .filter { entry -> key in entry.name || typed.all { start -> entry.words.any { it.startsWith(start) } } }
            .sortedBy { entry ->
                when {
                    entry.name.startsWith(key) -> 0

                    entry.words.any { it.startsWith(typed.first()) } -> 1

                    // Found inside a word, which is all there is in languages without spaces.
                    else -> 2
                }
            }.take(limit)
            .map { it.value }
    }

    private fun String.words() = split(separators).filter { it.isNotEmpty() }

    private companion object {
        val separators = Regex("""[^\p{L}\p{N}]+""")
    }
}

/** Two searches with the same key are the same search. */
fun searchKey(text: String): String = searchName(text).split(whitespace).joinToString(" ")

private val whitespace = Regex("""\s+""")
