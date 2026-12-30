package app.dodora.dodostream.shared

import app.dodora.dodostream.core.data.db.UserStore
import app.dodora.dodostream.core.data.library.ListStore
import app.dodora.dodostream.core.data.library.TitleRepository
import app.dodora.dodostream.core.data.playback.PlaybackEvent
import app.dodora.dodostream.core.data.playback.PlaybackRecorder
import app.dodora.dodostream.core.data.playback.PlaybackReporter
import app.dodora.dodostream.core.data.playback.PlayedItem
import app.dodora.dodostream.core.data.stremio.StremioQueries
import app.dodora.dodostream.core.data.testing.AddonReply
import app.dodora.dodostream.core.data.testing.ScriptedAddon
import app.dodora.dodostream.core.model.DodoJson
import app.dodora.dodostream.core.model.EpisodeKey
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.TitleId
import app.dodora.dodostream.core.model.library.PlaybackKind
import app.dodora.dodostream.core.model.library.TitleAnswer
import app.dodora.dodostream.core.model.library.TitleFields
import app.dodora.dodostream.core.model.library.TitleKind
import app.dodora.dodostream.core.model.library.TitleSource
import app.dodora.dodostream.core.model.library.titleKindOf
import app.dodora.dodostream.core.model.library.toTitleAnswer
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import okio.FileSystem
import okio.Path
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/**
 * An add-on with invented titles and real pictures, for everything whose look matters. They cover complete titles, a dark
 * logo, a bright picture, and titles with neither background nor description.
 */
object Cinema {
    private class Entry(
        val id: String,
        val name: String,
        val year: String,
        val rating: String? = null,
        val runtime: String? = null,
        val genres: List<String> = emptyList(),
        val description: String? = null,
        /** The names of the episodes, by season. */
        val seasons: List<List<String>> = emptyList(),
        val type: String = if (seasons.isEmpty()) "movie" else "series",
    ) {
        val isPoor get() = description == null
    }

    private val Salt =
        Entry(
            id = "salt",
            name = "Salt & Static",
            year = "2025-",
            rating = "8.3",
            runtime = "48 min",
            genres = listOf("Mystery", "Drama"),
            description =
                "A night host at a coastal station answers a caller who describes tomorrow’s storm. " +
                    "Then the ships he names begin to go missing.",
            seasons =
                listOf(
                    listOf("Dead Air", "The Caller", "Low Tide", "Ninety Fathoms"),
                    listOf("Return Signal", "Harbor Lights", "Undertow", "The Longest Wave", "Static", "All Stations"),
                ),
        )
    private val Moth =
        Entry(
            id = "moth",
            name = "Moth Season",
            year = "2024",
            rating = "8.0",
            runtime = "52 min",
            genres = listOf("Drama"),
            description = "Three sisters return to the house their mother never left the lights off in.",
            seasons = listOf(listOf("Porch Light", "Dust", "Paper Wings", "What the Lamp Knew")),
        )
    private val Engine =
        Entry(
            id = "engine",
            name = "The Quiet Engine",
            year = "2022-2024",
            rating = "7.6",
            runtime = "44 min",
            genres = listOf("History", "Drama"),
            description = "A mountain railway keeps running long after the war it was built for has ended.",
            seasons = listOf(listOf("Steam"), listOf("Snow Line"), listOf("Whistle Stop", "Last Train Up")),
        )
    private val Carto =
        Entry(
            id = "carto",
            name = "The Last Cartographer",
            year = "2025",
            rating = "7.9",
            runtime = "131 min",
            genres = listOf("Adventure"),
            description =
                "When the mountains start to move, the only person who still draws maps by hand sets out to find where the old " +
                    "roads went.",
        )
    private val Neon =
        Entry(
            id = "neon",
            name = "Neon Monsoon",
            year = "2026",
            rating = "7.4",
            runtime = "114 min",
            genres = listOf("Crime"),
            description =
                "Forty days of rain, one missing witness, and a detective who can no longer read the signs of the city she grew up in.",
        )
    private val Ferry =
        Entry(
            id = "ferry",
            name = "Small Hours Ferry",
            year = "2023",
            rating = "7.1",
            runtime = "97 min",
            genres = listOf("Thriller"),
            description = "The last crossing of the night has one passenger more than the list says.",
        )
    private val Thunder =
        Entry(
            id = "thunder",
            name = "A Field Guide to Thunder",
            year = "2025",
            rating = "7.7",
            runtime = "122 min",
            genres = listOf("Drama"),
            description = "A retired weather watcher teaches her grandson to count the seconds, and what to do with them.",
        )
    private val Glasshouse =
        Entry(
            id = "glasshouse",
            name = "Glasshouse Nine",
            year = "2026",
            rating = "6.9",
            runtime = "108 min",
            genres = listOf("Science Fiction"),
            description = "In the ninth winter without a spring, one glasshouse still has lights on. Nobody remembers switching them on.",
        )

