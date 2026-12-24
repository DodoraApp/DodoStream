plugins {
    `kotlin-dsl`
}

group = "app.dodora.dodostream.buildlogic"

dependencies {
    // compileOnly: the root build loads each plugin once (`apply false`), so every module shares one classloader.
    compileOnly(libs.android.gradlePlugin)
    compileOnly(libs.kotlin.gradlePlugin)
    compileOnly(libs.compose.gradlePlugin)
    compileOnly(libs.compose.compiler.gradlePlugin)

    testImplementation(kotlin("test"))
    testImplementation(libs.junit)
}

tasks.validatePlugins {
    enableStricterValidation = true
    failOnWarning = true
}

gradlePlugin {
    plugins {
        register("kmpLibrary") {
            id =
                libs.plugins.dodo.kmp.library
                    .get()
                    .pluginId
            implementationClass = "app.dodora.dodostream.buildlogic.KmpLibraryConventionPlugin"
        }
        register("kmpCompose") {
            id =
                libs.plugins.dodo.kmp.compose
                    .get()
                    .pluginId
            implementationClass = "app.dodora.dodostream.buildlogic.KmpComposeConventionPlugin"
        }
        register("androidApplication") {
            id =
                libs.plugins.dodo.android.application
                    .get()
                    .pluginId
            implementationClass = "app.dodora.dodostream.buildlogic.AndroidApplicationConventionPlugin"
        }
        register("versioning") {
            id =
                libs.plugins.dodo.versioning
                    .get()
                    .pluginId
            implementationClass = "app.dodora.dodostream.buildlogic.VersioningConventionPlugin"
        }
    }
}
