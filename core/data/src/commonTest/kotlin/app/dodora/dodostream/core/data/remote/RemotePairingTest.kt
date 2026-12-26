package app.dodora.dodostream.core.data.remote

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class RemotePairingTest {
    private var codes = 0

    /** The codes are "1", "2" and so on. */
    private fun TestScope.pairing() = RemotePairing({ currentTime }) { "${++codes}" }

    private fun TestScope.invite(pairing: RemotePairing) = backgroundScope.launch { pairing.invite() }.also { runCurrent() }

    private fun RemotePairing.welcome(code: String) = assertIs<PairingAnswer.Welcome>(pair(code)).key

    @Test
    fun `a code lets one phone in and works once`() =
        runTest {
            val pairing = pairing()
            val _ = invite(pairing)
            assertEquals(RemotePhone.Invited("1"), pairing.phone.first())
            val key = pairing.welcome("1")
            assertEquals(RemotePhone.Connected, pairing.phone.first())
            assertTrue(pairing.knows(key))
            assertFalse(pairing.knows("1"))
            assertFalse(pairing.knows(null))
            assertEquals(PairingAnswer.Wrong, pairing.pair("1"))
        }

    @Test
    fun `nobody gets in without an invitation`() =
        runTest {
            val pairing = pairing()
            assertEquals(PairingAnswer.Wrong, pairing.pair("1"))
            val invitation = invite(pairing)
            invitation.cancel()
            runCurrent()
            assertEquals(PairingAnswer.Wrong, pairing.pair("1"))
        }

    @Test
    fun `a code expires, and the next one brings no new guesses`() =
        runTest {
            val pairing = pairing()
            val _ = invite(pairing)
            repeat(RemotePairing.MOST_WRONG_ONES - 1) { assertEquals(PairingAnswer.Wrong, pairing.pair("x")) }
            advanceTimeBy(RemotePairing.CODE_LIFE + 1.seconds)
            assertEquals(RemotePhone.Invited("2"), pairing.phone.first())
            assertEquals(PairingAnswer.Blocked, pairing.pair("1"))
            assertEquals(PairingAnswer.Blocked, pairing.pair("2"))
            assertEquals(RemotePhone.Blocked, pairing.phone.first())
        }

    @Test
    fun `a new invitation ends the block`() =
        runTest {
            val pairing = pairing()
            val invitation = invite(pairing)
            repeat(RemotePairing.MOST_WRONG_ONES) { val _ = pairing.pair("x") }
            invitation.cancel()
            runCurrent()
            val _ = invite(pairing)
            val _ = pairing.welcome("2")
        }

    @Test
    fun `who is sent away needs a new code`() =
        runTest {
            val pairing = pairing()
            val _ = invite(pairing)
            val key = pairing.welcome("1")
            pairing.disconnect()
            runCurrent()
            assertFalse(pairing.knows(key))
            assertEquals(RemotePhone.Invited("2"), pairing.phone.first())
            assertNotEquals(key, pairing.welcome("2"))
        }

    @Test
    fun `a phone stays as long as it asks for something`() =
        runTest {
            val pairing = pairing()
            backgroundScope.launch { pairing.watch() }
            val invitation = invite(pairing)
            val key = pairing.welcome("1")
            invitation.cancel()
            repeat(3) {
                advanceTimeBy(RemotePairing.AWAY_LIMIT - 1.seconds)
                assertTrue(pairing.knows(key))
            }
            advanceTimeBy(RemotePairing.AWAY_LIMIT + 1.seconds)
            assertEquals(RemotePhone.None, pairing.phone.first())
            assertFalse(pairing.knows(key))
        }

    @Test
    fun `a phone that was away too long is not known, even if nobody watched`() =
        runTest {
            val pairing = pairing()
            val _ = invite(pairing)
            val key = pairing.welcome("1")
            advanceTimeBy(RemotePairing.AWAY_LIMIT + 1.seconds)
            assertFalse(pairing.knows(key))
        }
}
