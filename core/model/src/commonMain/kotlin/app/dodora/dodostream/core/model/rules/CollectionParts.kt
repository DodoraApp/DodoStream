package app.dodora.dodostream.core.model.rules

import app.dodora.dodostream.core.model.CollectionBlock
import app.dodora.dodostream.core.model.CollectionLayout
import app.dodora.dodostream.core.model.CollectionSource
import app.dodora.dodostream.core.model.ManifestCatalog
import app.dodora.dodostream.core.model.MetaPreview
import app.dodora.dodostream.core.model.isCollection

/** One installed add-on as the collection rule needs it, in the profile's order. */
data class CollectionAddon(
    val manifestId: String,
    val manifestUrl: String,
    val catalogs: List<ManifestCatalog>,
)

/** A catalog that a part will ask, whether or not the manifest declares it. */
data class ResolvedCollectionSource(
    val addonId: String,
    val manifestUrl: String,
    val type: String,
    val catalogId: String,
    val genre: String?,
    /** Null when the add-on did not declare the catalog; the source remains askable. */
    val catalog: ManifestCatalog?,
)

/** One row or tab of a collection. [kind] disambiguates equal names and holds the add-on's title type. */
sealed interface CollectionPart {
    val name: String
    val kind: String?

    data class Items(
        override val name: String,
        val items: List<MetaPreview>,
        override val kind: String? = null,
    ) : CollectionPart

    data class Source(
        override val name: String,
        val source: ResolvedCollectionSource,
        override val kind: String? = null,
    ) : CollectionPart
}

/** Nested collections form their own row above these ordered parts. */
data class CollectionParts(
    val nestedCollections: List<MetaPreview> = emptyList(),
    val parts: List<CollectionPart> = emptyList(),
    val layout: CollectionLayout = CollectionLayout.Tabs,
)

/** Resolves the sources of [block] without asking anybody or merging metadata answers. */
fun collectionParts(
    block: CollectionBlock,
    answered: CollectionAddon,
    activeAddons: List<CollectionAddon>,
    collectionName: String,
    collectionType: String = "",
): CollectionParts {
    val (nested, included) = block.items.partition { it.isCollection }
    val parts =
        buildList {
            if (included.isNotEmpty()) add(CollectionPart.Items(collectionName, included))
            val seen = mutableSetOf<String>()
            for (source in block.sources) {
                val resolved = source.resolve(answered, activeAddons) ?: continue
                val identity = resolved.identity()
                if (!seen.add(identity)) continue
                add(CollectionPart.Source(resolved.name(source), resolved))
            }
        }
    val repeated =
        parts
            .groupingBy { it.name.trim().lowercase() }
            .eachCount()
            .filterValues { it > 1 }
            .keys
    return CollectionParts(
        nestedCollections = nested,
        layout = block.effectiveLayout,
        parts =
            parts.map { part ->
                if (part.name.trim().lowercase() !in repeated) {
                    part
                } else {
                    when (part) {
                        is CollectionPart.Items -> part.copy(kind = collectionType.ifBlank { null })
                        is CollectionPart.Source -> part.copy(kind = part.source.type)
                    }
                }
            },
    )
}

private fun CollectionSource.resolve(
    answered: CollectionAddon,
    activeAddons: List<CollectionAddon>,
): ResolvedCollectionSource? {
    val requested = addonId?.trim()?.ifEmpty { null }
    val addon =
        if (requested == null) {
            answered
        } else {
            activeAddons.firstOrNull { it.manifestId == requested || sameAddonAddress(it.manifestUrl, requested) } ?: return null
        }
    val catalog = addon.catalogs.firstOrNull { it.id == catalogId && it.type == type }
    if (catalog?.extra.orEmpty().any { it.isRequired && !it.name.equals("genre", ignoreCase = true) }) return null
    return ResolvedCollectionSource(
        addonId = addon.manifestId,
        manifestUrl = addon.manifestUrl,
        type = type,
        catalogId = catalogId,
        genre = genre?.trim()?.ifEmpty { null },
        catalog = catalog,
    )
}

private fun ResolvedCollectionSource.name(source: CollectionSource): String {
    val given = source.name?.trim()?.ifEmpty { null }
    if (given != null) return given
    val catalogName = catalog?.name?.trim()?.ifEmpty { null } ?: catalogId
    return listOfNotNull(catalogName, genre).joinToString(" · ")
}

private fun ResolvedCollectionSource.identity(): String =
    listOf(normalizedAddonAddress(manifestUrl).ifEmpty { addonId }, type, catalogId, genre.orEmpty()).joinToString("\u0000")

private fun sameAddonAddress(
    one: String,
    other: String,
): Boolean = normalizedAddonAddress(one) == normalizedAddonAddress(other)

/** Scheme and a manifest path do not change which add-on an address names; a query remains part of its identity. */
private fun normalizedAddonAddress(address: String): String {
    val trimmed = address.trim()
    val query = trimmed.substringAfter('?', "").let { if (it.isEmpty()) "" else "?$it" }
    return trimmed
        .substringBefore('?')
        .replace(Regex("^https?://", RegexOption.IGNORE_CASE), "")
        .replace(Regex("/manifest\\.json$", RegexOption.IGNORE_CASE), "")
        .trimEnd('/') + query
}
