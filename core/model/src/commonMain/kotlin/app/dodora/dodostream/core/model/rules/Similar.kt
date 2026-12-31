package app.dodora.dodostream.core.model.rules

import app.dodora.dodostream.core.model.Manifest
import app.dodora.dodostream.core.model.MetaDetail
import app.dodora.dodostream.core.model.library.ExternalId
import app.dodora.dodostream.core.model.library.IdSource
import app.dodora.dodostream.core.model.library.TitleKind
import app.dodora.dodostream.core.model.library.ownIds
import app.dodora.dodostream.core.model.library.toTitleAnswer

/** A catalog to ask for titles like the one it knows as [titleId]. [manifestUrl] may hold a personal key. */
data class SimilarRequest(
    val manifestUrl: String,
    val type: String,
    val catalogId: String,
    /** The name of the extra as the manifest writes it. */
    val extra: String,
    val titleId: String,
)

/**
 * The catalogs of [addons], each a manifest under its address, that list titles like one of [type]: those that require
 * `similar` and nothing else. [ids] are those of the title, its own first. A catalog gets the first that fits one of its
 * prefixes, in the order of the prefixes, and the own ID where it names none.
 */
fun similarRequests(
    type: String,
    ids: List<String>,
    addons: List<Pair<String, Manifest>>,
): List<SimilarRequest> =
    addons.flatMap { (manifestUrl, manifest) ->
        manifest.catalogs.mapNotNull { catalog ->
            val required = catalog.extra.orEmpty().filter { it.isRequired }
            val similar = required.firstOrNull()?.name
            if (catalog.type != type || catalog.id.isBlank() || similar == null) return@mapNotNull null
            if (required.any { !it.name.equals("similar", ignoreCase = true) }) return@mapNotNull null
            val prefixes = catalog.idPrefixes
            val titleId =
                if (prefixes.isNullOrEmpty()) {
                    ids.first()
                } else {
                    prefixes.firstNotNullOfOrNull { prefix ->
                        ids.find { it.startsWith(prefix) }
                    }
                }
            titleId?.let { SimilarRequest(manifestUrl, type, catalog.id, similar, it) }
        }
    }

/** The ID of a title and those its details name, as add-ons write them. The own one comes first. */
fun titleIds(
    kind: TitleKind,
    ownId: String,
    details: List<MetaDetail>,
): List<String> = (listOf(ownId) + details.flatMap { it.toTitleAnswer(kind).ownIds() }.map { it.written() }).distinct()

/** IMDb IDs and those of the add-on stand for themselves, numbers of other databases follow their name. */
private fun ExternalId.written() =
    if (source == IdSource.Addon || source == IdSource.Imdb) value else "${source.key}:${value.removePrefix("${source.key}:")}"
