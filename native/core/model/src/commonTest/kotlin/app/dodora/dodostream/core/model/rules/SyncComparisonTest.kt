package app.dodora.dodostream.core.model.rules

import app.dodora.dodostream.core.model.EpisodeKey
import app.dodora.dodostream.core.model.PlayId
import app.dodora.dodostream.core.model.TitleId
import app.dodora.dodostream.core.model.library.TimeKind
import app.dodora.dodostream.core.model.sync.RemoteListItem
import app.dodora.dodostream.core.model.sync.RemotePlay
import app.dodora.dodostream.core.model.sync.Wanted
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SyncComparisonTest {
    private val title = TitleId(1)

    private fun local(
        id: Long,
        hour: Long,
        episode: Int = 1,
        kind: TimeKind = TimeKind.Exact,
        removed: Boolean = false,
        pending: Wanted? = null,
    ) = LocalPlay(title, Viewing(PlayId(id), EpisodeKey.of(1, episode), hour * HOUR, kind, removed = removed), pending)

    private fun remote(
        key: String,
        hour: Long,
        episode: Int = 1,
        kind: TimeKind = TimeKind.Exact,
    ) = RemotePlay(key, title, EpisodeKey.of(1, episode), hour * HOUR, kind)

    private fun compare(
        before: Map<String, Long?> = emptyMap(),
        now: List<RemotePlay> = emptyList(),
        local: List<LocalPlay> = emptyList(),
        first: Boolean = false,
        oncePerEpisode: Boolean = false,
    ) = comparePlays(before.mapValues { (_, id) -> id?.let(::PlayId) }, now, local, first, oncePerEpisode)

    @Test
    fun `the first comparison unites both sides`() {
        val both = remote("a", 2)
        val theirs = remote("b", 100)
        val changes = compare(now = listOf(both, theirs), local = listOf(local(1, 1), local(2, 50, episode = 2)), first = true)
        assertEquals(
            PlayChanges(add = listOf(theirs), link = listOf(PlayLink(both, PlayId(1))), send = setOf(PlayId(2))),
            changes,
        )
    }

    @Test
    fun `nothing new changes nothing`() =
        assertEquals(PlayChanges(), compare(mapOf("a" to 1), listOf(remote("a", 1)), listOf(local(1, 1), local(2, 50, episode = 2))))

    @Test
    fun `what was deleted there goes here`() =
        assertEquals(PlayChanges(gone = setOf("a"), remove = setOf(PlayId(1))), compare(mapOf("a" to 1), local = listOf(local(1, 1))))

    @Test
    fun `what was deleted here goes there`() {
        val now = listOf(remote("a", 1))
        assertEquals(
            PlayChanges(withdraw = setOf(PlayId(1))),
            compare(mapOf("a" to 1), now, listOf(local(1, 1, removed = true))),
        )
        assertEquals(PlayChanges(), compare(mapOf("a" to 1), now, listOf(local(1, 1, removed = true, pending = Wanted.Absent))))
        assertEquals(
            PlayChanges(gone = setOf("a"), settled = setOf(PlayId(1))),
            compare(mapOf("a" to 1), local = listOf(local(1, 1, removed = true, pending = Wanted.Absent))),
        )
    }

    @Test
    fun `an entry brought back here survives its deletion there`() =
        assertEquals(PlayChanges(gone = setOf("a")), compare(mapOf("a" to 1), local = listOf(local(1, 1, pending = Wanted.Present))))

    @Test
    fun `an entry created again there keeps its place here`() {
        val again = remote("b", 1)
        assertEquals(
            PlayChanges(link = listOf(PlayLink(again, PlayId(1))), gone = setOf("a")),
            compare(mapOf("a" to 1), listOf(again), listOf(local(1, 1))),
        )
    }

    @Test
    fun `an entry that was removed here before comes back without being passed on`() {
        val back = remote("b", 1)
        val another = remote("c", 90)
        assertEquals(
            PlayChanges(add = listOf(back, another), returning = setOf("b")),
            compare(now = listOf(back, another), local = listOf(local(1, 1, removed = true))),
        )
    }

    @Test
    fun `an entry that returns with its time cut to the minute is still known`() {
        val removed = local(1, 1, removed = true).let { it.copy(viewing = it.viewing.copy(playedAt = HOUR + 59_999)) }
        assertEquals(setOf("b"), compare(now = listOf(remote("b", 1)), local = listOf(removed)).returning)
    }

    @Test
    fun `a reported viewing is recognised when it comes back`() {
        val back = remote("a", 1)
        assertEquals(
            PlayChanges(link = listOf(PlayLink(back, PlayId(1))), settled = setOf(PlayId(1))),
            compare(now = listOf(back), local = listOf(local(1, 1, pending = Wanted.Present))),
        )
        // Removed while the report was on its way: it is linked, so it can be withdrawn.
        assertEquals(
            PlayChanges(link = listOf(PlayLink(back, PlayId(1)))),
            compare(now = listOf(back), local = listOf(local(1, 1, removed = true, pending = Wanted.Absent))),
        )
    }

    @Test
    fun `a better time replaces a guess but not a mark of the user`() {
        val exact = remote("a", 9)
        val marked = local(1, 0, kind = TimeKind.Unknown)
        assertTrue(compare(now = listOf(exact), local = listOf(marked)).link.single().takesTime)
        val reported = marked.copy(pending = Wanted.Present)
        assertFalse(compare(now = listOf(exact), local = listOf(reported)).link.single().takesTime)
    }

    @Test
    fun `a service without repeats stands for all viewings of an episode`() {
        val theirs = remote("a", 1)
        val monday = local(1, 1)
        val friday = local(2, 100)
        // A repeat is neither sent nor repeated.
        assertEquals(PlayChanges(), compare(mapOf("a" to 1), listOf(theirs), listOf(monday, friday), oncePerEpisode = true))
        assertEquals(setOf(PlayId(2)), compare(local = listOf(monday, friday), first = true, oncePerEpisode = true).send)
        // One of two viewings removed here: the episode stays watched there.
        val removed = monday.copy(viewing = monday.viewing.copy(removed = true))
        assertEquals(
            PlayChanges(link = listOf(PlayLink(theirs, PlayId(2)))),
            compare(mapOf("a" to 1), listOf(theirs), listOf(removed, friday), oncePerEpisode = true),
        )
        // Marked as unwatched there: it is unwatched here too.
        assertEquals(
            setOf(PlayId(1), PlayId(2)),
            compare(mapOf("a" to 1), local = listOf(monday, friday), oncePerEpisode = true).remove,
        )
    }

    @Test
    fun `my list follows the same three states`() {
        val kept = LocalListItem(TitleId(1), isListed = true)
        val watched = LocalListItem(TitleId(2), isListed = true, isWatched = true)
        val dropped = LocalListItem(TitleId(3), isListed = true)
        val removed = LocalListItem(TitleId(4), isListed = false, pending = Wanted.Absent)
        val mine = LocalListItem(TitleId(5), isListed = true)
        val before = mapOf("a" to TitleId(1), "b" to TitleId(2), "c" to TitleId(3), "d" to TitleId(4))
        val new = RemoteListItem("f", TitleId(6), 1)
        val now = listOf(RemoteListItem("a", TitleId(1), 1), RemoteListItem("d", TitleId(4), 1), new)
        val local = listOf(kept, watched, dropped, removed, mine)
        assertEquals(
            ListChanges(add = listOf(new), gone = setOf("b", "c"), remove = setOf(TitleId(3))),
            compareLists(before, now, local, first = false),
        )
        assertEquals(setOf(TitleId(5)), compareLists(emptyMap(), now, listOf(kept, mine), first = true).send)
    }

    @Test
    fun `many removals at once need a question`() {
        assertFalse(isTooMuchToRemove(removed = 20, left = 5, total = 25))
        assertFalse(isTooMuchToRemove(removed = 21, left = 500, total = 1000))
        assertTrue(isTooMuchToRemove(removed = 21, left = 100, total = 121))
        assertTrue(isTooMuchToRemove(removed = 3, left = 0, total = 40))
        assertFalse(isTooMuchToRemove(removed = 1, left = 0, total = 40))
    }

    /**
     * Two devices and a service that takes duplicates, with random actions between random runs. In the end all three hold
     * the same viewings, none twice, and one more run finds nothing to do.
     */
    @Test
    fun `random sequences end with the same viewings everywhere`() =
        repeat(2_000) { seed ->
            val random = Random(seed)
            val server = Server()
            val devices = List(2) { Device(server) }
            repeat(random.nextInt(4, 25)) { step ->
                val device = devices.random(random)
                val visible = device.plays.values.filter { !it.viewing.removed }
                when (random.nextInt(6)) {
                    // Days apart, so that two of them are never the same viewing.
                    0, 1 -> device.watch(random.nextInt(1, 4), at = step * 48 * HOUR)

                    2 -> visible.randomOrNull(random)?.let(device::remove)

                    3 -> server.plays.keys.randomOrNull(random)?.let(server.plays::remove)

                    4 -> server.add(random.nextInt(1, 4), step * 48 * HOUR + 24 * HOUR)

                    else -> device.sync()
                }
            }
            repeat(3) { devices.forEach { it.sync() } }
            val expected = server.plays.values.sortedBy { it.playedAt }.map { it.episode to it.playedAt }
            assertEquals(expected.distinct(), expected, "seed $seed: twice at the service")
            devices.forEach { device ->
                val held =
                    device.plays.values.map { it.viewing }.filter { !it.removed }.sortedBy { it.playedAt }.map {
                        it.episode to
                            it.playedAt
                    }
                assertEquals(expected, held, "seed $seed")
                assertEquals(0, device.sync(), "seed $seed: one more run changes something")
            }
        }

    private inner class Server {
        private var next = 0
        val plays = mutableMapOf<String, RemotePlay>()

        fun add(
            episode: Int,
            at: Long,
        ) {
            val key = "k${next++}"
            plays[key] = RemotePlay(key, title, EpisodeKey.of(1, episode), at, TimeKind.Exact)
        }
    }

    private inner class Device(
        private val server: Server,
    ) {
        private var next = 1L
        private var first = true
        private val links = mutableMapOf<String, PlayId?>()
        val plays = mutableMapOf<PlayId, LocalPlay>()

        private fun change(
            id: PlayId,
            pending: Wanted?,
            removed: Boolean = plays.getValue(id).viewing.removed,
        ) {
            val play = plays.getValue(id)
            plays[id] = play.copy(viewing = play.viewing.copy(removed = removed), pending = pending)
        }

        private fun insert(
            episode: EpisodeKey,
            at: Long,
            pending: Wanted?,
        ): PlayId {
            val id = PlayId(next++)
            plays[id] = LocalPlay(title, Viewing(id, episode, at, TimeKind.Exact), pending)
            return id
        }

        fun watch(
            episode: Int,
            at: Long,
        ) {
            insert(EpisodeKey.of(1, episode), at, Wanted.Present.takeIf { !first })
        }

        fun remove(play: LocalPlay) {
            val id = play.viewing.id
            change(id, pending = Wanted.Absent.takeIf { id in links.values }, removed = true)
        }

        /** Compares, reports what is pending and looks up what it reported. Returns the number of changes. */
        fun sync(): Int {
            var count = pull()
            plays.values.filter { it.pending != null }.toList().forEach { play ->
                count++
                val viewing = play.viewing
                if (play.pending == Wanted.Present) {
                    server.add(checkNotNull(episodeOf(viewing.episode)), viewing.playedAt)
                } else {
                    links.filterValues { it == viewing.id }.keys.forEach(server.plays::remove)
                }
            }
            return count + pull()
        }

        private fun pull(): Int {
            val changes = comparePlays(links, server.plays.values.toList(), plays.values.toList(), first)
            first = false
            changes.gone.forEach(links::remove)
            changes.link.forEach { links[it.remote.key] = it.play }
            changes.add.forEach { links[it.key] = insert(it.episode, it.playedAt, null) }
            changes.remove.forEach { change(it, pending = null, removed = true) }
            changes.settled.forEach { change(it, pending = null) }
            changes.send.forEach { change(it, Wanted.Present) }
            changes.withdraw.forEach { change(it, Wanted.Absent) }
            return if (changes == PlayChanges()) 0 else 1
        }
    }

    private fun episodeOf(key: EpisodeKey): Int? = key.value.substringAfter('e').toIntOrNull()

    private companion object {
        const val HOUR = 60 * 60 * 1000L
    }
}
