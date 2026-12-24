package app.dodora.dodostream.core.data.start

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okio.FileSystem
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class StartSettingsRepositoryTest {
    private val directory = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "dodo-start-${Random.nextLong()}"
    private val file = directory / "start.json"

    private val mia = StartProfile(1, "Mia", "cat:green", locked = false, lastUsedAt = 1, theme = "ember", language = "de")

    @AfterTest
    fun tearDown() = FileSystem.SYSTEM.deleteRecursively(directory)

    @Test
    fun `the profiles and their looks are there again after a restart`() {
        session { it.setProfiles(listOf(mia)) }
        session {
            assertEquals(listOf(mia), it.read().profiles)
            assertFalse(it.takeResetNotice())
        }
    }

    @Test
    fun `a first start has defaults and nothing to report`() =
        session {
            assertEquals(StartSettings(), it.read())
            assertFalse(it.takeResetNotice())
        }

    @Test
    fun `a damaged file gives defaults, is reported once and can be written again`() {
        listOf("", "{\"profiles\":", "not json", "[1]").forEach { damaged ->
            FileSystem.SYSTEM.createDirectories(directory)
            FileSystem.SYSTEM.write(file) { writeUtf8(damaged) }
            session {
                assertEquals(StartSettings(), it.read(), damaged)
                assertTrue(it.takeResetNotice(), damaged)
                assertFalse(it.takeResetNotice(), damaged)
                it.setProfiles(listOf(mia))
            }
            session { assertEquals(listOf(mia), it.read().profiles) }
        }
    }

    /** One run of the app: the file is closed at the end, as DataStore allows one owner per file. */
    private fun session(block: suspend (StartSettingsRepository) -> Unit) =
        runBlocking {
            val job: Job = SupervisorJob()
            try {
                block(StartSettingsRepository(file, CoroutineScope(job + Dispatchers.IO)))
            } finally {
                job.cancelAndJoin()
            }
        }

    private suspend fun StartSettingsRepository.read() = settings.filterNotNull().first()
}
