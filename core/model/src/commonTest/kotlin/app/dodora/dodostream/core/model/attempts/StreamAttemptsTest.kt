package app.dodora.dodostream.core.model.attempts

import app.dodora.dodostream.core.model.attempts.Behaviour.Fails
import app.dodora.dodostream.core.model.attempts.Behaviour.NeedsOtherEngine
import app.dodora.dodostream.core.model.attempts.Behaviour.Plays
import app.dodora.dodostream.core.model.attempts.Behaviour.Silent
import app.dodora.dodostream.core.model.attempts.Behaviour.Slow
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StreamAttemptsTest {
    private val works = listOf(Plays())
    private val refused = listOf(Fails(StreamFailure.Refused))

    // How a start goes on

    @Test
    fun `every failure before the first picture leads to the next stream`() {
        // What the first stream does, when the second one starts, and the mark.
        val cases =
            mapOf(
                Fails(StreamFailure.Refused) to (100L to StreamFailure.Refused),
                Fails(StreamFailure.NotFound) to (100L to StreamFailure.NotFound),
                Fails(StreamFailure.Unreachable, afterMs = 3_000) to (3_000L to StreamFailure.Unreachable),
                Fails(StreamFailure.Unreadable) to (100L to StreamFailure.Unreadable),
                Silent to (12_000L to StreamFailure.Silent),
            )
        for ((behaviour, expected) in cases) {
            val attempts = attempts(StreamStart.First, section(1, "a", "b"))
            val run = AttemptsRun(attempts, mapOf("a" to listOf(behaviour), "b" to works)).run()
            assertEquals(listOf("a", "b"), run.urls, "$behaviour")
            assertEquals(expected.first, run.opened[1].atMs, "$behaviour")
            assertEquals(mapOf(StreamKey(ONE, "a") to expected.second), attempts.failed)
            assertEquals(AttemptPhase.Playing(StreamKey(ONE, "b")), attempts.phase)
        }
    }

    @Test
    fun `a decoder failure tries the other engine once and then the next stream`() {
        val broken = NeedsOtherEngine(Fails(StreamFailure.Decoder))

        fun run(
            first: Behaviour,
            hasOtherEngine: Boolean = true,
        ) = AttemptsRun(
            StreamAttempts(StreamStart.First, listOf(section(1, "a", "b")), 7_000, hasOtherEngine = hasOtherEngine),
            mapOf("a" to listOf(first), "b" to works),
        ).run()

        assertEquals(listOf("a", "a"), run(NeedsOtherEngine(Plays())).urls)
        val both = run(broken)
        assertEquals(listOf("a", "a", "b"), both.urls)
        // The next stream starts with the usual engine again, and an engine does not count as a stream.
        assertEquals(listOf(EngineChoice.Usual, EngineChoice.Other, EngineChoice.Usual), both.opened.map { it.engine })
        assertEquals(listOf(1, 1, 2), both.shownNumbers.map { it.first })
        assertEquals(listOf<Long?>(7_000, 7_000, 7_000), both.opened.map { it.positionMs })
        assertEquals(listOf("a", "b"), run(broken, hasOtherEngine = false).urls)
    }

    @Test
    fun `a slow stream is kept as long as data arrives`() {
        val attempts = attempts(StreamStart.First, section(1, "a", "b"))
        val run = AttemptsRun(attempts, mapOf("a" to listOf(Slow(pictureAfterMs = 300_000)))).run()
        val a = StreamKey(ONE, "a")
        assertEquals(listOf("a"), run.urls)
        assertEquals(listOf(AttemptPhase.Opening(a), AttemptPhase.Opening(a, isSlow = true), AttemptPhase.Playing(a)), run.phases)
    }

    @Test
    fun `the user can skip a slow stream`() {
        val attempts = attempts(StreamStart.First, section(1, "a", "b"))
        val run = AttemptsRun(attempts, mapOf("a" to listOf(Slow(300_000)), "b" to works))
        run.at(15_000, AttemptEvent.TryAnother)
        run.run()
        assertEquals(listOf("a", "b"), run.urls)
        assertEquals(StreamFailure.Skipped, attempts.failed[StreamKey(ONE, "a")])
    }

    @Test
    fun `twelve silent seconds count from the last data`() {
        val run = AttemptsRun(attempts(StreamStart.First, section(1, "a", "b")), mapOf("a" to listOf(Silent), "b" to works))
        run.atOpen(5_000) { AttemptEvent.DataArrived(it) }
        assertEquals(17_000, run.run().opened[1].atMs)
    }

    // Limits

    @Test
    fun `after five streams the list opens on the first untried one`() {
        val names = List(8) { "s$it" }
        val attempts = attempts(StreamStart.First, section(1, *names.toTypedArray()))
        val run = AttemptsRun(attempts, names.associateWith { refused }).run()
        assertEquals(names.take(5), run.urls)
        assertEquals(List<Pair<Int, Int?>>(5) { it + 1 to 5 }, run.shownNumbers)
        assertEquals(names.take(5).toSet(), attempts.failed.keys.map { it.value }.toSet())
        assertEquals(AttemptPhase.ListOpen(StreamKey(ONE, "s5")), attempts.phase)
    }

    @Test
    fun `a short list says how many streams there are and ends`() {
        val attempts = attempts(StreamStart.First, section(1, "a", "b"))
        val run = AttemptsRun(attempts, mapOf("a" to refused, "b" to refused)).run()
        assertEquals(listOf<Pair<Int, Int?>>(1 to 2, 2 to 2), run.shownNumbers)
        assertEquals(AttemptPhase.ListOpen(null), attempts.phase)
    }

    @Test
    fun `without any stream the list opens`() {
        val attempts = attempts(StreamStart.First, StreamSection(ONE, null))
        AttemptsRun(attempts, emptyMap(), mapOf(ONE to AttemptsRun.Answer(null))).run()
        assertEquals(AttemptPhase.ListOpen(null), attempts.phase)
    }

    // The order for each kind of start

    @Test
    fun `continuing uses all four steps`() {
        val remembered = stream("old", group = "g")
        val fresh = remembered.copy(link = StreamLink("new"))
        val list = listOf(stream("a"), fresh, stream("b"), stream("c", group = "g"))
        val attempts = attempts(StreamStart.Continue(remembered), StreamSection(ONE, null), StreamSection(TWO, null))
        val behaviours = listOf("old", "new", "a", "b", "c", "d").associateWith { refused }
        val answers = mapOf(ONE to AttemptsRun.Answer(list), TWO to AttemptsRun.Answer(listOf(stream("d", addon = TWO))))
        val run = AttemptsRun(attempts, behaviours, answers).run()
        assertEquals(listOf("old", "new", "c", "b", "d"), run.urls)
        // The fresh link is still the first stream. The add-on that answered already is not asked again.
        assertEquals(listOf(1, 1, 2, 3, 4), run.shownNumbers.map { it.first })
        assertEquals(listOf(AttemptCommand.RequestAgain(ONE), AttemptCommand.LoadStreams(listOf(TWO))), run.requests)
        assertEquals(AttemptPhase.ListOpen(StreamKey(ONE, "a")), attempts.phase)
    }

    @Test
    fun `a valid remembered link starts without any request`() {
        val run =
            AttemptsRun(
                attempts(StreamStart.Continue(stream("a")), StreamSection(ONE, null)),
                mapOf("a" to works),
            ).run()
        assertEquals(0, run.opened.single().atMs)
        assertTrue(run.requests.isEmpty())
    }

    @Test
    fun `an old link is requested again and an unchanged one that failed is not opened twice`() {
        val answers = mapOf(ONE to AttemptsRun.Answer(listOf(stream("a"), stream("b"))))
        val behaviours = mapOf("a" to refused, "b" to works)
        val sections = StreamSection(ONE, null)
        val old = AttemptsRun(attempts(StreamStart.Continue(stream("a", link = null)), sections), behaviours, answers).run()
        assertEquals(listOf("a", "b"), old.urls)
        assertEquals(AttemptPhase.Refreshing, old.phases.first())
        val unchanged = AttemptsRun(attempts(StreamStart.Continue(stream("a")), sections), behaviours, answers).run()
        assertEquals(listOf("a", "b"), unchanged.urls)
    }

    @Test
    fun `a remembered stream that is gone leaves no mark`() {
        val attempts = attempts(StreamStart.Continue(stream("gone", link = null)), StreamSection(ONE, null))
        val run = AttemptsRun(attempts, mapOf("a" to works), mapOf(ONE to AttemptsRun.Answer(listOf(stream("a"))))).run()
        assertEquals(listOf("a"), run.urls)
        assertTrue(attempts.failed.isEmpty())
        assertEquals(1, attempts.streamNumber)
    }

    @Test
    fun `the add-on of a remembered stream was removed or stays silent`() {
        val start = StreamStart.Continue(stream("old", link = null))
        val removed = AttemptsRun(attempts(start, section(2, "a")), mapOf("a" to works)).run()
        assertEquals(0, removed.opened.single().atMs)
        val silent = AttemptsRun(attempts(start, StreamSection(ONE, null), section(2, "a")), mapOf("a" to works)).run()
        // Twelve seconds for the request, three for the place before the other add-on.
        assertEquals(15_000, silent.opened.single().atMs)
    }

    @Test
    fun `the next episode uses its binge group and then the list`() {
        val list = section(1, "a", "b:g", "c", "d:g")
        val behaviours = listOf("a", "b", "c", "d").associateWith { refused }
        assertEquals(listOf("b", "d", "c"), AttemptsRun(attempts(StreamStart.NextEpisode("g"), list), behaviours).run().urls)
        assertEquals(listOf("a", "b", "c", "d"), AttemptsRun(attempts(StreamStart.NextEpisode(null), list), behaviours).run().urls)
    }

    @Test
    fun `others follow a choice by hand only if it fails`() {
        val list = section(1, "a", "b", "c:g", "d", "e:g")
        val chosen = StreamStart.Chosen(stream("c", group = "g"))
        val behaviours = listOf("a", "b", "c", "d", "e").associateWith { refused }
        assertEquals(listOf("c"), AttemptsRun(attempts(chosen, list), behaviours + ("c" to works)).run().urls)
        val run = AttemptsRun(attempts(chosen, list), behaviours).run()
        assertEquals(listOf("c", "e", "d"), run.urls)
        assertTrue(run.requests.isEmpty())
    }

    @Test
    fun `only a choice by hand tries a stream that failed earlier`() {
        val list = listOf(section(1, "a", "b", "c"))
        val failed = setOf(StreamKey(ONE, "a"), StreamKey(ONE, "b"))
        val behaviours = mapOf("a" to refused, "b" to works, "c" to works)

        fun urls(start: StreamStart) = AttemptsRun(StreamAttempts(start, list, 0, failedEarlier = failed), behaviours).run().urls
        assertEquals(listOf("c"), urls(StreamStart.First))
        assertEquals(listOf("a", "c"), urls(StreamStart.Chosen(stream("a"))))
    }

    @Test
    fun `a link for another app cannot be started`() {
        assertFailsWith<IllegalArgumentException> { attempts(StreamStart.Chosen(stream("web", link = null)), section(1)) }
    }

    @Test
    fun `an earlier add-on gets three seconds and later ones nothing`() {
        fun openedAt(
            firstAnswersAfter: Long,
            first: String,
        ): Long {
            val attempts = attempts(StreamStart.First, StreamSection(ONE, null), StreamSection(TWO, null))
            val answers =
                mapOf(
                    ONE to AttemptsRun.Answer(listOf(stream("a")), firstAnswersAfter),
                    TWO to AttemptsRun.Answer(listOf(stream("b", addon = TWO)), afterMs = 1_000),
                )
            val run = AttemptsRun(attempts, mapOf("a" to works, "b" to works), answers).run()
            assertEquals(listOf(first), run.urls)
            return run.opened.single().atMs
        }
        assertEquals(200, openedAt(200, "a"))
        assertEquals(2_900, openedAt(2_900, "a"))
        assertEquals(3_000, openedAt(8_000, "b"))
    }

    // In the middle

    @Test
    fun `a failure in the middle requests the same stream again at the same position`() {
        for (failure in listOf(StreamFailure.Refused, StreamFailure.NotFound, StreamFailure.Unreachable, StreamFailure.Unreadable)) {
            val attempts = attempts(StreamStart.Chosen(stream("a")), section(1, "a", "b"))
            val run =
                AttemptsRun(
                    attempts,
                    mapOf("a" to listOf(Plays(forMs = 30_000, thenFails = failure)), "new" to refused, "b" to works),
                    freshAnswers = mapOf(ONE to AttemptsRun.Answer(listOf(stream("a", link = "new"), stream("b")))),
                ).run()
            assertEquals(listOf("a", "new", "b"), run.urls)
            assertEquals(listOf<Long?>(0, 30_000, 30_000), run.opened.map { it.positionMs })
            assertEquals(listOf(AttemptCommand.RequestAgain(ONE)), run.requests.toList())
        }
    }

    @Test
    fun `a picture that stands without data is a failure in the middle and a pause is not`() {
        val behaviours = mapOf("a" to listOf(Plays(thenStalls = true), Plays()))
        val fresh = mapOf(ONE to AttemptsRun.Answer(listOf(stream("a"))))

        fun run() = AttemptsRun(attempts(StreamStart.Chosen(stream("a")), section(1, "a")), behaviours, freshAnswers = fresh)
        // The same link again: a lost connection does not make it wrong.
        assertEquals(listOf(0L, 5_500L + 12_000 + 100), run().run().opened.map { it.atMs })
        val paused = run()
        paused.atOpen(6_000) { AttemptEvent.Paused(it) }
        paused.at(3_600_000, AttemptEvent.DataArrived(AttemptId(1)))
        assertEquals(1, paused.run().opened.size)
    }

    @Test
    fun `a decoder failure in the middle changes the engine at the same position`() {
        val attempts = attempts(StreamStart.Chosen(stream("a")), section(1, "a"))
        val run = AttemptsRun(attempts, mapOf("a" to listOf(Plays(thenFails = StreamFailure.Decoder)))).run()
        assertEquals(listOf(EngineChoice.Usual to 0L, EngineChoice.Other to 5_000L), run.opened.map { it.engine to it.positionMs })
        assertTrue(run.requests.isEmpty())
    }

    @Test
    fun `a jump is kept even if the stream fails there`() {
        val attempts = attempts(StreamStart.Chosen(stream("a")), section(1, "a", "b"))
        val run = AttemptsRun(attempts, mapOf("a" to listOf(Plays()), "b" to works), freshAnswers = mapOf(ONE to AttemptsRun.Answer(null)))
        run.atOpen(6_000) { AttemptEvent.Seeked(it, 900_000) }
        run.atOpen(6_100) { AttemptEvent.Failed(it, StreamFailure.Unreadable) }
        assertEquals(900_000, run.run().opened[1].positionMs)
    }

    @Test
    fun `a stream that breaks again and again is requested once`() {
        val attempts = attempts(StreamStart.Chosen(stream("a")), section(1, "a", "b"))
        val breaks = listOf(Plays(forMs = 3_000, thenFails = StreamFailure.Unreachable))
        val run =
            AttemptsRun(
                attempts,
                mapOf("a" to breaks, "b" to breaks),
                freshAnswers = mapOf(ONE to AttemptsRun.Answer(listOf(stream("a"), stream("b")))),
            ).run()
        assertEquals(listOf("a", "a", "b", "b"), run.urls)
        assertIs<AttemptPhase.ListOpen>(attempts.phase)
        assertEquals(12_000, attempts.positionMs)
    }

    @Test
    fun `after a minute of steady playback all attempts are available again`() {
        val attempts = attempts(StreamStart.Chosen(stream("a")), section(1, "a", "b", "c", "d", "e", "f"))
        val hourly = Plays(forMs = 3_600_000, thenFails = StreamFailure.Refused)
        val run =
            AttemptsRun(
                attempts,
                mapOf("a" to listOf(hourly, hourly, hourly, Fails(StreamFailure.Refused))) +
                    listOf("b", "c", "d", "e", "f").associateWith { refused },
                freshAnswers = mapOf(ONE to AttemptsRun.Answer(section(1, "a", "b", "c", "d", "e", "f").streams)),
            ).run()
        // The link expires every hour. Then the stream itself and four others.
        assertEquals(listOf("a", "a", "a", "a", "b", "c", "d", "e"), run.urls)
        assertEquals(3 * 3_600_000L, attempts.positionMs)
        assertEquals(AttemptPhase.ListOpen(StreamKey(ONE, "f")), attempts.phase)
    }

    @Test
    fun `failures before a steady playback do not count afterwards`() {
        val names = List(9) { "s$it" }
        val behaviours = names.associateWith { refused } + ("s3" to listOf(Plays(forMs = 100_000, thenFails = StreamFailure.Refused)))
        val list = section(1, *names.toTypedArray())
        val run = AttemptsRun(attempts(StreamStart.First, list), behaviours, freshAnswers = mapOf(ONE to AttemptsRun.Answer(null))).run()
        // The one that played is the first of five again.
        assertEquals(names.take(8), run.urls)
    }

    @Test
    fun `after a stream played the list goes on behind it`() {
        val run =
            AttemptsRun(
                attempts(StreamStart.NextEpisode("g"), section(1, "a", "b:g", "c", "d:g", "e")),
                mapOf("b" to refused, "d" to listOf(Plays(thenFails = StreamFailure.Refused)), "e" to works),
                freshAnswers = mapOf(ONE to AttemptsRun.Answer(null)),
            ).run()
        assertEquals(listOf("b", "d", "e"), run.urls)
    }

    @Test
    fun `after a stream played its own binge group counts`() {
        val list = section(1, "a", "b:g", "c", "d:g")
        val breaks = listOf(Plays(thenFails = StreamFailure.Refused))
        val run =
            AttemptsRun(
                attempts(StreamStart.First, list),
                mapOf("a" to refused, "b" to breaks, "d" to works),
                freshAnswers = mapOf(ONE to AttemptsRun.Answer(null)),
            ).run()
        assertEquals(listOf("a", "b", "d"), run.urls)
    }

    @Test
    fun `a live stream reconnects first and joins at the live edge`() {
        val attempts = StreamAttempts(StreamStart.Chosen(stream("a")), listOf(section(1, "a", "b")), positionMs = null)
        val run =
            AttemptsRun(
                attempts,
                mapOf(
                    "a" to listOf(Plays(isLive = true, thenFails = StreamFailure.Unreachable)),
                    "new" to refused,
                    "b" to listOf(Plays(isLive = true)),
                ),
                freshAnswers = mapOf(ONE to AttemptsRun.Answer(listOf(stream("a", link = "new"), stream("b")))),
            ).run()
        assertEquals(listOf("a", "a", "new", "b"), run.urls)
        assertTrue(run.opened.all { it.positionMs == null })
        assertNull(attempts.positionMs)
    }

    @Test
    fun `joining a live stream again takes none of its attempts`() {
        val attempts = StreamAttempts(StreamStart.Chosen(stream("a")), listOf(section(1, "a", "b")), positionMs = null)
        val live = Plays(isLive = true)
        val run = AttemptsRun(attempts, mapOf("a" to listOf(live, live, live)))
        run.at(10_000, AttemptEvent.Rejoin)
        run.at(20_000, AttemptEvent.Rejoin)
        run.run()
        assertEquals(listOf("a", "a", "a"), run.urls)
        assertEquals(1, attempts.streamNumber)
        assertTrue(attempts.failed.isEmpty())
    }

    @Test
    fun `a film is never joined again`() {
        val attempts = attempts(StreamStart.Chosen(stream("a")), section(1, "a"))
        val run = AttemptsRun(attempts, mapOf("a" to works))
        run.at(10_000, AttemptEvent.Rejoin)
        run.run()
        assertEquals(listOf("a"), run.urls)
    }

    // Without a network

    @Test
    fun `without a network everything stops and Try again continues with the same stream`() {
        val attempts = attempts(StreamStart.Chosen(stream("a")), section(1, "a", "b"))
        val run = AttemptsRun(attempts, mapOf("a" to listOf(Plays(forMs = 20_000), Plays())))
        run.at(10_000, AttemptEvent.OnlineChanged(false))
        // The buffer lasts until here.
        run.atOpen(20_600) { AttemptEvent.Stalled(it) }
        run.at(30_000, AttemptEvent.TryAgain)
        run.at(40_000, AttemptEvent.OnlineChanged(true))
        run.at(50_000, AttemptEvent.TryAgain)
        run.run()
        assertEquals(listOf(0L to 0L, 50_000L to 20_000L), run.opened.map { it.atMs to it.positionMs })
        assertTrue(attempts.failed.isEmpty())
        val a = StreamKey(ONE, "a")
        val expected =
            listOf(AttemptPhase.Opening(a), AttemptPhase.Playing(a), AttemptPhase.Offline, AttemptPhase.Opening(a), AttemptPhase.Playing(a))
        assertEquals(expected, run.phases)
    }

    @Test
    fun `a loss of the network marks no stream in any phase`() {
        val starts =
            mapOf(
                "opening" to StreamStart.Chosen(stream("silent")),
                "requesting again" to StreamStart.Continue(stream("old", link = null)),
                "waiting for the list" to StreamStart.First,
            )
        for ((name, start) in starts) {
            val attempts = attempts(start, StreamSection(ONE, null))
            val answers = mapOf(ONE to AttemptsRun.Answer(listOf(stream("old", link = "new")), afterMs = 1_000))
            val run = AttemptsRun(attempts, mapOf("silent" to listOf(Silent, Plays()), "new" to works), answers)
            run.at(500, AttemptEvent.OnlineChanged(false))
            run.at(5_000, AttemptEvent.OnlineChanged(true))
            run.at(6_000, AttemptEvent.TryAgain)
            run.run()
            assertTrue(AttemptPhase.Offline in run.phases, name)
            assertTrue(attempts.failed.isEmpty(), name)
            assertIs<AttemptPhase.Playing>(attempts.phase, name)
        }
    }

    @Test
    fun `an add-on whose request failed without a network is asked again later`() {
        val attempts = attempts(StreamStart.First, section(1, "a"), StreamSection(TWO, null))
        val answers = mapOf(TWO to AttemptsRun.Answer(listOf(stream("b", addon = TWO)), afterMs = 5_000))
        val fresh = mapOf(ONE to AttemptsRun.Answer(null))
        val behaviours = mapOf("a" to listOf(Plays(forMs = 20_000, thenFails = StreamFailure.Refused)), "b" to works)
        val run = AttemptsRun(attempts, behaviours, answers, fresh)
        run.at(4_000, AttemptEvent.OnlineChanged(false))
        run.at(10_000, AttemptEvent.OnlineChanged(true))
        run.run()
        assertEquals(listOf("a", "b"), run.urls)
        assertEquals(2, run.requests.count { it == AttemptCommand.LoadStreams(listOf(TWO)) })
    }

    @Test
    fun `a remembered stream that was requested at the start is requested once more in the middle`() {
        val run =
            AttemptsRun(
                attempts(StreamStart.Continue(stream("a", link = null)), section(1, "a", "b")),
                mapOf("a" to listOf(Plays(thenFails = StreamFailure.Refused)), "b" to works),
                freshAnswers = mapOf(ONE to AttemptsRun.Answer(section(1, "a", "b").streams)),
            ).run()
        assertEquals(listOf("a", "a", "b"), run.urls)
    }

    @Test
    fun `a request for the same stream that the network interrupted is made again`() {
        val attempts = attempts(StreamStart.Continue(stream("a", link = "old")), StreamSection(ONE, null))
        val answers = mapOf(ONE to AttemptsRun.Answer(listOf(stream("a", link = "new")), afterMs = 1_000))
        val run = AttemptsRun(attempts, mapOf("old" to refused, "new" to works), answers)
        run.at(500, AttemptEvent.OnlineChanged(false))
        run.at(5_000, AttemptEvent.OnlineChanged(true))
        run.at(5_000, AttemptEvent.TryAgain)
        run.run()
        assertEquals(listOf("old", "old", "new"), run.urls)
        assertTrue(attempts.failed.isEmpty())
    }

    @Test
    fun `a start without a network opens nothing`() {
        val attempts = StreamAttempts(StreamStart.First, listOf(section(1, "a")), 0, isOnline = false)
        val run = AttemptsRun(attempts, mapOf("a" to works)).run()
        assertTrue(run.opened.isEmpty())
        assertEquals(AttemptPhase.Offline, attempts.phase)
    }

    // The user

    @Test
    fun `leaving and choosing end the attempts in every phase`() {
        val behaviours = mapOf("a" to listOf(Plays(forMs = 60_000)), "silent" to listOf(Silent))
        val starts = listOf(StreamStart.Chosen(stream("silent")), StreamStart.Chosen(stream("a")), StreamStart.First)
        for (start in starts) {
            for ((event, end) in listOf(
                AttemptEvent.Cancel to AttemptPhase.Cancelled,
                AttemptEvent.ChooseMyself to AttemptPhase.ListOpen(null),
            )) {
                val attempts = attempts(start, StreamSection(ONE, null))
                val run = AttemptsRun(attempts, behaviours)
                run.at(2_000, event)
                run.at(3_000, AttemptEvent.AddonAnswered(ONE, listOf(stream("a"))))
                run.at(3_000, AttemptEvent.TryAnother)
                run.run()
                assertEquals(end, attempts.phase)
                assertTrue(run.opened.all { it.atMs < 2_000 })
                assertTrue(attempts.failed.isEmpty())
            }
        }
    }

    @Test
    fun `events of a closed engine change nothing`() {
        val attempts = attempts(StreamStart.First, section(1, "a", "b"))
        val run = AttemptsRun(attempts, mapOf("a" to refused, "b" to listOf(Slow(5_000))))
        run.at(1_000, AttemptEvent.FirstPicture(AttemptId(1)))
        run.at(2_000, AttemptEvent.Failed(AttemptId(1), StreamFailure.Decoder))
        run.run()
        assertEquals(listOf("a", "b"), run.urls)
        assertEquals(AttemptPhase.Playing(StreamKey(ONE, "b")), attempts.phase)
    }

    // Everything at once

    @Test
    fun `random sessions always end within the limits`() {
        repeat(3_000) { seed ->
            val random = Random(seed)
            val names = List(random.nextInt(1, 10)) { "s$it" }
            val options =
                names.map { name ->
                    stream(
                        name,
                        group = listOf(null, "g", "h").random(random),
                        addon = listOf(ONE, TWO).random(random),
                        link = name.takeIf { random.nextInt(5) > 0 },
                    )
                }
            val lists = options.groupBy { it.key.addon }
            val playable = options.filter { it.link != null }
            val sections = listOf(ONE, TWO).map { StreamSection(it, lists[it].orEmpty().takeIf { random.nextBoolean() }) }
            val start =
                when (random.nextInt(4)) {
                    0 -> StreamStart.First
                    1 -> StreamStart.NextEpisode("g")
                    2 -> StreamStart.Continue(options.random(random))
                    else -> playable.randomOrNull(random)?.let { StreamStart.Chosen(it) } ?: StreamStart.First
                }
            val attempts = attempts(start, *sections.toTypedArray())
            val answers = listOf(ONE, TWO).associateWith { AttemptsRun.Answer(lists[it].orEmpty(), random.nextLong(20_000)) }
            // Short playback only, so that no start counts as steady.
            val run = AttemptsRun(attempts, names.associateWith { List(3) { behaviour(random) } }, answers)
            val changes = random.nextInt(3)
            repeat(changes) {
                val at = random.nextLong(60_000)
                run.at(at, AttemptEvent.OnlineChanged(false))
                run.at(at + 5_000, AttemptEvent.OnlineChanged(true))
                run.at(at + 5_000, AttemptEvent.TryAgain)
            }
            run.run()
            assertTrue(run.urls.toSet().size <= 5, "seed $seed: ${run.urls}")
            // Both engines, the link again and once more for every time the network was gone.
            assertTrue(run.urls.groupingBy { it }.eachCount().values.all { it <= 3 + 2 * changes }, "seed $seed: ${run.urls}")
            assertTrue(run.opened.zipWithNext().all { (one, two) -> two.positionMs!! >= one.positionMs!! }, "seed $seed")
            val isSettled = attempts.isOver || attempts.phase is AttemptPhase.Playing || attempts.phase == AttemptPhase.Offline
            assertTrue(isSettled, "seed $seed: ${attempts.phase}")
        }
    }

    private fun behaviour(random: Random): Behaviour =
        when (random.nextInt(7)) {
            0 -> Silent
            1 -> Slow(random.nextLong(1_000, 40_000))
            2 -> NeedsOtherEngine(Plays(random.nextLong(1_000, 20_000), thenStalls = true))
            3 -> Plays(random.nextLong(1_000, 20_000), thenFails = StreamFailure.entries.random(random))
            4 -> Plays()
            else -> Fails(StreamFailure.entries.random(random), random.nextLong(5_000))
        }

    private fun attempts(
        start: StreamStart,
        vararg sections: StreamSection,
    ) = StreamAttempts(start, sections.toList(), positionMs = 0)
}
