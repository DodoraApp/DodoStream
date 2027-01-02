package app.dodora.dodostream.core.designsystem.resources

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Checks parity of the native Compose string resources across languages (default English): every shipped language
 * defines every key, placeholders match per key, and every language offers the plural forms its grammar needs. A
 * language outside [shipped] may lack keys, so that it never blocks a new feature.
 */
class StringResourcesTest {
    private val resourcesDirectory =
        File(requireNotNull(System.getProperty("dodo.composeResourcesDir")) { "dodo.composeResourcesDir is not set" })

    /** The languages the app promises completely, by the qualifier of their directory. English is empty. */
    private val shipped =
        listOf("", "de", "pt", "pt-rBR", "es", "fr", "it", "nl", "pl", "tr", "ro", "cs", "hu", "sv", "da", "nb", "fi", "id")

    /** The plural forms a language must spell out by hand; every missing form falls back to "other". */
    private val pluralQuantities =
        mapOf(
            "pl" to listOf("one", "few", "many", "other"),
            "cs" to listOf("one", "few", "many", "other"),
            "ro" to listOf("one", "few", "other"),
            "id" to listOf("other"),
        )

    @Test
    fun `every language defines the same keys with the same placeholders`() {
        val locales = locales()
        assertEquals(shipped.toSet(), locales.keys, "shipped languages with a strings file")
        val parsed = locales.mapValues { (_, file) -> readEntries(file) }
        val defaultEntries = parsed.getValue("")
        assertTrue(defaultEntries.isNotEmpty(), "default strings.xml must not be empty")

        for ((locale, entries) in parsed) {
            if (locale in shipped) {
                assertEquals(defaultEntries.keys, entries.keys, "string keys in ${name(locale)}")
            }
            for ((key, entry) in entries) {
                val expected = defaultEntries[key] ?: continue
                assertEquals(placeholders(expected), placeholders(entry), "placeholders of $key in ${name(locale)}")
            }
        }
    }

    @Test
    fun `every language has the plural forms its grammar needs`() {
        for ((locale, file) in locales()) {
            val needed = pluralQuantities[locale] ?: listOf("one", "other")
            for ((key, entry) in readEntries(file)) {
                if (entry !is Plurals) continue
                for (quantity in needed) {
                    assertTrue(quantity in entry.items, "$key in ${name(locale)} is missing quantity $quantity")
                }
            }
        }
    }

    /** Every locale directory with its strings file, English first without qualifier. */
    private fun locales(): Map<String, File> =
        requireNotNull(resourcesDirectory.listFiles()) { "no resources in $resourcesDirectory" }
            .filter { it.isDirectory && it.name.startsWith("values") }
            .associate { dir ->
                val locale = dir.name.removePrefix("values").removePrefix("-")
                locale to File(dir, "strings.xml")
            }

    private fun name(locale: String) = if (locale.isEmpty()) "values" else "values-$locale"

    private sealed interface Entry {
        val texts: Collection<String>
    }

    private class Text(
        val text: String,
    ) : Entry {
        override val texts get() = listOf(text)
    }

    private class Plurals(
        val items: Map<String, String>,
    ) : Entry {
        override val texts get() = items.values
    }

    private fun readEntries(file: File): Map<String, Entry> {
        assertTrue(file.isFile, "missing $file")
        val entries = linkedMapOf<String, Entry>()
        val text = file.readText()
        val strings = Regex("""<string name="([^"]+)"[^>]*>(.*?)</string>""", RegexOption.DOT_MATCHES_ALL)
        val plurals = Regex("""<plurals name="([^"]+)"[^>]*>(.*?)</plurals>""", RegexOption.DOT_MATCHES_ALL)
        val item = Regex("""<item quantity="([^"]+)">(.*?)</item>""", RegexOption.DOT_MATCHES_ALL)
        for (match in strings.findAll(text)) {
            val name = match.groupValues[1]
            assertTrue(entries.put(name, Text(match.groupValues[2])) == null, "duplicate string resource $name in ${file.path}")
        }
        for (match in plurals.findAll(text)) {
            val name = match.groupValues[1]
            val items = item.findAll(match.groupValues[2]).associate { it.groupValues[1] to it.groupValues[2] }
            assertTrue(entries.put(name, Plurals(items)) == null, "duplicate string resource $name in ${file.path}")
        }
        return entries
    }

    private fun placeholders(entry: Entry): Set<String> = entry.texts.flatMapTo(mutableSetOf()) { placeholders(it) }

    private fun placeholders(text: String): Set<String> = Regex("""%(\d+)\$[sd]""").findAll(text).map { it.value }.toSet()
}