    /** Its logo is too dark for the canvas, and nobody has rated it. */
    private val Kite =
        Entry(
            id = "kite",
            name = "Kite Weather",
            year = "2024",
            runtime = "98 min",
            genres = listOf("Family"),
            description = "A village without wind builds the largest kite in the world, just in case.",
        )

    /** Two titles about which the add-on knows next to nothing. */
    private val Orchard = Entry(id = "orchard", name = "Copper Orchard", year = "2021")
    private val Account =
        Entry(
            id = "account",
            name = "The Extraordinary and Mostly True Account of the Night the Orchard Caught Fire",
            year = "2023",
        )

    private val Cast =
        listOf(
            "Ines Aldercott",
            "Tobias Renwick",
            "Mara Vell",
            "Jonah Castellane",
            "Priya Anand",
            "Emil Sørby",
            "Lucía Ferrer",
            "Theo Blackwood",
        )

    private val all = listOf(Salt, Moth, Engine, Carto, Neon, Ferry, Thunder, Glasshouse, Kite, Orchard, Account)

    /** Names and descriptions, which no language of the app translates. */
    val texts: Set<String> = all.flatMap { listOfNotNull(it.name, it.description) + it.seasons.flatten() }.toSet()

    private val catalogs =
        listOf(
            Triple("series", "Popular series", listOf(Salt, Moth, Engine, Account)),
            Triple("movie", "Popular movies", listOf(Kite, Carto, Glasshouse, Neon, Orchard, Thunder, Ferry, Account)),
            Triple("night", "For late evenings", listOf(Ferry, Neon, Salt, Glasshouse, Moth, Thunder, Engine)),
        )

    private val manifest =
        buildJsonObject {
            put("id", "test.cinema")
            put("name", "cinema")
            put("version", "1.0.0")
            putJsonArray("types") { listOf("movie", "series").forEach { add(it) } }
            putJsonArray("resources") { listOf("catalog", "meta", "stream").forEach { add(it) } }
            put(
                "catalogs",
                buildJsonArray {
                    catalogs.forEach { (id, name) ->
                        add(
                            buildJsonObject {
                                put("type", if (id == "night") "movie" else id)
                                put("id", id)
                                put("name", name)
                            },
                        )
                    }
                },
            )
        }

    /** The key of a row on Home when this is the first add-on that was installed. */
    const val SERIES = "1-series-series"
    const val MOVIES = "1-movie-movie"
    const val NIGHT = "1-movie-night"

