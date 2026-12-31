plugins {
    // Load every plugin once here so all modules share one classloader; modules apply them by convention plugin.
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.kotlin.multiplatform.library) apply false
    alias(libs.plugins.kotlin.multiplatform) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.compose.compiler) apply false
    alias(libs.plugins.compose.multiplatform) apply false
    alias(libs.plugins.sqldelight) apply false
    alias(libs.plugins.aboutlibraries) apply false
    alias(libs.plugins.spotless)
}

spotless {
    val ktlintVersion = libs.versions.ktlint.get()
    val composeRules =
        libs.compose.rules.ktlint
            .get()
            .toString()
    val editorConfig = rootProject.file(".editorconfig")
    // Named one by one: a pattern over the whole repository would also search `node_modules`.
    val sources = listOf("androidApp", "build-logic", "core", "shared")
    kotlin {
        target(sources.map { "$it/**/*.kt" })
        targetExclude("**/build/**")
        ktlint(ktlintVersion)
            .setEditorConfigPath(editorConfig)
            .customRuleSets(listOf(composeRules))
            // Spotless ignores .editorconfig properties of custom rule sets, so compose-rules settings live here.
            // Allowed CompositionLocals: the theme values DodoTheme provides, the focus state of the screen, and how a
            // page with a stage changes its rails and reaches the window edges, the language of the app, and what the platform gives
            // to play an animated poster.
            .editorConfigOverride(
                mapOf(
                    "compose_allowed_composition_locals" to
                        listOf(
                            "LocalDodoColors",
                            "LocalDodoTypography",
                            "LocalDodoWindowSizeClass",
                            "LocalDodoSkeletonPulse",
                            "LocalScreenFocus",
                            "LocalFocusReturn",
                            "LocalLayerFocus",
                            "LocalRailStyle",
                            "LocalContentEdges",
                            "LocalAppLanguage",
                            "LocalAnimatedPictures",
                        ).joinToString(","),
                ),
            )
    }
    kotlinGradle {
        target(sources.map { "$it/**/*.gradle.kts" } + "*.gradle.kts")
        targetExclude("**/build/**")
        ktlint(ktlintVersion).setEditorConfigPath(editorConfig)
    }
}

// The gate in two halves of similar length, so that the CI can run them at the same time.
val dodoTests =
    tasks.register("dodoTests") {
        group = "verification"
        description = "The tests of all shared modules: logic, data, interface, app flows and screenshots."
        dependsOn(subprojects.map { project -> project.tasks.matching { it.name == "desktopTest" } })
    }

val dodoChecks =
    tasks.register("dodoChecks") {
        group = "verification"
        description = "Format, build-logic tests, database migrations, Android tests, lint, and debug assembly."
        dependsOn("spotlessCheck")
        dependsOn(gradle.includedBuild("build-logic").task(":convention:check"))
        // Every change of a user.db table needs a migration from each committed schema.
        dependsOn(":core:data:verifySqlDelightMigration")
        dependsOn(
            ":androidApp:testDebugUnitTest",
            ":androidApp:lintDebug",
            ":androidApp:assembleDebug",
        )
    }

tasks.register("dodoVerify") {
    group = "verification"
    description = "Everything that needs no device: the gate of the app."
    dependsOn(dodoTests, dodoChecks)
}
