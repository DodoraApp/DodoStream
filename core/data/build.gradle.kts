import app.dodora.dodostream.buildlogic.serviceClientId

plugins {
    alias(libs.plugins.dodo.kmp.library)
    alias(libs.plugins.sqldelight)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.core.model)
            implementation(libs.ktor.client.core)
            implementation(libs.ktor.client.content.negotiation)
            implementation(libs.ktor.serialization.kotlinx.json)
            implementation(libs.ktor.server.cio)
            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.kotlinx.serialization.json)
            implementation(libs.androidx.datastore.core)
            implementation(libs.androidx.datastore.core.okio)
            implementation(libs.okio)
            implementation(libs.kermit)
            api(libs.sqldelight.runtime)
            implementation(libs.sqldelight.coroutines)
        }
        getByName("desktopMain").dependencies {
            implementation(libs.sqldelight.driver.jvm)
            // The scripted add-ons of the tests, here and in :shared.
            implementation(libs.ktor.client.mock)
        }
        getByName("desktopTest").dependencies {
            // Only for the real run.
            implementation(libs.ktor.client.okhttp)
        }
        commonTest.dependencies {
            implementation(libs.ktor.client.mock)
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.kotlinx.serialization.json)
            implementation(libs.okio.fakefilesystem)
        }
    }
}

sqldelight {
    databases {
        // What the user did. Never deleted; every change of a table is a tested migration.
        create("UserDatabase") {
            packageName.set("app.dodora.dodostream.core.data.db.user")
            dialect(libs.sqldelight.dialect)
            srcDirs("src/commonMain/sqldelight-user")
            schemaOutputDirectory.set(file("src/commonMain/sqldelight-user/schemas"))
            verifyMigrations.set(true)
        }
        // Answers of the add-ons. Deleted and created anew when its table changes.
        create("CacheDatabase") {
            packageName.set("app.dodora.dodostream.core.data.db.cache")
            dialect(libs.sqldelight.dialect)
            srcDirs("src/commonMain/sqldelight-cache")
        }
    }
}

// The migration test opens a filled file of every version users may have.
tasks.named<Test>("desktopTest") {
    val schemas = layout.projectDirectory.dir("src/commonMain/sqldelight-user/schemas")
    inputs.dir(schemas).withPropertyName("userSchemas").withPathSensitivity(PathSensitivity.RELATIVE)
    systemProperty("dodo.userSchemas", schemas.asFile.absolutePath)
}

// The run against a real service starts only by hand, with -Pdodo.realRun=trakt, simkl or both and nothing else.
val realRun = providers.gradleProperty("dodo.realRun")
val realClientIds =
    realRun.map { run ->
        (
            if (run ==
                "both"
            ) {
                listOf("trakt", "simkl")
            } else {
                listOf(run)
            }
        ).associateWith { serviceClientId(it).get() }
    }
tasks.named<Test>("desktopTest") {
    val run = realRun.orNull
    if (run != null) {
        filter.includeTestsMatching("*.${run.replaceFirstChar(Char::uppercase)}RealRun")
        systemProperty("dodo.testAccounts", rootProject.file("test-accounts.local.json").absolutePath)
        realClientIds.get().forEach { (name, id) -> systemProperty("dodo.${name}ClientId", id) }
        systemProperty("dodo.answers", rootProject.file("build/evidence/service-answers").absolutePath)
        testLogging.showStandardStreams = true
        outputs.upToDateWhen { false }
        outputs.cacheIf { false }
    } else {
        exclude("**/*RealRun*")
    }
}
