package app.dodora.dodostream.core.data.testing

import app.dodora.dodostream.core.data.testing.AddonReply.Json
import app.dodora.dodostream.core.data.testing.AddonReply.Refuse
import app.dodora.dodostream.core.data.testing.AddonReply.Silence
import app.dodora.dodostream.core.data.testing.AddonReply.Status
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/**
 * The fixed cast of `docs/test-setup.md`. Every call makes new add-ons, so no test sees the counts of another. All
 * know the same titles: movies [movieId] 1 to [MOVIES] and series [seriesId] 1 to [SERIES]; an even series has ended.
 */
object LineUps {
    const val MOVIES = 120
    const val SERIES = 4

    /** The page size of the protocol; a shorter page is the last one. */
    const val PAGE = 100

    /** For every feature. */
    fun normal() = ScriptedAddons(normalCast())

    /** For every feature that loads something. */
    fun rough() = ScriptedAddons(normalCast() + listOf(slow(), flaky(), down(), broken()))

    fun movieId(number: Int) = "tt90${number.toString().padStart(5, '0')}"

    fun seriesId(number: Int) = "tt91${number.toString().padStart(5, '0')}"

    private fun normalCast() = listOf(main(), overlap(), streams())

    /** Fast and complete. */
    fun main() = library("main", catalog = "Popular", subtitles = true)

    /** The titles of [main] with other names and artwork; a description is always missing, a poster every second time. */
    fun overlap() = library("overlap", catalog = "Popular", describe = { name, id, title -> otherwise(name, id, title) })

    /** Streams only, with the hints that the next episode and the player need. */
    fun streams(): ScriptedAddon {
        val manifest = manifest("streams", catalog = null, "stream")
        return ScriptedAddon("streams", manifest) { call ->
            if (call.resource == "stream") Json(streams("streams", call.id)) else otherReply(manifest, call)
        }
    }

    /** Correct, but only after eight seconds. */
    fun slow() = library("slow", catalog = "Slow", delayMillis = 8_000)

    /** Every address answers 500, then 429 with a wait of three seconds, then correctly. */
    fun flaky(): ScriptedAddon {
        val healthy = library("flaky", catalog = "Flaky")
        return ScriptedAddon("flaky", manifest("flaky", "Flaky", "stream")) { call ->
            when (call.count) {
                1 -> Status(500)
                2 -> Status(429, retryAfterSeconds = 3)
                else -> healthy.reply(call)
            }
        }
    }

    /** Refuses the connection; a request for streams is accepted and never answered. */
    fun down() =
        ScriptedAddon("down", manifest("down", "Down", "stream")) { call ->
            if (call.resource == "stream") Silence else Refuse
        }

    /** Good entries between unusable ones, and metadata that is no JSON at all. */
    fun broken(): ScriptedAddon {
        val manifest = manifest("broken", "Broken", "stream")
        return ScriptedAddon("broken", manifest) { call ->
            when (call.resource) {
                "catalog" -> {
                    Json(
                        """{"metas":[
                        {"id":"${movieId(1)}","type":"movie","name":"Good one"},
                        {"type":"movie","name":"No ID"},
                        "not an object",
                        {"id":["wrong"],"type":"movie","name":"ID of the wrong type"},
                        {"id":"${movieId(2)}","type":"movie","name":"Good but for its genres","genres":"Drama"},
                        null,
                        {"id":"${movieId(3)}"}
                        ]}""",
                    )
                }

                "meta" -> {
                    Json("""{"meta":{"id":"${call.id}","name":""")
                }

                "stream" -> {
                    Json("""{"streams":[{"name":"Nothing to play"},7,{"name":"Good one","url":"https://broken.test/1.mp4"}]}""")
                }

                else -> {
                    otherReply(manifest, call)
                }
            }
        }
    }

    /** An add-on with catalogs of movies and series, their metadata and streams. */
    private fun library(
        name: String,
        catalog: String,
        subtitles: Boolean = false,
        delayMillis: Long = ScriptedAddon.FAST_MILLIS,
        describe: JsonObjectBuilder.(name: String, id: String, title: String) -> Unit = { name, id, title -> completely(name, id, title) },
    ): ScriptedAddon {
        val resources = listOfNotNull("stream", "subtitles".takeIf { subtitles }).toTypedArray()
        val manifest = manifest(name, catalog, *resources)
        return ScriptedAddon(name, manifest, delayMillis) { call ->
            when (call.resource) {
                "catalog" -> page(call) { id, title -> describe(name, id, title) }
                "meta" -> meta(call, name) { id, title -> describe(name, id, title) }
                "stream" -> if (titleOf(call.id) == null) Json("""{"streams":[]}""") else Json(streams(name, call.id))
                "subtitles" -> if (subtitles) Json(subtitles(name)) else Status(404)
                else -> otherReply(manifest, call)
            }
        }
    }

    /** The manifest, and a missing page for everything the add-on does not know. */
    private fun otherReply(
        manifest: JsonObject,
        call: AddonCall,
    ): AddonReply = if (call.resource == "manifest") Json(manifest.toString()) else Status(404)

