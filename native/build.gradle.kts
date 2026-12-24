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
    kotlin {
        target("**/*.kt")
        targetExclude("**/build/**")
        ktlint(ktlintVersion)
            .setEditorConfigPath(editorConfig)
            .customRuleSets(listOf(composeRules))
            // Spotless ignores .editorconfig properties of custom rule sets, so compose-rules settings live here.
            // Allowed CompositionLocals: the theme values DodoTheme provides, the focus state of the screen, and how a
            // page with a stage changes its rails and reaches the window edges, and the language of the app.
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
                        ).joinToString(","),
                ),
            )
    }
    kotlinGradle {
        target("**/*.gradle.kts")
        targetExclude("**/build/**")
        ktlint(ktlintVersion).setEditorConfigPath(editorConfig)
    }
}

tasks.register("dodoVerify") {
    group = "verification"
    description = "Format, JVM and build-logic tests, Android lint, and debug assembly: the native PR gate."
    dependsOn("spotlessCheck")
    dependsOn(gradle.includedBuild("build-logic").task(":convention:check"))
    dependsOn(subprojects.map { project -> project.tasks.matching { it.name == "desktopTest" } })
    // Every change of a user.db table needs a migration from each committed schema.
    dependsOn(":core:data:verifySqlDelightMigration")
    dependsOn(
        ":androidApp:testDebugUnitTest",
        ":androidApp:lintDebug",
        ":androidApp:assembleDebug",
    )
}
