package app.dodora.dodostream.core.data.testing

import app.dodora.dodostream.core.model.sync.TrackingService
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import kotlin.time.Instant

/** Something Simkl knows. An anime is one entry per broadcast block. */
data class SimklTitle(
    val simkl: Long,
    /** `movies`, `shows` or `anime`. */
    val type: String,
    val name: String,
    val year: Int,
    val ids: Map<String, String>,
    /** The number of episodes by season. */
    val seasons: Map<Int, Int> = emptyMap(),
    val animeType: String? = null,
    /** The season of the show at TVDB that this block is. */
    val showSeason: Int? = null,
) {
    val isFilm get() = type == "movies" || animeType == "movie"
}

/**
 * Simkl as its contracts of autumn 2026 (AUTH V2) describe it, with the properties that hurt: one entry per title and no
 * repeats, removing a title takes its status along, no list of deletions, one write at a time, and a small daily allowance.
 */
class FakeSimkl(
    nowMillis: () -> Long,
    elapsedMillis: () -> Long,
) : FakeService(TrackingService.Simkl, setOf("api.simkl.com"), nowMillis, elapsedMillis) {
    data class Entry(
        val status: String,
        val addedAt: Long,
        /** The time of every watched episode, null if nobody knows it. A film has the one episode 1 to 1. */
        val watched: Map<Pair<Int, Int>, Long?> = emptyMap(),
        /** Marked as a whole at this time, so no single episode was recorded. */
        val completedAt: Long? = null,
        val changedAt: Long,
    )

    /** Movies and series are those of [LineUps]; the last series is an anime in two blocks, with a film and an extra. */
    val titles =
        (1..LineUps.MOVIES).map {
            SimklTitle(10_000L + it, "movies", "Movie $it", 2000 + it % 25, mapOf("imdb" to LineUps.movieId(it), "tmdb" to "${5_000 + it}"))
        } +
            (1 until LineUps.SERIES).map {
                val ids = mapOf("imdb" to LineUps.seriesId(it), "tmdb" to "${7_000 + it}")
                SimklTitle(20_000L + it, "shows", "Series $it", 2010 + it, ids, mapOf(0 to 1, 1 to 3, 2 to 3))
            } +
            listOf(
                SimklTitle(30_001, "anime", "Anime", 2014, block(1) + show, mapOf(0 to 1, 1 to 3), "tv", showSeason = 1),
                SimklTitle(30_002, "anime", "Anime 2", 2016, block(2) + show, mapOf(1 to 3), "tv", showSeason = 2),
                SimklTitle(30_003, "anime", "Anime: The Film", 2018, block(3) + ("tvdb" to PARENT_TVDB), mapOf(1 to 1), "movie"),
                SimklTitle(30_004, "anime", "Anime: Extras", 2019, block(4) + ("tvdb" to PARENT_TVDB), mapOf(1 to 2), "ova"),
            )

    fun movie(number: Int) = titles[number - 1]

    fun series(number: Int) = titles.first { it.name == "Series $number" }

    /** 1 and 2 are the blocks of one show, 3 is a film, 4 an extra. */
    fun anime(number: Int) = titles.first { it.simkl == 30_000L + number }

    var library = mapOf<SimklTitle, Entry>()
        private set

    /** What was reported as playing or paused. */
    val scrobbles = mutableListOf<String>()

    var userName = "robot"
    var userId = 77L
    var scope = "media:read media:write"

    /** More entries than this are refused in one answer. */
    var mostItems = Int.MAX_VALUE

    /** Requests a free account may send per day. */
    var allowance = 500

    /** Reads show the state of an earlier moment, as behind a cache. */
    var isFrozen = false
        set(value) {
            field = value
            shown = Shown(library, times.toMap())
        }

    private class Shown(
        val library: Map<SimklTitle, Entry>,
        val times: Map<String, Long>,
    )

    private var shown = Shown(library, emptyMap())
    private val visible get() = if (isFrozen) shown.library else library

    /** Every time of the activities, as `anime.watching`. */
    private val times = mutableMapOf<String, Long>()
    private var lastMove = 0L

    private class SignIn(
        var access: String,
        val refresh: String,
        var until: Long,
    )

    private var tokens = 0
    private val signIns = mutableListOf<SignIn>()

    /** What the user did with the code at the website. Simkl does not tell when they decline. */
    enum class CodeState { Open, Accepted, Used }

    var code = CodeState.Open

    // The user's other apps

    fun watch(
        title: SimklTitle,
        season: Int = 1,
        number: Int = 1,
        at: Long? = nowMillis(),
    ) = synchronized(this) {
        val old = library[title]
        // A free account keeps the first viewing.
        if (old?.watched?.containsKey(season to number) == true) return@synchronized
        val watched = old?.watched.orEmpty() + ((season to number) to at)
        put(title, statusOf(title, watched, old?.completedAt), watched, old?.completedAt)
    }

    /** "Mark as completed" for a whole show. */
    fun complete(
        title: SimklTitle,
        at: Long = nowMillis(),
    ) = synchronized(this) { put(title, "completed", library[title]?.watched.orEmpty(), completedAt = at) }

    fun unwatch(
        title: SimklTitle,
        season: Int = 1,
        number: Int = 1,
    ) = synchronized(this) {
        val old = library[title] ?: return@synchronized
        val left = old.allWatched(title) - (season to number)
        if (left.size < old.allWatched(title).size) put(title, if (old.status == "completed") "watching" else old.status, left, null)
    }

    fun list(
        title: SimklTitle,
        status: String = "plantowatch",
    ) = synchronized(this) { put(title, status, library[title]?.watched.orEmpty(), library[title]?.completedAt) }

    fun remove(title: SimklTitle) =
        synchronized(this) {
            if (title !in library) return@synchronized
            library = library - title
            moved(title.type, "removed_from_list")
        }

    fun clear() = library.keys.forEach(::remove)

    /** A rating moves the times, but nothing the app keeps. */
    fun rate(title: SimklTitle) = synchronized(this) { moved(title.type, "rated_at") }

    fun withdrawAccess() = signIns.clear()

    fun expireAccess() = signIns.forEach { it.until = 0 }

    private fun put(
        title: SimklTitle,
        status: String,
        watched: Map<Pair<Int, Int>, Long?>,
        completedAt: Long?,
    ) {
        val time = moved(title.type, status)
        library = library + (title to Entry(status, library[title]?.addedAt ?: nowMillis(), watched, completedAt, time))
    }

    private fun statusOf(
        title: SimklTitle,
        watched: Map<Pair<Int, Int>, Long?>,
        completedAt: Long?,
    ): String {
        val regular = if (title.type == "movies") 1 else title.seasons.filterKeys { it > 0 }.values.sum()
        return if (completedAt != null || watched.keys.count { it.first > 0 } >= regular) "completed" else "watching"
    }

    private fun Entry.allWatched(title: SimklTitle): Map<Pair<Int, Int>, Long?> {
        if (completedAt == null) return watched
        val all = title.seasons.filterKeys { it > 0 }.flatMap { (season, count) -> (1..count).map { season to it } }
        return all.associateWith { completedAt } + watched
    }

    /** The `all` of the activities. */
    val lastActivity get() = synchronized(this) { times["all"]?.let(::time) }

    /** Whole seconds, as Simkl counts. Never the same twice, although the clock of a test may stand still. */
    private fun moved(
        type: String,
        what: String,
    ): Long {
        val now = maxOf(nowMillis() / 1_000 * 1_000, lastMove + 1_000)
        lastMove = now
        val block = if (type == "shows") "tv_shows" else type
        listOf("$block.$what", "$block.all", "all").forEach { times[it] = now }
        return now
    }

    // The server

    private var lastWrite: Long? = null
    private val lastReads = ArrayDeque<Long>()
    private var day = 0L
    private var today = 0

    /** The most requests on one day. */
    var busiestDay = 0
        private set

    override fun reply(call: ServiceCall): ServiceReply {
        val names = listOf("client_id", "app-name", "app-version")
        val isAuth = call.path.startsWith("/oauth2/")
        if (names.any { call.query(it).isNullOrEmpty() } ||
            call.headers["User-Agent"].isNullOrEmpty()
        ) {
            return error(412, "client_id_failed")
        }
        if (isAuth) return authorize(call)
        if (call.token == null) return error(401, "user_token_required")
        if (signIns.none { it.access == call.token && nowMillis() < it.until }) return error(401, "user_token_failed")
        limit(call)?.let { return it }
        return if (call.method == "GET") read(call) else write(call)
    }

    private fun limit(call: ServiceCall): ServiceReply? {
        val now = elapsedMillis()
        (nowMillis() / DAY).let {
            if (it != day) today = 0
            day = it
        }
        if (++today > allowance) return refuse("user_limit_exceeded", (DAY - nowMillis() % DAY) / 1_000)
        busiestDay = maxOf(busiestDay, today)
        val isTooFast =
            if (call.method == "GET") {
                while (lastReads.isNotEmpty() && lastReads.first() <= now - 1_000) lastReads.removeFirst()
                (lastReads.size >= READS_PER_SECOND).also { if (!it) lastReads += now }
            } else {
                (lastWrite?.let { now - it < 1_000 } == true).also { if (!it) lastWrite = now }
            }
        return if (isTooFast) refuse("rate_limit", 1) else null
    }

    private fun refuse(
        error: String,
        wait: Long,
    ): ServiceReply {
        refusals++
        return ServiceReply(429, """{"error":"$error","code":429}""", mapOf("Retry-After" to wait.toString()))
    }

    private fun error(
        status: Int,
        name: String,
    ) = ServiceReply(status, """{"error":"$name","code":$status,"message":"For people only"}""")

    private fun authorize(call: ServiceCall): ServiceReply {
        if (call.form["client_id"].isNullOrEmpty()) return error(401, "invalid_client")
        return when (call.path) {
            "/oauth2/device" -> {
                json {
                    put("device_code", "device-secret")
                    put("user_code", "BDWP-HQPK")
                    put("verification_uri", "https://simkl.com/pin")
                    put("verification_uri_complete", "https://simkl.com/pin?user_code=BDWP-HQPK")
                    put("expires_in", 900)
                    put("interval", 5)
                }
            }

            "/oauth2/token" -> {
                if (call.form["grant_type"] == "refresh_token") {
                    val old = signIns.find { it.refresh == call.form["refresh_token"] } ?: return error(400, "invalid_grant")
                    // The refresh token stays, the access token does not.
                    old.access = "simkl-access-${++tokens}"
                    old.until = nowMillis() + 7 * DAY
                    tokensOf(old)
                } else {
                    when (code) {
                        CodeState.Open -> {
                            error(400, "authorization_pending")
                        }

                        CodeState.Used -> {
                            error(400, "invalid_grant")
                        }

                        CodeState.Accepted -> {
                            code = CodeState.Used
                            tokens++
                            tokensOf(SignIn("simkl-access-$tokens", "simkl-refresh-$tokens", nowMillis() + 7 * DAY).also { signIns += it })
                        }
                    }
                }
            }

            "/oauth2/revoke" -> {
                signIns.removeAll { it.access == call.form["token"] || it.refresh == call.form["token"] }
                ServiceReply(200, "{}")
            }

            else -> {
                error(404, "url_failed")
            }
        }
    }

    private fun tokensOf(signIn: SignIn) =
        json {
            put("access_token", signIn.access)
            put("token_type", "Bearer")
            put("expires_in", 7 * DAY / 1_000)
            put("refresh_token", signIn.refresh)
            put("scope", scope)
        }

    private fun read(call: ServiceCall): ServiceReply {
        val parts = call.path.removePrefix("/").split("/")
        return when {
            call.path == "/users/settings" -> {
                json {
                    putJsonObject("user") { put("name", userName) }
                    putJsonObject("account") {
                        put("id", userId)
                        put("type", "free")
                    }
                }
            }

            call.path == "/sync/activities" -> {
                val seen = if (isFrozen) shown.times else times
                json {
                    put("all", seen["all"]?.let(::time))
                    listOf("tv_shows", "anime", "movies").forEach { block ->
                        putJsonObject(block) {
                            (STATUSES + "all" + "rated_at" + "removed_from_list").forEach { put(it, seen["$block.$it"]?.let(::time)) }
                        }
                    }
                }
            }

            parts.take(2) == listOf("sync", "all-items") -> {
                items(call, parts.getOrNull(2), parts.getOrNull(3))
            }

            else -> {
                error(404, "url_failed")
            }
        }
    }

    private fun items(
        call: ServiceCall,
        type: String?,
        status: String?,
    ): ServiceReply {
        val since = call.query("date_from")?.let { Instant.parse(it).toEpochMilliseconds() }
        val found =
            visible.entries.filter { (title, entry) ->
                (type == null || title.type == type) && (status == null || entry.status == status) &&
                    // Without the second itself.
                    (since == null || entry.changedAt > since)
            }
        val onlyIds = call.query("extended") == "simkl_ids_only"
        if (found.size > if (onlyIds) mostItems.toLong() * 3 else mostItems.toLong()) return error(400, "max_items")
        return json {
            found.groupBy { it.key.type }.forEach { (kind, entries) ->
                putJsonArray(kind) {
                    entries.forEach { (title, entry) ->
                        addJsonObject {
                            if (!onlyIds) describe(call, title, entry)
                            putJsonObject(if (kind == "movies") "movie" else "show") {
                                if (!onlyIds) {
                                    put("title", title.name)
                                    put("year", title.year)
                                }
                                putJsonObject("ids") {
                                    put("simkl", title.simkl)
                                    put("slug", title.name.lowercase().replace(' ', '-'))
                                    if (!onlyIds) title.ids.forEach { (source, value) -> put(source, value) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun JsonObjectBuilder.describe(
        call: ServiceCall,
        title: SimklTitle,
        entry: Entry,
    ) {
        val watched = entry.allWatched(title)
        put("added_to_watchlist_at", time(entry.addedAt))
        put("last_watched_at", if (watched.isEmpty()) null else time(watched.values.maxOf { it ?: LONG_AGO }))
        put("status", entry.status)
        title.animeType?.let { put("anime_type", it) }
        if (title.type == "movies" || call.query("extended")?.startsWith("full") != true) return
        val told =
            when {
                call.query("include_all_episodes") == "yes" -> watched
                call.query("include_all_episodes") == "original" || entry.status !in listOf("completed", "dropped") -> entry.watched
                else -> emptyMap()
            }
        putJsonArray("seasons") {
            told.entries.groupBy { it.key.first }.forEach { (season, episodes) ->
                addJsonObject {
                    put("number", season)
                    putJsonArray("episodes") {
                        episodes.forEach { (place, at) ->
                            addJsonObject {
                                put("number", place.second)
                                if (call.query("episode_watched_at") == "yes") put("watched_at", time(at ?: LONG_AGO))
                                if (title.showSeason != null && season > 0 && "full_anime_seasons" in call.query("extended").orEmpty()) {
                                    putJsonObject("tvdb") {
                                        put("season", title.showSeason)
                                        put("episode", place.second)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun write(call: ServiceCall): ServiceReply =
        when (call.path) {
            "/sync/history" -> {
                change(call, "added") { title, episode, item ->
                    // Without a season Simkl marks everything, which the app must never ask for.
                    check(title.type == "movies" || episode != null || title.isFilm) { "marks the whole show" }
                    val at =
                        item["watched_at"]?.jsonPrimitive?.contentOrNull?.let { Instant.parse(it).toEpochMilliseconds() } ?: nowMillis()
                    val (season, number) = episode ?: (1 to 1)
                    watch(title, season, number, at.takeIf { it != LONG_AGO })
                }
            }

            "/sync/history/remove" -> {
                change(call, "deleted") { title, episode, _ ->
                    if (episode == null) remove(title) else unwatch(title, episode.first, episode.second)
                }
            }

            "/sync/add-to-list" -> {
                val items = TYPES.flatMap { call.json[it]?.jsonArray.orEmpty() }
                if (items.any { it.jsonObject["to"] == null }) {
                    error(400, "empty_field")
                } else {
                    change(call, "added") { title, _, item -> list(title, item.getValue("to").jsonPrimitive.content) }
                }
            }

            "/scrobble/start", "/scrobble/pause" -> {
                val (kind, target) = call.json.entries.first { it.key in listOf("movie", "show", "anime") }
                val episode = call.json["episode"]?.jsonObject
                val season = episode?.get("season")?.jsonPrimitive?.int
                val title = find(target.jsonObject, isMovie = kind == "movie", season = season.takeIf { kind == "show" })
                if (title == null) {
                    error(404, "id_err")
                } else {
                    val place = episode?.let { " ${season ?: 1}x${it["number"]}" }.orEmpty()
                    val progress =
                        call.json
                            .getValue("progress")
                            .jsonPrimitive.content
                            .toDouble()
                            .toInt()
                    scrobbles += "${call.path.substringAfterLast('/')} ${title.name}$place $progress"
                    if (call.query("min_progress") != "100") error(400, "wrong_parameter") else ServiceReply(201, "{}")
                }
            }

            else -> {
                error(404, "url_failed")
            }
        }

    /** Applies [act] to every title or episode of the body and names those nobody knows, repeating what was sent. */
    private fun change(
        call: ServiceCall,
        verb: String,
        act: (SimklTitle, Pair<Int, Int>?, JsonObject) -> Unit,
    ): ServiceReply {
        val movies = mutableListOf<JsonElement>()
        val shows = mutableListOf<JsonElement>()
        val episodes = mutableListOf<JsonElement>()
        var done = 0
        TYPES.forEach { type ->
            call.json[type]?.jsonArray.orEmpty().map { it.jsonObject }.forEach { item ->
                val seasons = item["seasons"]?.jsonArray.orEmpty().map { it.jsonObject }
                val places =
                    seasons.flatMap { season ->
                        val number = season.getValue("number").jsonPrimitive.int
                        season.getValue("episodes").jsonArray.map { number to it.jsonObject }
                    }
                if (places.isEmpty()) {
                    val title = find(item, type == "movies", season = null)
                    if (title == null) (if (type == "movies") movies else shows) += item else act(title, null, item).also { done++ }
                }
                places.forEach { (season, episode) ->
                    val byShow = item["use_tvdb_anime_seasons"]?.jsonPrimitive?.contentOrNull == "true"
                    val title = find(item, type == "movies", season.takeIf { byShow })
                    val number = episode.getValue("number").jsonPrimitive.int
                    val own = if (byShow && title?.showSeason != null) 1 else season
                    when {
                        title == null -> {
                            shows += item
                        }

                        number !in 1..(title.seasons[own] ?: 0) -> {
                            episodes +=
                                buildJsonObject {
                                    put("ids", item.getValue("ids"))
                                    putJsonArray("seasons") {
                                        addJsonObject {
                                            put("number", season)
                                            put("episodes", JsonArray(listOf(episode)))
                                        }
                                    }
                                }
                        }

                        else -> {
                            act(title, own to number, episode).also { done++ }
                        }
                    }
                }
            }
        }
        val body =
            buildJsonObject {
                putJsonObject(verb) { put("episodes", done) }
                putJsonObject("not_found") {
                    put("movies", JsonArray(movies))
                    put("shows", JsonArray(shows.distinct()))
                    put("episodes", JsonArray(episodes))
                }
            }
        return ServiceReply(201, body.toString())
    }

    /** The IDs of a show stand for all its blocks; [season] tells which one is meant. */
    private fun find(
        item: JsonObject,
        isMovie: Boolean,
        season: Int?,
    ): SimklTitle? {
        val ids = item.getValue("ids").jsonObject.mapValues { (it.value as JsonPrimitive).content }
        val group = titles.filter { if (isMovie) it.isFilm else it.type != "movies" }
        ids["simkl"]?.let { wanted -> return titles.find { it.simkl.toString() == wanted } }
        val matches = ids.firstNotNullOfOrNull { (source, value) -> group.filter { it.ids[source] == value }.ifEmpty { null } }.orEmpty()
        return if (season == null ||
            matches.none { it.showSeason != null }
        ) {
            matches.firstOrNull()
        } else {
            matches.find { it.showSeason == season }
        }
    }

    private fun json(describe: JsonObjectBuilder.() -> Unit) = ServiceReply(200, buildJsonObject(describe).toString())

    private fun time(millis: Long) = Instant.fromEpochMilliseconds(millis).toString()

    private companion object {
        const val DAY = 24 * 60 * 60_000L
        const val READS_PER_SECOND = 10

        /** What Simkl writes for a time nobody knows. */
        const val LONG_AGO = 1_000L
        const val PARENT_TVDB = "267440"
        val TYPES = listOf("movies", "shows", "anime")
        val STATUSES = listOf("plantowatch", "watching", "completed", "hold", "dropped")
        val show = mapOf("imdb" to LineUps.seriesId(LineUps.SERIES), "tvdb" to PARENT_TVDB)

        fun block(number: Int) = mapOf("mal" to "${400 + number}", "kitsu" to "${600 + number}")
    }
}
