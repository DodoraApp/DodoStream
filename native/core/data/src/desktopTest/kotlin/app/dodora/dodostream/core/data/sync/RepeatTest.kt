package app.dodora.dodostream.core.data.sync

import app.dodora.dodostream.core.data.testing.FakeService
import app.dodora.dodostream.core.data.testing.FakeSimkl
import app.dodora.dodostream.core.data.testing.FakeTrakt
import app.dodora.dodostream.core.data.testing.LineUps.movieId
import app.dodora.dodostream.core.data.testing.ServiceReply
import app.dodora.dodostream.core.model.PlayId
import app.dodora.dodostream.core.model.library.MarkScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.currentTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** The library keeps every viewing, a free account one per episode. What must not get lost on the way between the two. */
@OptIn(ExperimentalCoroutinesApi::class)
class RepeatTest : SyncTest() {
    private class Account(
        val service: FakeService,
        val accept: () -> Unit,
        val count: () -> Int,
        /** The user deletes everything at the website. */
        val clear: () -> Unit,
    )

    private val film = movieId(1) + "/"

    /** With two devices in the same account, once per service, and with Trakt also as VIP. */
    private fun everywhere(block: suspend TestScope.(Account, SyncDevice, SyncDevice) -> Unit) =
        test {
            val simkl = FakeSimkl({ now }, { currentTime })
            val simklAccount =
                Account(
                    simkl,
                    accept = { simkl.code = FakeSimkl.CodeState.Accepted },
                    count = { simkl.library.size },
                    clear = { simkl.library.keys.toList().forEach(simkl::remove) },
                )
            val trakts =
                listOf(false, true).map { isVip ->
                    val trakt = FakeTrakt({ now }, { currentTime }).also { it.isVip = isVip }
                    Account(
                        trakt,
                        accept = { trakt.code = FakeTrakt.CodeState.Accepted },
                        count = { trakt.history.size },
                        clear = { trakt.history.forEach(trakt::unwatch) },
                    )
                }
            (trakts + simklAccount).forEach { account ->
                val devices =
                    List(2) {
                        account.accept()
                        device(account.service).also { it.signIn() }
                    }
                block(account, devices[0], devices[1])
                devices.forEach { assertEquals(emptyList(), it.outbox()) }
            }
        }

    private suspend fun SyncDevice.lastPlay() = PlayId(rows("SELECT max(id) FROM play").single().toLong())

    private suspend fun SyncDevice.firstPlay() = PlayId(rows("SELECT min(id) FROM play").single().toLong())

    @Test
    fun `one of two viewings removed leaves the other everywhere`() =
        everywhere { account, tv, phone ->
            tv.watch(tv.movie(1))
            tv.sync()
            wait(1.days)
            tv.watch(tv.movie(1))
            tv.sync()
            phone.sync()
            tv.journal.removePlays(listOf(tv.firstPlay()))
            repeat(2) {
                wait(1.minutes)
                tv.sync()
                phone.sync()
            }
            assertEquals(listOf(film), tv.watched())
            assertEquals(listOf(film), phone.watched())
            assertEquals(1, account.count())

            // With the last one the episode is unwatched there too.
            tv.journal.removePlays(listOf(tv.lastPlay()))
            repeat(2) {
                wait(1.minutes)
                tv.sync()
                phone.sync()
            }
            assertEquals(emptyList(), tv.watched() + phone.watched())
            assertEquals(0, account.count())
        }

    @Test
    fun `unwatched and watched again before a run stays watched`() =
        everywhere { account, tv, phone ->
            tv.watch(tv.movie(1))
            tv.sync()
            phone.sync()
            tv.journal.markUnwatched(tv.movie(1), MarkScope.WholeTitle)
            wait(5.seconds)
            tv.watch(tv.movie(1))
            repeat(2) {
                wait(1.minutes)
                tv.sync()
                phone.sync()
            }
            assertEquals(listOf(film), tv.watched())
            assertEquals(listOf(film), phone.watched())
            assertEquals(1, account.count())
        }

    @Test
    fun `watched again while nobody knows whether the removal arrived`() =
        everywhere { account, tv, phone ->
            tv.watch(tv.movie(1))
            tv.sync()
            phone.sync()
            listOf(true, false).forEach { arrives ->
                account.service.losesAnswer = { arrives && it.method == "POST" }
                account.service.before = { if (!arrives && it.method == "POST") ServiceReply(502) else null }
                tv.journal.markUnwatched(tv.movie(1), MarkScope.WholeTitle)
                tv.sync()
                account.service.losesAnswer = { false }
                account.service.before = { null }
                tv.watch(tv.movie(1))
                repeat(4) {
                    wait(2.minutes)
                    tv.sync()
                    phone.sync()
                }
                assertEquals(listOf(film), tv.watched(), "arrives: $arrives")
                assertEquals(listOf(film), phone.watched(), "arrives: $arrives")
                assertEquals(1, account.count(), "arrives: $arrives")
            }
        }

    @Test
    fun `deleted there before the device saw its own entry, the viewing stays`() =
        everywhere { account, tv, _ ->
            tv.watch(tv.movie(1))
            // The entry is accepted, but the look for it fails.
            var isSent = false
            account.service.before = {
                if (it.method == "POST") isSent = true
                if (isSent && it.method == "GET") ServiceReply(502) else null
            }
            tv.sync()
            account.service.before = { null }
            account.clear()
            repeat(5) {
                wait(2.minutes)
                tv.sync()
            }
            // Whether it was deleted or never kept, nobody can tell. The app then does not delete.
            assertEquals(listOf(film), tv.watched())
            assertEquals(0, account.count())
        }

    @Test
    fun `both devices watched the same film before a run`() =
        everywhere { account, tv, phone ->
            tv.watch(tv.movie(1))
            wait(20.seconds)
            phone.watch(phone.movie(1))
            repeat(2) {
                tv.sync()
                phone.sync()
            }
            assertEquals(listOf(film), tv.watched())
            assertEquals(listOf(film), phone.watched())
            assertEquals(1, account.count())
        }
}
