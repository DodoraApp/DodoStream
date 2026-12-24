plugins {
    alias(libs.plugins.dodo.kmp.compose)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.core.data)
            api(projects.core.designsystem)
            api(libs.koin.core)
            implementation(libs.koin.compose)
            implementation(libs.androidx.navigation3.ui)
            implementation(libs.androidx.lifecycle.viewmodel.navigation3)
            implementation(libs.androidx.lifecycle.viewmodel.compose)
            implementation(libs.androidx.lifecycle.runtime.compose)
            implementation(libs.androidx.paging.compose)
            api(libs.androidx.datastore.core)
            api(libs.ktor.client.core)
            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.kotlinx.serialization.json)
            implementation(libs.kermit)
            api(libs.coil.compose)
            implementation(libs.coil.network.ktor3)
            api(libs.okio)
        }
        commonTest.dependencies {
            implementation(libs.compose.ui.test)
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.ktor.client.mock)
        }
        named("desktopTest") {
            // The artwork of the invented titles in the tests. It is in no app.
            resources.srcDir("src/sampleArt")
        }
    }
}

// Screenshots are compared with the reviewed images in the repository. Record new ones with -Pdodo.recordScreenshots=true.
val screenshotDirectory = layout.projectDirectory.dir("src/desktopTest/screenshots")
val screenshotOutput = layout.buildDirectory.dir("screenshots")
val recordScreenshots = providers.gradleProperty("dodo.recordScreenshots").map(String::toBoolean).orElse(false)
tasks.named<Test>("desktopTest") {
    // Every class starts the whole app and shares nothing with the others.
    maxParallelForks = 3
    // The CI runs the screenshots in a job of their own: --tests '*ScreenshotTest' there, and this property in the other one.
    if (providers.gradleProperty("dodo.skipScreenshots").map(String::toBoolean).getOrElse(false)) {
        filter.excludeTestsMatching("*ScreenshotTest")
    }
    inputs.files(fileTree(screenshotDirectory)).withPropertyName("screenshots").withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.property("recordScreenshots", recordScreenshots)
    outputs.dir(screenshotOutput).withPropertyName("screenshotOutput")
    systemProperty("dodo.screenshotDir", screenshotDirectory.asFile.absolutePath)
    systemProperty("dodo.screenshotOutput", screenshotOutput.get().asFile.absolutePath)
    systemProperty("dodo.recordScreenshots", recordScreenshots.get())
    // The copy in the images must not depend on the computer's language.
    systemProperty("user.language", "en")
    systemProperty("user.country", "US")
    // Nor on where it stands.
    systemProperty("user.timezone", "UTC")
}
