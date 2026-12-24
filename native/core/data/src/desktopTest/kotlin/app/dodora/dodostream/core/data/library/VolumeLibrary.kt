package app.dodora.dodostream.core.data.library

import app.cash.sqldelight.db.SqlDriver
import kotlin.random.Random
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

/**
 * A library after many years: [PLAYS] viewings and [TITLES] titles in profile 1, and two smaller profiles beside it. The
 * same [seed] always gives the same rows. [now] is the time at which the library is looked at.
 */
class VolumeLibrary(
    private val now: Long,
    seed: Int = 7,
) {
    data class Title(
        val id: Long,
        val profile: Long,
        val kind: String,
        val name: String,
        val episodes: List<Episode>,
    ) {
        /** Neighbouring titles share a show, as the parts of an anime do. The other half names none. */
        val show = if (id % 4 < 2) "tt${id / 4}" else null
    }

    data class Episode(
        val season: Int,
        val number: Int,
        val releasedAt: Long,
    ) {
        val key = "s${season}e$number"
    }

    /** [episode] is null for a movie. */
    data class Play(
        val title: Title,
        val episode: Episode?,
        val at: Long,
        val timeKind: String,
        val removedAt: Long? = null,
    )

    data class Position(
        val title: Title,
        val episode: Episode?,
        val updatedAt: Long,
    )

    private val random = Random(seed)
    val titles = mutableListOf<Title>()
    val plays = mutableListOf<Play>()
    val positions = mutableListOf<Position>()

    /** Title and time of the addition, for My List of the title's profile. */
    val listed = mutableListOf<Pair<Title, Long>>()
    val hidden = mutableListOf<Pair<Title, Long>>()

    init {
        addProfile(1, movies = 600, series = 380, channels = 20, viewings = PLAYS)
        addProfile(2, movies = 100, series = 95, channels = 5, viewings = 5_000)
        addProfile(3, movies = 100, series = 95, channels = 5, viewings = 5_000)
    }

    private fun addProfile(
        profile: Long,
        movies: Int,
        series: Int,
        channels: Int,
        viewings: Int,
    ) {
        val kinds = List(movies) { "movie" } + List(series) { "series" } + List(channels) { "channel" }
        val added =
            kinds.shuffled(random).map { kind ->
                val name = List(random.nextInt(1, 4)) { WORDS.random(random) }.joinToString(" ")
                val episodes = if (kind == "series") episodes() else emptyList()
                Title(titles.size + 1L, profile, kind, name, episodes).also { titles += it }
            }
        val watchable = added.filter { it.kind != "channel" }

        val first = watchable.flatMap { firstViewing(it) }
        check(first.size < viewings) { "${first.size} first viewings leave no room for repeats" }
        val watched = first.groupBy { it.title }
        val repeats =
            generateSequence { watched.values.random(random) }
                .flatMap { repeat(it) }
                .take(viewings - first.size)
                .toList()
        val all = first + repeats
        plays += all
        // Viewings the user removed are still there for 90 days.
        plays += all.shuffled(random).take(viewings / 40).map { it.copy(removedAt = now - random.nextLong(80.days.inWholeMilliseconds)) }

        watchable.shuffled(random).take(watchable.size / 7).forEach { title -> addPosition(title, watched[title].orEmpty()) }
        added.shuffled(random).take(added.size / 3).forEach { listed += it to pastTime() }
        watched.keys
            .shuffled(random)
            .take(added.size / 15)
            .forEach { hidden += it to pastTime() }
    }

    private fun episodes(): List<Episode> {
        // A few shows run for decades and hold half of all episodes.
        val count = if (random.nextInt(19) == 0) random.nextInt(300, 700) else random.nextInt(6, 60)
        val seasonLength = random.nextInt(6, 25)
        val isRunning = random.nextInt(4) == 0
        val finale = if (isRunning) now + random.nextInt(1, 4) * WEEK - 1 else pastTime()
        val regular = List(count) { Episode(it / seasonLength + 1, it % seasonLength + 1, finale - (count - 1 - it) * WEEK) }
        // Specials come last in the order of the source.
        val specials = if (random.nextInt(4) == 0) List(random.nextInt(1, 6)) { Episode(0, it + 1, finale - it * WEEK) } else emptyList()
        return regular + specials
    }

    /** One title is finished, the next one given up halfway, another one never started. */
    private fun firstViewing(title: Title): List<Play> {
        val seen: List<Episode?> =
            if (title.kind == "movie") {
                listOf(null).filter { random.nextInt(8) > 0 }
            } else {
                val released = title.episodes.filter { it.releasedAt <= now }
                when (random.nextInt(10)) {
                    0 -> {
                        emptyList()
                    }

                    in 1..3 -> {
                        released
                    }

                    // The last viewing was a special, so the next episode follows an earlier one.
                    4 -> {
                        released.filter { it.season != 0 }.let { it.take(random.nextInt(it.size) + 1) } +
                            released.filter { it.season == 0 }
                    }

                    else -> {
                        released.take(random.nextInt(released.size + 1))
                    }
                }
            }
        return viewings(title, seen, start = pastTime())
    }

    /** A season or a movie once more. */
    private fun repeat(before: List<Play>): List<Play> {
        val season = before.random(random).episode?.season
        val again = before.filter { it.episode?.season == season }
        return viewings(before.first().title, again.map { it.episode }, start = again.last().at + 1.days.inWholeMilliseconds)
    }

    private fun viewings(
        title: Title,
        episodes: List<Episode?>,
        start: Long,
    ): List<Play> {
        // Imports without a real time give all episodes the same one.
        val timeKind = listOf("bulk", "unknown").random(random).takeIf { random.nextInt(5) == 0 } ?: "exact"
        val step =
            if (timeKind ==
                "exact"
            ) {
                minOf(random.nextInt(1, 72).hours.inWholeMilliseconds, (now - start) / (episodes.size + 1))
            } else {
                0
            }
        return episodes.mapIndexed { index, episode -> Play(title, episode, minOf(start + index * step.coerceAtLeast(0), now), timeKind) }
    }

    private fun addPosition(
        title: Title,
        before: List<Play>,
    ) {
        val last = before.lastOrNull()
        val next = title.episodes.getOrNull(title.episodes.indexOf(last?.episode) + 1) ?: title.episodes.firstOrNull()
        // Every tenth one was overtaken by a viewing on another device.
        val isOutdated = last != null && random.nextInt(10) == 0
        positions +=
            if (isOutdated) {
                Position(title, last.episode, last.at)
            } else {
                Position(title, next, updatedAt = (last?.at ?: pastTime()) + 5.minutes.inWholeMilliseconds)
            }
    }

    /** Within the last ten years. */
    private fun pastTime() = now - random.nextLong(1.days.inWholeMilliseconds, TEN_YEARS)

    /** Writes everything into an empty database. Call it inside a transaction. */
    fun writeTo(driver: SqlDriver) {
        titles.map { it.profile }.distinct().forEach {
            driver.insert("profile(id,name,avatar,sort_order,created_at,last_used_at)", it, "Profile $it", "fox", it, 1L, 1L)
            driver.insert("user_list(id,profile_id,kind)", it, it, "my_list")
        }
        titles.forEach { driver.write(it) }
        plays.forEach { play ->
            driver.insert(
                "play(profile_id,title_id,episode_key,season,number,played_at,time_kind,origin,created_at,removed_at)",
                play.title.profile,
                play.title.id,
                play.episode?.key.orEmpty(),
                play.episode?.season,
                play.episode?.number,
                play.at,
                play.timeKind,
                "trakt",
                play.at,
                play.removedAt,
            )
        }
        positions.forEach {
            driver.insert(
                "position(title_id,episode_key,position_ms,duration_ms,updated_at)",
                it.title.id,
                it.episode?.key.orEmpty(),
                900_000,
                2_700_000,
                it.updatedAt,
            )
        }
        listed.forEach { (title, at) ->
            driver.insert("user_list_item(profile_id,list_id,title_id,added_at)", title.profile, title.profile, title.id, at)
        }
        hidden.forEach { (title, at) -> driver.insert("cw_hidden(title_id,hidden_at)", title.id, at) }
    }

    private fun SqlDriver.write(title: Title) {
        val imdb = "tt${10_000_000 + title.id}"
        val image = "https://images.example/$imdb"
        insert(
            "title(id,profile_id,kind,type,content_id,name,search_name,year,runtime_ms,ended,poster,background,logo,refresh_at,created_at)",
            title.id,
            title.profile,
            title.kind,
            title.kind,
            imdb,
            title.name,
            title.name.lowercase(),
            2000 + title.id % 26,
            2_700_000,
            title.id % 2,
            "$image/poster/medium.jpg",
            "$image/background/medium.jpg",
            "$image/logo/medium.png",
            // One in five waits for a refresh.
            if (title.id % 5 == 0L) 0L else now + title.id,
            1L,
        )
        listOf("addon" to imdb, "imdb" to imdb, "tmdb" to "${title.id}").forEach { (source, value) ->
            insert("title_alias(profile_id,kind,source,value,title_id)", title.profile, title.kind, source, value, title.id)
        }
        title.episodes.forEachIndexed { ordinal, episode ->
            insert(
                "episode(title_id,episode_key,video_id,season,number,ordinal,name,released_at,image,runtime_ms)",
                title.id,
                episode.key,
                "$imdb:${episode.season}:${episode.number}",
                episode.season,
                episode.number,
                ordinal,
                "Episode ${episode.number} of ${title.name}",
                episode.releasedAt,
                "$image/${episode.key}/w780.jpg",
                2_700_000,
            )
            if (title.show != null) {
                insert(
                    "episode_ref(title_id,episode_key,source,series,season,number,external_id)",
                    title.id,
                    episode.key,
                    "imdb",
                    title.show,
                    episode.season,
                    episode.number,
                    "${title.show}-${episode.key}",
                )
            }
        }
    }

    companion object {
        const val PLAYS = 20_000
        const val TITLES = 1_000
        private val WEEK = 7.days.inWholeMilliseconds
        private val TEN_YEARS = 3650.days.inWholeMilliseconds
        private val WORDS =
            listOf("North", "Harbor", "Silent", "Meridian", "Winter", "Lantern", "River", "Glass", "Station", "Orchard", "Signal", "Ash") +
                listOf("Paper", "Tide", "Hollow", "Summer", "Copper", "Night", "Garden", "Border", "Echo", "Mountain", "Letter", "Zenith")
    }
}

/** [into] names the table and its columns, like `profile(id,name)`. */
private fun SqlDriver.insert(
    into: String,
    vararg values: Any?,
) = execute(null, "INSERT INTO $into VALUES(${values.joinToString(",") { "?" }})", values.size) {
    values.forEachIndexed { index, value ->
        when (value) {
            null -> bindString(index, null)
            is String -> bindString(index, value)
            else -> bindLong(index, (value as Number).toLong())
        }
    }
}
