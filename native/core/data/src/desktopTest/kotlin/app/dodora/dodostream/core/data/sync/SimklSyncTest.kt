package app.dodora.dodostream.core.data.sync

import app.dodora.dodostream.core.data.playback.PlaybackProgress
import app.dodora.dodostream.core.data.playback.PlayedItem
import app.dodora.dodostream.core.data.testing.FakeSimkl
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
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class SimklSyncTest : SyncTest() {
    private fun TestScope.simkl() = FakeSimkl({ now }, { currentTime }).also { it.code = FakeSimkl.CodeState.Accepted }

    private fun TestScope.trakt() = FakeTrakt({ now }, { currentTime }).also { it.code = FakeTrakt.CodeState.Accepted }

    /** As the library names it, an anime by its show. */
    private fun FakeSimkl.watched() =
        library
            .flatMap { (title, entry) ->
                val id = title.ids["imdb"] ?: title.name
                entry.watched.keys.map { (season, number) ->
                    if (title.isFilm) "$id/" else "$id/s${title.showSeason?.takeIf { season > 0 } ?: season}e$number"
                }
            }.sorted()

    private fun FakeSimkl.listed() = library.filterValues { it.status == "plantowatch" }.keys.map { it.ids["imdb"] ?: it.name }.sorted()

    private fun FakeTrakt.watched() =
        history
            .map { it.title.imdb + "/" + (it.season?.let { s -> "s${s}e${it.number}" } ?: "") }
            .distinct()
            .sorted()

    private fun episodes(
        id: String,
        vararg keys: String,
    ) = keys.map { "$id/$it" }

    @Test
    fun `the first connection unites both sides`() =
        test {
            val simkl = simkl()
            simkl.watch(simkl.movie(1), at = now - DAY)
            simkl.watch(simkl.series(1), 1, 1, at = now - 2 * DAY)
            simkl.watch(simkl.movie(3), at = now - 3 * DAY)
            simkl.list(simkl.movie(5))
            simkl.list(simkl.series(2), "hold")
            val device = device(simkl)
            device.watch(device.movie(2), at = now - DAY)
            device.watch(device.movie(3), at = now - 3 * DAY + HOUR)
            device.lists.add(device.movie(6))

            device.signIn()

            val all = listOf(movieId(1) + "/", movieId(2) + "/", movieId(3) + "/", seriesId(1) + "/s1e1")
            assertEquals(all, device.watched())
            assertEquals(all, simkl.watched())
            assertEquals(listOf(movieId(5), movieId(6)), device.listed())
            assertEquals(listOf(movieId(5), movieId(6)), simkl.listed())
            assertEquals("hold", simkl.library.getValue(simkl.series(2)).status)
            assertEquals(emptyList(), device.outbox())
            assertEquals(Connection.State.Idle, device.connection().state)
            assertEquals("robot", device.connection().accountName)
            assertEquals(0, simkl.refusals)
        }

    @Test
    fun `without changes a run costs one request, and a rating no library`() =
        test {
            val simkl = simkl()
            repeat(30) { simkl.watch(simkl.movie(it + 1), at = now - it * DAY) }
            val device = device(simkl)
            device.signIn()
            simkl.forgetCalls()
            device.sync()
            assertEquals(listOf("GET /sync/activities"), simkl.calls.map { it.toString() })

            simkl.rate(simkl.movie(1))
            device.sync()
            assertEquals(2, simkl.calls.size)
            assertEquals(30, device.watched().size)
        }

    @Test
    fun `later runs ask only for what changed`() =
        test {
            val simkl = simkl()
            repeat(30) { simkl.watch(simkl.movie(it + 1), at = now - it * DAY) }
            val device = device(simkl)
            device.signIn()
            val last = simkl.lastActivity
            wait(31.days)
            simkl.watch(simkl.series(1), 1, 2, at = now - 900 * DAY)
            simkl.forgetCalls()
            device.sync()
            assertEquals(31, device.watched().size)
            // The time exactly as Simkl told it, also after a month.
            val since = simkl.calls.single { "all-items" in it.path }.query("date_from")
            assertEquals(last, since)
        }

    @Test
    fun `a show completed in one go has all its episodes, without crowding the history`() =
        test {
            val simkl = simkl()
            simkl.complete(simkl.series(1), at = now - DAY)
            simkl.watch(simkl.movie(1), at = null)
            val device = device(simkl)
            device.signIn()
            assertEquals(
                listOf(movieId(1) + "/") + episodes(seriesId(1), "s1e1", "s1e2", "s1e3", "s2e1", "s2e2", "s2e3"),
                device.watched(),
            )
            assertEquals(listOf("bulk"), device.rows("SELECT DISTINCT time_kind FROM play WHERE season IS NOT NULL"))
            assertEquals(listOf("unknown 0"), device.rows("SELECT time_kind||' '||played_at FROM play WHERE season IS NULL"))
        }

    @Test
    fun `a library that is too large for one answer arrives in pieces`() =
        test {
            val simkl = simkl().apply { mostItems = 40 }
            repeat(40) { simkl.watch(simkl.movie(it + 1), at = now - it * DAY) }
            repeat(40) { simkl.list(simkl.movie(it + 41)) }
            val device = device(simkl)
            device.signIn()
            assertEquals(40, device.watched().size)
            assertEquals(40, device.listed().size)
        }

    @Test
    fun `what is watched here is there once, a repeat stays here`() =
        test {
            val simkl = simkl()
            val device = device(simkl)
            device.signIn()
            val series = device.series(1)
            device.watch(series, EpisodeKey.of(1, 1))
            device.sync()
            wait(1.days)
            device.watch(series, EpisodeKey.of(1, 1))
            simkl.forgetCalls()
            device.sync()
            assertEquals(episodes(seriesId(1), "s1e1"), simkl.watched())
            assertEquals(2, device.watched().size)
            assertEquals(emptyList(), device.outbox())
            assertEquals(0, simkl.calls.count { it.method == "POST" })
        }

    @Test
    fun `a removal goes both ways and leaves the rest`() =
        test {
            val simkl = simkl()
            val device = device(simkl)
            val series = device.series(1)
            (1..3).forEach { device.watch(series, EpisodeKey.of(1, it), at = now - it * DAY) }
            device.watch(device.movie(1), at = now - DAY)
            device.watch(device.movie(2), at = now - DAY)
            device.signIn()

            device.journal.markUnwatched(series, MarkScope.Episode(EpisodeKey.of(1, 2)))
            device.journal.markUnwatched(device.movie(1), MarkScope.WholeTitle)
            device.sync()
            assertEquals(listOf(movieId(2) + "/") + episodes(seriesId(1), "s1e1", "s1e3"), simkl.watched())

            simkl.unwatch(simkl.series(1), 1, 1)
            device.sync()
            assertEquals(listOf(movieId(2) + "/") + episodes(seriesId(1), "s1e3"), device.watched())

            // Simkl does not say which title is gone.
            simkl.remove(simkl.movie(2))
            device.sync()
            assertEquals(episodes(seriesId(1), "s1e3"), device.watched())
            assertEquals(emptyList(), device.outbox())
        }

    @Test
    fun `My List never overwrites another status and never takes viewings with it`() =
        test {
            val simkl = simkl()
            simkl.watch(simkl.series(1), 1, 1, at = now - DAY)
            simkl.list(simkl.movie(1))
            simkl.list(simkl.movie(2))
            val device = device(simkl)
            device.signIn()

            device.lists.add(device.series(1))
            device.sync()
            assertEquals("watching", simkl.library.getValue(simkl.series(1)).status)
            assertEquals(emptyList(), device.outbox())
            assertEquals(emptyList(), device.connection().rejected)

            // Watched and taken off the list before anybody heard of it.
            device.watch(device.movie(1))
            device.lists.remove(device.movie(1))
            device.lists.remove(device.movie(2))
            device.sync()
            assertEquals("completed", simkl.library.getValue(simkl.movie(1)).status)
            assertEquals(null, simkl.library[simkl.movie(2)])
            assertEquals(listOf(seriesId(1)), device.listed())
            assertEquals(emptyList(), device.outbox())

            // The other way round: no longer watched, but planned.
            device.journal.markUnwatched(device.movie(1), MarkScope.WholeTitle)
            device.lists.add(device.movie(1))
            device.sync()
            assertEquals(listOf(movieId(1)), simkl.listed())
            assertEquals(emptyList(), device.outbox())
        }

    @Test
    fun `a planned title that is watched elsewhere stays in My List`() =
        test {
            val simkl = simkl()
            (1..3).forEach { simkl.list(simkl.movie(it)) }
            val device = device(simkl)
            device.signIn()
            simkl.watch(simkl.movie(1))
            simkl.remove(simkl.movie(2))
            device.sync()
            assertEquals(listOf(movieId(1), movieId(3)), device.listed())
        }

    @Test
    fun `an anime of a library that knows neither block nor show becomes a part of its show`() =
        test {
            val simkl = simkl()
            simkl.watch(simkl.anime(1), 1, 2, at = now - 2 * DAY)
            simkl.watch(simkl.anime(1), 0, 1, at = now - 2 * DAY)
            simkl.watch(simkl.anime(2), 1, 3, at = now - DAY)
            simkl.watch(simkl.anime(3), at = now - DAY)
            simkl.watch(simkl.anime(4), 1, 1, at = now - DAY)
            val device = device(simkl)
            device.signIn()
            // The film and the extra are titles of their own, whatever show their entry names.
            assertEquals(listOf("kitsu:603/", "kitsu:604/s1e1") + episodes(seriesId(4), "s1e2", "s2e3"), device.watched())
            assertEquals(5, simkl.watched().size)

            device.watch(device.series(4), EpisodeKey.of(2, 1))
            device.sync()
            assertEquals(setOf(1 to 1, 1 to 3), simkl.library.getValue(simkl.anime(2)).watched.keys)
            device.journal.markUnwatched(device.series(4), MarkScope.Episode(EpisodeKey.of(2, 3)))
            device.sync()
            assertEquals(setOf(1 to 1), simkl.library.getValue(simkl.anime(2)).watched.keys)
            assertEquals(emptyList(), device.outbox())
        }

    @Test
    fun `an anime block of the library keeps its own numbers`() =
        test {
            val simkl = simkl()
            simkl.watch(simkl.anime(2), 1, 1, at = now - DAY)
            val device = device(simkl)
            val block = device.title("kitsu:602", TitleKind.Series)
            device.watch(block, EpisodeKey.of(1, 2), at = now - DAY)
            device.watch(device.title("mal:403", TitleKind.Movie), at = now - DAY)
            device.signIn()
            assertEquals(listOf("kitsu:602/s1e1", "kitsu:602/s1e2", "mal:403/"), device.watched())
            assertEquals(setOf(1 to 1, 1 to 2), simkl.library.getValue(simkl.anime(2)).watched.keys)
            assertEquals("completed", simkl.library.getValue(simkl.anime(3)).status)
        }

    @Test
    fun `two planned blocks are one entry in My List and leave together`() =
        test {
            val simkl = simkl()
            simkl.list(simkl.anime(1))
            simkl.list(simkl.anime(2))
            val device = device(simkl)
            device.signIn()
            assertEquals(listOf(seriesId(4)), device.listed())
            simkl.remove(simkl.anime(1))
            device.sync()
            assertEquals(listOf(seriesId(4)), device.listed())
            simkl.list(simkl.anime(1))
            device.sync()
            device.lists.remove(device.series(4))
            device.sync()
            assertEquals(emptyList(), simkl.listed())
            assertEquals(emptyList(), device.outbox())
        }

    @Test
    fun `a title Simkl does not know is named and holds up nothing`() =
        test {
            val simkl = simkl()
            val device = device(simkl)
            val series = device.series(1)
            device.watch(series, EpisodeKey.of(1, 1), at = now - DAY)
            device.watch(series, EpisodeKey.of(9, 9), at = now - DAY)
            device.watch(device.title("own:1", TitleKind.Movie), at = now - DAY)
            device.watch(device.title("tt123", TitleKind.Movie), at = now - DAY)
            device.signIn()
            assertEquals(episodes(seriesId(1), "s1e1"), simkl.watched())
            assertEquals(
                setOf("own:1" to null, "tt123" to null, seriesId(1) to 9),
                device
                    .connection()
                    .rejected
                    .map { it.title to it.season }
                    .toSet(),
            )
            simkl.forgetCalls()
            device.sync()
            assertEquals(0, simkl.calls.count { it.method == "POST" })
        }

    @Test
    fun `an emptied account asks first`() =
        test {
            val simkl = simkl()
            repeat(5) { simkl.watch(simkl.movie(it + 1), at = now - DAY) }
            simkl.list(simkl.movie(9))
            val device = device(simkl)
            device.signIn()
            simkl.clear()
            device.sync()
            assertEquals(Connection.State.NeedsDecision(6), device.connection().state)
            assertEquals(5, device.watched().size)
            device.connections.decide(device.profile, TrackingService.Simkl, removeHere = false)
            assertEquals(5, simkl.watched().size)
            assertEquals(1, simkl.listed().size)

            simkl.clear()
            device.sync()
            device.connections.decide(device.profile, TrackingService.Simkl, removeHere = true)
            assertEquals(emptyList(), device.watched())
            assertEquals(emptyList(), device.listed())
        }

    @Test
    fun `a locked account is asked again a little later`() =
        test {
            val simkl = simkl()
            val device = device(simkl)
            device.signIn()
            var answers = 0
            simkl.before = { if (it.path == "/sync/history" && answers++ == 0) ServiceReply(400, """{"error":"RATE_LIMIT"}""") else null }
            device.watch(device.movie(1))
            device.sync()
            assertEquals(listOf(movieId(1) + "/"), simkl.watched())
            assertEquals(Connection.State.Idle, device.connection().state)
        }

    @Test
    fun `a used up day stops everything and loses nothing`() =
        test {
            val simkl = simkl()
            val device = device(simkl)
            device.signIn()
            simkl.allowance = 0
            device.watch(device.movie(1))
            device.sync()
            assertEquals(Connection.State.Failed(ServiceFailure.Reason.DailyLimit), device.connection().state)
            simkl.forgetCalls()
            val reporter = device.reporter()
            reporter.started(PlaybackProgress(PlayedItem(device.movie(2), EpisodeKey.Title, stream = null), 100, 1_000))
            wait(5.seconds)
            assertEquals(0, simkl.calls.size)
            device.sync()
            assertTrue(simkl.calls.size <= 1)
            simkl.allowance = 500
            wait(1.days)
            device.sync()
            assertEquals(listOf(movieId(1) + "/"), simkl.watched())
        }

    @Test
    fun `an evening in front of the TV stays far below the free allowance`() =
        test {
            val simkl = simkl()
            val device = device(simkl)
            device.signIn()
            wait(1.days)
            simkl.forgetCalls()
            val job = launch { device.connections.keepInStep(device.profile) }
            val reporter = device.reporter()
            repeat(3) { season ->
                repeat(if (season == 0) 1 else 3) { episode ->
                    val key = EpisodeKey.of(season, episode + 1)
                    val item = PlayedItem(device.series(1), key, stream = null)
                    device.connections.setPlaying(true)
                    reporter.started(PlaybackProgress(item, 0, 1_000))
                    repeat(4) {
                        wait(5.minutes)
                        reporter.paused(PlaybackProgress(item, 200L * it + 100, 1_000))
                        wait(1.minutes)
                        reporter.started(PlaybackProgress(item, 200L * it + 100, 1_000))
                    }
                    device.watch(device.series(1), key)
                    device.connections.setPlaying(false)
                    wait(1.minutes)
                }
            }
            job.cancel()
            assertEquals(7, simkl.watched().size)
            assertEquals(0, simkl.refusals)
            assertTrue(simkl.calls.size < 150, "${simkl.calls.size} requests")
        }

    @Test
    fun `an expired access is renewed once, a withdrawn one asks to sign in`() =
        test {
            val simkl = simkl()
            val device = device(simkl)
            device.signIn()
            repeat(2) {
                simkl.expireAccess()
                simkl.forgetCalls()
                device.watch(device.movie(it + 1))
                device.sync()
                assertEquals(1, simkl.calls.count { call -> call.path == "/oauth2/token" })
                device.restart()
            }
            assertEquals(2, simkl.watched().size)

            simkl.withdrawAccess()
            device.watch(device.movie(3))
            device.sync()
            assertEquals(Connection.State.SignedOut, device.connection().state)
            simkl.code = FakeSimkl.CodeState.Accepted
            device.signIn()
            assertEquals(3, simkl.watched().size)
        }

    @Test
    fun `signing in follows what the user does`() =
        test {
            val simkl = simkl().apply { code = FakeSimkl.CodeState.Open }
            val device = device(simkl)
            val steps = mutableListOf<SignInStep>()
            val job = launch { device.connections.signIn(device.profile, TrackingService.Simkl).collect { steps += it } }
            wait(12.seconds)
            val code = assertIs<SignInStep.EnterCode>(steps.last())
            assertEquals("BDWP-HQPK", code.code)
            assertEquals("https://simkl.com/pin?user_code=BDWP-HQPK", code.quickAddress)
            job.join()
            assertEquals(SignInStep.Expired, steps.last())

            // A sign-in that may only read would fail at the first change.
            simkl.scope = "media:read"
            simkl.code = FakeSimkl.CodeState.Accepted
            assertEquals(
                SignInStep.Failed(ServiceFailure.Reason.Refused),
                device.connections.signIn(device.profile, TrackingService.Simkl).toList().last(),
            )
        }

    @Test
    fun `what plays is shown there and never counts as watched`() =
        test {
            val simkl = simkl()
            val device = device(simkl)
            device.signIn()
            val reporter = device.reporter()

            suspend fun play(item: PlayedItem) {
                reporter.started(PlaybackProgress(item, 100, 1_000))
                wait(5.seconds)
                reporter.paused(PlaybackProgress(item, 500, 1_000))
                wait(5.seconds)
            }
            play(PlayedItem(device.movie(1), EpisodeKey.Title, stream = null))
            play(PlayedItem(device.series(4), EpisodeKey.of(2, 1), stream = null))
            play(PlayedItem(device.title("kitsu:602", TitleKind.Series), EpisodeKey.of(1, 3), stream = null))
            assertEquals(
                listOf("Movie 1", "Anime 2 2x1", "Anime 2 1x3").flatMap { listOf("start $it 10", "pause $it 50") },
                simkl.scrobbles,
            )
            assertEquals(emptyList(), simkl.watched())
        }

    @Test
    fun `the end of the app at any statement does no harm`() =
        test {
            var step = 0
            var isDone = false
            while (!isDone) {
                val simkl = simkl()
                simkl.watch(simkl.movie(1), at = now - DAY)
                simkl.watch(simkl.series(1), 1, 1, at = now - DAY)
                simkl.list(simkl.movie(3))
                val device = device(simkl)
                device.watch(device.movie(2), at = now - DAY)
                device.connections.signIn(device.profile, TrackingService.Simkl).toList()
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
                assertEquals(all, simkl.watched(), "stopped at statement $step")
                assertEquals(listOf(movieId(3)), device.listed())
                step += 7
            }
            assertTrue(step > 50)
        }

    @Test
    fun `an answer that lags behind causes no return`() =
        test {
            val simkl = simkl()
            val device = device(simkl)
            val movie = device.movie(1)
            device.signIn()
            simkl.isFrozen = true
            device.watch(movie)
            repeat(6) {
                device.sync()
                wait(2.minutes)
            }
            simkl.isFrozen = false
            device.sync()
            assertEquals(listOf(movieId(1) + "/"), device.watched())
            simkl.isFrozen = true
            device.journal.markUnwatched(movie, MarkScope.WholeTitle)
            repeat(2) { device.sync() }
            simkl.isFrozen = false
            wait(2.minutes)
            device.sync()
            assertEquals(emptyList(), device.watched())
            assertEquals(emptyList(), simkl.watched())
            assertEquals(emptyList(), device.outbox())
        }

    @Test
    fun `both services hear of each other through the journal`() =
        test {
            val simkl = simkl()
            val trakt = trakt()
            simkl.watch(simkl.movie(1), at = now - DAY)
            simkl.watch(simkl.anime(2), 1, 1, at = now - DAY)
            simkl.list(simkl.movie(4))
            trakt.watch(trakt.movie(2), at = now - DAY)
            // The same evening at both.
            simkl.watch(simkl.movie(3), at = now - 2 * DAY)
            trakt.watch(trakt.movie(3), at = now - 2 * DAY + HOUR / 2)
            val device = device(trakt, simkl)
            device.signIn(TrackingService.Trakt)
            device.signIn(TrackingService.Simkl)
            device.sync(TrackingService.Trakt)
            val all = (1..3).map { movieId(it) + "/" } + (seriesId(4) + "/s2e1")
            assertEquals(all, device.watched())
            assertEquals(all, simkl.watched())
            assertEquals(all, trakt.watched())
            assertEquals(4, trakt.history.size)
            assertEquals(listOf(movieId(4)), trakt.watchlist.keys.map { it.imdb })

            simkl.remove(simkl.movie(1))
            device.sync(TrackingService.Simkl)
            device.sync(TrackingService.Trakt)
            assertEquals(all.drop(1), trakt.watched())
            trakt.unwatch(trakt.history.first { it.title == trakt.movie(2) })
            device.sync(TrackingService.Trakt)
            device.sync(TrackingService.Simkl)
            assertEquals(all.drop(2), simkl.watched())
            assertEquals(all.drop(2), device.watched())
            assertEquals(emptyList(), device.outbox())
        }

    @Test
    fun `two devices agree with Simkl whatever happens on the way`() = agree(withTrakt = false)

    @Test
    fun `two devices agree with both services whatever happens on the way`() = agree(withTrakt = true)

    private fun agree(withTrakt: Boolean) =
        test {
            repeat(SEQUENCES) { seed ->
                val random = Random(seed)
                val simkl = simkl()
                val trakt = if (withTrakt) trakt() else null
                val services = listOfNotNull(trakt, simkl)
                val devices = List(2) { device(*services.toTypedArray()) }
                devices.forEach { device ->
                    services.forEach {
                        simkl.code = FakeSimkl.CodeState.Accepted
                        trakt?.code = FakeTrakt.CodeState.Accepted
                        device.signIn(it.service)
                    }
                }
                repeat(12) {
                    val device = devices.random(random)
                    // Deleted there before a device saw its own entry: it keeps the viewing, see RepeatTest.
                    val isInDoubt = devices.any { one -> one.outbox().any { "unclear" in it } }
                    when (random.nextInt(9)) {
                        0, 1 -> {
                            device.watch(device.movie(random.nextInt(1, 4)))
                        }

                        2 -> {
                            device.watch(device.series(4), EpisodeKey.of(random.nextInt(1, 3), random.nextInt(1, 4)))
                        }

                        3 -> {
                            device.journal.markUnwatched(device.movie(random.nextInt(1, 4)), MarkScope.WholeTitle)
                        }

                        4 -> {
                            simkl.library.keys
                                .randomOrNull(
                                    random,
                                )?.takeIf { !isInDoubt }
                                ?.let { if (it.isFilm) simkl.remove(it) else simkl.unwatch(it) }
                        }

                        5 -> {
                            simkl.watch(simkl.movie(random.nextInt(1, 4)))
                        }

                        6 -> {
                            simkl.losesAnswer = { it.path.startsWith("/sync/") && random.nextInt(4) == 0 }
                        }

                        7 -> {
                            trakt?.watch(trakt.movie(random.nextInt(1, 4)), at = now)
                        }

                        else -> {
                            services.forEach { device.sync(it.service) }
                        }
                    }
                    wait((random.nextInt(1, 30) * 60).minutes)
                }
                simkl.losesAnswer = { false }
                repeat(6) {
                    wait(5.minutes)
                    devices.forEach { device ->
                        services.forEach {
                            device.sync(it.service)
                            if (device.connection(it.service).state is Connection.State.NeedsDecision) {
                                device.connections.decide(device.profile, it.service, removeHere = true)
                            }
                        }
                    }
                }
                devices.forEach {
                    assertEquals(simkl.watched(), it.watched().distinct(), "sequence $seed")
                    assertEquals(emptyList(), it.outbox(), "sequence $seed")
                }
                trakt?.let { assertEquals(simkl.watched(), it.watched(), "sequence $seed") }
            }
        }

    private companion object {
        const val SEQUENCES = 60
    }
}