    /** While [isSilentAbout] says so for a resource, asking for it fails. */
    fun addon(
        hasStreams: () -> Boolean = { true },
        isSilentAbout: (resource: String) -> Boolean = { false },
        /** Its series, if the add-on names it. */
        imdbId: String? = null,
        /** Whether its series are animation from Japan. */
        isAnime: Boolean = false,
        /** Its titles have an IMDb ID, [imdbOf]. */
        hasImdbIds: Boolean = false,
        /** Follows every description on the page of a title. */
        moreText: () -> String = { "" },
        /** The page of its series says everything an extended add-on can. */
        isRich: Boolean = false,
        /** Its series has named seasons, people with roles and facts about episodes. Asked for each answer. */
        isExtended: () -> Boolean = { false },
        /** The first season of its series has a poster, the second one only if this says so. Asked for each answer. */
        seasonPosters: () -> SeasonPosters = { SeasonPosters.None },
        /** A trailer of every title that is no video of YouTube. Asked for each answer. */
        webTrailer: () -> String? = { null },
    ) = ScriptedAddon("cinema", manifest) { call ->
        if (isSilentAbout(call.resource)) return@ScriptedAddon AddonReply.Status(500)
        when (call.resource) {
            "manifest" -> {
                AddonReply.Json(manifest.toString())
            }

            "catalog" -> {
                val titles = catalogs.first { it.first == call.id }.third
                AddonReply.Json(
                    buildJsonObject {
                        put("metas", buildJsonArray { titles.forEach { add(card(it)) } })
                    }.toString(),
                )
            }

            "meta" -> {
                all.find { it.id == call.id && !it.isPoor }?.let {
                    AddonReply.Json(
                        meta(it, imdbId, isAnime, moreText(), hasImdbIds, isRich && it == Salt, isExtended() && it == Salt, webTrailer())
                            .withSeasonPosters(if (it == Salt) seasonPosters() else SeasonPosters.None)
                            .toString(),
                    )
                }
                    ?: AddonReply.Status(404)
            }

            "stream" if !hasStreams() -> {
                AddonReply.Json("""{"streams":[]}""")
            }

            "stream" -> {
                AddonReply.Json("""{"streams":[{"name":"1080p","url":"https://cinema.test/${call.id}.mp4"}]}""")
            }

            else -> {
                AddonReply.Status(404)
            }
        }
    }

    /** Lists [films] as similar to any film and [series] as similar to any series, also by their [imdbOf]. */
    fun similar(
        films: () -> List<String> = { listOf("thunder", "glasshouse", "kite", "carto") },
        series: () -> List<String> = { listOf("moth", "engine") },
    ): ScriptedAddon {
        val manifest =
            DodoJson
                .parseToJsonElement(
                    """{"id":"test.likes","name":"Likes","version":"1.0.0","types":["movie","series"],"resources":["catalog"],"catalogs":[
                    {"type":"movie","id":"like","name":"Like","extra":[{"name":"similar","isRequired":true}]},
                    {"type":"series","id":"like","name":"Like","extra":[{"name":"similar","isRequired":true}]}]}""",
                ).jsonObject
        return ScriptedAddon("likes", manifest) { call ->
            if (call.resource == "manifest") return@ScriptedAddon AddonReply.Json(manifest.toString())
            val cards =
                (if (call.type == "movie") films() else series()).map { id ->
                    val entry = all.first { it.id == id || imdbOf(it.id) == id }
                    JsonObject(card(entry) + ("id" to JsonPrimitive(id)))
                }
            AddonReply.Json(buildJsonObject { put("metas", JsonArray(cards)) }.toString())
        }
    }

    /** The same titles in one catalog with genres. */
    fun shelf(): ScriptedAddon {
        val genres = all.flatMap { it.genres }.distinct()
        val manifest =
            buildJsonObject {
                put("id", "test.shelf")
                put("name", "Shelf")
                put("version", "1.0.0")
                putJsonArray("types") { add("movie") }
                putJsonArray("resources") { add("catalog") }
                put(
                    "catalogs",
                    DodoJson.parseToJsonElement(
                        """[{"type":"movie","id":"all","name":"Top rated","extra":[{"name":"genre","options":${genres.map {
                            "\"$it\""
                        }}}]}]""",
                    ),
                )
            }
        return ScriptedAddon("shelf", manifest) { call ->
            val genre = call.extra["genre"]?.replace("%20", " ")
            val found = all.filter { genre == null || genre in it.genres }
            AddonReply.Json(buildJsonObject { put("metas", buildJsonArray { found.forEach { add(card(it)) } }) }.toString())
        }
    }

