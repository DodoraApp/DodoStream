package app.dodora.dodostream.buildlogic

import com.android.build.api.dsl.CompileSdkSpec
import org.gradle.api.JavaVersion
import org.gradle.api.Project
import org.gradle.api.artifacts.MinimalExternalModuleDependency
import org.gradle.api.artifacts.VersionCatalog
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.api.provider.Provider
import org.gradle.kotlin.dsl.getByType
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

/** Build policy shared by every convention plugin. */
internal object DodoBuild {
    const val BASE_NAMESPACE = "app.dodora.dodostream"

    /** Bytecode level of Android compilations; desktop compilations use the JDK toolchain level (catalog `jdk`). */
    val ANDROID_JVM_TARGET = JvmTarget.JVM_17
    val ANDROID_JAVA_VERSION: JavaVersion = JavaVersion.VERSION_17

    /** `-Pdodo.composeReports=true` writes Compose compiler reports and metrics to `build/compose-reports`. */
    const val COMPOSE_REPORTS_PROPERTY = "dodo.composeReports"
}

internal val Project.libs: VersionCatalog
    get() = extensions.getByType<VersionCatalogsExtension>().named("libs")

internal fun VersionCatalog.versionOf(alias: String): String = findVersion(alias).get().requiredVersion

internal fun VersionCatalog.libraryOf(alias: String): Provider<MinimalExternalModuleDependency> = findLibrary(alias).get()

/** JDK used to compile and test every JVM and Android compilation. */
internal val Project.jdkToolchain: Int
    get() = libs.versionOf("jdk").toInt()

/** compileSdk `android-compileSdk`.`android-compileSdkMinor` from the catalog. */
internal fun CompileSdkSpec.dodoCompileSdk(libs: VersionCatalog) {
    version =
        release(libs.versionOf("android-compileSdk").toInt()) {
            minorApiLevel = libs.versionOf("android-compileSdkMinor").toInt()
        }
}

/** `:core:designsystem` → `app.dodora.dodostream.core.designsystem`. */
internal fun Project.dodoNamespace(): String = DodoBuild.BASE_NAMESPACE + path.replace(':', '.').replace("-", "")