    private fun manifest(
        name: String,
        catalog: String?,
        vararg others: String,
    ) = buildJsonObject {
        put("id", "test.$name")
        put("name", name)
        put("version", "1.0.0")
        putJsonArray("types") {
            add("movie")
            add("series")
        }
        putJsonArray("idPrefixes") { add("tt") }
        putJsonArray("resources") {
            if (catalog != null) {
                add("catalog")
                add("meta")
            }
            others.forEach { add(it) }
        }
        putJsonArray("catalogs") {
            for (type in if (catalog == null) emptyList() else listOf("movie", "series")) {
                add(
                    buildJsonObject {
                        put("type", type)
                        put("id", "top")
                        put("name", catalog)
                        putJsonArray("extra") {
                            for (extra in listOf("search", "skip")) add(buildJsonObject { put("name", extra) })
                        }
                    },
                )
            }
        }
    }

    private fun JsonObjectBuilder.completely(
        name: String,
        id: String,
        title: String,
    ) {
        put("name", title)
        put("poster", "https://$name.test/poster/$id.jpg")
        put("background", "https://$name.test/background/$id.jpg")
        put("description", "What happens in $title.")
        put("releaseInfo", "2024")
        putJsonArray("genres") { add("Drama") }
    }

    private fun JsonObjectBuilder.otherwise(
        name: String,
        id: String,
        title: String,
    ) {
        put("name", "$title, retold")
        if (id.last().digitToInt() % 2 == 1) put("poster", "https://$name.test/other/$id.jpg")
        put("logo", "https://$name.test/logo/$id.png")
    }

    private fun page(
        call: AddonCall,
        describe: JsonObjectBuilder.(id: String, title: String) -> Unit,
    ): AddonReply {
        val all =
            when (call.type) {
                "movie" -> (1..MOVIES).map { movieId(it) to "Movie $it" }
                "series" -> (1..SERIES).map { seriesId(it) to "Series $it" }
                else -> return Status(404)
            }
        val search = call.extra["search"]?.replace("%20", " ")
        val found = all.filter { (_, title) -> search == null || title.contains(search, ignoreCase = true) }
        val metas =
            found.drop(call.extra["skip"]?.toInt() ?: 0).take(PAGE).map { (id, title) ->
                buildJsonObject {
                    put("id", id)
                    put("type", call.type)
                    describe(id, title)
                }
            }
        return Json(buildJsonObject { put("metas", JsonArray(metas)) }.toString())
    }

    private fun meta(
        call: AddonCall,
        name: String,
        describe: JsonObjectBuilder.(id: String, title: String) -> Unit,
    ): AddonReply {
        val title = titleOf(call.id) ?: return Status(404)
        val number = title.substringAfter(" ").toInt()
        val meta =
            buildJsonObject {
                put("id", call.id)
                put("type", call.type)
                describe(call.id, title)
                putJsonObject("ids") {
                    put("imdb", call.id)
                    if (name == "main") put("tmdb", 64_000 + number) else put("tmdb", (64_000 + number).toString())
                }
                if (call.type == "series") {
                    put("status", if (number % 2 == 0) "Ended" else "Continuing")
                    put("videos", episodes(call.id, name))
                }
            }
        return Json(buildJsonObject { put("meta", meta) }.toString())
    }

    /** Two seasons with three episodes each, and one special. */
    private fun episodes(
        id: String,
        name: String,
    ) = buildJsonArray {
        for ((season, episode) in listOf(0 to 1) + (1..2).flatMap { season -> (1..3).map { season to it } }) {
            add(
                buildJsonObject {
                    put("id", "$id:$season:$episode")
                    put("title", "Episode $episode")
                    put("season", season)
                    put("episode", episode)
                    put("released", "2024-0${season + 1}-0${episode}T00:00:00.000Z")
                    putJsonObject("ids") {
                        put("imdb", "$id:$season:$episode")
                        val tvdb = 91_000 + season * 10 + episode
                        if (name == "main") put("tvdb", tvdb) else put("tvdb", tvdb.toString())
                    }
                    if (name == "main") put("rating", 8.4) else put("rating", "7.9")
                },
            )
        }
    }

    private fun titleOf(id: String): String? {
        val series = id.substringBefore(":")
        return (1..MOVIES).find { movieId(it) == series }?.let { "Movie $it" }
            ?: (1..SERIES).find { seriesId(it) == series }?.let { "Series $it" }
    }

    private fun streams(
        name: String,
        id: String,
    ) = buildJsonObject {
        putJsonArray("streams") {
            for (quality in listOf("1080p", "720p")) {
                add(stream(name, id, quality))
            }
        }
    }.toString()

    private fun stream(
        name: String,
        id: String,
        quality: String,
    ): JsonObject =
        buildJsonObject {
            put("name", "$name $quality")
            put("url", "https://$name.test/$quality/$id.mp4")
            if (name == "streams") {
                putJsonObject("behaviorHints") {
                    put("bingeGroup", "$name-$quality")
                    putJsonObject("proxyHeaders") { putJsonObject("request") { put("Referer", JsonPrimitive("https://$name.test/")) } }
                }
            }
        }

    private fun subtitles(name: String) =
        """{"subtitles":[{"id":"1","lang":"eng","url":"https://$name.test/en.srt"},{"id":"2","lang":"ger","url":"https://$name.test/de.srt"}]}"""
}