    /** The same titles in an add-on that can search them and also has two channels. */
    fun archive(): ScriptedAddon {
        val manifest =
            DodoJson
                .parseToJsonElement(
                    """{"id":"test.archive","name":"Archive","version":"1.0.0","types":["movie","series","tv"],"resources":["catalog"],"catalogs":[
                    {"type":"movie","id":"find","name":"Find","extra":[{"name":"search","isRequired":true}]},
                    {"type":"series","id":"find","name":"Find","extra":[{"name":"search","isRequired":true}]},
                    {"type":"tv","id":"find","name":"Find","extra":[{"name":"search","isRequired":true}]}]}""",
                ).jsonObject
        return ScriptedAddon("archive", manifest) { call ->
            val text = call.extra["search"]?.replace("%20", " ").orEmpty()
            val channels =
                listOf(
                    "The Harbor Channel",
                    "Theater Live",
                ).map { Entry(id = it.lowercase(), name = it, year = "", type = "tv") }
            val isCast = Cast.any { it.equals(text, ignoreCase = true) }
            val found = (all + channels).filter { it.type == call.type && (isCast || it.name.contains(text, ignoreCase = true)) }
            AddonReply.Json(buildJsonObject { put("metas", buildJsonArray { found.forEach { add(card(it)) } }) }.toString())
        }
    }

    fun imdbOf(id: String) = "tt900000" + all.indexOfFirst { it.id == id }.toString().padStart(2, '0')

    /** Trakt, as far as it is asked without an account. */
    fun trakt(isBroken: () -> Boolean = { false }): ScriptedAddon {
        fun title(id: String): JsonObject {
            val entry = all.first { it.id == id }
            return buildJsonObject {
                put("title", entry.name)
                put("year", entry.year.take(4).toInt())
                put("released", "${entry.year.take(4)}-03-01")
                put("ids", buildJsonObject { put("imdb", imdbOf(id)) })
                put("images", buildJsonObject { putJsonArray("poster") { add(art("poster", id)) } })
            }
        }
        val movies = listOf("thunder", "glasshouse", "kite", "orchard", "account", "carto")
        return ScriptedAddon("trakt", buildJsonObject { put("id", "trakt") }, host = "api.trakt.tv") { call ->
            if (isBroken()) return@ScriptedAddon AddonReply.Status(500)
            val isMovie = call.path.startsWith("/movies/")
            AddonReply.Json(
                when {
                    call.path.endsWith("/ratings") -> {
                        """{"trakt":{"rating":8.22},"imdb":{"rating":7.1},"rotten_tomatoes":{"rating":94}}"""
                    }

                    call.path.endsWith("/related") -> {
                        buildJsonArray { (if (isMovie) movies else listOf("engine", "moth")).forEach { add(title(it)) } }.toString()
                    }

                    call.path.endsWith("/popular") -> {
                        """[{"name":"Popular Movies","item_count":250,"ids":{"trakt":1,"slug":"popular-movies"}},
                        {"name":"Night Crossing Collection","item_count":3,"ids":{"trakt":2,"slug":"night-crossing-collection"}}]"""
                    }

                    call.path.startsWith("/lists/") -> {
                        buildJsonArray {
                            listOf("carto", "ferry", "neon").forEach { add(buildJsonObject { put("movie", title(it)) }) }
                        }.toString()
                    }

                    else -> {
                        """{"network":"Harbor One","status":"returning series"}"""
                    }
                },
            )
        }
    }

    const val SEASON_OVERVIEW =
        "The mast comes down in the first storm, and the caller moves closer to the coast with every night. " +
            "The station has six nights to find out who is speaking, and which of the ships is next."

