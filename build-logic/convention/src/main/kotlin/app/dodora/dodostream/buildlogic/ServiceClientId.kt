package app.dodora.dodostream.buildlogic

import org.gradle.api.Project
import org.gradle.api.provider.Provider
import java.io.StringReader
import java.util.Properties

/**
 * The ID of this app at [service] (`trakt` or `simkl`): the Gradle property `dodo.<service>ClientId`, otherwise
 * `<SERVICE>_CLIENT_ID` in the ignored `.env` beside the settings. Without a value the build has none.
 */
fun Project.serviceClientId(service: String): Provider<String> =
    providers
        .gradleProperty("dodo.${service}ClientId")
        .orElse(
            providers
                .fileContents(rootProject.layout.projectDirectory.file(".env"))
                .asText
                .map { envValue(it, "${service.uppercase()}_CLIENT_ID").orEmpty() },
        ).filter(String::isNotBlank)

internal fun envValue(
    text: String,
    name: String,
): String? = Properties().apply { load(StringReader(text)) }.getProperty(name)?.trim()?.takeIf(String::isNotEmpty)
