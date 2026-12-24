package app.dodora.dodostream.buildlogic

import com.android.build.api.dsl.ApplicationExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.jetbrains.kotlin.gradle.dsl.KotlinAndroidProjectExtension

/**
 * `dodo.android.application`: an Android application (AGP built-in Kotlin) with Compose, the shared SDK levels,
 * strict lint, and standard debug signing. Release signing is configured by each application.
 */
class AndroidApplicationConventionPlugin : Plugin<Project> {
    override fun apply(target: Project): Unit =
        with(target) {
            pluginManager.apply("com.android.application")
            pluginManager.apply("org.jetbrains.kotlin.plugin.compose")
            pluginManager.apply("dodo.versioning")

            extensions.configure<ApplicationExtension> {
                compileSdk { dodoCompileSdk(libs) }
                defaultConfig {
                    minSdk = libs.versionOf("android-minSdk").toInt()
                    targetSdk = libs.versionOf("android-targetSdk").toInt()
                }
                compileOptions {
                    sourceCompatibility = DodoBuild.ANDROID_JAVA_VERSION
                    targetCompatibility = DodoBuild.ANDROID_JAVA_VERSION
                }
                buildFeatures {
                    compose = true
                    buildConfig = true
                }
                buildTypes.getByName("release") {
                    isMinifyEnabled = true
                    isShrinkResources = true
                    proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
                }
                lint {
                    abortOnError = true
                    warningsAsErrors = true
                    checkDependencies = true
                    checkReleaseBuilds = true
                    // These compare against the newest published versions, so their result changes without a
                    // code change. Dependabot owns version freshness.
                    disable += setOf("AndroidGradlePluginVersion", "GradleDependency", "NewerVersionAvailable", "OldTargetApi")
                }
            }

            extensions.configure<KotlinAndroidProjectExtension> {
                jvmToolchain(jdkToolchain)
                compilerOptions {
                    jvmTarget.set(DodoBuild.ANDROID_JVM_TARGET)
                    allWarningsAsErrors.set(true)
                }
            }
        }
}