    /** The people of one episode: more guest stars than the panel names, and somebody else. */
    private const val GUESTS =
        """[{"name":"Ari Sol","role":"guestStar"},{"name":"Bo Reed","role":"GuestStar"},{"name":"Kit Moor","role":"writer"},
            {"name":"Cleo Vann","role":"guestStar"},{"name":"Dov Lind","role":"guestStar"}]"""

    private const val SEASONS =
        """[{"season":1,"name":"The First Calls"},{"season":2,"name":"The Storm Season","overview":"$SEASON_OVERVIEW"}]"""

    private data class Person(
        val name: String,
        val role: String,
        val character: String? = null,
        val photo: String? = null,
    )

    private val People =
        listOf(
            Person("Ines Aldercott", "actor", "Night host", "moth"),
            Person("Nils Aker", "creator", photo = "kite"),
            Person("Tobias Renwick", "actor", "The caller", "ferry"),
            Person("Sanne Holt", "writer"),
            Person("Ola Brandvik", "director", photo = "neon"),
            Person("Mara Vell", "guestStar", "Harbour master", "orchard"),
        )

    private const val RICH = """{"originalTitle":"Salz und Rauschen","certification":"PG-13","certificationLocal":"16",
        "networks":["Harbor One"],"studios":["Tidewater"],"airDays":["Monday","Thursday"],"airTime":"21:00",
        "criticRating":91,"ratings":[{"source":"imdb","value":8.1},{"source":"tomatoesAudience","value":"84"},
        {"source":"metacritic","value":77},{"source":"letterboxd","value":4.1},{"source":"rogerebert","value":3.5},
        {"source":"tmdb","value":82,"scale":100}]}"""

    /** Which seasons of the first series have a poster. */
    enum class SeasonPosters { None, First, Both }

    private fun JsonObject.withSeasonPosters(posters: SeasonPosters): JsonObject {
        if (posters == SeasonPosters.None) return this
        val byNumber =
            buildJsonObject {
                put("1", art("poster", "kite"))
                if (posters == SeasonPosters.Both) put("2", art("poster", "moth"))
            }
        val extras = buildJsonObject { put("seasonPosters", byNumber) }
        val meta = getValue("meta").jsonObject
        return JsonObject(this + ("meta" to JsonObject(meta + ("app_extras" to extras))))
    }

    private fun card(entry: Entry): JsonObject =
        buildJsonObject {
            put("id", entry.id)
            put("type", entry.type)
            put("name", entry.name)
            put("releaseInfo", entry.year)
            put("poster", art("poster", entry.id))
            if (entry.isPoor) return@buildJsonObject
            put("background", art("backdrop", entry.id))
            put("logo", art("logo", entry.id))
            // Many add-ons send the rating as a number.
            entry.rating?.let { put("imdbRating", JsonPrimitive(it.toDouble())) }
            put("runtime", entry.runtime)
            put("description", entry.description)
            putJsonArray("genres") { entry.genres.forEach { add(it) } }
        }

    private fun meta(
        entry: Entry,
        imdbId: String? = null,
        isAnime: Boolean = false,
        moreText: String = "",
        hasImdbId: Boolean = false,
        isRich: Boolean = false,
        isExtended: Boolean = false,
        webTrailer: String? = null,
    ): JsonObject =
        buildJsonObject {
            put(
                "meta",
                buildJsonObject {
                    card(entry).forEach { (name, value) -> put(name, value) }
                    entry.description?.let { put("description", it + moreText) }
                    if (isRich) DodoJson.parseToJsonElement(RICH).jsonObject.forEach { (name, value) -> put(name, value) }
                    if (hasImdbId) {
                        put("imdb_id", imdbOf(entry.id))
                        put("app_extras", buildJsonObject { put("certification", "12") })
                    }
                    putJsonArray("cast") { Cast.forEach { add(it) } }
                    putJsonArray("trailerStreams") {
                        listOf("Trailer", "Behind the scenes").forEachIndexed { index, name ->
                            add(
                                buildJsonObject {
                                    put("title", name)
                                    put("ytId", "sample-000$index")
                                },
                            )
                        }
                    }
                    webTrailer?.let { put("trailers", buildJsonArray { add(buildJsonObject { put("source", it) }) }) }
                    putJsonArray("director") { add("Ola Brandvik") }
                    if (entry.seasons.isNotEmpty()) put("videos", episodes(entry, imdbId, isExtended))
                    if (isExtended) {
                        put("seasons", DodoJson.parseToJsonElement(SEASONS))
                        put(
                            "people",
                            buildJsonArray {
                                People.forEach { (name, role, character, photo) ->
                                    add(
                                        buildJsonObject {
                                            put("name", name)
                                            put("role", role)
                                            character?.let { put("character", it) }
                                            photo?.let { put("photo", art("poster", it)) }
                                        },
                                    )
                                }
                            },
                        )
                    }
                    if (isAnime && entry.seasons.isNotEmpty()) {
                        putJsonArray("genres") { add("Animation") }
                        put("country", "Japan")
                    }
                },
            )
        }

