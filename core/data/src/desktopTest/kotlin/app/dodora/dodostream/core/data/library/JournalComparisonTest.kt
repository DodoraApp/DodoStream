package app.dodora.dodostream.core.data.library

import app.dodora.dodostream.core.data.db.UserStore
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.TitleId
import app.dodora.dodostream.core.model.library.HistoryCursor
import app.dodora.dodostream.core.model.library.HistoryEntry
import app.dodora.dodostream.core.model.library.HistoryFilter
import app.dodora.dodostream.core.model.library.MarkScope
import app.dodora.dodostream.core.model.library.TitleKind
import kotlinx.coroutines.flow.first
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The queries against a slow version in plain Kotlin that reads everything, with random journals. */
class JournalComparisonTest : LibraryTest() {
    private class Title(
        val id: Long,
        val profile: Long,
        val isSeries: Boolean,
        val hiddenAt: Long?,
        val episodes: List<Episode>,
    )

    private class Episode(
        val key: String,
        val season: Int?,
        val number: Int?,
        val ordinal: Int?,
        val releasedAt: Long?,
        /** The number of the episode in a show that several titles share. */
        val reference: Int?,
    )

    private class Play(
        val id: Long,
        val title: Title,
        val key: String,
        val season: Int?,
        val number: Int?,
        val at: Long,
        val timeKind: String,
        val isRemoved: Boolean,
    )

    private class Position(
        val title: Title,
        val key: String,
        val updatedAt: Long,
    )

    private class Library(
        val titles: List<Title>,
        val plays: List<Play>,
        val positions: List<Position>,
    ) {
        private val livePlays = plays.filter { !it.isRemoved }

        fun plays(
            title: Title,
            key: String? = null,
        ) = livePlays.filter { it.title === title && (key == null || it.key == key) }

        fun position(
            title: Title,
            key: String,
        ) = positions.find { it.title === title && it.key == key && plays(title, key).none { play -> play.at >= it.updatedAt } }

        fun last(
            title: Title,
            regularOnly: Boolean = false,
        ) = plays(title)
            .filter { !regularOnly || it.season != 0 }
            .maxWithOrNull(compareBy<Play>({ it.at }, { it.season ?: -1 }, { it.number ?: -1 }, { it.id }))

        fun next(
            title: Title,
            last: Play,
            now: Long,
        ): Episode? {
            val listed = title.episodes.filter { it.ordinal != null }.sortedBy { it.ordinal }
            val index = listed.indexOfFirst { it.key == last.key }
            if (index < 0) return null
            val isRepeat = plays(title, last.key).size > 1
            return listed.drop(index + 1).firstOrNull { episode ->
                (episode.releasedAt ?: 0) <= now &&
                    (episode.season != 0 || last.season == 0) &&
                    (isRepeat || plays(title, episode.key).isEmpty())
            }
        }

        fun continueRow(
            title: Title,
            now: Long,
        ): String? {
            val last = last(title)
            val stopped =
                positions
                    .filter { it.title === title && position(title, it.key) != null }
                    .maxWithOrNull(compareBy({ it.updatedAt }, { it.key }))
            if (last == null && stopped == null) return null
            val next =
                last?.let {
                    next(title, it, now) ?: if (it.season == 0) last(title, regularOnly = true)?.let { next(title, it, now) } else null
                }
            // Nothing to resume and nothing to start.
            if (stopped == null && next == null && last?.season != 0) return null
            val nextPosition = next?.let { position(title, it.key) }
            val hasNew =
                title.hiddenAt?.let { hidden ->
                    title.episodes.any { it.ordinal != null && it.season != 0 && it.releasedAt != null && it.releasedAt in hidden + 1..now }
                }
            return "${title.id}: last ${last?.at} ${last?.timeKind == "exact"}, stopped ${stopped?.key} ${stopped?.updatedAt}, " +
                "next ${next?.key} ${nextPosition?.updatedAt}, hidden ${title.hiddenAt} $hasNew"
        }
    }

