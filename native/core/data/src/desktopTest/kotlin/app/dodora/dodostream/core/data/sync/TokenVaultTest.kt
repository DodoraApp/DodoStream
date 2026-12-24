package app.dodora.dodostream.core.data.sync

import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.sync.TrackingService
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import okio.Path.Companion.toPath
import okio.fakefilesystem.FakeFileSystem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TokenVaultTest {
    private val files = FakeFileSystem()
    private val directory = "/accounts".toPath()
    private val tokens = Tokens("access", "refresh", 5)

    @Test
    fun `each profile and service has its own sign-in`() =
        runTest {
            val vault = TokenVault(directory, PlainBox(), StandardTestDispatcher(testScheduler), files)
            assertNull(vault.load(ProfileId(1), TrackingService.Trakt))
            vault.save(ProfileId(1), TrackingService.Trakt, tokens)
            vault.save(ProfileId(1), TrackingService.Trakt, tokens.copy(access = "newer"))
            vault.save(ProfileId(2), TrackingService.Simkl, tokens)
            assertEquals("newer", vault.load(ProfileId(1), TrackingService.Trakt)?.access)
            assertNull(vault.load(ProfileId(1), TrackingService.Simkl))
            vault.keepOnly(setOf(ProfileId(2) to TrackingService.Simkl))
            assertNull(vault.load(ProfileId(1), TrackingService.Trakt))
            assertEquals(tokens, vault.load(ProfileId(2), TrackingService.Simkl))
        }

    @Test
    fun `what cannot be opened any more means signing in again`() =
        runTest {
            val vault = TokenVault(directory, PlainBox(), StandardTestDispatcher(testScheduler), files)
            files.createDirectories(directory)
            files.write(directory / "1-trakt") { writeUtf8("made with another key") }
            assertNull(vault.load(ProfileId(1), TrackingService.Trakt))
            files.write(directory / "1-trakt") { writeUtf8("sealed:{no json") }
            assertNull(vault.load(ProfileId(1), TrackingService.Trakt))
        }
}