    private fun episodes(
        entry: Entry,
        imdbId: String?,
        isExtended: Boolean,
    ) = buildJsonArray {
        entry.seasons.forEachIndexed { season, names ->
            names.forEachIndexed { index, name ->
                add(
                    buildJsonObject {
                        put("id", "${entry.id}:${season + 1}:${index + 1}")
                        put("title", name)
                        put("season", season + 1)
                        if (imdbId != null) {
                            put("imdb_id", imdbId)
                            put("imdbSeason", season + 1)
                            put("imdbEpisode", index + 1)
                        }
                        put("episode", index + 1)
                        put("released", "2025-0${season + 1}-0${index + 1}T00:00:00.000Z")
                        put("thumbnail", art("backdrop", entry.id))
                        put("overview", "“$name”: ${entry.description}")
                        if (isExtended && season == 1) {
                            if (index == 2) put("recap", true)
                            if (index == 3) put("filler", true)
                            put("rating", listOf("7.6", "8.1", "7.9", "8.4", "8.0", "9.1")[index])
                        }
                        if (isExtended && season == 1 && index == 3) put("people", DodoJson.parseToJsonElement(GUESTS))
                    },
                )
            }
        }
    }

    fun art(
        kind: String,
        id: String,
    ): String =
        javaClass
            .getResource("/home-sample/$kind-$id.webp")
            ?.toString()
            .orEmpty()

    /** [profile] stopped these titles halfway, the last one most recently. */
    suspend fun watch(
        profile: ProfileId,
        titles: TitleRepository,
        store: UserStore,
        nowMillis: Long,
    ) {
        val stopped =
            listOf(
                Stopped(Salt, 30.minutes, 48.minutes, EpisodeKey.of(2, 4)),
                Stopped(Thunder, 60.minutes, 122.minutes),
                Stopped(Engine, 5.minutes, 44.minutes, EpisodeKey.of(3, 1)),
                Stopped(Ferry, 56.minutes, 97.minutes),
                Stopped(Moth, 32.minutes, 52.minutes, EpisodeKey.of(1, 3)),
            )
        stopped.forEachIndexed { index, item ->
            val title = titles.know(profile, item.entry)
            val time = nowMillis - (stopped.size - index) * 60_000L
            val recorder = PlaybackRecorder(store, PlaybackReporter.None, "seed-$index", { time }, onSaveFailed = { error("not saved") })
            val at = item.at.inWholeMilliseconds
            recorder.onEvent(
                PlaybackEvent.FirstPicture(
                    PlayedItem(title, item.episode, stream = null),
                    PlaybackKind.OnDemand(item.length.inWholeMilliseconds),
                    at,
                ),
            )
            recorder.onEvent(PlaybackEvent.Left(at))
        }
    }

