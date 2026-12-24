package app.dodora.dodostream.core.data.sync

import app.dodora.dodostream.core.data.playback.PlaybackProgress
import app.dodora.dodostream.core.data.playback.PlayedItem
import app.dodora.dodostream.core.data.testing.FakeTrakt
import app.dodora.dodostream.core.data.testing.LineUps.movieId
import app.dodora.dodostream.core.data.testing.LineUps.seriesId
import app.dodora.dodostream.core.data.testing.ServiceReply
import app.dodora.dodostream.core.model.EpisodeKey
import app.dodora.dodostream.core.model.library.MarkScope
import app.dodora.dodostream.core.model.library.TitleKind
import app.dodora.dodostream.core.model.sync.TrackingService
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class TraktSyncTest : SyncTest() {
    private fun TestScope.trakt() = FakeTrakt({ now }, { currentTime }).also { it.code = FakeTrakt.CodeState.Accepted }

    private fun FakeTrakt.watched() = history.map { it.title.imdb + "/" + (it.season?.let { s -> "s${s}e${it.number}" } ?: "") }.sorted()

    private fun FakeTrakt.listed() = watchlist.keys.map { it.imdb }.sorted()

    @Test
    fun `the first connection unites both sides`() =
        test {
            val trakt = trakt()
            trakt.watch(trakt.movie(1), at = now - DAY)
            trakt.watch(trakt.series(1), 1, 1, at = now - 2 * DAY)
            trakt.watch(trakt.movie(3), at = now - 3 * DAY)
            trakt.list(trakt.movie(5))
            val device = device(trakt)
            device.watch(device.movie(2), at = now - DAY)
            // The same evening on both sides.
            device.watch(device.movie(3), at = now - 3 * DAY + HOUR)
            device.lists.add(device.movie(6))

            device.signIn()

            val all = listOf(movieId(1) + "/", movieId(2) + "/", movieId(3) + "/", seriesId(1) + "/s1e1")
            assertEquals(all, device.watched())
            assertEquals(all, trakt.watched())
            assertEquals(listOf(movieId(5), movieId(6)), device.listed())
            assertEquals(listOf(movieId(5), movieId(6)), trakt.listed())
            assertEquals(emptyList(), device.outbox())
            assertEquals(Connection.State.Idle, device.connection().state)
            assertEquals("robot", device.connection().accountName)
            assertEquals(0, trakt.refusals)
        }

    @Test
    fun `without changes a run costs one request`() =
        test {
            val trakt = trakt()
            repeat(30) { trakt.watch(trakt.movie(it + 1), at = now - it * DAY) }
            val device = device(trakt)
            device.signIn()
            trakt.forgetCalls()
            val before = device.rows("SELECT total_changes()")

            device.sync()

            assertEquals(listOf("GET /sync/last_activities"), trakt.calls.map { it.toString() })
            assertEquals(30, device.watched().size)
            // Only the state of the run.
            assertTrue(device.rows("SELECT total_changes()").single().toInt() - before.single().toInt() <= 2)
        }

    @Test
    fun `an answer longer than a page arrives as a whole`() =
        test {
            val trakt = trakt().apply { isVip = true }
            repeat(700) { trakt.watch(trakt.movie(it % 120 + 1), at = now - it * HOUR * 7) }
            listOf(true, false).forEach { countsPages ->
                trakt.countsPages = countsPages
                trakt.code = FakeTrakt.CodeState.Accepted
                val device = device(trakt)
                device.signIn()
                assertEquals(700, device.watched().size)
            }
        }

    @Test
    fun `what is watched here is there once, with VIP every repeat too`() =
        test {
            val trakt = trakt().apply { isVip = true }
            val device = device(trakt)
            device.signIn()
            val series = device.series(1)
            device.watch(series, EpisodeKey.of(1, 1))
            wait(1.days)
            device.watch(series, EpisodeKey.of(1, 1))
            device.sync()
            device.sync()

            assertEquals(List(2) { seriesId(1) + "/s1e1" }, trakt.watched())
            assertEquals(2, device.watched().size)
            assertEquals(emptyList(), device.outbox())
        }

    @Test
    fun `a removal on one side leaves the other viewings of the title`() =
        test {
            val trakt = trakt().apply { isVip = true }
            val device = device(trakt)
            val series = device.series(1)
            (1..3).forEach { device.watch(series, EpisodeKey.of(1, it), at = now - it * DAY) }
            device.watch(series, EpisodeKey.of(1, 1), at = now - 9 * DAY)
            device.signIn()
            assertEquals(4, trakt.history.size)

            device.journal.markUnwatched(series, MarkScope.Episode(EpisodeKey.of(1, 2)))
            device.sync()
            assertEquals(listOf("s1e1", "s1e1", "s1e3").map { seriesId(1) + "/" + it }, trakt.watched())

            trakt.unwatch(trakt.history.first { it.number == 1 })
            device.sync()
            assertEquals(listOf("s1e1", "s1e3").map { seriesId(1) + "/" + it }, device.watched())
        }

    @Test
    fun `what was removed and taken back before a run changes nothing there`() =
        test {
            val trakt = trakt()
            val device = device(trakt)
            val movie = device.movie(1)
            device.watch(movie)
            device.signIn()
            val before = trakt.history

            device.journal.markUnwatched(movie, MarkScope.WholeTitle).undo()
            device.lists.add(movie)
            device.lists.remove(movie)
            device.sync()

            assertEquals(before, trakt.history)
            assertEquals(emptyList(), trakt.listed())
            assertEquals(listOf(movieId(1) + "/"), device.watched())
        }

    @Test
    fun `a removal the activity times keep quiet about is found within a week`() =
        test {
            val trakt = trakt().apply { tellsOfDeletions = false }
            val play = trakt.watch(trakt.movie(1), at = now - DAY)
            trakt.watch(trakt.movie(2), at = now - DAY)
            val device = device(trakt)
            device.signIn()
            trakt.unwatch(play)
            device.sync()
            assertEquals(2, device.watched().size)

            wait(8.days)
            device.sync()
            assertEquals(listOf(movieId(2) + "/"), device.watched())
        }

    @Test
    fun `an entry added later for an old date is found`() =
        test {
            val trakt = trakt()
            trakt.watch(trakt.series(1), 1, 1, at = now - DAY)
            val device = device(trakt)
            device.signIn()
            trakt.watch(trakt.series(1), 1, 2, at = now - 900 * DAY)
            trakt.forgetCalls()
            device.sync()
            assertEquals(2, device.watched().size)
            // Only the history of the one title.
            assertEquals(1, trakt.calls.count { it.path.startsWith("/sync/history") })
        }

    @Test
    fun `a lost answer causes no second entry`() =
        test {
            val trakt = trakt()
            val device = device(trakt)
            device.signIn()
            trakt.losesAnswer = { it.path == "/sync/history" }
            device.watch(device.movie(1))
            device.sync()
            assertEquals(Connection.State.Failed(ServiceFailure.Reason.Unclear), device.connection().state)
            assertEquals(1, trakt.history.size)
            assertEquals(listOf("play present unclear"), device.outbox())

            trakt.losesAnswer = { false }
            device.sync()
            assertEquals(1, trakt.history.size)
            assertEquals(emptyList(), device.outbox())
        }

    @Test
    fun `a report that never arrived is repeated, but only after a second look`() =
        test {
            val trakt = trakt()
            val device = device(trakt)
            device.signIn()
            // An error of the server may come before or after it did its work.
            trakt.before = { if (it.path == "/sync/history") ServiceReply(502) else null }
            device.watch(device.movie(1))
            device.sync()
            trakt.before = { null }
            device.sync()
            assertEquals(0, trakt.history.size)
            wait(2.minutes)
            device.sync()
            assertEquals(1, trakt.history.size)
            assertEquals(emptyList(), device.outbox())
        }

    @Test
    fun `an answer that lags behind causes no second entry and no return`() =
        test {
            val trakt = trakt()
            val device = device(trakt)
            val movie = device.movie(1)
            device.signIn()
            trakt.isFrozen = true
            device.watch(movie)
            repeat(6) {
                device.sync()
                wait(2.minutes)
            }
            assertEquals(1, trakt.history.size)
            trakt.isFrozen = false
            device.sync()
            wait(8.days)
            device.sync()
            assertEquals(1, trakt.history.size)
            assertEquals(listOf(movieId(1) + "/"), device.watched())

            trakt.isFrozen = true
            device.journal.markUnwatched(movie, MarkScope.WholeTitle)
            device.sync()
            assertEquals(0, trakt.history.size)
            device.sync()
            trakt.isFrozen = false
            wait(2.minutes)
            device.sync()
            assertEquals(emptyList(), device.watched())
            assertEquals(emptyList(), device.outbox())
        }

    @Test
    fun `the end of the app at any statement does no harm`() =
        test {
            var step = 0
            var isDone = false
            while (!isDone) {
                val trakt = trakt()
                trakt.watch(trakt.movie(1), at = now - DAY)
                trakt.watch(trakt.series(1), 1, 1, at = now - DAY)
                trakt.list(trakt.movie(3))
                val device = device(trakt)
                device.watch(device.movie(2), at = now - DAY)
                device.connections.signIn(device.profile, TrackingService.Trakt).toList()
                var left = step
                device.drivers.onStatement = { if (left-- <= 0) error("the app ends here") }
                device.sync()
                isDone = left >= 0
                device.drivers.onStatement = {}
                device.restart()
                repeat(4) {
                    device.sync()
                    wait(2.minutes)
                }
                val all = listOf(movieId(1) + "/", movieId(2) + "/", seriesId(1) + "/s1e1")
                assertEquals(all, device.watched(), "stopped at statement $step")
                assertEquals(all, trakt.watched(), "stopped at statement $step")
                assertEquals(listOf(movieId(3)), device.listed())
                step += 7
            }
            assertTrue(step > 50)
        }

    @Test
    fun `an emptied account asks first`() =
        test {
            val trakt = trakt()
            repeat(5) { trakt.watch(trakt.movie(it + 1), at = now - DAY) }
            trakt.list(trakt.movie(9))
            val device = device(trakt)
            device.signIn()
            trakt.clear()
            device.sync()
            assertEquals(Connection.State.NeedsDecision(6), device.connection().state)
            assertEquals(5, device.watched().size)

            device.connections.decide(device.profile, TrackingService.Trakt, removeHere = false)
            assertEquals(Connection.State.Idle, device.connection().state)
            assertEquals(5, trakt.history.size)
            assertEquals(1, trakt.watchlist.size)

            trakt.clear()
            device.sync()
            device.connections.decide(device.profile, TrackingService.Trakt, removeHere = true)
            assertEquals(emptyList(), device.watched())
            assertEquals(emptyList(), device.listed())
            assertEquals(emptyList(), trakt.watched())
        }

    @Test
    fun `an episode Trakt does not know is named and holds up nothing`() =
        test {
            val trakt = trakt()
            val device = device(trakt)
            val series = device.series(1)
            device.watch(series, EpisodeKey.of(1, 1), at = now - DAY)
            device.watch(series, EpisodeKey.of(9, 9), at = now - DAY)
            device.watch(device.title("own:1", TitleKind.Movie), at = now - DAY)
            device.signIn()

            assertEquals(listOf(seriesId(1) + "/s1e1"), trakt.watched())
            val rejected = device.connection().rejected
            assertEquals(setOf("own:1" to null, seriesId(1) to 9), rejected.map { it.title to it.season }.toSet())
            assertEquals(0, device.connection().waiting)
            trakt.forgetCalls()
            device.sync()
            assertEquals(0, trakt.calls.count { it.method == "POST" })
        }

    @Test
    fun `a full watchlist is named`() =
        test {
            val trakt = trakt().apply { watchlistLimit = 0 }
            val device = device(trakt)
            device.lists.add(device.movie(1))
            device.signIn()
            assertEquals(listOf(Rejection.Full), device.connection().rejected.map { it.reason })
            assertEquals(listOf(movieId(1)), device.listed())
        }

    @Test
    fun `a title Trakt tidies up after watching stays in My List`() =
        test {
            val trakt = trakt()
            trakt.list(trakt.movie(1))
            trakt.list(trakt.movie(2))
            trakt.list(trakt.movie(3))
            val device = device(trakt)
            device.signIn()
            trakt.watch(trakt.movie(1), at = now)
            assertEquals(listOf(movieId(2), movieId(3)), trakt.listed())
            trakt.unlist(trakt.movie(2))
            device.sync()
            assertEquals(listOf(movieId(1), movieId(3)), device.listed())
        }

    @Test
    fun `a title listed and watched before a run stays in My List and on the watchlist`() =
        test {
            val trakt = trakt()
            val device = device(trakt)
            device.signIn()
            val series = device.series(1)
            device.lists.add(device.movie(2))
            device.watch(series, EpisodeKey.of(1, 1))
            device.lists.add(series)
            device.watch(device.movie(2))
            device.sync()
            device.sync()
            assertEquals(listOf(movieId(2), seriesId(1)), device.listed())
            assertEquals(listOf(movieId(2), seriesId(1)), trakt.listed())
            assertEquals(emptyList(), device.outbox())
        }

    @Test
    fun `a free account keeps one viewing, a repeat stays here`() =
        test {
            val trakt = trakt()
            val device = device(trakt)
            device.signIn()
            val series = device.series(1)
            device.watch(series, EpisodeKey.of(1, 1))
            device.sync()
            val first = trakt.history
            wait(1.days)
            device.watch(series, EpisodeKey.of(1, 1))
            trakt.forgetCalls()
            device.sync()
            // Sent, it would overwrite the first one.
            assertEquals(0, trakt.calls.count { it.method == "POST" })
            assertEquals(first, trakt.history)
            assertEquals(2, device.watched().size)
            assertEquals(emptyList(), device.outbox())
        }

    @Test
    fun `an account that becomes VIP keeps repeats from then on`() =
        test {
            val trakt = trakt()
            val device = device(trakt)
            device.signIn()
            device.watch(device.movie(1))
            device.sync()
            trakt.isVip = true
            // Seen with the next change.
            trakt.watch(trakt.movie(2), at = now)
            device.sync()
            wait(1.days)
            device.watch(device.movie(1))
            device.sync()
            assertEquals(2, trakt.watched().count { it == movieId(1) + "/" })
            trakt.isVip = false
            trakt.watch(trakt.movie(3), at = now)
            device.sync()
            wait(1.days)
            device.watch(device.movie(1))
            device.sync()
            assertEquals(2, trakt.watched().count { it == movieId(1) + "/" })
            assertEquals(3, device.watched().count { it == movieId(1) + "/" })
            assertEquals(emptyList(), device.outbox())
        }

    @Test
    fun `an older episode deleted on one device leaves the other too`() =
        test {
            val trakt = trakt()
            val devices = List(2) { device(trakt).also { trakt.code = FakeTrakt.CodeState.Accepted } }
            val (tv, phone) = devices
            val series = tv.series(1)
            (1..3).forEach { tv.watch(series, EpisodeKey.of(1, it), at = now - it * DAY) }
            tv.signIn()
            trakt.code = FakeTrakt.CodeState.Accepted
            phone.signIn()
            tv.journal.markUnwatched(series, MarkScope.Episode(EpisodeKey.of(1, 2)))
            tv.sync()
            phone.sync()
            assertEquals(episodes("s1e1", "s1e3"), trakt.watched())
            assertEquals(episodes("s1e1", "s1e3"), phone.watched())
        }

    @Test
    fun `more watched shows and films than fit on a page all count`() =
        test {
            val trakt = trakt()
            (1..120).forEach { trakt.watch(trakt.movie(it), at = now - it * DAY) }
            val device = device(trakt)
            device.signIn()
            trakt.unwatch(trakt.history.first { it.title == trakt.movie(110) })
            device.sync()
            assertEquals(119, device.watched().size)
        }

    @Test
    fun `specials, a missing season and a mark without a time`() =
        test {
            val trakt = trakt()
            val device = device(trakt)
            val series = device.series(1)
            device.watch(series, EpisodeKey.of(0, 1), at = now - DAY)
            device.watch(series, EpisodeKey.of(7, 1), at = now - DAY)
            trakt.watch(trakt.series(1), 1, 3, at = null)
            device.signIn()
            device.sync()
            assertEquals(episodes("s0e1", "s1e3"), trakt.watched())
            assertEquals(listOf("play present rejected"), device.outbox())
            assertEquals(listOf("unknown 0"), device.rows("SELECT time_kind||' '||played_at FROM play WHERE episode_key='s1e3'"))
        }

    @Test
    fun `what the website already deleted is no problem`() =
        test {
            val trakt = trakt()
            val device = device(trakt)
            listOf(1, 2, 3).forEach { device.watch(device.movie(it), at = now - DAY) }
            device.signIn()
            device.journal.markUnwatched(device.movie(1), MarkScope.WholeTitle)
            trakt.unwatch(trakt.history.first { it.title == trakt.movie(1) })
            device.sync()
            assertEquals(listOf(movieId(2) + "/", movieId(3) + "/"), device.watched())
            assertEquals(emptyList(), device.outbox())
        }

    private fun episodes(vararg keys: String) = keys.map { seriesId(1) + "/" + it }

    @Test
    fun `an anime block keeps the episodes of its show`() =
        test {
            val trakt = trakt()
            trakt.watch(trakt.series(1), 2, 1, at = now - DAY)
            trakt.watch(trakt.series(1), 1, 1, at = now - DAY)
            val device = device(trakt)
            val block = device.title("kitsu:7", TitleKind.Series)
            device.store.write {
                (1..3).forEach {
                    device.drivers.user.execute(
                        null,
                        "INSERT INTO episode_ref(title_id,episode_key,source,series,season,number) " +
                            "VALUES(${block.value},'s1e$it','imdb','${seriesId(1)}',2,$it)",
                        0,
                    )
                }
            }
            device.watch(block, EpisodeKey.of(1, 2), at = now - DAY)
            device.signIn()
            assertEquals(listOf("kitsu:7/s1e1", "kitsu:7/s1e2", seriesId(1) + "/s1e1"), device.watched())
            assertEquals(listOf("s1e1", "s2e1", "s2e2").map { seriesId(1) + "/" + it }, trakt.watched())
        }

    @Test
    fun `an expired access is renewed once, a withdrawn one asks to sign in`() =
        test {
            val trakt = trakt()
            val device = device(trakt)
            device.signIn()
            trakt.expireAccess()
            trakt.forgetCalls()
            device.watch(device.movie(1))
            device.sync()
            assertEquals(1, trakt.history.size)
            assertEquals(1, trakt.calls.count { it.path == "/oauth/token" })
            // The new pair survives a restart.
            device.restart()
            trakt.expireAccess()
            device.sync()
            assertEquals(Connection.State.Idle, device.connection().state)

            trakt.withdrawAccess()
            device.watch(device.movie(2))
            device.sync()
            assertEquals(Connection.State.SignedOut, device.connection().state)
            assertEquals(1, trakt.history.size)

            trakt.code = FakeTrakt.CodeState.Accepted
            device.signIn()
            assertEquals(2, trakt.history.size)
            assertEquals(Connection.State.Idle, device.connection().state)
        }

    @Test
    fun `another account begins anew and gets everything`() =
        test {
            val trakt = trakt()
            trakt.watch(trakt.movie(1), at = now - DAY)
            val device = device(trakt)
            device.signIn()
            trakt.clear()
            trakt.userId = "other"
            trakt.watch(trakt.movie(2), at = now - DAY)
            trakt.code = FakeTrakt.CodeState.Accepted
            device.signIn()
            val both = listOf(movieId(1) + "/", movieId(2) + "/")
            assertEquals(both, device.watched())
            assertEquals(both, trakt.watched())
        }

    @Test
    fun `disconnecting keeps the library and forgets the sign-in`() =
        test {
            val trakt = trakt()
            trakt.watch(trakt.movie(1), at = now - DAY)
            val device = device(trakt)
            device.signIn()
            device.connections.disconnect(device.profile, TrackingService.Trakt)
            wait(5.seconds)
            assertEquals(listOf(movieId(1) + "/"), device.watched())
            assertEquals(emptyList(), device.rows("SELECT service FROM sync_state"))
            assertEquals(0, device.signIns())
            assertTrue(trakt.calls.any { it.path == "/oauth/revoke" })
        }

    @Test
    fun `signing in follows what the user does`() =
        test {
            val trakt = trakt().apply { code = FakeTrakt.CodeState.Open }
            val device = device(trakt)
            val steps = mutableListOf<SignInStep>()
            val job = launch { device.connections.signIn(device.profile, TrackingService.Trakt).collect { steps += it } }
            wait(12.seconds)
            val code = assertIs<SignInStep.EnterCode>(steps.last())
            assertEquals("5055CC52", code.code)
            assertEquals("https://auth.trakt.tv/activate/5055CC52", code.quickAddress)
            trakt.code = FakeTrakt.CodeState.Declined
            job.join()
            assertEquals(SignInStep.Declined, steps.last())

            trakt.code = FakeTrakt.CodeState.Open
            assertEquals(SignInStep.Expired, device.connections.signIn(device.profile, TrackingService.Trakt).toList().last())
            device.online.value = false
            assertEquals(
                SignInStep.Failed(ServiceFailure.Reason.Offline),
                device.connections.signIn(device.profile, TrackingService.Trakt).toList().last(),
            )
        }

    @Test
    fun `runs come at start, after own changes and after playback, not in between`() =
        test {
            val trakt = trakt()
            val device = device(trakt)
            device.signIn()
            trakt.forgetCalls()
            val job = launch { device.connections.keepInStep(device.profile) }
            wait(30.minutes)
            assertEquals(0, trakt.calls.size, "nothing runs by a timer")

            device.connections.setPlaying(true)
            device.watch(device.movie(1))
            wait(1.minutes)
            assertEquals(0, trakt.calls.size, "the network belongs to the video")
            device.connections.setPlaying(false)
            wait(1.minutes)
            assertEquals(1, trakt.history.size)

            device.watch(device.movie(2))
            wait(1.minutes)
            assertEquals(2, trakt.history.size)

            device.online.value = false
            device.watch(device.movie(3))
            wait(1.minutes)
            device.online.value = true
            wait(5.minutes)
            assertEquals(3, trakt.history.size)
            job.cancel()
            runCurrent()
        }

    @Test
    fun `a busy service is left alone for as long as it asks`() =
        test {
            val trakt = trakt()
            val device = device(trakt)
            device.signIn()
            var answers = 0
            trakt.before =
                { if (it.path == "/sync/history" && answers++ == 0) ServiceReply(429, headers = mapOf("Retry-After" to "3")) else null }
            device.watch(device.movie(1))
            device.sync()
            assertEquals(1, trakt.history.size)

            trakt.before = { ServiceReply(429, headers = mapOf("Retry-After" to "600")) }
            device.watch(device.movie(2))
            device.sync()
            assertEquals(Connection.State.Failed(ServiceFailure.Reason.Busy), device.connection().state)
            trakt.forgetCalls()
            val job = launch { device.connections.keepInStep(device.profile) }
            wait(1.minutes)
            assertEquals(0, trakt.calls.size)
            trakt.before = { null }
            wait(10.minutes)
            device.sync()
            assertEquals(2, trakt.history.size)
            job.cancel()
        }

    @Test
    fun `a problem is told once and being offline never`() =
        test {
            val trakt = trakt()
            val device = device(trakt)
            device.signIn()
            val told = mutableListOf<SyncProblem>()
            val job = launch { device.connections.problems.collect { told += it } }
            runCurrent()
            device.online.value = false
            device.sync()
            assertEquals(emptyList(), told)
            device.online.value = true
            trakt.before = { ServiceReply(503) }
            repeat(3) { device.sync() }
            assertEquals(listOf(SyncProblem(TrackingService.Trakt, ServiceFailure.Reason.Unreachable)), told)
            job.cancel()
        }

    @Test
    fun `what plays is shown there, and the journal alone says what was watched`() =
        test {
            val trakt = trakt()
            val device = device(trakt)
            device.signIn()
            val reporter = device.reporter()
            val item = PlayedItem(device.series(1), EpisodeKey.of(1, 2), stream = null)
            reporter.started(PlaybackProgress(item, 0, 1_000))
            wait(5.seconds)
            reporter.paused(PlaybackProgress(item, 500, 1_000))
            // Overtaken before anybody could send it.
            reporter.started(PlaybackProgress(item, 510, 1_000))
            reporter.started(PlaybackProgress(item, 600, 1_000))
            wait(5.seconds)
            reporter.paused(PlaybackProgress(item, 850, 1_000))
            reporter.stopped(PlaybackProgress(item, 950, 1_000))
            wait(5.seconds)
            assertEquals(listOf("start Series 1 1x2 0", "pause Series 1 1x2 50", "start Series 1 1x2 60"), trakt.scrobbles)
            assertEquals(0, trakt.history.size)

            // Unknown there, and no reason to disturb anybody.
            reporter.started(
                PlaybackProgress(PlayedItem(device.title("own:1", TitleKind.Movie), EpisodeKey.Title, stream = null), 0, 1_000),
            )
            wait(5.seconds)
            assertEquals(Connection.State.Idle, device.connection().state)
        }

    @Test
    fun `the sign-in of a deleted profile goes with it`() =
        test {
            val trakt = trakt()
            val device = device(trakt)
            device.signIn()
            device.connections.cleanUp()
            assertEquals(1, device.signIns())
            device.store.write { device.drivers.user.execute(null, "DELETE FROM profile", 0) }
            device.connections.cleanUp()
            assertEquals(0, device.signIns())
        }

    @Test
    fun `without an app ID there is no service`() =
        test {
            val device = device(trakt(), clientId = null)
            assertEquals(emptyList(), device.connections.services)
            device.connections.keepInStep(device.profile)
        }

    @Test
    fun `two devices agree whatever happens on the way`() =
        test {
            repeat(SEQUENCES) { seed ->
                val random = Random(seed)
                val trakt = trakt()
                trakt.isVip = seed % 4 < 2
                trakt.tellsOfDeletions = seed % 2 == 0
                val devices = List(2) { device(trakt) }
                devices.forEach {
                    trakt.code = FakeTrakt.CodeState.Accepted
                    it.signIn()
                }
                // Both share one account, but signing in a second time must not end the first.
                repeat(12) {
                    val device = devices.random(random)
                    val other = trakt.history.randomOrNull(random)
                    // Deleted there before a device saw its own entry: it keeps the viewing, see RepeatTest.
                    val isInDoubt = devices.any { one -> one.outbox().any { "unclear" in it } }
                    when (random.nextInt(8)) {
                        0, 1 -> device.watch(device.movie(random.nextInt(1, 4)))
                        2 -> device.watch(device.series(1), EpisodeKey.of(1, random.nextInt(1, 4)))
                        3 -> device.journal.markUnwatched(device.movie(random.nextInt(1, 4)), MarkScope.WholeTitle)
                        4 -> if (other != null && trakt.history.size > 2 && !isInDoubt) trakt.unwatch(other)
                        5 -> trakt.watch(trakt.movie(random.nextInt(1, 4)), at = now)
                        6 -> trakt.losesAnswer = { it.path.startsWith("/sync/") && random.nextInt(4) == 0 }
                        else -> device.sync()
                    }
                    wait((random.nextInt(1, 30) * 60).minutes)
                }
                trakt.losesAnswer = { false }
                // Quiet deletions are only found by the weekly look.
                val pause = if (trakt.tellsOfDeletions) 5.minutes else 8.days
                repeat(5) {
                    wait(pause)
                    devices.forEach { device ->
                        device.sync()
                        if (device.connection().state is Connection.State.NeedsDecision) {
                            device.connections.decide(device.profile, TrackingService.Trakt, removeHere = true)
                        }
                    }
                }
                devices.forEach {
                    assertEquals(trakt.watched(), it.watched().let { all -> if (trakt.isVip) all else all.distinct() }, "sequence $seed")
                    assertEquals(emptyList(), it.outbox(), "sequence $seed")
                }
                // Every step was at least an hour later, so two entries of the same moment are one viewing twice.
                assertEquals(trakt.history.size, trakt.history.distinctBy { it.title to it.number to it.at }.size, "sequence $seed")
            }
        }

    private companion object {
        const val SEQUENCES = 60
    }
}
