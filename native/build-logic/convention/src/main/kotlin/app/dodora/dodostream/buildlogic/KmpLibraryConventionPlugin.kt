package app.dodora.dodostream.buildlogic

import com.android.build.api.dsl.KotlinMultiplatformAndroidLibraryTarget
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.getByType
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

/**
 * `dodo.kmp.library`: a Kotlin Multiplatform library with an Android target and the `desktop` JVM target.
 *
 * Feature code lives in `commonMain`; `desktopTest` runs `commonTest` on the JVM.
 */
class KmpLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project): Unit =
        with(target) {
            pluginManager.apply("org.jetbrains.kotlin.multiplatform")
            pluginManager.apply("org.jetbrains.kotlin.plugin.serialization")
            pluginManager.apply("com.android.kotlin.multiplatform.library")

            extensions.configure<KotlinMultiplatformExtension> {
                jvmToolchain(jdkToolchain)
                compilerOptions {
                    allWarningsAsErrors.set(true)
                }

                jvm("desktop")

                extensions.configure<KotlinMultiplatformAndroidLibraryTarget>("android") {
                    namespace = dodoNamespace()
                    compileSdk { dodoCompileSdk(libs) }
                    minSdk = libs.versionOf("android-minSdk").toInt()
                    compilerOptions {
                        jvmTarget.set(DodoBuild.ANDROID_JVM_TARGET)
                    }
                }

                sourceSets.getByName("commonTest").dependencies {
                    implementation(kotlin("test"))
                }
            }
        }
}

internal val Project.kotlinMultiplatform: KotlinMultiplatformExtension
    get() = extensions.getByType()
