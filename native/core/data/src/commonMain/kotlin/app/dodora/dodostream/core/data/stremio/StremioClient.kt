package app.dodora.dodostream.core.data.stremio

import app.dodora.dodostream.core.data.addons.FoundAddon
import app.dodora.dodostream.core.data.request.AddonRequest
import app.dodora.dodostream.core.data.request.Importance
import app.dodora.dodostream.core.data.request.RequestError
import app.dodora.dodostream.core.data.request.RequestError.Reason
import app.dodora.dodostream.core.data.request.RequestLayer
import app.dodora.dodostream.core.model.DodoJson
import app.dodora.dodostream.core.model.Manifest

/** Loads the manifest of an add-on. Everything else goes through the cache, see [StremioQueries]. */
class StremioClient(
    private val requests: RequestLayer,
) {
    /** Throws a [RequestError] when there is no usable manifest at [manifestUrl]. */
    suspend fun fetchManifest(
        manifestUrl: String,
        importance: Importance = Importance.Opened,
    ): FoundAddon {
        if (!manifestUrl.substringBefore('?').endsWith(AddonRequest.MANIFEST_PATH)) throw RequestError(Reason.BadAddress)
        // When the user is asking, an earlier failure does not count.
        if (importance == Importance.Opened) requests.wake(manifestUrl)
        val body = requests.fetch(AddonRequest.manifest(manifestUrl), importance).body
        val manifest =
            try {
                body?.let { DodoJson.decodeFromString(Manifest.serializer(), it) }
            } catch (_: IllegalArgumentException) {
                null
            }
        if (body == null ||
            manifest == null ||
            manifest.id.isBlank() ||
            manifest.version.isBlank() ||
            manifest.name.isBlank() ||
            manifest.resources.isEmpty() ||
            manifest.types.isEmpty()
        ) {
            throw RequestError(if (body == null) Reason.Refused else Reason.Unreadable)
        }
        return FoundAddon(manifestUrl, manifest, body)
    }
}
