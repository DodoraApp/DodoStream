package app.dodora.dodostream.core.data.db

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.sql.DriverManager
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.time.Duration.Companion.milliseconds

class UserStoreTest : DatabaseTest() {
    private fun withStore(block: suspend CoroutineScope.(UserStore) -> Unit) =
        runBlocking {
            val store = UserStore(drivers)
            try {
                block(store)
            } finally {
                store.close()
            }
        }

    private suspend fun UserStore.add(name: String) = write { profilesQueries.insertProfile(name, "fox", 0, 1, 1) }

    @Test
    fun `the file is opened on first use`() =
        withStore { store ->
            assertFalse(files.exists(userFile))
            assertFalse(store.startedAnew())
        }

    @Test
    fun `a write that fails halfway leaves nothing`() =
        withStore { store ->
            assertFailsWith<IllegalStateException> {
                store.write {
                    profilesQueries.insertProfile("Ada", "fox", 0, 1, 1)
                    error("stopped")
                }
            }
            assertEquals(emptyList(), store.read { profilesQueries.profiles().executeAsList() })
        }

    @Test
    fun `parallel writes and reads all succeed`() =
        withStore { store ->
            (1..50)
                .map { index ->
                    async {
                        store.add("Profile $index")
                        store.read { profilesQueries.profiles().executeAsList().size }
                    }
                }.awaitAll()
            assertEquals(50, store.read { profilesQueries.profiles().executeAsList().size })
        }

    @Test
    fun `a write that reads first waits while the file is locked`() =
        withStore { store ->
            store.add("Ada")
            DriverManager.getConnection("jdbc:sqlite:$userFile").use { other ->
                other.createStatement().use { it.execute("BEGIN IMMEDIATE") }
                val write =
                    async {
                        store.write {
                            val known = profilesQueries.profiles().executeAsList().size
                            profilesQueries.insertProfile("Number ${known + 1}", "fox", 0, 1, 1)
                        }
                    }
                delay(300.milliseconds)
                other.createStatement().use { it.execute("COMMIT") }
                write.await()
            }
            assertEquals(2, store.read { profilesQueries.profiles().executeAsList().size })
        }

    @Test
    fun `observers see a write`() =
        withStore { store ->
            val seen = async { store.observe { profilesQueries.profiles() }.first { it.isNotEmpty() }.map { it.name } }
            store.add("Ada")
            assertEquals(listOf("Ada"), seen.await())
        }

    @Test
    fun `a new file takes a reader and a writer at once`() =
        runBlocking(Dispatchers.IO) {
            repeat(100) { number ->
                val store = UserStore(JdbcDatabaseDrivers(directory / "$number"))
                try {
                    val seen = async { store.read { profilesQueries.profiles().executeAsList() } }
                    store.add("Ada")
                    seen.await()
                } finally {
                    store.close()
                }
            }
        }
}
