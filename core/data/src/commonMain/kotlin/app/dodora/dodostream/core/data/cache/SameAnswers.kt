package app.dodora.dodostream.core.data.cache

import app.dodora.dodostream.core.data.request.AddonRequest

/** What somebody sees of an answer about one title. Two titles do not look the same. */
data class Look(
    val name: String,
    val description: String?,
    val poster: String?,
)

/**
 * Notices when an add-on says the same about different titles. Then it is no answer but a notice, such as one about too many
 * requests, sent as if it were metadata.
 */
internal class SameAnswers {
    private val requests = LinkedHashMap<Pair<String, Look>, MutableSet<AddonRequest>>()

    /** Returns every request that got [look] from this add-on, if they are too many to be true. Else nothing. */
    fun add(
        request: AddonRequest,
        look: Look,
    ): Set<AddonRequest> {
        val key = request.manifestUrl to look
        val same = requests.remove(key) ?: mutableSetOf()
        if (same.size < TOO_MANY) same += request
        requests[key] = same
        if (requests.size > REMEMBERED) requests.remove(requests.keys.first())
        return if (same.size < TOO_MANY) emptySet() else same
    }

    // All start values.
    private companion object {
        const val TOO_MANY = 3
        const val REMEMBERED = 200
    }
}
