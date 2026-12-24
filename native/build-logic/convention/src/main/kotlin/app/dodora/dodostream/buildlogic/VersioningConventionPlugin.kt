package app.dodora.dodostream.buildlogic

import com.android.build.api.dsl.ApplicationExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import java.io.FileInputStream
import java.util.Properties

/**
 * `dodo.versioning`: exposes the native app version from `native/version.properties` as the `dodoVersion`
 * extension and applies it to `versionName`/`versionCode` of Android applications.
 */
class VersioningConventionPlugin : Plugin<Project> {
    override fun apply(target: Project): Unit =
        with(target) {
            val versionFile = target.rootProject.layout.projectDirectory.file("version.properties").asFile
            val properties = Properties()
            require(versionFile.isFile) { "${versionFile.absolutePath} does not exist." }
            FileInputStream(versionFile).use(properties::load)
            val versionName =
                requireNotNull(properties.getProperty("version")?.takeIf(String::isNotBlank)) {
                    "${versionFile.absolutePath} has no non-empty \"version\" property."
                }
            val version = DodoVersion.parse(versionName)
            extensions.add(DodoVersion::class.java, "dodoVersion", version)

            pluginManager.withPlugin("com.android.application") {
                extensions.configure<ApplicationExtension> {
                    defaultConfig {
                        this.versionName = version.name
                        versionCode = version.code
                    }
                }
            }
        }
}