    @Test
    fun `random journals give the same answers as a naive version`() {
        var specialsLeft = 0
        var nextFound = 0
        repeat(ROUNDS) { seed ->
            deleteFiles()
            val random = Random(seed)
            val library = random.library()
            withStore { store ->
                store.insert(library)
                val journal = JournalStore(store) { now }

                val facts = journal.continueFacts(ProfileId(1)).first()
                val expected = library.titles.filter { it.profile == 1L }.mapNotNull { library.continueRow(it, now) }
                val actual =
                    facts.sortedBy { it.title.id.value }.map {
                        "${it.title.id.value}: last ${it.lastPlay?.at} ${it.lastPlay?.hasExactTime ?: false}, " +
                            "stopped ${it.stopped?.let { stopped ->
                                stopped.episode?.key?.value.orEmpty()
                            }} ${it.stopped?.position?.updatedAt}, " +
                            "next ${it.next?.key?.value} ${it.nextPosition?.updatedAt}, hidden ${it.hidden?.at} ${it.hidden?.hasNewEpisode}"
                    }
                assertEquals(expected, actual, "Continue Watching, seed $seed")
                nextFound += facts.count { it.next != null }
                specialsLeft +=
                    library.titles.count { library.last(it)?.season == 0 && library.next(it, library.last(it)!!, now) == null }

                compareSeasons(library, journal, seed)
                compareHistory(library, journal, random, seed)
                compareMarks(library, store, journal, random, seed)
            }
        }
        // Otherwise the comparison would prove little.
        assertTrue(nextFound > ROUNDS && specialsLeft > ROUNDS / 4, "$nextFound next episodes, $specialsLeft last specials")
    }

    private suspend fun compareSeasons(
        library: Library,
        journal: JournalStore,
        seed: Int,
    ) = library.titles.filter { it.isSeries }.forEach { title ->
        listOf(0, 1, 2, null).forEach { season ->
            val expected =
                title.episodes.filter { it.season == season && it.ordinal != null }.sortedBy { it.ordinal }.map { episode ->
                    val elsewhere =
                        library.titles.any { other ->
                            other !== title && other.profile == title.profile &&
                                other.episodes.any {
                                    episode.reference != null && it.reference == episode.reference &&
                                        library.plays(other, it.key).isNotEmpty()
                                }
                        }
                    "${episode.key} ${library.plays(title, episode.key).size} $elsewhere ${library.position(title, episode.key)?.updatedAt}"
                }
            val actual =
                journal.season(TitleId(title.id), season).first().map {
                    "${it.episode.key.value} ${it.timesWatched} ${it.isWatchedElsewhere} ${it.position?.updatedAt}"
                }
            assertEquals(expected, actual, "season $season of ${title.id}, seed $seed")
        }
    }

    private suspend fun compareHistory(
        library: Library,
        journal: JournalStore,
        random: Random,
        seed: Int,
    ) {
        val filter =
            HistoryFilter(
                kind = listOf(null, TitleKind.Movie, TitleKind.Series).random(random),
                name = listOf(null, "title 1", "3").random(random),
                from = listOf(null, 40L).random(random),
            )
        val expected =
            library.plays
                .filter { play ->
                    !play.isRemoved && play.timeKind == "exact" && play.title.profile == 1L &&
                        (filter.kind == null || (filter.kind == TitleKind.Series) == play.title.isSeries) &&
                        filter.name.orEmpty() in "title ${play.title.id}" && play.at >= (filter.from ?: 0)
                }.sortedWith(compareByDescending<Play> { it.at }.thenByDescending { it.id })
                .map { it.id }
        val pages = mutableListOf<List<HistoryEntry>>()
        var cursor: HistoryCursor? = null
        do {
            pages += journal.history(ProfileId(1), filter, cursor)
            cursor = pages.last().lastOrNull()?.cursor
        } while (cursor != null)
        assertEquals(expected, pages.flatten().map { it.id.value }, "history with $filter, seed $seed")
    }

    /** Whatever is marked, undo leads back to the same journal. */
    private suspend fun compareMarks(
        library: Library,
        store: UserStore,
        journal: JournalStore,
        random: Random,
        seed: Int,
    ) {
        val state =
            "SELECT id||' '||title_id||episode_key FROM play WHERE removed_at IS NULL " +
                "UNION ALL SELECT title_id||episode_key||updated_at FROM position"
        val before = store.rows(state).sorted()
        val undos =
            List(4) {
                val title = library.titles.random(random)
                val scope = listOf(MarkScope.WholeTitle, MarkScope.Season(1), MarkScope.Season(0)).random(random)
                if (random.nextBoolean()) journal.markWatched(TitleId(title.id), scope) else journal.markUnwatched(TitleId(title.id), scope)
            }
        undos.reversed().forEach { it.undo() }
        assertEquals(before, store.rows(state).sorted(), "undo, seed $seed")
    }

    private fun Random.library(): Library {
        val titles =
            List(12) { index ->
                val isSeries = nextInt(5) > 0
                Title(
                    id = index + 1L,
                    profile = if (index < 9) 1 else 2,
                    isSeries = isSeries,
                    hiddenAt = nextLong(TIMES).takeIf { nextInt(4) == 0 },
                    episodes = if (isSeries) episodes() else emptyList(),
                )
            }
        val plays =
            List(nextInt(20, 320)) { index ->
                val title = titles.random(this)
                val episode = title.episodes.randomOrNull(this)
                // Some viewings are of episodes that no list knows.
                val isForeign = title.isSeries && nextInt(12) == 0
                Play(
                    id = index + 1L,
                    title = title,
                    key = if (isForeign) "s7e7" else episode?.key.orEmpty(),
                    season = if (isForeign) 7 else episode?.season,
                    number = if (isForeign) 7 else episode?.number,
                    at = if (nextInt(8) == 0) 0 else nextLong(TIMES),
                    timeKind = listOf("exact", "exact", "bulk", "unknown").random(this),
                    isRemoved = nextInt(6) == 0,
                )
            }.filter { play -> !play.title.isSeries || play.key != "" }
        val positions =
            titles.flatMap { title ->
                val keys =
                    if (title.isSeries) {
                        title.episodes
                            .map { it.key }
                            .shuffled(
                                this,
                            ).take(nextInt(3))
                    } else {
                        listOf("").take(nextInt(2))
                    }
                keys.map { Position(title, it, nextLong(TIMES)) }
            }
        return Library(titles, plays, positions)
    }

    private fun Random.episodes(): List<Episode> {
        val numbers = (1..2).flatMap { season -> List(nextInt(5)) { season to it + 1 } } + List(nextInt(3)) { 0 to it + 1 }
        return numbers.mapIndexed { ordinal, (season, number) ->
            val isUnnumbered = nextInt(10) == 0
            Episode(
                key = if (isUnnumbered) "v:x$ordinal" else "s${season}e$number",
                season = season.takeUnless { isUnnumbered },
                number = number.takeUnless { isUnnumbered },
                ordinal = ordinal.takeUnless { nextInt(10) == 0 },
                releasedAt = listOf(null, nextLong(TIMES), nextLong(TIMES), now + 1).random(this),
                reference = nextInt(12).takeIf { nextInt(4) == 0 },
            )
        }
    }

    private suspend fun UserStore.insert(library: Library) {
        repeat(2) { addProfile() }
        library.titles.forEach { addTitle(it.id, if (it.isSeries) "series" else "movie", it.profile) }
        val statements =
            library.titles.flatMap { title ->
                title.episodes.flatMap { episode ->
                    listOfNotNull(
                        "INSERT INTO episode(title_id,episode_key,video_id,season,number,ordinal,released_at) VALUES(${title.id}," +
                            "'${episode.key}','x',${episode.season},${episode.number},${episode.ordinal},${episode.releasedAt})",
                        episode.reference?.let {
                            "INSERT INTO episode_ref VALUES(${title.id},'${episode.key}','imdb','tt1',1,$it,NULL)"
                        },
                    )
                } + listOfNotNull(title.hiddenAt?.let { "INSERT INTO cw_hidden VALUES(${title.id},$it)" })
            } +
                library.plays.map {
                    "INSERT INTO play(id,profile_id,title_id,episode_key,season,number,played_at,time_kind,origin,created_at,removed_at) " +
                        "VALUES(${it.id},${it.title.profile},${it.title.id},'${it.key}',${it.season},${it.number},${it.at}," +
                        "'${it.timeKind}','trakt',1,${if (it.isRemoved) 5 else null})"
                } + library.positions.map { "INSERT INTO position VALUES(${it.title.id},'${it.key}',1,2,${it.updatedAt})" }
        sql(*statements.toTypedArray())
    }

    private companion object {
        const val ROUNDS = 60

        /** Few different times, so that equal ones are common. */
        val TIMES = 1L..80L
    }
}

private fun Random.nextLong(range: LongRange) = nextLong(range.first, range.last + 1)
