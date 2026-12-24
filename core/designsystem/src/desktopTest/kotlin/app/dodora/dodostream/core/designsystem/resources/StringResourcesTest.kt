package app.dodora.dodostream.core.designsystem.resources

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Checks parity of the native Compose string resources across locales (default English, German, Portuguese):
 * every key exists in all locales, no duplicates, and format placeholders match per key.
 */
class StringResourcesTest {
    private val resourcesDirectory =
        File(requireNotNull(System.getProperty("dodo.composeResourcesDir")) { "dodo.composeResourcesDir is not set" })

    @Test
    fun `every locale defines the same string keys with the same placeholders`() {
        val locales = listOf("values", "values-de", "values-pt")
        val parsed = locales.associateWith { locale -> readEntries(File(resourcesDirectory, "$locale/strings.xml")) }
        val defaultEntries = parsed.getValue("values")
        assertTrue(defaultEntries.isNotEmpty(), "default strings.xml must not be empty")

        for (locale in locales.drop(1)) {
            val entries = parsed.getValue(locale)
            assertEquals(defaultEntries.keys, entries.keys, "string keys in $locale")
            for ((key, text) in defaultEntries) {
                assertEquals(
                    placeholders(text),
                    placeholders(entries.getValue(key)),
                    "placeholders of $key in $locale",
                )
            }
        }
    }

    private fun readEntries(file: File): Map<String, String> {
        assertTrue(file.isFile, "missing $file")
        val entries = linkedMapOf<String, String>()
        val entry = Regex("""<(?:string|plurals) name="([^"]+)"[^>]*>(.*?)</(?:string|plurals)>""", RegexOption.DOT_MATCHES_ALL)
        for (match in entry.findAll(file.readText())) {
            val name = match.groupValues[1]
            assertTrue(entries.put(name, match.groupValues[2]) == null, "duplicate string resource $name in ${file.path}")
        }
        return entries
    }

    private fun placeholders(text: String): Set<String> = Regex("""%(\d+)\$[sd]""").findAll(text).map { it.value }.toSet()
}
