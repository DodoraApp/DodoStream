package app.dodora.dodostream.core.data.request

import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** How much the user is waiting for an answer. The first is the most important. */
enum class Importance {
    Playback,

    /** What the user just opened. */
    Opened,

    /** On the screen, but not asked for. */
    Visible,

    /** About to come into view. */
    Nearby,
    Background,
}

/** What an add-on is asked for. [limit] is the time for one complete answer. [key] is stored and never changes. */
enum class RequestKind(
    val key: String,
    val limit: Duration,
) {
    Manifest("manifest", 10.seconds),
    Catalog("catalog", 15.seconds),
    Search("search", 15.seconds),
    Meta("meta", 15.seconds),
    Streams("streams", 20.seconds),
    Subtitles("subtitles", 15.seconds),

    /** Asked of IntroDB, not of an add-on. */
    Intro("intro", 10.seconds),

    /** Asked of ARM, not of an add-on. */
    AnimeIds("anime-ids", 10.seconds),

    /** Asked of AniSkip, not of an add-on. */
    SkipTimes("skip-times", 10.seconds),

    /** Asked of Trakt without an account, not of an add-on. */
    TitleFacts("title-facts", 10.seconds),
    TitleRatings("title-ratings", 10.seconds),
    SimilarTitles("similar-titles", 10.seconds),
    TitleLists("title-lists", 10.seconds),
    FilmSeries("film-series", 10.seconds),
}

/**
 * One question to one add-on. Two requests with the same address are the same request. [path] follows the add-on's
 * base address, such as `/meta/movie/tt1.json`.
 */
data class AddonRequest(
    val manifestUrl: String,
    val kind: RequestKind,
    val path: String,
    /** What the server wants to know about the app. Never anything about the user. */
    val headers: Map<String, String> = emptyMap(),
) {
    /** A configuration in the query of the manifest URL belongs to every request. */
    val url: String
        get() {
            val address = manifestUrl.substringBefore('?')
            val query = manifestUrl.removePrefix(address)
            return address.removeSuffix(MANIFEST_PATH) + path + query
        }

    /** The address may hold a personal key, so it never gets into a log. */
    override fun toString() = "AddonRequest(${kind.key})"

    companion object {
        const val MANIFEST_PATH = "/manifest.json"

        fun manifest(manifestUrl: String) = AddonRequest(manifestUrl, RequestKind.Manifest, MANIFEST_PATH)
    }
}

/** The answer as the add-on sent it. [body] is null when it knows nothing about the question. */
class RawAnswer(
    val body: String?,
    val receivedAt: Long,
)

/** Why there is no answer. It never contains an address, because that may hold a personal key. */
class RequestError(
    val reason: Reason,
    /** Before this time another request makes no sense. */
    val retryAt: Long? = null,
    val detail: String? = null,
) : Exception(listOfNotNull(reason.name, detail).joinToString(": ")) {
    enum class Reason {
        /** The device has no network. */
        Offline,

        /** The add-on failed several times in a row and is left alone for a while. */
        Resting,
        NoConnection,
        TooSlow,

        /** The server answered with an error. */
        Refused,

        /** An answer came, but it makes no sense. */
        Unreadable,

        /** The address of the add-on is none. */
        BadAddress,

        /** The system keeps the app away from the home network, and the user did not allow it. */
        HomeNetworkForbidden,
    }
}
