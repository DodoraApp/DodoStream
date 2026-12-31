import app.dodora.dodostream.buildlogic.serviceClientId
import com.mikepenz.aboutlibraries.plugin.StrictMode

plugins {
    alias(libs.plugins.dodo.android.application)
    alias(libs.plugins.aboutlibraries)
}

// Release keys, from the environment only; there is no fallback key.
val releaseSigningEnvironment = listOf("DODO_KEYSTORE_FILE", "DODO_KEYSTORE_PASSWORD", "DODO_KEY_ALIAS", "DODO_KEY_PASSWORD")
val releaseSigning = releaseSigningEnvironment.associateWith { providers.environmentVariable(it).orNull?.takeIf(String::isNotBlank) }

// The key of the test builds, from the environment too. Without it the e2e build is signed with the debug key.
val testSigningEnvironment =
    listOf("DODO_TEST_KEYSTORE_FILE", "DODO_TEST_KEYSTORE_PASSWORD", "DODO_TEST_KEYSTORE_ALIAS", "DODO_TEST_KEYSTORE_KEY_PASSWORD")
val testSigning = testSigningEnvironment.associateWith { providers.environmentVariable(it).orNull?.takeIf(String::isNotBlank) }

// When the source was last changed, in epoch milliseconds. A TV can start with a date in the past; the app then uses this one.
val changedAt =
    providers
        .exec { commandLine("git", "log", "-1", "--format=%ct") }
        .standardOutput.asText
        .map { it.trim().toLong() * 1000 }

val commit =
    providers
        .exec { commandLine("git", "rev-parse", "--short=8", "HEAD") }
        .standardOutput.asText
        .map(String::trim)

// Where the app looks for updates. A build signed with the debug key could not install a published one, so it looks nowhere
// unless a test gives it an address.
val releasesUrl = providers.gradleProperty("dodo.releasesUrl")

fun releasesUrlField(default: String) = "\"${releasesUrl.getOrElse(default)}\""

// The IDs of this app at Trakt and Simkl. They are public, but belong to whoever builds; without one the app does not
// offer that service.
val traktClientId = serviceClientId("trakt")
val simklClientId = serviceClientId("simkl")

// With -Pdodo.testRelease=true the e2e build looks as a release does, without the gallery, and still stands beside one.
val testRelease = providers.gradleProperty("dodo.testRelease").map(String::toBoolean).getOrElse(false)

android {
    namespace = "app.dodora.dodostream"

    buildFeatures {
        resValues = true
    }

    defaultConfig {
        // The ID of the versions up to 0.12 as well: a release installs as their update and takes over what it finds.
        applicationId = "app.dodora.dodostream"
        proguardFile("proguard-rules.pro")
        buildConfigField("long", "CHANGED_AT", "${changedAt.get()}L")
        buildConfigField("String", "TRAKT_CLIENT_ID", "\"${traktClientId.getOrElse("")}\"")
        buildConfigField("String", "SIMKL_CLIENT_ID", "\"${simklClientId.getOrElse("")}\"")
        buildConfigField("String", "COMMIT", "\"${commit.get()}\"")
    }

    signingConfigs {
        create("release") {
            releaseSigning["DODO_KEYSTORE_FILE"]?.let { storeFile = file(it) }
            storePassword = releaseSigning["DODO_KEYSTORE_PASSWORD"]
            keyAlias = releaseSigning["DODO_KEY_ALIAS"]
            keyPassword = releaseSigning["DODO_KEY_PASSWORD"]
        }
        testSigning["DODO_TEST_KEYSTORE_FILE"]?.let { keystore ->
            create("test") {
                storeFile = file(keystore)
                storePassword = testSigning["DODO_TEST_KEYSTORE_PASSWORD"]
                keyAlias = testSigning["DODO_TEST_KEYSTORE_ALIAS"]
                keyPassword = testSigning["DODO_TEST_KEYSTORE_KEY_PASSWORD"]
            }
        }
    }

    // Builds for development stand beside the released app.
    val developmentSuffix = ".next"
    val channelType = "app.dodora.dodostream.core.data.platform.AppChannel"
    buildTypes {
        // Release-like (R8, not debuggable) but signed with a test or debug key and on the Dev channel, for checks on a device and of performance.
        // Created before the channel fields below, so it inherits only the release build configuration.
        create("e2e") {
            initWith(getByName("release"))
            signingConfig = signingConfigs.findByName("test") ?: signingConfigs.getByName("debug")
            applicationIdSuffix = developmentSuffix
            resValue("string", "app_name", if (testRelease) "DodoStream (Test)" else "DodoStream (Dev)")
            buildConfigField(channelType, "CHANNEL", if (testRelease) "$channelType.Release" else "$channelType.Dev")
            buildConfigField("String", "RELEASES_URL", releasesUrlField(""))
        }
        getByName("debug") {
            applicationIdSuffix = developmentSuffix
            resValue("string", "app_name", "DodoStream (Dev)")
            buildConfigField(channelType, "CHANNEL", "$channelType.Dev")
            buildConfigField("String", "RELEASES_URL", releasesUrlField(""))
        }
        getByName("release") {
            signingConfig = signingConfigs.getByName("release")
            resValue("string", "app_name", "DodoStream")
            buildConfigField(channelType, "CHANNEL", "$channelType.Release")
            buildConfigField(
                "String",
                "RELEASES_URL",
                releasesUrlField("https://api.github.com/repos/DodoraApp/DodoStream/releases?per_page=30"),
            )
        }
    }

    splits {
        abi {
            isEnable = true
            reset()
            include("arm64-v8a", "armeabi-v7a", "x86_64", "x86")
            // The one file of a release; the others keep installs during development small.
            isUniversalApk = true
        }
    }
}

aboutLibraries {
    // A build needs no network beyond its dependencies, and is the same every time.
    offlineMode = true
    license {
        // A new licence stops the build: it has to fit the GPL of this app and needs its text in Licenses.kt.
        strictMode = StrictMode.FAIL
        allowedLicenses.addAll("Apache-2.0", "MIT", "GPL-3.0-only")
    }
}

val verifyReleaseSigning =
    tasks.register("verifyReleaseSigning") {
        description = "Fails unless every release signing environment variable is set."
        val missing = releaseSigning.filterValues { it == null }.keys.toList()
        doLast {
            if (missing.isNotEmpty()) {
                throw GradleException("Release signing needs ${missing.joinToString()}; there is no fallback key.")
            }
        }
    }

androidComponents {
    onVariants(selector().withBuildType("release")) { variant ->
        val preBuild = "pre${variant.name.replaceFirstChar(Char::uppercaseChar)}Build"
        tasks.matching { it.name == preBuild }.configureEach { dependsOn(verifyReleaseSigning) }
    }
}

android {
    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
}

dependencies {
    implementation(projects.shared)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.work.runtime)
    implementation(libs.coil.gif)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.ktor.client.core)
    implementation(libs.ktor.client.okhttp)
    implementation(libs.sqldelight.driver.android)
    implementation(libs.androidx.sqlite.framework)
    implementation(libs.okio)
    implementation(libs.kermit)
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.exoplayer.hls)
    implementation(libs.androidx.media3.exoplayer.dash)
    implementation(libs.androidx.media3.datasource.okhttp)
    implementation(libs.androidx.media3.ui.compose)
    implementation(libs.nextlib.media3ext)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.work.testing)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.androidx.media3.test.utils)
    testImplementation(libs.androidx.media3.test.utils.robolectric)
}
