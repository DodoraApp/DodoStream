package app.dodora.dodostream.core.data.playback

import app.dodora.dodostream.core.data.db.UserStore
import app.dodora.dodostream.core.data.library.JournalStore
import app.dodora.dodostream.core.data.library.LibraryTest
import app.dodora.dodostream.core.data.platform.ExternalPlayerResult
import app.dodora.dodostream.core.model.AddonId
import app.dodora.dodostream.core.model.EpisodeKey
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.TitleId
import app.dodora.dodostream.core.model.library.PlaybackKind
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PlaybackRecorderTest : LibraryTest() {
    private val stream = PlayedStream(AddonId(1), "key", validUntil = NOW_MILLIS)
    private val firstEpisode = PlayedItem(TitleId(1), EpisodeKey.of(1, 1), stream)
    private val secondEpisode = PlayedItem(TitleId(1), EpisodeKey.of(1, 2), stream)
    private val fortyMinutes = PlaybackKind.OnDemand(40 * MINUTE)
    private var sessions = 0
    private var failures = 0
    private val reports = mutableListOf<String>()

    private val reporter =
        object : PlaybackReporter {
            override fun started(progress: PlaybackProgress) = add("start", progress)

            override fun paused(progress: PlaybackProgress) = add("pause", progress)

            override fun stopped(progress: PlaybackProgress) = add("stop", progress)

            private fun add(
                event: String,
                progress: PlaybackProgress,
            ) {
                reports += "$event ${progress.item.episode.value} ${progress.positionMs / MINUTE}"
            }
        }

    private fun UserStore.player() =
        SimulatedPlayer(PlaybackRecorder(this, reporter, "session ${sessions++}", { now }, { failures++ })) { now += it }

    private suspend fun UserStore.addLibrary() {
        addProfile()
        addTitle(1, "series")
        addEpisodes(1, "s1e1", "s1e2", "s1e3")
        addTitle(2, "channel")
        addTitle(3, "movie")
        sql("INSERT INTO addon(id,url,manifest,manifest_at,installed_at) VALUES(1,'https://addon.test','{}',1,1)")
    }

    private fun withLibrary(block: suspend (UserStore) -> Unit) =
        withStore { store ->
            store.addLibrary()
            block(store)
        }

    private suspend fun UserStore.positions() = rows("SELECT title_id||':'||episode_key||' '||(position_ms/1000) FROM position ORDER BY 1")

    private suspend fun UserStore.streams() = rows("SELECT title_id||':'||episode_key FROM stream_choice ORDER BY 1")

    private suspend fun UserStore.next() =
        JournalStore(this) { now }.continueWatching(ProfileId(1)).first().map { it.episode?.key?.value to it.position?.positionMs }

    @Test
    fun `a look inside leaves only the stream`() =
        withLibrary { store ->
            val player = store.player()
            player.open(firstEpisode, fortyMinutes)
            player.play(20_000)
            player.close()
            assertEquals(emptyList(), store.positions())
            assertEquals(listOf("1:s1e1"), store.streams())
            assertEquals(emptyList(), store.next())
        }

    @Test
    fun `stopping halfway saves the position and brings a hidden title back`() =
        withLibrary { store ->
            store.sql("INSERT INTO cw_hidden VALUES(1,1)")
            val player = store.player()
            player.open(firstEpisode, fortyMinutes)
            player.play(15 * MINUTE)
            player.close()
            assertEquals(listOf("1:s1e1 900"), store.positions())
            assertEquals(emptyList(), store.rows("SELECT hidden_at FROM cw_hidden"))
            assertEquals(listOf("start s1e1 0", "pause s1e1 15"), reports)

            // A short look from the beginning keeps the older position.
            val later = store.player()
            later.open(firstEpisode, fortyMinutes)
            later.play(20_000)
            later.close()
            assertEquals(listOf("1:s1e1 900"), store.positions())
        }

    @Test
    fun `the position is saved every ten seconds, on pause and on seeking`() =
        withLibrary { store ->
            val player = store.player()
            player.open(firstEpisode, fortyMinutes, atMs = 10 * MINUTE)
            player.play(9_500)
            assertEquals(emptyList(), store.positions())
            player.play(500)
            assertEquals(listOf("1:s1e1 610"), store.positions())
            player.play(4_000)
            player.pause()
            assertEquals(listOf("1:s1e1 614"), store.positions())
            player.seekTo(20 * MINUTE)
            assertEquals(listOf("1:s1e1 1200"), store.positions())
            // The clock was set back; saving must not wait for it to catch up.
            now -= 86_400_000
            player.play(1_000)
            assertEquals(listOf("1:s1e1 1200"), store.positions())
            player.play(10_000)
            assertEquals(listOf("1:s1e1 1210"), store.positions())
        }

    @Test
    fun `watching to the end counts once in a session and again in the next one`() =
        withLibrary { store ->
            store.connect("trakt")
            store.sql("INSERT INTO position VALUES(1,'s1e1',900000,2400000,1)", "INSERT INTO cw_hidden VALUES(1,1)")
            val player = store.player()
            player.open(firstEpisode, fortyMinutes, atMs = 35 * MINUTE)
            player.play(MINUTE - 500)
            assertEquals(emptyList(), store.watched())
            player.play(500)
            assertEquals(listOf("1:s1e1"), store.watched())
            assertEquals(emptyList(), store.positions())
            assertEquals(emptyList(), store.rows("SELECT hidden_at FROM cw_hidden"))
            assertEquals(listOf("present"), store.rows("SELECT wanted FROM outbox"))
            assertEquals(listOf<Pair<String?, Long?>>("s1e2" to null), store.next())

            player.seekTo(20 * MINUTE)
            player.play(17 * MINUTE)
            player.close()
            assertEquals(listOf("1:s1e1"), store.watched())
            assertEquals(emptyList(), store.positions(), "no position after the mark")
            assertEquals("stop s1e1 37", reports.last())

            val again = store.player()
            again.open(firstEpisode, fortyMinutes)
            again.seekTo(39 * MINUTE)
            assertEquals(listOf("1:s1e1", "1:s1e1"), store.watched())
        }

    @Test
    fun `known credits replace the mark at 90 percent`() =
        withLibrary { store ->
            val player = store.player()
            player.open(firstEpisode, fortyMinutes)
            player.findCredits(38 * MINUTE)
            player.seekTo(37 * MINUTE)
            assertEquals(emptyList(), store.watched())
            player.play(MINUTE)
            assertEquals(listOf("1:s1e1"), store.watched())
        }

    @Test
    fun `the next episode belongs to the same session and starts on its own`() =
        withLibrary { store ->
            val player = store.player()
            player.open(firstEpisode, fortyMinutes)
            player.findCredits(33 * MINUTE)
            player.seekTo(34 * MINUTE)
            player.open(secondEpisode, fortyMinutes)
            // The credits belonged to the first episode.
            player.seekTo(34 * MINUTE)
            assertEquals(listOf("1:s1e1"), store.watched())
            // Leaving without a word saves the last known position.
            player.play(5_000)
            player.open(firstEpisode, fortyMinutes)
            assertEquals(listOf("1:s1e2 2045"), store.positions())
            assertEquals(listOf("start s1e1 0", "stop s1e1 34", "start s1e2 0", "pause s1e2 34", "start s1e1 0"), reports)
            assertEquals(listOf("1"), store.rows("SELECT count(DISTINCT session_id) FROM play"))
        }

    @Test
    fun `movies and episodes without numbers are recorded too`() =
        withLibrary { store ->
            val extra = EpisodeKey.ofVideo("extra")
            store.sql("INSERT INTO episode(title_id,episode_key,video_id,season,number,ordinal) VALUES(1,'v:extra','extra',1,1,9)")
            listOf(PlayedItem(TitleId(3), EpisodeKey.Title, null), PlayedItem(TitleId(1), extra, null)).forEach {
                val player = store.player()
                player.open(it, fortyMinutes)
                // Engines overshoot the end.
                player.seekTo(41 * MINUTE)
                player.close()
            }
            assertEquals(listOf("1:v:extra", "3:"), store.watched())
            assertEquals(listOf("1"), store.rows("SELECT season FROM play WHERE title_id=1"))
            assertEquals(emptyList(), store.streams())
        }

    @Test
    fun `live, unknown length and films listed as channels save no position and no viewing`() {
        val channel = PlayedItem(TitleId(2), EpisodeKey.Title, stream)
        // Item and kind, and whether it is a visit to a channel.
        val cases =
            listOf(
                Triple(channel, PlaybackKind.Live, true),
                // A live event inside a series. The database could not refuse this one.
                Triple(firstEpisode, PlaybackKind.of(isLive = true, durationMs = 2 * 60 * MINUTE), true),
                Triple(firstEpisode, PlaybackKind.UnknownLength, false),
                Triple(channel, PlaybackKind.UnknownLength, false),
                Triple(channel, fortyMinutes, false),
            )
        cases.forEach { (item, kind, isVisit) ->
            deleteFiles()
            reports.clear()
            withLibrary { store ->
                store.connect("trakt")
                val player = store.player()
                player.open(item, kind)
                player.findCredits(33 * MINUTE)
                player.play(5 * MINUTE)
                player.pause()
                player.seekTo(39 * MINUTE)
                player.play(MINUTE)
                player.close()
                val case = "$kind in title ${item.title.value}"
                listOf(
                    "position",
                    "play",
                    "outbox",
                ).forEach { assertEquals(listOf("0"), store.rows("SELECT count(*) FROM $it"), "$it: $case") }
                assertEquals(
                    if (isVisit) listOf("${item.title.value}") else emptyList(),
                    store.rows("SELECT title_id FROM channel_visit"),
                    case,
                )
                assertEquals(1, store.streams().size, case)
                assertEquals(emptyList(), store.next(), case)
                assertEquals(emptyList(), reports, case)
                assertEquals(0, failures, case)
            }
        }
    }

    @Test
    fun `an external player result for unknown length saves only the stream choice`() {
        val results = listOf(ExternalPlayerResult.Completed, ExternalPlayerResult.Position(15 * MINUTE), ExternalPlayerResult.None)
        results.forEach { result ->
            deleteFiles()
            reports.clear()
            withLibrary { store ->
                store.connect("trakt")
                val recorder = PlaybackRecorder(store, reporter, "session ${sessions++}", { now }, { failures++ })
                recorder.onEvent(PlaybackEvent.FirstPicture(firstEpisode, PlaybackKind.UnknownLength, 0))
                recorder.onEvent(PlaybackEvent.Left(0))
                recorder.recordExternalResult(firstEpisode, durationMs = null, creditsAtMs = null, result = result)
                val case = "result=$result"
                listOf(
                    "position",
                    "play",
                    "outbox",
                    "channel_visit",
                ).forEach { assertEquals(listOf("0"), store.rows("SELECT count(*) FROM $it"), "$it: $case") }
                assertEquals(listOf("1:s1e1"), store.streams(), case)
                assertEquals(emptyList(), store.next(), case)
                assertEquals(emptyList(), reports, case)
                assertEquals(0, failures, case)
            }
        }
    }

    @Test
    fun `playback goes on when saving fails and is saved once it works again`() =
        withLibrary { store ->
            val player = store.player()
            player.open(firstEpisode, fortyMinutes, atMs = 10 * MINUTE)
            watchedDrivers.onStatement = { error("disk full") }
            player.play(MINUTE)
            player.seekTo(37 * MINUTE)
            assertEquals(1, failures, "one message is enough")
            watchedDrivers.onStatement = {}
            assertEquals(emptyList(), store.positions() + store.watched())
            player.play(10_000)
            assertEquals(listOf("1:s1e1"), store.watched())
        }

    @Test
    fun `a removed add-on or title does not disturb playback`() =
        withLibrary { store ->
            store.sql("DELETE FROM addon")
            val player = store.player()
            player.open(firstEpisode, fortyMinutes)
            store.sql("DELETE FROM title")
            player.play(3 * MINUTE)
            player.seekTo(39 * MINUTE)
            player.close()
            assertEquals(0, failures)
            assertEquals(emptyList(), store.positions() + store.watched() + store.streams())
        }

    @Test
    fun `the last position arrives although the screen is gone`() =
        withLibrary { store ->
            val player = store.player()
            player.open(firstEpisode, fortyMinutes, atMs = 10 * MINUTE)
            coroutineScope {
                val screen = launch(start = CoroutineStart.UNDISPATCHED) { player.close() }
                screen.cancel()
            }
            assertEquals(listOf("1:s1e1 600"), store.positions())
        }

    /** An evening: two episodes with pauses and jumps, ending in the middle of the second. */
    private fun evening(): List<suspend (SimulatedPlayer) -> Unit> =
        listOf(
            { it.open(firstEpisode, fortyMinutes) },
            { it.play(MINUTE) },
            { it.play(2 * MINUTE) },
            { it.pause() },
            { it.play(12_500) },
            { it.seekTo(30 * MINUTE) },
            { it.seekTo(35 * MINUTE + 55_000) },
            { it.play(20_000) },
            { it.seekTo(20 * MINUTE) },
            { it.play(20_000) },
            { it.open(secondEpisode, fortyMinutes) },
            { it.seekTo(12 * MINUTE) },
            { it.play(25_000) },
            { it.close() },
        )

    /** Everything playback may have written. */
    private suspend fun UserStore.state(): List<String> =
        rows(
            "SELECT 'position '||episode_key||' '||position_ms FROM position " +
                "UNION ALL SELECT 'play '||episode_key||' '||played_at||' '||ifnull(removed_at,'') FROM play " +
                "UNION ALL SELECT 'outbox '||play_id||' '||wanted FROM outbox " +
                "UNION ALL SELECT 'stream '||episode_key FROM stream_choice " +
                "UNION ALL SELECT 'hidden '||title_id FROM cw_hidden",
        ).sorted()

    @Test
    fun `the app can die after every step`() {
        evening().indices.forEach { lastStep ->
            deleteFiles()
            now = NOW_MILLIS
            lateinit var expected: List<String>
            var position = 0L
            withLibrary { store ->
                store.connect("trakt")
                val player = store.player()
                evening().take(lastStep + 1).forEach { it(player) }
                position = player.positionMs
                expected = store.state()
            }
            // The recorder is gone without a goodbye.
            withStore { store ->
                assertEquals(expected, store.state(), "after step $lastStep")
                val hasWatched = lastStep >= 7
                assertEquals(if (hasWatched) listOf("1:s1e1") else emptyList(), store.watched(), "after step $lastStep")
                val saved = store.rows("SELECT position_ms FROM position").singleOrNull()?.toLong()
                val isSavedHere = lastStep in 1..6 || lastStep >= 11
                if (isSavedHere) {
                    assertTrue(position - checkNotNull(saved) in 0..10_000, "step $lastStep: $saved is too old for $position")
                } else {
                    assertEquals(null, saved, "after step $lastStep")
                }
                // Nothing left over gets in the way of the next session.
                val player = store.player()
                player.open(secondEpisode, fortyMinutes)
                player.seekTo(39 * MINUTE)
                assertEquals("1:s1e2", store.watched().last())
                assertEquals(listOf<Pair<String?, Long?>>("s1e3" to null), store.next())
            }
        }
    }

    @Test
    fun `the app can die inside a step`() {
        // The complete evening: which state is on the disk before each statement.
        val onDisk = mutableListOf<List<String>>()
        withLibrary { store ->
            store.prepareEvening()
            val player = store.player()
            var before = store.state()
            player.aroundEvent = { event ->
                var statements = 0
                watchedDrivers.onStatement = { statements++ }
                event()
                watchedDrivers.onStatement = {}
                repeat(statements) { onDisk += before }
                if (statements > 0) before = store.state()
            }
            evening().forEach { it(player) }
        }
        assertTrue(onDisk.size > 40, "only ${onDisk.size} statements")

        onDisk.forEachIndexed { deadAt, expected ->
            deleteFiles()
            now = NOW_MILLIS
            withLibrary { store ->
                store.prepareEvening()
                val player = store.player()
                var statement = 0
                watchedDrivers.onStatement = { if (statement++ >= deadAt) error("dead") }
                evening().forEach { if (statement <= deadAt) it(player) }
                watchedDrivers.onStatement = {}
            }
            withStore { store -> assertEquals(expected, store.state(), "dead at statement $deadAt") }
        }
    }

    private suspend fun UserStore.prepareEvening() {
        connect("trakt")
        sql("INSERT INTO cw_hidden VALUES(1,1)")
    }

    private companion object {
        const val MINUTE = 60_000L
    }
}
