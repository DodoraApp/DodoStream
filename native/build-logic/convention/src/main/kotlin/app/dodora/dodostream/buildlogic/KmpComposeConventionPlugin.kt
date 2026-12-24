package app.dodora.dodostream.buildlogic

import com.android.build.api.dsl.KotlinMultiplatformAndroidLibraryTarget
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.jetbrains.kotlin.compose.compiler.gradle.ComposeCompilerGradlePluginExtension

/**
 * `dodo.kmp.compose`: `dodo.kmp.library` plus Compose Multiplatform (runtime, foundation, ui; never Material).
 *
 * `-Pdodo.composeReports=true` writes compiler stability reports and metrics to `build/compose-reports`.
 */
class KmpComposeConventionPlugin : Plugin<Project> {
    override fun apply(target: Project): Unit =
        with(target) {
            pluginManager.apply("dodo.kmp.library")
            pluginManager.apply("org.jetbrains.compose")
            pluginManager.apply("org.jetbrains.kotlin.plugin.compose")

            with(kotlinMultiplatform) {
                extensions.configure<KotlinMultiplatformAndroidLibraryTarget>("android") {
                    // Compose resources are packaged as Android resources on Android.
                    androidResources { enable = true }
                }
                sourceSets.getByName("commonMain").dependencies {
                    implementation(libs.libraryOf("compose-runtime"))
                    implementation(libs.libraryOf("compose-foundation"))
                    implementation(libs.libraryOf("compose-ui"))
                }
            }

            if (providers.gradleProperty(DodoBuild.COMPOSE_REPORTS_PROPERTY).orNull == "true") {
                extensions.configure<ComposeCompilerGradlePluginExtension> {
                    reportsDestination.set(layout.buildDirectory.dir("compose-reports"))
                    metricsDestination.set(layout.buildDirectory.dir("compose-reports"))
                }
            }
        }
}
