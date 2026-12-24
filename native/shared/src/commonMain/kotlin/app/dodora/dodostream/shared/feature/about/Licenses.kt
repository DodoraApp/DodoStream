package app.dodora.dodostream.shared.feature.about

import app.dodora.dodostream.core.designsystem.resources.Res
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** A licence and everything in the app that is under it. */
internal data class LicenseUse(
    val license: License,
    val names: List<String>,
)

/**
 * The licences of the app and its parts. [spdxId] is the name the build gives a licence, [file] its text. [parts] are
 * those the build does not know, because they are no library of their own.
 */
internal enum class License(
    val title: String,
    val file: String,
    val parts: List<String> = emptyList(),
    val spdxId: String? = null,
) {
    Gpl3("GNU General Public License 3.0", "GPL-3.0", listOf("DodoStream"), "GPL-3.0-only"),
    Apache2("Apache License 2.0", "Apache-2.0", spdxId = "Apache-2.0"),
    Mit("MIT License", "MIT", spdxId = "MIT"),

    // Both are inside NextLib.
    Lgpl3("GNU Lesser General Public License 3.0", "LGPL-3.0", listOf("FFmpeg")),
    Bsd2("BSD 2-Clause License", "BSD-2-Clause", listOf("dav1d")),
    Isc("ISC License", "ISC", listOf("Lucide")),
    OflOutfit("SIL Open Font License 1.1", "OFL-Outfit", listOf("Outfit")),
    OflPoppins("SIL Open Font License 1.1", "OFL-Poppins", listOf("Poppins")),
}

/** [readLibraries] returns what the build wrote about the libraries in the app. */
internal class Licenses(
    private val readLibraries: () -> String,
    private val io: CoroutineDispatcher,
) {
    suspend fun uses(): List<LicenseUse> =
        withContext(io) {
            val libraries = LibrariesJson.decodeFromString<Libraries>(readLibraries()).libraries
            License.entries.map { license ->
                val found = libraries.filter { license.spdxId in it.licenses }.map { it.name }
                LicenseUse(license, license.parts + found.distinct().sortedBy(String::lowercase))
            }
        }

    /** In paragraphs. The files break their lines for a terminal, which looks torn in a narrow panel. */
    suspend fun text(license: License): String =
        Res
            .readBytes("files/licenses/${license.file}.txt")
            .decodeToString()
            .split(BlankLines)
            .joinToString("\n\n") { it.trim().replace(Spaces, " ") }
}

internal const val NO_LIBRARIES = """{"libraries":[]}"""

private val BlankLines = Regex("\\n\\s*\\n")

private val Spaces = Regex("\\s+")

private val LibrariesJson = Json { ignoreUnknownKeys = true }

@Serializable
private data class Libraries(
    val libraries: List<Library>,
)

@Serializable
private data class Library(
    val name: String,
    val licenses: List<String> = emptyList(),
)
