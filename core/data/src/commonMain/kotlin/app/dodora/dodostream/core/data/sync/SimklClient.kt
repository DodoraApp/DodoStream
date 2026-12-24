package app.dodora.dodostream.core.data.sync

import app.dodora.dodostream.core.data.sync.ServiceFailure.Reason
import app.dodora.dodostream.core.model.DodoJson
import app.dodora.dodostream.core.model.library.ExternalId
import app.dodora.dodostream.core.model.library.IdScope
import app.dodora.dodostream.core.model.library.IdSource
import app.dodora.dodostream.core.model.library.TitleKind
import app.dodora.dodostream.core.model.library.scope
import app.dodora.dodostream.core.model.sync.TrackingService
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.forms.FormDataContent
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.setBody
import io.ktor.client.request.url
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.parametersOf
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonArrayBuilder
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.seconds

/**
 * Simkl, see `docs/architecture/api-limits.md`. It holds one entry per title with a status and the watched episodes, no single
 * viewings. An anime is one entry per broadcast block, and each of its episodes names its place in the show. Changes can be
 * asked for by time, removed entries only by comparing all IDs.
 */
internal class SimklClient(
    private val http: ServiceHttp,
    private val clientId: String,
    private val appVersion: String,
    private val userAgent: String,
    private val nowMillis: () -> Long,
) : ServiceClient {
    override val service = TrackingService.Simkl

    // More only with PRO or VIP, which the app does not use.
    override fun keepsOneViewing(saved: String?) = true

    override val batchSize = 100

    /** Removing a title takes everything with it, so the app has to know what is there. */
    override val looksBetweenKinds = true

    override suspend fun startSignIn(): SignInCode {
        val code = auth("device", "scope" to SCOPE).read(SimklCode.serializer())
        return SignInCode(
            secret = code.device_code,
            userCode = code.user_code,
            address = code.verification_uri,
            quickAddress = code.verification_uri_complete ?: code.verification_uri,
            expiresInSeconds = code.expires_in,
            intervalSeconds = code.interval,
        )
    }

    /** Simkl does not tell when the user declines. Then the code runs out. */
    override suspend fun checkSignIn(code: SignInCode): SignInAnswer {
        val answer = auth("token", "grant_type" to "urn:ietf:params:oauth:grant-type:device_code", "device_code" to code.secret)
        return when (answer.error()) {
            "authorization_pending" -> SignInAnswer.Waiting
            "slow_down" -> SignInAnswer.TooFast
            "expired_token", "invalid_grant" -> SignInAnswer.Expired
            "access_denied" -> SignInAnswer.Declined
            else -> SignInAnswer.Accepted(answer.read(SimklTokens.serializer()).toTokens())
        }
    }

    /** The old access token is void afterwards; the refresh token stays the same. */
    override suspend fun refresh(tokens: Tokens): Tokens {
        val answer = auth("token", "grant_type" to "refresh_token", "refresh_token" to tokens.refresh)
        if (answer.error() == "invalid_grant") throw ServiceFailure(Reason.SignedOut)
        return answer.read(SimklTokens.serializer()).toTokens(tokens.refresh)
    }

    override suspend fun revoke(tokens: Tokens) {
        auth("revoke", "token" to tokens.refresh)
    }

    private fun SimklTokens.toTokens(oldRefresh: String? = null): Tokens {
        // Without the right to write everything would seem to work until the first change.
        if (WRITE !in scope.split(' ')) throw ServiceFailure(Reason.Refused, detail = "read only")
        val refresh = refresh_token ?: oldRefresh ?: throw ServiceFailure(Reason.Unreachable, detail = "no refresh token")
        return Tokens(access_token, refresh, nowMillis() + expires_in.seconds.inWholeMilliseconds)
    }

    private suspend fun auth(
        path: String,
        vararg fields: Pair<String, String>,
    ): ServiceAnswer =
        http.post {
            url("$API/oauth2/$path")
            identify()
            val form = fields.toList() + ("client_id" to clientId)
            setBody(FormDataContent(parametersOf(*form.map { (name, value) -> name to listOf(value) }.toTypedArray())))
        }

    override suspend fun account(session: ServiceSession): ServiceAccount {
        val settings = get(session, "/users/settings", SimklSettings.serializer())
        return ServiceAccount(settings.account.id.toString(), settings.user.name)
    }

    override suspend fun pull(
        session: ServiceSession,
        saved: String?,
        thorough: Boolean,
        inDoubt: Set<String>,
    ): ServicePull? {
        val before = saved?.let(::read)
        // First of all: what changes from here on is found by the next run.
        val activities = get(session, "/sync/activities", SimklActivities.serializer())
        return when {
            before == null -> everything(session, activities)

            before.all != activities.all -> news(session, activities, before)

            // Nothing moved, so nothing is fetched. That alone settles what became of a write without an answer.
            thorough -> ServicePull(saved)

            else -> null
        }
    }

    private suspend fun everything(
        session: ServiceSession,
        activities: SimklActivities,
    ): ServicePull {
        // One after the other, as Simkl asks for.
        val found = Type.entries.flatMap { items(session, it, status = null, since = null) }
        val entries = found.associate { it.id to it.entry(before = null) }
        return pullOf(Saved(activities.all, activities.library, activities.removed, entries), found, covers = null)
    }

    private suspend fun news(
        session: ServiceSession,
        activities: SimklActivities,
        before: Saved,
    ): ServicePull {
        val found =
            if (before.library != activities.library) items(session, type = null, status = null, since = before.all) else emptyList()
        val gone =
            if (before.removed != activities.removed) {
                before.titles.keys - allIds(session) - found.mapTo(mutableSetOf()) { it.id }
            } else {
                emptySet()
            }
        val changed = found.associate { it.id to it.entry(before) }
        val now =
            before.copy(
                all = activities.all,
                library = activities.library,
                removed = activities.removed,
                titles = before.titles - gone + changed,
            )
        return pullOf(now, found, covers = changed.keys + gone)
    }

    private fun pullOf(
        saved: Saved,
        found: List<Found>,
        covers: Set<String>?,
    ): ServicePull {
        val titles = found.map { it.toTitle(saved.titles.getValue(it.id)) }
        return ServicePull(
            saved = DodoJson.encodeToString(Saved.serializer(), saved),
            plays = RemoteArea(titles.filter { it.plays.isNotEmpty() }, covers),
            list = RemoteArea(titles.filter { it.listedAt != null }, covers),
        )
    }

    private enum class Type(
        /** In addresses and in answers. */
        val key: String,
        /** In what the app keeps. */
        val short: String,
        val statuses: List<String>,
    ) {
        Shows("shows", "s", listOf("watching", PLANNED, "hold", COMPLETED, "dropped")),
        Movies("movies", "m", listOf(PLANNED, COMPLETED, "dropped")),
        Anime("anime", "a", listOf("watching", PLANNED, "hold", COMPLETED, "dropped")),
    }

    private class Found(
        val id: String,
        val type: Type,
        val item: SimklItem,
        val media: SimklMedia,
    ) {
        /** An anime can be a film too. */
        val isMovie get() = type == Type.Movies || item.anime_type == "movie"
    }

    /**
     * The entries of a library with their watched episodes. Simkl refuses more than it can count at once; then they come
     * piece by piece, and at last without the episodes it only assumes.
     */
    private suspend fun items(
        session: ServiceSession,
        type: Type?,
        status: String?,
        since: String?,
        episodes: String = "yes",
    ): List<Found> {
        val answer =
            request(session, "/sync/all-items" + listOfNotNull(type?.key, status).joinToString("") { "/$it" }) {
                parameter("extended", "full_anime_seasons")
                parameter("episode_watched_at", "yes")
                parameter("include_all_episodes", episodes)
                since?.let { parameter("date_from", it) }
            }
        if (answer.error() == TOO_MANY) {
            return when {
                type == null -> Type.entries.flatMap { items(session, it, status, since) }
                status == null -> type.statuses.flatMap { items(session, type, it, since) }
                episodes == "yes" -> items(session, type, status, since, episodes = "original")
                else -> throw ServiceFailure(Reason.Refused, detail = TOO_MANY)
            }
        }
        val library = answer.library()
        return listOf(Type.Shows to library.shows, Type.Movies to library.movies, Type.Anime to library.anime)
            .flatMap { (kind, items) ->
                items.mapNotNull { item ->
                    val media = item.media ?: return@mapNotNull null
                    idOf(media.ids)?.let { Found(it, kind, item, media) }
                }
            }.distinctBy { it.id }
    }

    private suspend fun allIds(session: ServiceSession): Set<String> {
        suspend fun ask(type: Type?) =
            request(session, "/sync/all-items${type?.let { "/${it.key}" }.orEmpty()}") { parameter("extended", "simkl_ids_only") }
        val answer = ask(null)
        val libraries =
            if (answer.error() == TOO_MANY) Type.entries.map { ask(it).library() } else listOf(answer.library())
        return libraries.flatMap { it.shows + it.movies + it.anime }.mapNotNullTo(
            mutableSetOf(),
        ) { item -> item.media?.let { idOf(it.ids) } }
    }

    /** Nothing at all is an empty library. */
    private fun ServiceAnswer.library(): SimklLibrary =
        read(JsonElement.serializer()).let { content ->
            if (content is JsonObject) read(SimklLibrary.serializer()) else SimklLibrary()
        }

    private fun Found.entry(before: Saved?): Entry {
        val known = before?.titles?.get(id)
        val status = item.status.orEmpty()
        val hasEpisodes = item.seasons.any { season -> season.episodes.any { it.watched_at != null } }
        val isWatched =
            if (isMovie) {
                // Planned once more it is still a film the user has seen. One that was removed and comes back is not.
                status == COMPLETED || hasEpisodes || (known?.isWatched == true && item.last_watched_at != null)
            } else {
                hasEpisodes
            }
        // The library knows the others by their Simkl ID.
        val isInLibrary = type != Type.Anime && (isWatched || status == PLANNED)
        val ids = if (isInLibrary) emptyList() else (ownIds() + showIds()).filter { it.source != IdSource.Simkl }
        return Entry(type.short, status, isWatched, isMovie && type == Type.Anime, ids.map { "${it.source.key}:${it.value}" })
    }

    private fun Found.ids(vararg sources: IdSource): List<ExternalId> =
        sources.mapNotNull { source ->
            val value = if (source == IdSource.Simkl) id else media.ids.text(source.key)
            value?.takeIf { it.isNotBlank() && it != "0" }?.let { ExternalId(source, it) }
        }

    private fun Found.ownIds(): List<ExternalId> =
        when {
            type != Type.Anime -> ids(IdSource.Imdb, IdSource.Tmdb, IdSource.Tvdb, IdSource.Simkl)

            // The other databases often name the show a film belongs to.
            isMovie -> ids(IdSource.Imdb, IdSource.Kitsu, IdSource.Mal, IdSource.AniList, IdSource.AniDb, IdSource.Simkl)

            else -> ids(IdSource.Kitsu, IdSource.Mal, IdSource.AniList, IdSource.AniDb, IdSource.Simkl)
        }

    /** The show a broadcast block belongs to. Extras also name it, but only a block is a part of it. */
    private fun Found.showIds(): List<ExternalId> {
        val isPart = item.anime_type in BLOCKS || item.seasons.any { season -> season.episodes.any { it.tvdb?.episode != null } }
        return if (type == Type.Anime && !isMovie && isPart) ids(IdSource.Imdb, IdSource.Tmdb, IdSource.Tvdb) else emptyList()
    }

    private fun Found.toTitle(entry: Entry): RemoteTitle {
        val plays =
            when {
                !entry.isWatched -> emptyList()
                isMovie -> listOf(RemoteViewing(WATCHED, null, null, timeOf(item.last_watched_at)))
                else -> item.seasons.flatMap { season -> season.episodes.mapNotNull { viewing(season.number, it) } }.distinctBy { it.key }
            }
        return RemoteTitle(
            id = id,
            kind = if (isMovie) TitleKind.Movie else TitleKind.Series,
            name = media.title,
            year = media.year,
            ids = ownIds(),
            plays = plays,
            listedAt = if (entry.status == PLANNED) timeOf(item.added_to_watchlist_at) ?: nowMillis() else null,
            show = showIds(),
        )
    }

    private fun viewing(
        season: Int,
        episode: SimklItem.Episode,
    ): RemoteViewing? {
        val time = episode.watched_at ?: return null
        val place = episode.tvdb?.let { if (it.season != null && it.episode != null) it.season to it.episode else null }
        return RemoteViewing("${season}x${episode.number}", season, episode.number, timeOf(time), place)
    }

    override suspend fun send(
        session: ServiceSession,
        saved: String?,
        kind: ChangeKind,
        changes: List<Outgoing>,
    ): Map<Long, Rejection> {
        val titles = saved?.let(::read)?.titles.orEmpty()
        return when (kind) {
            ChangeKind.AddPlays -> addPlays(session, changes)
            ChangeKind.AddToList -> addToList(session, titles, changes)
            ChangeKind.RemovePlays -> removePlays(session, titles, changes)
            ChangeKind.RemoveFromList -> removeFromList(session, titles, changes)
        }
    }

    /** What Simkl understands: its IDs, and for an episode its numbers. */
    private data class Target(
        val type: Type,
        val ids: JsonObject,
        /** The numbers are those of the show, also for an anime that Simkl keeps in blocks. */
        val isCountedByShow: Boolean = false,
        val season: Int? = null,
        val number: Int? = null,
    )

    private fun target(change: Outgoing): Target? {
        val ids = change.ids.filter { it.source in sources }
        val json = ids.toJson()
        val isBlock = ids.any { it.source.scope == IdScope.Block }
        return when {
            change.kind == TitleKind.Movie -> {
                val isKnownAsMovie = ids.any { it.source.scope == IdScope.Show }
                val plain = JsonObject(json - IdSource.Tvdb.key)
                when {
                    plain.isEmpty() -> null
                    isBlock && !isKnownAsMovie -> Target(Type.Anime, plain, season = 1, number = 1)
                    else -> Target(Type.Movies, plain)
                }
            }

            ids.isNotEmpty() -> {
                Target(if (isBlock) Type.Anime else Type.Shows, json, ids.scope == IdScope.Show, change.season, change.number)
            }

            else -> {
                change.place?.let { Target(Type.Shows, listOf(ExternalId(IdSource.Imdb, it.imdb)).toJson(), true, it.season, it.number) }
            }
        }
    }

    private suspend fun addPlays(
        session: ServiceSession,
        changes: List<Outgoing>,
    ): Map<Long, Rejection> {
        val targets = changes.associateWith { target(it)?.takeIf { goal -> goal.type == Type.Movies || goal.number != null } }
        return sendKnown(targets) { known ->
            post(
                session,
                "/sync/history",
                body(known.map { it.second }) { target ->
                    val change = known.first { it.second == target }.first
                    put("watched_at", change.playedAt?.let(::secondsOf) ?: LONG_AGO)
                },
            )
        }
    }

    private suspend fun addToList(
        session: ServiceSession,
        titles: Map<String, Entry>,
        changes: List<Outgoing>,
    ): Map<Long, Rejection> {
        // Another status would be overwritten, in every app of the user.
        val (kept, open) = changes.partition { change -> titles.any { (id, entry) -> entry.isAbout(change, id) } }
        val targets = open.associateWith { change -> target(change)?.copy(season = null, number = null) }
        return kept.associate { it.id to Rejection.Needless } +
            sendKnown(targets) { known -> post(session, "/sync/add-to-list", body(known.map { it.second }) { put("to", PLANNED) }) }
    }

    /** Sends the changes with a target. The others and those Simkl cannot find are unknown there. */
    private suspend fun sendKnown(
        targets: Map<Outgoing, Target?>,
        send: suspend (List<Pair<Outgoing, Target>>) -> ServiceAnswer,
    ): Map<Long, Rejection> {
        val known = targets.mapNotNull { (change, target) -> target?.let { change to it } }
        val missing = if (known.isEmpty()) NotFound() else send(known).read(Report.serializer()).not_found
        return targets
            .filterValues { it == null || missing.names(it.type == Type.Movies, it.ids, it.season, it.number) }
            .keys
            .associate { it.id to Rejection.Unknown }
    }

    private suspend fun removePlays(
        session: ServiceSession,
        titles: Map<String, Entry>,
        changes: List<Outgoing>,
    ): Map<Long, Rejection> =
        remove(session, changes) { key ->
            val entry = titles[key.substringBefore(':')] ?: return@remove null
            val ids = ownId(key.substringBefore(':'))
            when (val episode = key.substringAfter(':')) {
                // Goes with the whole entry, and that must not take a plan of the user with it.
                WATCHED -> Target(entry.kind, ids).takeIf { entry.status != PLANNED }

                else -> Target(entry.kind, ids, false, episode.substringBefore('x').toInt(), episode.substringAfter('x').toInt())
            }
        }

    /** Leaving the list means that the whole entry goes, so it must not hold anything else. */
    private suspend fun removeFromList(
        session: ServiceSession,
        titles: Map<String, Entry>,
        changes: List<Outgoing>,
    ): Map<Long, Rejection> =
        remove(session, changes.filter { !it.isWatched }) { id ->
            titles[id]?.takeIf { it.status == PLANNED && !it.isWatched }?.let { Target(it.kind, ownId(id)) }
        } + changes.filter { it.isWatched }.associate { it.id to Rejection.Needless }

    private suspend fun remove(
        session: ServiceSession,
        changes: List<Outgoing>,
        targetOf: (String) -> Target?,
    ): Map<Long, Rejection> {
        val targets = changes.associateWith { it.remoteKeys.mapNotNull(targetOf) }
        val all = targets.values.flatten().distinct()
        if (all.isNotEmpty()) post(session, "/sync/history/remove", body(all) {}).read(JsonObject.serializer())
        return targets.filterValues { it.isEmpty() }.keys.associate { it.id to Rejection.Needless }
    }

    private fun ownId(id: String) = listOf(ExternalId(IdSource.Simkl, id)).toJson()

    /** [describe] adds what belongs to an episode, or to the title if it is about all of it. */
    private fun body(
        targets: List<Target>,
        describe: JsonObjectBuilder.(Target) -> Unit,
    ): JsonObject =
        buildJsonObject {
            targets.groupBy { it.type }.forEach { (type, ofType) ->
                putJsonArray(type.key) {
                    ofType.groupBy { it.ids to (it.number == null) }.values.forEach { addTitle(it, describe) }
                }
            }
        }

    private fun JsonArrayBuilder.addTitle(
        targets: List<Target>,
        describe: JsonObjectBuilder.(Target) -> Unit,
    ) = addJsonObject {
        val title = targets.first()
        put("ids", title.ids)
        if (title.number == null) return@addJsonObject describe(title)
        // Has no effect on anything but anime.
        if (title.isCountedByShow) put("use_tvdb_anime_seasons", true)
        putJsonArray("seasons") {
            targets.groupBy { it.season }.forEach { (season, episodes) ->
                addJsonObject {
                    put("number", season)
                    putJsonArray("episodes") {
                        episodes.forEach {
                            addJsonObject {
                                put("number", it.number)
                                describe(it)
                            }
                        }
                    }
                }
            }
        }
    }

    /**
     * Only what is on the screen right now. A finished viewing reaches Simkl through the history alone, so nothing here may
     * count as watched, however far it is.
     */
    override suspend fun report(
        session: ServiceSession,
        item: Outgoing,
        isPlaying: Boolean,
        percent: Double,
    ) {
        val target = target(item) ?: return
        val body =
            buildJsonObject {
                val name =
                    when (target.type) {
                        Type.Movies -> "movie"
                        Type.Shows -> "show"
                        Type.Anime -> "anime"
                    }
                putJsonObject(name) { put("ids", target.ids) }
                if (item.kind != TitleKind.Movie) {
                    putJsonObject("episode") {
                        // The number of a block stands alone.
                        if (target.type == Type.Shows || target.season != 1) put("season", target.season)
                        put("number", target.number)
                    }
                }
                put("progress", percent.coerceIn(0.0, 100.0))
            }
        post(session, if (isPlaying) "/scrobble/start" else "/scrobble/pause", body) { parameter("min_progress", 100) }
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
        describe: HttpRequestBuilder.() -> Unit = {},
    ): ServiceAnswer =
        session.request { token ->
            http
                .post {
                    url("$API$path")
                    identify(token)
                    describe()
                    contentType(ContentType.Application.Json)
                    setBody(body.toString())
                }.checked()
        }

    private fun HttpRequestBuilder.identify(token: String? = null) {
        parameter("client_id", clientId)
        parameter("app-name", APP_NAME)
        parameter("app-version", appVersion)
        header(HttpHeaders.UserAgent, userAgent)
        token?.let { header(HttpHeaders.Authorization, "Bearer $it") }
    }

    private fun ServiceAnswer.checked(): ServiceAnswer = if (status == 401) throw ServiceFailure(Reason.SignedOut) else this

    @Serializable
    private data class Saved(
        val all: String?,
        val library: List<String?>,
        val removed: List<String?>,
        val titles: Map<String, Entry>,
    )

    /** What has to be known of every title before something may be changed there. One is kept per title, hence the short names. */
    @Serializable
    private data class Entry(
        @SerialName("t") val type: String,
        @SerialName("s") val status: String,
        @SerialName("w") val isWatched: Boolean = false,
        @SerialName("f") val isAnimeFilm: Boolean = false,
        @SerialName("i") val ids: List<String> = emptyList(),
    ) {
        val kind: Type get() = Type.entries.first { it.short == type }

        fun isAbout(
            change: Outgoing,
            simkl: String,
        ): Boolean {
            val isMovie = kind == Type.Movies || isAnimeFilm
            return isMovie == (change.kind == TitleKind.Movie) &&
                change.ids.any { if (it.source == IdSource.Simkl) it.value == simkl else "${it.source.key}:${it.value}" in ids }
        }
    }

    private companion object {
        const val API = "https://api.simkl.com"
        const val APP_NAME = "dodostream"
        const val WRITE = "media:write"
        const val SCOPE = "media:read $WRITE"
        const val PLANNED = "plantowatch"
        const val COMPLETED = "completed"
        const val TOO_MANY = "max_items"

        /** The key of a watched film. Episodes are called after their numbers. */
        const val WATCHED = "w"

        /** Simkl's own sign for a viewing nobody knows the time of. */
        const val LONG_AGO = "1970-01-01T00:00:01Z"

        /** The kinds of anime that are a piece of their show. */
        val BLOCKS = setOf(null, "tv", "ona")
        val sources = IdSource.entries.toSet() - IdSource.Addon - IdSource.Trakt

        fun read(saved: String): Saved = DodoJson.decodeFromString(Saved.serializer(), saved)

        fun JsonObject.text(name: String): String? = (this[name] as? JsonPrimitive)?.contentOrNull

        fun idOf(ids: JsonObject): String? = ids.text("simkl") ?: ids.text("simkl_id")

        fun List<ExternalId>.toJson(): JsonObject =
            buildJsonObject {
                forEach { id ->
                    val number = if (id.source == IdSource.Simkl) id.value.toLongOrNull() else null
                    if (number != null) put(id.source.key, number) else put(id.source.key, id.value)
                }
            }

        /** The first day of 1970 stands for "a long time ago". */
        fun timeOf(time: String?): Long? = millisOf(time)?.takeIf { it > 1.days.inWholeMilliseconds }

        fun secondsOf(millis: Long): String = "${timeOf(millis).substringBefore('.')}Z"
    }
}

/** The name of what went wrong, or null after a success. */
internal fun ServiceAnswer.error(): String? {
    if (isSuccess) return null
    return try {
        DodoJson.decodeFromString(SimklError.serializer(), body).error.lowercase()
    } catch (_: SerializationException) {
        ""
    }
}

/** Simkl works on one change per user at a time and refuses the next one with a 400. */
internal fun ServiceAnswer.isLocked(): Boolean = status == 400 && error() == "rate_limit"