    /** [profile] stopped in the middle of an episode, and only its season and number are known, as after an import. */
    suspend fun watchUnnamed(
        profile: ProfileId,
        titles: TitleRepository,
        store: UserStore,
        nowMillis: Long,
    ) {
        val fields = TitleFields(name = Salt.name)
        val title = titles.ensure(profile, TitleSource.Hint(TitleAnswer(TitleKind.Series, "series", Salt.id, fields = fields)))
        store.play(title, EpisodeKey.of(2, 4), nowMillis - 60_000, share = 0.5)
    }

    private suspend fun TitleRepository.know(
        profile: ProfileId,
        entry: Entry,
    ): TitleId {
        val query = StremioQueries.meta("https://cinema.test/manifest.json", entry.type, entry.id)
        val answer = checkNotNull(query.read(DodoJson.parseToJsonElement(meta(entry).toString()).jsonObject))
        return ensure(profile, TitleSource.Loaded(listOf(answer.toTitleAnswer(titleKindOf(entry.type))), everyAddonAnswered = true))
    }

    /** The titles of My List by the time they were added, the last one most recently. */
    private val listed = listOf(Salt, Engine, Carto, Orchard, Moth, Thunder, Kite, Ferry, Glasshouse, Account, Neon)

    /**
     * [profile] put every title into My List and saw some of it: "Salt & Static" has a new episode, "Moth Season" goes on,
     * "The Quiet Engine", "Copper Orchard" and "Small Hours Ferry" are finished, "A Field Guide to Thunder" stopped halfway.
     */
    suspend fun fillMyList(
        profile: ProfileId,
        titles: TitleRepository,
        store: UserStore,
        nowMillis: Long,
    ) {
        val known = listed.associateWith { titles.know(profile, it) }
        listed.forEachIndexed {
            index,
            entry,
            ->
            ListStore(store) { nowMillis - (listed.size - index) * 60_000L }.add(known.getValue(entry))
        }
        // The day before its last episode came out.
        val beforeRelease = Instant.parse("2025-02-05T20:00:00Z").toEpochMilliseconds()
        store.play(known.getValue(Salt), EpisodeKey.of(2, 5), beforeRelease)
        store.play(known.getValue(Moth), EpisodeKey.of(1, 1), nowMillis - 3.days.inWholeMilliseconds)
        listOf(1 to 1, 2 to 1, 3 to 1, 3 to 2).forEachIndexed { index, (season, number) ->
            store.play(known.getValue(Engine), EpisodeKey.of(season, number), nowMillis - (9 - index).days.inWholeMilliseconds)
        }
        store.play(known.getValue(Orchard), EpisodeKey.Title, nowMillis - 4.days.inWholeMilliseconds)
        store.play(known.getValue(Ferry), EpisodeKey.Title, nowMillis - 2.days.inWholeMilliseconds)
        store.play(known.getValue(Thunder), EpisodeKey.Title, nowMillis - 1.days.inWholeMilliseconds, share = 0.5)
    }

    /** [profile] watched on several days: three episodes of "Salt & Static" yesterday, and "Glasshouse Nine" long ago. */
    suspend fun fillHistory(
        profile: ProfileId,
        titles: TitleRepository,
        store: UserStore,
        nowMillis: Long,
    ) {
        val hour = 1.hours.inWholeMilliseconds
        val day = 1.days.inWholeMilliseconds
        val salt = titles.know(profile, Salt)
        store.play(titles.know(profile, Neon), EpisodeKey.Title, nowMillis - hour)
        store.play(titles.know(profile, Moth), EpisodeKey.of(1, 1), nowMillis - 3 * hour)
        listOf(4, 3, 2).forEachIndexed { index, number ->
            store.play(salt, EpisodeKey.of(1, number), nowMillis - 10 * hour - index * hour)
        }
        store.play(titles.know(profile, Ferry), EpisodeKey.Title, nowMillis - 13 * hour - hour / 2)
        store.play(salt, EpisodeKey.of(1, 1), nowMillis - 3 * day)
        store.play(titles.know(profile, Kite), EpisodeKey.Title, nowMillis - 10 * day)
        store.play(titles.know(profile, Orchard), EpisodeKey.Title, nowMillis - 40 * day)
        store.play(titles.know(profile, Glasshouse), EpisodeKey.Title, nowMillis - 400 * day)
    }

