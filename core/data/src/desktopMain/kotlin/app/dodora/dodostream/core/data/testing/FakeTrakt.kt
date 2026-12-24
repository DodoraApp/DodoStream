package app.dodora.dodostream.core.data.testing

import app.dodora.dodostream.core.model.sync.TrackingService
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import kotlin.time.Instant

/** Something Trakt knows. It knows the cast of [LineUps]. */
data class TraktTitle(
    val trakt: Long,
    val isMovie: Boolean,
    val name: String,
    val year: Int,
    val imdb: String,
    val tmdb: Long,
    /** The number of episodes by season. */
    val seasons: Map<Int, Int> = emptyMap(),
)

/**
 * Trakt as a free account showed it in December 2026, see `docs/architecture/api-limits.md`, with the properties that hurt: it
 * keeps one viewing of an episode and overwrites its time, cuts times to the minute, does not say which entry it made,
 * tidies the watchlist, and its pages are shorter than asked for. An account with [isVip] follows the contracts alone.
 */
class FakeTrakt(
    nowMillis: () -> Long,
    elapsedMillis: () -> Long,
) : FakeService(TrackingService.Trakt, setOf("api.trakt.tv", "auth.trakt.tv"), nowMillis, elapsedMillis) {
    data class Play(
        val id: Long,
        val title: TraktTitle,
        val season: Int?,
        val number: Int?,
        /** Null if the time was sent as unknown. */
        val at: Long?,
    )

    val titles =
        (1..LineUps.MOVIES).map { TraktTitle(1_000L + it, true, "Movie $it", 2000 + it % 25, LineUps.movieId(it), 5_000L + it) } +
            (1..LineUps.SERIES).map {
                TraktTitle(3_000L + it, false, "Series $it", 2010 + it, LineUps.seriesId(it), 7_000L + it, mapOf(0 to 1, 1 to 3, 2 to 3))
            }

    fun movie(number: Int) = titles[number - 1]

    fun series(number: Int) = titles[LineUps.MOVIES + number - 1]

    var history = listOf<Play>()
        private set

    /** The listed titles and since when. */
    var watchlist = mapOf<TraktTitle, Long>()
        private set

    /** What was reported as playing or paused. */
    val scrobbles = mutableListOf<String>()

    var userName = "robot"
    var userId = "a1b2"
    var watchlistLimit = Int.MAX_VALUE

    /** Only such an account keeps every viewing of the same episode. */
    var isVip = false

    /** Whether deleting a single viewing moves the activity times. It does, but nobody promises it. */
    var tellsOfDeletions = true

    /** Whether an answer says how many pages there are. The contracts leave it open. */
    var countsPages = true

    /** Reads show the state of an earlier moment, as behind a cache. */
    var isFrozen = false
        set(value) {
            field = value
            shownHistory = history
            shownWatchlist = watchlist
        }
    private var shownHistory = history
    private var shownWatchlist = watchlist
    private val visibleHistory get() = if (isFrozen) shownHistory else history
    private val visibleWatchlist get() = if (isFrozen) shownWatchlist else watchlist

    private val updated = mutableMapOf<TraktTitle, Long>()
    private var nextId = 9_007_199_254L
    private var tick = 0L
    private var moviesWatched = 0L
    private var episodesWatched = 0L
    private var listed = 0L

    /** Several devices use one account, each with its own sign-in. */
    private class SignIn(
        val access: String,
        val refresh: String,
        var until: Long,
    )

    private var tokens = 0
    private val signIns = mutableListOf<SignIn>()

    /** What the user did with the code at the website. */
    enum class CodeState { Open, Accepted, Declined, Used }

    var code = CodeState.Open

    // The user's other apps

    fun watch(
        title: TraktTitle,
        season: Int? = null,
        number: Int? = null,
        at: Long?,
    ): Play =
        synchronized(this) {
            // Full minutes, and nothing in the future.
            val time = at?.let { minOf(it, nowMillis()) }?.let { it - it.mod(MINUTE) }
            val old = history.find { it.title == title && it.season == season && it.number == number }.takeIf { !isVip }
            val play = old?.copy(at = time) ?: Play(nextId++, title, season, number, time)
            history = history - setOfNotNull(old) + play
            moved(title)
            // Whatever is watched leaves the watchlist, a show with its first episode.
            if (title in watchlist) unlist(title)
            play
        }

    fun unwatch(play: Play) =
        synchronized(this) {
            history = history - play
            if (tellsOfDeletions) moved(play.title)
        }

    fun list(
        title: TraktTitle,
        at: Long = nowMillis(),
    ) = synchronized(this) {
        watchlist = watchlist + (title to (watchlist[title] ?: at))
        listed = stamp()
    }

    fun unlist(title: TraktTitle) =
        synchronized(this) {
            watchlist = watchlist - title
            listed = stamp()
        }

    fun clear() =
        synchronized(this) {
            history = emptyList()
            watchlist = emptyMap()
            moviesWatched = stamp()
            episodesWatched = stamp()
            listed = stamp()
        }

    /** The user withdrew the app's access at the website. */
    fun withdrawAccess() {
        signIns.clear()
    }

    fun expireAccess() {
        signIns.forEach { it.until = 0 }
    }

    private fun moved(title: TraktTitle) {
        updated[title] = stamp()
        if (title.isMovie) moviesWatched = stamp() else episodesWatched = stamp()
    }

    /** Never the same twice, although the clock of a test may stand still. */
    private fun stamp() = nowMillis() + ++tick

    // The server

    private var lastWrite: Long? = null
    private val lastReads = ArrayDeque<Long>()

    override fun reply(call: ServiceCall): ServiceReply {
        if (call.url.host == "auth.trakt.tv") return authorize(call)
        if (call.headers["trakt-api-version"] != "2" || call.headers["trakt-api-key"].isNullOrEmpty()) return ServiceReply(403)
        if (signIns.none { it.access == call.token && nowMillis() < it.until }) return ServiceReply(401)
        limit(call)?.let { return it }
        return if (call.method == "GET") read(call) else write(call)
    }

    private fun limit(call: ServiceCall): ServiceReply? {
        val now = elapsedMillis()
        val wait =
            if (call.method == "GET") {
                while (lastReads.isNotEmpty() && lastReads.first() <= now - READ_WINDOW) lastReads.removeFirst()
                if (lastReads.size < READS) null else (lastReads.first() + READ_WINDOW - now) / 1_000 + 1
            } else {
                lastWrite?.takeIf { now - it < 1_000 }?.let { 1L }
            }
        if (wait == null) {
            if (call.method == "GET") lastReads += now else lastWrite = now
            return null
        }
        refusals++
        return ServiceReply(429, headers = mapOf("Retry-After" to wait.toString()))
    }

    private fun authorize(call: ServiceCall): ServiceReply {
        if (call.json["client_id"] == null) return ServiceReply(401)
        return when (call.path) {
            "/oauth/device/code" -> {
                json {
                    put("device_code", "device-secret")
                    put("user_code", "5055CC52")
                    put("verification_url", "https://auth.trakt.tv/activate")
                    put("expires_in", 600)
                    put("interval", 5)
                }
            }

            "/oauth/device/token" -> {
                when (code) {
                    CodeState.Open -> ServiceReply(400)
                    CodeState.Declined -> ServiceReply(418)
                    CodeState.Used -> ServiceReply(409)
                    CodeState.Accepted -> newTokens().also { code = CodeState.Used }
                }
            }

            "/oauth/token" -> {
                val old = signIns.find { it.refresh == call.json["refresh_token"]?.jsonPrimitive?.content }
                if (signIns.remove(old)) newTokens() else ServiceReply(400, """{"error":"invalid_grant"}""")
            }

            "/oauth/revoke" -> {
                signIns.removeAll { it.access == call.json["token"]?.jsonPrimitive?.content }
                ServiceReply(200, "{}")
            }

            else -> {
                ServiceReply(404)
            }
        }
    }

    private fun newTokens(): ServiceReply {
        tokens++
        val signIn = SignIn("access-$tokens", "refresh-$tokens", nowMillis() + 7 * DAY).also { signIns += it }
        return json {
            put("access_token", signIn.access)
            put("token_type", "bearer")
            put("expires_in", 7 * DAY / 1_000)
            put("refresh_token", signIn.refresh)
            put("scope", "public")
            put("created_at", nowMillis() / 1_000)
        }
    }

    private fun read(call: ServiceCall): ServiceReply {
        val parts = call.path.removePrefix("/").split("/")
        return when {
            call.path == "/users/settings" -> {
                json {
                    putJsonObject("user") {
                        put("username", userName)
                        put("vip", isVip)
                        putJsonObject("ids") {
                            put("slug", userName)
                            put("uuid", userId)
                        }
                    }
                }
            }

            call.path == "/sync/last_activities" -> {
                json {
                    putJsonObject("movies") {
                        put("watched_at", time(moviesWatched))
                        put("watchlisted_at", time(listed))
                    }
                    putJsonObject("episodes") { put("watched_at", time(episodesWatched)) }
                    putJsonObject("shows") { put("watchlisted_at", time(listed)) }
                    putJsonObject("watchlist") { put("updated_at", time(listed)) }
                }
            }

            call.path == "/sync/watched/movies" -> {
                page(
                    call,
                    visibleHistory.filter { it.title.isMovie }.groupBy { it.title }.entries.toList(),
                    WATCHED_PAGE,
                ) { (title, plays) ->
                    putWatched(plays)
                    put("last_updated_at", time(updated.getValue(title)))
                    putJsonObject("movie") { describe(title) }
                }
            }

            call.path == "/sync/watched/shows" -> {
                page(
                    call,
                    visibleHistory.filter { !it.title.isMovie }.groupBy { it.title }.entries.toList(),
                    WATCHED_PAGE,
                ) { (title, plays) ->
                    putWatched(plays)
                    // Neither a deletion nor an older entry moves it.
                    put("last_updated_at", time(plays.maxOf { it.at ?: 0L }))
                    putJsonObject("show") { describe(title) }
                    if (call.query("extended") != "progress") return@page
                    putJsonArray("seasons") {
                        plays.groupBy { it.season }.forEach { (season, ofSeason) ->
                            addJsonObject {
                                put("number", season)
                                putJsonArray("episodes") {
                                    ofSeason.groupBy { it.number }.forEach { (number, ofEpisode) ->
                                        addJsonObject {
                                            put("number", number)
                                            putWatched(ofEpisode)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            parts.take(2) == listOf("sync", "history") -> {
                val ofType = visibleHistory.filter { parts.getOrNull(2) == null || it.title.isMovie == (parts[2] == "movies") }
                val wanted = ofType.filter { parts.getOrNull(3) == null || it.title.trakt.toString() == parts[3] }
                page(call, wanted.sortedWith(compareByDescending<Play> { it.at ?: 0L }.thenByDescending { it.id })) { play ->
                    put("id", play.id)
                    put("watched_at", time(play.at ?: 0L))
                    put("action", "watch")
                    put("type", if (play.title.isMovie) "movie" else "episode")
                    putJsonObject(if (play.title.isMovie) "movie" else "show") { describe(play.title) }
                    if (!play.title.isMovie) {
                        putJsonObject("episode") {
                            put("season", play.season)
                            put("number", play.number)
                        }
                    }
                }
            }

            parts.take(2) == listOf("sync", "watchlist") -> {
                page(call, visibleWatchlist.entries.filter { it.key.isMovie == (parts[2] == "movies") }) { (title, at) ->
                    put("listed_at", time(at))
                    put("type", if (title.isMovie) "movie" else "show")
                    putJsonObject(if (title.isMovie) "movie" else "show") { describe(title) }
                }
            }

            else -> {
                ServiceReply(404)
            }
        }
    }

    private fun JsonObjectBuilder.putWatched(plays: List<Play>) {
        put("plays", plays.size)
        put("last_watched_at", time(plays.maxOf { it.at ?: 0L }))
    }

    private fun JsonObjectBuilder.describe(title: TraktTitle) {
        put("title", title.name)
        put("year", title.year)
        putJsonObject("ids") {
            put("trakt", title.trakt)
            put("slug", title.name.lowercase().replace(' ', '-'))
            put("imdb", title.imdb)
            put("tmdb", title.tmdb)
        }
    }

    private fun <T> page(
        call: ServiceCall,
        items: List<T>,
        longest: Int = LONGEST_PAGE,
        describe: JsonObjectBuilder.(T) -> Unit,
    ): ServiceReply {
        val page = call.query("page")?.toInt() ?: 1
        val limit = minOf(call.query("limit")?.toInt() ?: 10, longest)
        val body = buildJsonArray { items.drop((page - 1) * limit).take(limit).forEach { item -> addJsonObject { describe(item) } } }
        val count = mapOf("X-Pagination-Page-Count" to ((items.size + limit - 1) / limit).toString()).takeIf { countsPages }.orEmpty()
        return ServiceReply(200, body.toString(), mapOf("X-Pagination-Page" to "$page", "X-Pagination-Limit" to "$limit") + count)
    }

    private fun write(call: ServiceCall): ServiceReply =
        when (call.path) {
            "/sync/history" -> {
                change(call, 201, "added") { title, season, number, item ->
                    val at = item["watched_at"]?.jsonPrimitive?.contentOrNull
                    watch(
                        title,
                        season,
                        number,
                        if (at ==
                            "unknown"
                        ) {
                            null
                        } else {
                            at?.let { Instant.parse(it).toEpochMilliseconds() } ?: nowMillis()
                        },
                    )
                }
            }

            "/sync/history/remove" -> {
                val ids = call.json["ids"]?.jsonArray.orEmpty().map { it.jsonPrimitive.long }
                val removed = history.filter { it.id in ids }
                removed.forEach(::unwatch)
                json { putJsonObject("deleted") { put("movies", removed.count { it.title.isMovie }) } }
            }

            "/sync/watchlist" -> {
                if (watchlist.size >=
                    watchlistLimit
                ) {
                    ServiceReply(420)
                } else {
                    change(call, 201, "added", wholeShows = true) { title, _, _, _ -> list(title) }
                }
            }

            "/sync/watchlist/remove" -> {
                change(call, 200, "deleted", wholeShows = true) { title, _, _, _ -> unlist(title) }
            }

            "/scrobble/start", "/scrobble/pause" -> {
                val target = call.json["movie"] ?: call.json["show"]
                val title = target?.let { find(it.jsonObject, isMovie = "movie" in call.json) }
                val progress = call.json.getValue("progress").jsonPrimitive.content
                val episode = call.json["episode"]?.jsonObject?.let { " ${it["season"]}x${it["number"]}" }.orEmpty()
                val percent = progress.toDouble()
                val isPause = call.path.endsWith("pause")
                if (title == null) {
                    ServiceReply(404)
                } else if (isPause && percent < 1) {
                    ServiceReply(422, """{"error":"progress_too_low"}""")
                } else if (isPause && percent >= 80) {
                    ServiceReply(422, """{"error":"progress_too_high"}""")
                } else {
                    scrobbles += "${call.path.substringAfterLast('/')} ${title.name}$episode ${percent.toInt()}"
                    ServiceReply(201, "{}")
                }
            }

            else -> {
                ServiceReply(404)
            }
        }

    private fun find(
        item: JsonObject,
        isMovie: Boolean,
    ): TraktTitle? {
        val ids = item["ids"]?.jsonObject ?: return null
        return titles.find { title ->
            title.isMovie == isMovie &&
                (
                    ids["trakt"]?.jsonPrimitive?.content == title.trakt.toString() ||
                        ids["imdb"]?.jsonPrimitive?.content == title.imdb ||
                        ids["tmdb"]?.jsonPrimitive?.content == title.tmdb.toString()
                )
        }
    }

    /** Does [act] for everything it finds and names the rest as Trakt does: a missing episode inside its show. */
    private fun change(
        call: ServiceCall,
        status: Int,
        name: String,
        wholeShows: Boolean = false,
        act: (TraktTitle, Int?, Int?, JsonObject) -> Unit,
    ): ServiceReply {
        val noMovies = mutableListOf<JsonElement>()
        val noShows = mutableListOf<JsonElement>()
        val noSeasons = mutableListOf<JsonElement>()
        val noEpisodes = mutableListOf<JsonElement>()
        var changed = 0
        call.json["movies"]?.jsonArray.orEmpty().map { it.jsonObject }.forEach { item ->
            val movie = find(item, isMovie = true)
            if (movie == null) noMovies += item else act(movie, null, null, item).also { changed++ }
        }
        call.json["shows"]?.jsonArray.orEmpty().map { it.jsonObject }.forEach { item ->
            val show = find(item, isMovie = false)
            when {
                show == null -> {
                    noShows += item
                }

                wholeShows -> {
                    act(show, null, null, item)
                    changed++
                }

                else -> {
                    item["seasons"]?.jsonArray.orEmpty().map { it.jsonObject }.forEach { season ->
                        val number = season.getValue("number").jsonPrimitive.int
                        if (number !in show.seasons) {
                            noSeasons += missing(item, number, null)
                            return@forEach
                        }
                        season.getValue("episodes").jsonArray.map { it.jsonObject }.forEach { episode ->
                            val episodeNumber = episode.getValue("number").jsonPrimitive.int
                            if (episodeNumber in 1..(show.seasons[number] ?: 0)) {
                                act(show, number, episodeNumber, episode)
                                changed++
                            } else {
                                noEpisodes += missing(item, number, episodeNumber)
                            }
                        }
                    }
                }
            }
        }
        return json(status) {
            putJsonObject(name) { put("movies", changed) }
            putJsonObject("not_found") {
                put("movies", JsonArray(noMovies))
                put("shows", JsonArray(noShows))
                put("seasons", JsonArray(noSeasons))
                put("episodes", JsonArray(noEpisodes))
            }
        }
    }

    private fun missing(
        show: JsonObject,
        season: Int,
        number: Int?,
    ) = buildJsonObject {
        put("ids", show.getValue("ids"))
        putJsonArray("seasons") {
            addJsonObject {
                put("number", season)
                if (number != null) putJsonArray("episodes") { addJsonObject { put("number", JsonPrimitive(number)) } }
            }
        }
    }

    private fun json(
        status: Int = 200,
        build: JsonObjectBuilder.() -> Unit,
    ) = ServiceReply(status, buildJsonObject(build).toString())

    private fun time(millis: Long): String =
        Instant.fromEpochMilliseconds(millis).toString().let {
            if ('.' in
                it
            ) {
                it
            } else {
                it.removeSuffix("Z") + ".000Z"
            }
        }

    private companion object {
        const val READS = 500
        const val READ_WINDOW = 5 * 60_000L
        const val LONGEST_PAGE = 250
        const val WATCHED_PAGE = 100
        const val MINUTE = 60_000L
        const val DAY = 24 * 60 * 60 * 1_000L
    }
}
