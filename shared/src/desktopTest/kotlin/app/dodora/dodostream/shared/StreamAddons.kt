package app.dodora.dodostream.shared

import app.dodora.dodostream.core.data.testing.AddonReply
import app.dodora.dodostream.core.data.testing.ScriptedAddon
import app.dodora.dodostream.core.model.streams.GIGABYTE
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

/** Invented add-ons with nothing but streams, written the way real ones do it. */
object StreamAddons {
    fun all() = listOf(lantern(), harbor(), silent(), slow())

    /** Has nothing but subtitles: a German file that is gone, a German one that works, and an English one. */
    fun chorus() =
        ScriptedAddon("chorus", manifest("chorus", "subtitles")) { call ->
            when (call.resource) {
                "subtitles" -> AddonReply.Json(subtitles("ger" to "gone.srt", "ger" to "de.srt", "eng" to "en.srt"))
                "de.srt" -> AddonReply.Json(wholeFilm("Das Meer war ruhig in dieser Nacht."))
                "en.srt" -> AddonReply.Json(wholeFilm("The sea was calm that night."))
                else -> AddonReply.Status(404)
            }
        }

    private fun subtitles(vararg files: Pair<String, String>) =
        buildJsonObject {
            putJsonArray("subtitles") {
                files.forEachIndexed { index, (language, file) ->
                    add(
                        buildJsonObject {
                            put("id", "$index")
                            put("lang", language)
                            put("url", "https://chorus.test/$file")
                        },
                    )
                }
            }
        }.toString()

    /** One line that stays from the first to the last minute. */
    private fun wholeFilm(line: String) = "1\n00:00:01,000 --> 01:59:00,000\n$line\n"

    /** Several lines, sizes, groups. */
    fun lantern() =
        addon("lantern") { video ->
            listOf(
                stream(
                    "Lantern\n4K HDR",
                    "$video 2160p.mkv\n💾 14.2 GB  ⚡ direct\n🔊 5.1 · English, German",
                    "2160",
                    "lantern-2160",
                ),
                stream(
                    "Lantern\n1080p",
                    "$video 1080p.mkv\n💾 3.1 GB  ⚡ direct\n🔊 Stereo · English",
                    "1080",
                    "lantern-1080",
                ),
                stream("Lantern\n720p", "$video 720p.mkv\n💾 980 MB", "720", "lantern-720"),
            )
        }

    /** Short, with everything the player cannot open. */
    fun harbor() =
        addon("harbor") {
            listOf(
                stream("Harbor Direct", null, "direct"),
                buildJsonObject {
                    put("name", "Harbor Web")
                    put("description", "Watch on the site")
                    put("externalUrl", "https://harbor.test/watch")
                },
                buildJsonObject {
                    put("name", "Harbor 1080p")
                    put("title", "2.4 GB")
                    put("infoHash", "00112233445566778899aabbccddeeff00112233")
                },
                buildJsonObject {
                    put("name", "Harbor Magnet")
                    put("description", "Not a real magnet link")
                    put("url", "magnet:?xt=urn:btih:00112233445566778899aabbccddeeff00112233")
                },
            )
        }

    /** Says about its streams all an extended add-on can, except for the last one, which says nothing. */
    fun reef(nowMillis: Long) =
        addon("reef") {
            listOf(
                stream(
                    "Reef Fresh",
                    null,
                    "fresh",
                    hints =
                        hints(
                            true,
                            "Kelp",
                            "Tide Archive",
                            published =
                                nowMillis - 2.days.inWholeMilliseconds,
                            gigabytes = 6.0,
                        ),
                ),
                stream(
                    "Reef Old",
                    null,
                    "old",
                    hints =
                        hints(
                            false,
                            "Harbour",
                            "Harbour Index",
                            published =
                                nowMillis - 200.days.inWholeMilliseconds,
                            gigabytes = 1.5,
                        ),
                ),
                stream("Reef Plain", null, "plain"),
            )
        }

    private fun hints(
        cached: Boolean,
        service: String,
        indexer: String,
        published: Long,
        gigabytes: Double,
    ): JsonObject =
        buildJsonObject {
            put("cached", cached)
            put("service", service)
            put("indexer", indexer)
            put("publishDate", Instant.fromEpochMilliseconds(published).toString())
            put("duration", 2400)
            put("videoSize", (gigabytes * GIGABYTE).toLong())
        }

    fun silent() = ScriptedAddon("pier", manifest("pier")) { AddonReply.Status(500) }

    /** Answers so late that no test waits for it. */
    fun slow() = addon("breakwater", delayMillis = 20_000) { listOf(stream("Breakwater 1080p", null, "slow")) }

    fun stream(
        name: String,
        text: String?,
        file: String,
        group: String? = null,
        hints: JsonObject? = null,
    ): JsonObject =
        buildJsonObject {
            put("name", name)
            text?.let { put("title", it) }
            put("url", "https://files.test/$file")
            group?.let { putJsonObject("behaviorHints") { put("bingeGroup", it) } }
            hints?.let { put("behaviorHints", it) }
        }

    fun addon(
        name: String,
        delayMillis: Long = ScriptedAddon.FAST_MILLIS,
        streams: (video: String) -> List<JsonObject>,
    ): ScriptedAddon {
        val manifest = manifest(name)
        return ScriptedAddon(name, manifest, delayMillis) { call ->
            when (call.resource) {
                "manifest" -> {
                    AddonReply.Json(manifest.toString())
                }

                "stream" -> {
                    AddonReply.Json(
                        buildJsonObject {
                            putJsonArray("streams") { streams(call.id.replace(':', '.')).forEach { add(it) } }
                        }.toString(),
                    )
                }

                else -> {
                    AddonReply.Status(404)
                }
            }
        }
    }

    private fun manifest(
        name: String,
        resource: String = "stream",
    ) = buildJsonObject {
        put("id", "test.$name")
        put("name", name.replaceFirstChar { it.uppercase() })
        put("version", "1.0.0")
        putJsonArray("types") { listOf("movie", "series").forEach { add(it) } }
        putJsonArray("resources") { add(resource) }
        putJsonArray("catalogs") {}
    }
}
