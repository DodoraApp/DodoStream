plugins {
    alias(libs.plugins.dodo.kmp.compose)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(libs.compose.components.resources)
            api(libs.icons.lucide)
            implementation(libs.compose.material3)
            implementation(libs.compose.material3.adaptive)
            implementation(libs.coil.compose)
            implementation(libs.coil.network.ktor3)
            implementation(libs.qrose)
        }
        commonTest.dependencies {
            implementation(libs.compose.ui.test)
        }
        named("desktopTest").dependencies {
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.kotlinx.serialization.json)
        }
    }
}

compose.resources {
    // Native string resources, fonts, and license texts are used by every UI module.
    publicResClass = true
    packageOfResClass = "app.dodora.dodostream.core.designsystem.resources"
}

// The string test verifies locale parity across the Compose resource XML files.
val composeResourcesDirectory = layout.projectDirectory.dir("src/commonMain/composeResources")
tasks.named<Test>("desktopTest") {
    inputs.dir(composeResourcesDirectory).withPropertyName("composeResources").withPathSensitivity(PathSensitivity.RELATIVE)
    systemProperty("dodo.composeResourcesDir", composeResourcesDirectory.asFile.absolutePath)
}