    /** [profile] watched the same movie on each of [days] days, two years ago. */
    suspend fun watchDaily(
        profile: ProfileId,
        titles: TitleRepository,
        store: UserStore,
        nowMillis: Long,
        days: Int,
    ) {
        val title = titles.know(profile, Kite)
        repeat(days) { store.play(title, EpisodeKey.Title, nowMillis - (800 + it).days.inWholeMilliseconds) }
    }

    /** [profile] watched one episode [times] times on a single day, as an import may say. */
    suspend fun binge(
        profile: ProfileId,
        titles: TitleRepository,
        store: UserStore,
        nowMillis: Long,
        times: Int,
    ) {
        val title = titles.know(profile, Engine)
        repeat(times) { store.play(title, EpisodeKey.of(1, 1), nowMillis - 5.days.inWholeMilliseconds - it * 1_000L) }
    }

    /** "Small Hours Ferry" and two episodes of "Salt & Static" are in [files], the others wait, stopped or need somebody. */
    suspend fun fillDownloads(
        profile: ProfileId,
        titles: TitleRepository,
        store: UserStore,
        files: Path,
    ) {
        val salt = titles.know(profile, Salt)
        val gigabyte = 1_000_000_000L
        FileSystem.SYSTEM.createDirectories(files)
        listOf(
            Saved(titles.know(profile, Ferry), EpisodeKey.Title, "done", 1_420_000_000, 1_420_000_000),
            Saved(titles.know(profile, Thunder), EpisodeKey.Title, "paused", gigabyte * 3 / 2, gigabyte * 2),
            Saved(titles.know(profile, Orchard), EpisodeKey.Title, "failed", 0, gigabyte, failure = "gone"),
            Saved(salt, EpisodeKey.of(1, 1), "done", 640_000_000, 640_000_000),
            Saved(salt, EpisodeKey.of(1, 2), "done", 655_000_000, 655_000_000),
            Saved(salt, EpisodeKey.of(1, 3), "queued", 210_000_000, 610_000_000),
            Saved(salt, EpisodeKey.of(1, 4), "queued", 0, null),
        ).forEachIndexed { index, saved ->
            FileSystem.SYSTEM.write(files / "file-$index") { writeUtf8("video") }
            store.write<Unit> {
                downloadQueriesQueries.restoreDownload(
                    id = index + 1L,
                    title = saved.title.value,
                    episode = saved.episode.value,
                    addon = 0,
                    streamKey = null,
                    bingeGroup = null,
                    url = null,
                    headers = null,
                    fileName = "file-$index",
                    state = saved.state,
                    failure = saved.failure,
                    bytesDone = saved.done,
                    bytesTotal = saved.total,
                    createdAt = index.toLong(),
                    finishedAt = null,
                )
            }
        }
    }

    private class Saved(
        val title: TitleId,
        val episode: EpisodeKey,
        val state: String,
        val done: Long,
        val total: Long?,
        val failure: String? = null,
    )

    /** Plays a video of 48 minutes until [share] of it, at one moment. Most of it counts as watched. */
    private suspend fun UserStore.play(
        title: TitleId,
        episode: EpisodeKey,
        at: Long,
        share: Double = 0.95,
    ) {
        val recorder = PlaybackRecorder(this, PlaybackReporter.None, "$title-$episode-$at", { at }, onSaveFailed = { error("not saved") })
        val length = 48.minutes
        recorder.onEvent(
            PlaybackEvent.FirstPicture(PlayedItem(title, episode, stream = null), PlaybackKind.OnDemand(length.inWholeMilliseconds), 0),
        )
        recorder.onEvent(PlaybackEvent.Left((length * share).inWholeMilliseconds))
    }

    private class Stopped(
        val entry: Entry,
        val at: Duration,
        val length: Duration,
        val episode: EpisodeKey = EpisodeKey.Title,
    )
}
