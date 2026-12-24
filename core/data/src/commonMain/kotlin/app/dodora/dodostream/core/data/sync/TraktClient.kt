package app.dodora.dodostream.core.data.sync

import app.dodora.dodostream.core.data.sync.ServiceFailure.Reason
import app.dodora.dodostream.core.model.DodoJson
import app.dodora.dodostream.core.model.library.ExternalId
import app.dodora.dodostream.core.model.library.IdScope
import app.dodora.dodostream.core.model.library.IdSource
import app.dodora.dodostream.core.model.library.TitleKind
import app.dodora.dodostream.core.model.sync.TrackingService
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.setBody
import io.ktor.client.request.url
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/**
 * Trakt, see `docs/architecture/api-limits.md`. Its history can only be asked by the date of the viewing, so an entry added
 * later for an old date would be missed. Therefore the watched overview is compared with a mark per title, and only the
 * history of the titles that differ is fetched.
 */
internal class TraktClient(
    private val http: ServiceHttp,
    private val clientId: String,
    private val userAgent: String,
    private val nowMillis: () -> Long,
) : ServiceClient {
    override val service = TrackingService.Trakt
    override val batchSize = 100

    /**
     * An entry that is sent again is only overwritten, and a removal behind it would take both. Watching takes a title off
     * the watchlist, so what belongs there comes last.
     */
    override val order = listOf(ChangeKind.RemovePlays, ChangeKind.AddPlays, ChangeKind.RemoveFromList, ChangeKind.AddToList)

    /** Without VIP a repeat overwrites the time of the first viewing. */
    override fun keepsOneViewing(saved: String?) = saved?.let(::read)?.vip != true

    override suspend fun startSignIn(): SignInCode {
        val code = auth("device/code") { put("client_id", clientId) }.read(DeviceCode.serializer())
        return SignInCode(
            secret = code.device_code,
            userCode = code.user_code,
            address = code.verification_url,
            quickAddress = "${code.verification_url.trimEnd('/')}/${code.user_code}",
            expiresInSeconds = code.expires_in,
            intervalSeconds = code.interval,
        )
    }

    override suspend fun checkSignIn(code: SignInCode): SignInAnswer {
        val answer =
            try {
                auth("device/token") {
                    put("code", code.secret)
                    put("client_id", clientId)
                }
            } catch (failure: ServiceFailure) {
                if (failure.reason == Reason.Busy) return SignInAnswer.TooFast
                throw failure
            }
        return when (answer.status) {
            400 -> SignInAnswer.Waiting

            // 404 for a code Trakt forgot, 409 for one that was used.
            404, 409, 410 -> SignInAnswer.Expired

            418 -> SignInAnswer.Declined

            else -> SignInAnswer.Accepted(answer.read(TokenAnswer.serializer()).toTokens())
        }
    }

    /** The old refresh token is void from this moment on, so the caller stores the new one first of all. */
    override suspend fun refresh(tokens: Tokens): Tokens {
        val answer =
            auth("token") {
                put("grant_type", "refresh_token")
                put("refresh_token", tokens.refresh)
                put("client_id", clientId)
                put("redirect_uri", "urn:ietf:wg:oauth:2.0:oob")
            }
        if (answer.status in listOf(400, 401)) throw ServiceFailure(Reason.SignedOut)
        return answer.read(TokenAnswer.serializer()).toTokens()
    }

    override suspend fun revoke(tokens: Tokens) {
        auth("revoke") {
            put("token", tokens.access)
            put("client_id", clientId)
        }
    }

    private suspend fun auth(
        path: String,
        body: JsonObjectBuilder.() -> Unit,
    ): ServiceAnswer =
        http.post {
            url("$AUTH/oauth/$path")
            header(HttpHeaders.UserAgent, userAgent)
            contentType(ContentType.Application.Json)
            setBody(buildJsonObject(body).toString())
        }

    override suspend fun account(session: ServiceSession): ServiceAccount {
        val user = get(session, "/users/settings", UserSettings.serializer()).user
        return ServiceAccount(user.ids.uuid ?: user.ids.slug, user.username)
    }

    override suspend fun pull(
        session: ServiceSession,
        saved: String?,
        thorough: Boolean,
        inDoubt: Set<String>,
    ): ServicePull? {
        val before = saved?.let(::read)
        // First of all: what changes from here on is found by the next run.
        val activities = get(session, "/sync/last_activities", Activities.serializer())
        val now = nowMillis()
        // In case a deletion moves neither the activity times nor the mark: then the whole history is read.
        val isOld = before != null && (now - before.checkedAt).let { it < 0 || it > CHECK_EVERY.inWholeMilliseconds }
        val playsMoved = before == null || thorough || isOld || before.watched != activities.watched
        val listMoved = before == null || thorough || isOld || before.listed != activities.listed
        if (!playsMoved && !listMoved) return null

        val vip = get(session, "/users/settings", UserSettings.serializer()).user.vip
        val overview = if (playsMoved) overview(session) else null
        val marks = overview?.associate { it.id to it.mark } ?: before?.marks.orEmpty()
        return ServicePull(
            saved =
                DodoJson.encodeToString(
                    Saved.serializer(),
                    Saved(activities.watched, activities.listed, marks, if (playsMoved) now else before.checkedAt, vip),
                ),
            plays = overview?.let { plays(session, before?.marks.takeIf { !isOld }, it, inDoubt) },
            list = if (listMoved) RemoteArea(watchlist(session)) else null,
        )
    }

    /** What Trakt says about a title without naming the single viewings. */
    private class Overview(
        val id: String,
        val plays: Int,
        val mark: Long,
    )

    private suspend fun overview(session: ServiceSession): List<Overview> {
        val movies = pages(session, "/sync/watched/movies", WatchedMovie.serializer())
        // Only with their episodes: the times of a show itself keep quiet about deletions and older entries.
        val shows = pages(session, "/sync/watched/shows", WatchedShow.serializer(), extended = "progress")
        return movies.map {
            Overview(movieId(it.movie.ids.trakt), it.plays, markOf(listOf("${it.plays}@${it.last_watched_at}/${it.last_updated_at}")))
        } +
            shows.map { watched ->
                val episodes =
                    watched.seasons.orEmpty().flatMap { season ->
                        season.episodes.map { "${season.number}x${it.number}:${it.plays}@${it.last_watched_at}" }
                    }
                Overview(
                    showId(watched.show.ids.trakt),
                    watched.seasons.orEmpty().sumOf { s -> s.episodes.sumOf { it.plays } },
                    markOf(episodes + "${watched.last_updated_at}"),
                )
            }
    }

    private suspend fun plays(
        session: ServiceSession,
        before: Map<String, Long>?,
        overview: List<Overview>,
        inDoubt: Set<String>,
    ): RemoteArea {
        val changed = overview.filter { it.id in inDoubt || before?.get(it.id) != it.mark }
        val titles =
            if (before == null || changed.size > TITLES_ONE_BY_ONE) {
                val wanted = changed.mapTo(mutableSetOf()) { it.id }
                pages(session, "/sync/history", HistoryItem.serializer()).toTitles().filter { it.id in wanted }
            } else {
                changed.flatMap { title ->
                    val (type, id) = if (title.id.startsWith(MOVIE)) "movies" to title.id else "shows" to title.id
                    pages(session, "/sync/history/$type/${id.drop(1)}", HistoryItem.serializer(), expected = title.plays).toTitles()
                }
            }
        if (before == null) return RemoteArea(titles)
        val gone = before.keys - overview.mapTo(mutableSetOf()) { it.id }
        return RemoteArea(titles, covers = changed.mapTo(mutableSetOf()) { it.id } + gone)
    }

    private fun List<HistoryItem>.toTitles(): List<RemoteTitle> =
        // A new viewing moves the pages while they are read, so an entry may come twice.
        distinctBy { it.id }
            .groupBy { item -> item.movie?.let { movieId(it.ids.trakt) } ?: item.show?.let { showId(it.ids.trakt) } }
            .mapNotNull { (id, items) ->
                val media = items.first().movie ?: items.first().show
                if (id == null || media == null) return@mapNotNull null
                media.toTitle(
                    id,
                    plays =
                        items.map {
                            RemoteViewing(it.id.toString(), it.episode?.season, it.episode?.number, millisOf(it.watched_at))
                        },
                )
            }

    private suspend fun watchlist(session: ServiceSession): List<RemoteTitle> =
        listOf("movies", "shows").flatMap { type ->
            pages(session, "/sync/watchlist/$type/added/desc", ListedItem.serializer()).mapNotNull { item ->
                val media = item.movie ?: item.show ?: return@mapNotNull null
                val id = if (item.movie != null) movieId(media.ids.trakt) else showId(media.ids.trakt)
                media.toTitle(id, listedAt = millisOf(item.listed_at) ?: nowMillis())
            }
        }

    private fun Media.toTitle(
        id: String,
        plays: List<RemoteViewing> = emptyList(),
        listedAt: Long? = null,
    ) = RemoteTitle(
        id = id,
        kind = if (id.startsWith(MOVIE)) TitleKind.Movie else TitleKind.Series,
        name = title,
        year = year,
        ids =
            listOfNotNull(
                ids.imdb?.let { ExternalId(IdSource.Imdb, it) },
                ids.tmdb?.let { ExternalId(IdSource.Tmdb, it.toString()) },
                ids.tvdb?.let { ExternalId(IdSource.Tvdb, it.toString()) },
                ExternalId(IdSource.Trakt, ids.trakt.toString()),
            ),
        plays = plays,
        listedAt = listedAt,
    )

    /**
     * All pages. Trakt decides how long one is. If it does not say how many there are, only an empty page is the end, or
     * [expected] entries. An answer without a page number is complete.
     */
    private suspend fun <T> pages(
        session: ServiceSession,
        path: String,
        type: KSerializer<T>,
        expected: Int? = null,
        extended: String? = null,
    ): List<T> {
        val all = mutableListOf<T>()
        var page = 1
        while (true) {
            val answer =
                request(session, path) {
                    parameter("page", page)
                    parameter("limit", PAGE)
                    extended?.let { parameter("extended", it) }
                }
            val items = answer.read(ListSerializer(type))
            all += items
            val last = answer.headers["X-Pagination-Page-Count"]?.toIntOrNull()
            val isLast = (last != null && page >= last) || answer.headers["X-Pagination-Page"] == null
            if (items.isEmpty() || all.size == expected || isLast) return all
            page++
        }
    }

    private suspend fun <T> get(
        session: ServiceSession,
        path: String,
        type: DeserializationStrategy<T>,
    ): T = request(session, path) {}.read(type)

    private suspend fun request(
        session: ServiceSession,
        path: String,
        describe: HttpRequestBuilder.() -> Unit,
    ): ServiceAnswer =
        session.request { token ->
            http
                .get {
                    url("$API$path")
                    identify(token)
                    describe()
                }.checked()
        }

    private suspend fun post(
        session: ServiceSession,
        path: String,
        body: JsonObject,
    ): ServiceAnswer =
        session.request { token ->
            http
                .post {
                    url("$API$path")
                    identify(token)
                    contentType(ContentType.Application.Json)
                    setBody(body.toString())
                }.checked()
        }

    private fun HttpRequestBuilder.identify(token: String) {
        header(HttpHeaders.UserAgent, userAgent)
        header(HttpHeaders.Authorization, "Bearer $token")
        header("trakt-api-version", "2")
        header("trakt-api-key", clientId)
    }

    private fun ServiceAnswer.checked(): ServiceAnswer = if (status == 401) throw ServiceFailure(Reason.SignedOut) else this

    override suspend fun send(
        session: ServiceSession,
        saved: String?,
        kind: ChangeKind,
        changes: List<Outgoing>,
    ): Map<Long, Rejection> {
        if (kind == ChangeKind.RemovePlays) {
            val ids = changes.flatMap { it.remoteKeys }.mapNotNull { it.substringAfter(':').toLongOrNull() }
            if (ids.isNotEmpty()) {
                post(session, "/sync/history/remove", buildJsonObject { put("ids", JsonArray(ids.map(::JsonPrimitive))) })
                    .read(JsonObject.serializer())
            }
            return emptyMap()
        }
        val targets = changes.associateWith { target(it, needsEpisode = kind == ChangeKind.AddPlays) }
        val known = targets.mapNotNull { (change, target) -> target?.let { change to it } }
        val unknown = targets.filterValues { it == null }.keys.associate { it.id to Rejection.Unknown }
        if (known.isEmpty()) return unknown
        val path =
            when (kind) {
                ChangeKind.AddPlays -> "/sync/history"
                ChangeKind.AddToList -> "/sync/watchlist"
                else -> "/sync/watchlist/remove"
            }
        val answer = post(session, path, body(known))
        if (answer.status == ACCOUNT_LIMIT) return unknown + known.associate { (change, _) -> change.id to Rejection.Full }
        val missing = answer.read(Report.serializer()).not_found
        return unknown +
            known
                .filter { (_, target) ->
                    missing.names(target.change.kind == TitleKind.Movie, target.ids, target.season, target.number)
                }.associate { (change, _) ->
                    change.id to
                        Rejection.Unknown
                }
    }

    /** What Trakt understands: the IDs of a film or a whole show, and the numbers of an episode. */
    private class Target(
        val change: Outgoing,
        val ids: JsonObject,
        val season: Int?,
        val number: Int?,
    )

    private fun target(
        change: Outgoing,
        needsEpisode: Boolean,
    ): Target? {
        // Trakt counts by show. A broadcast block of an anime has another number there.
        val ids = change.ids.filter { it.source in sources && it.source.scope == IdScope.Show }.toJson()
        return when {
            change.kind == TitleKind.Movie -> Target(change, JsonObject(ids - "tvdb"), null, null).takeIf { it.ids.isNotEmpty() }
            !needsEpisode -> Target(change, ids, null, null).takeIf { ids.isNotEmpty() }
            ids.isNotEmpty() && change.season != null && change.number != null -> Target(change, ids, change.season, change.number)
            else -> change.place?.let { Target(change, JsonObject(mapOf("imdb" to JsonPrimitive(it.imdb))), it.season, it.number) }
        }
    }

    private fun List<ExternalId>.toJson(): JsonObject =
        JsonObject(
            mapNotNull { id ->
                val value = if (id.source == IdSource.Imdb) JsonPrimitive(id.value) else id.value.toLongOrNull()?.let(::JsonPrimitive)
                value?.let { id.source.key to it }
            }.toMap(),
        )

    private fun body(targets: List<Pair<Outgoing, Target>>): JsonObject {
        val (movies, shows) = targets.map { it.second }.partition { it.change.kind == TitleKind.Movie }
        return buildJsonObject {
            putJsonArray("movies") {
                movies.forEach {
                    addJsonObject {
                        put("ids", it.ids)
                        putTime(it)
                    }
                }
            }
            putJsonArray("shows") {
                shows.groupBy { it.ids }.forEach { (ids, episodes) ->
                    addJsonObject {
                        put("ids", ids)
                        if (episodes.all { it.season == null }) return@addJsonObject
                        putJsonArray("seasons") {
                            episodes.groupBy { it.season }.forEach { (season, ofSeason) ->
                                addJsonObject {
                                    put("number", season)
                                    putJsonArray("episodes") {
                                        ofSeason.forEach {
                                            addJsonObject {
                                                put("number", it.number)
                                                putTime(it)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun JsonObjectBuilder.putTime(target: Target) {
        // Only a viewing has one; the watchlist ignores it.
        put("watched_at", target.change.playedAt?.let(::timeOf) ?: "unknown")
    }

    /**
     * Only what is on the screen right now. A finished viewing reaches Trakt through the history alone, so it cannot
     * arrive twice.
     */
    override suspend fun report(
        session: ServiceSession,
        item: Outgoing,
        isPlaying: Boolean,
        percent: Double,
    ) {
        val target = target(item, needsEpisode = true) ?: return
        // Trakt refuses a pause before the first percent.
        if (!isPlaying && percent < 1) return
        val body =
            buildJsonObject {
                if (item.kind == TitleKind.Movie) {
                    putJsonObject("movie") { put("ids", target.ids) }
                } else {
                    putJsonObject("show") { put("ids", target.ids) }
                    putJsonObject("episode") {
                        put("season", target.season)
                        put("number", target.number)
                    }
                }
                put("progress", percent.coerceIn(0.0, 100.0))
            }
        post(session, if (isPlaying) "/scrobble/start" else "/scrobble/pause", body)
    }

    private fun TokenAnswer.toTokens() = Tokens(access_token, refresh_token, nowMillis() + expires_in.seconds.inWholeMilliseconds)

    @Serializable
    private data class Saved(
        val watched: List<String?>,
        val listed: List<String?>,
        /** A mark per title: it changes with every viewing that is added or removed. */
        val marks: Map<String, Long>,
        val checkedAt: Long,
        val vip: Boolean = false,
    )

    private companion object {
        const val AUTH = "https://auth.trakt.tv"
        const val API = "https://api.trakt.tv"
        const val MOVIE = "m"
        const val PAGE = 250
        const val ACCOUNT_LIMIT = 420

        /** With more changed titles than this the whole history is cheaper (start value). */
        const val TITLES_ONE_BY_ONE = 20
        val CHECK_EVERY = 7.days
        val sources = setOf(IdSource.Imdb, IdSource.Tmdb, IdSource.Tvdb, IdSource.Trakt)

        fun read(saved: String): Saved = DodoJson.decodeFromString(Saved.serializer(), saved)

        fun movieId(trakt: Long) = "$MOVIE$trakt"

        fun showId(trakt: Long) = "s$trakt"

        fun markOf(parts: List<String>): Long =
            parts.sorted().fold(17L) { mark, part ->
                part.fold(mark * 31 + 7) { sum, char ->
                    sum * 31 +
                        char.code
                }
            }
    }
}

/** Epoch milliseconds, or null for a time that stands for none. */
internal fun millisOf(time: String?): Long? = time?.let(Instant::parseOrNull)?.toEpochMilliseconds()?.takeIf { it > 0 }

/** ISO 8601 in UTC, always with milliseconds. */
internal fun timeOf(millis: Long): String {
    val text = Instant.fromEpochMilliseconds(millis - millis.mod(1_000L)).toString().removeSuffix("Z")
    return "$text.${millis.mod(1_000L).toString().padStart(3, '0')}Z"
}
