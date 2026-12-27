package app.dodora.dodostream.core.data.cache

import app.dodora.dodostream.core.data.request.AddonRequest
import kotlinx.serialization.json.JsonObject
import kotlin.time.Duration

/** A [request], how to read its answer and how long to keep it. */
class AddonQuery<T : Any>(
    val request: AddonRequest,
    /** Depends on the answer: a running series changes more often than a movie. */
    val policy: (T) -> CachePolicy,
    /** How long "nothing found" counts. */
    val nothingFound: Duration,
    /** False for what must not outlive the app, such as links with personal keys. */
    val onDisk: Boolean = true,
    /** Set for answers about one title, which no other title may share. */
    val look: (T) -> Look? = { null },
    /** The answer is a list, which [read] gets as the value [LIST] of an object. */
    val isList: Boolean = false,
    /** Null means that the add-on found nothing. Throws when the answer makes no sense. */
    val read: (JsonObject) -> T?,
) {
    companion object {
        const val LIST = "list"
    }
}
