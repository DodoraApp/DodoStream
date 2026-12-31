package app.dodora.dodostream.core.data.catalog

import app.dodora.dodostream.core.data.addons.AddonStore
import app.dodora.dodostream.core.data.addons.InstalledAddon
import app.dodora.dodostream.core.data.cache.Cached
import app.dodora.dodostream.core.data.cache.ResponseCache
import app.dodora.dodostream.core.data.request.Importance
import app.dodora.dodostream.core.data.stremio.StremioQueries
import app.dodora.dodostream.core.model.AddonId
import app.dodora.dodostream.core.model.Manifest
import app.dodora.dodostream.core.model.ManifestCatalog
import app.dodora.dodostream.core.model.MetaPreview
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.baseType
import app.dodora.dodostream.core.model.eligibleCatalogs
import app.dodora.dodostream.core.model.isCollection
import app.dodora.dodostream.core.model.rules.SimilarRequest
import app.dodora.dodostream.core.model.rules.similarRequests
import app.dodora.dodostream.core.model.searchableCatalogs
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.transformWhile

/** A list of titles that an add-on offers without being asked for something certain. [manifestUrl] may hold a personal key. */
data class Catalog(
    val addon: AddonId,
    val addonName: String,
    val manifestUrl: String,
    val type: String,
    val id: String,
    val name: String,
    /** What the add-on lets one choose from; it takes one at a time. */
    val genres: List<String> = emptyList(),
    /** Whether there may be more than one page. */
    val hasPages: Boolean = false,
    /** The genre to send while none is chosen, or null to send no genre. */
    val defaultGenre: String? = null,
) {
    /** Unique among the installed add-ons, and free of the address. */
    val key: String get() = "${addon.value}-$type-$id"

    /** Provenance for the older collection form; no catalog identity is copied into a title. */
    val looksLikeCollection: Boolean
        get() = listOf(type, id, name).any { it.contains("collection", ignoreCase = true) }
}

/** The catalogs of the add-ons and what is in them. */
class CatalogStore(
    private val addons: AddonStore,
    private val cache: ResponseCache,
) {
    /** The catalogs that [profile] can browse, in the order of its add-ons. */
    fun catalogs(profile: ProfileId): Flow<List<Catalog>> = catalogs(profile, Manifest::eligibleCatalogs)

    /** The catalogs that [profile] can search, in the order of its add-ons. */
    fun searchable(profile: ProfileId): Flow<List<Catalog>> = catalogs(profile, Manifest::searchableCatalogs)

    /** A catalog by its stable key, including one hidden from Home. */
    suspend fun catalog(
        profile: ProfileId,
        key: String,
    ): Catalog? =
        addons
            .addons(profile)
            .first()
            .flatMap { addon -> addon.manifest.catalogs.map { addon.catalog(it) } }
            .firstOrNull { it.key == key }

    /**
     * The source of a collection part. Unlike the Home lookup this also accepts a catalog that the manifest does not
     * declare. [genre] is the source's fixed genre, including null when the source asks without one; so it offers none
     * to choose from.
     */
    suspend fun catalog(
        profile: ProfileId,
        addonId: String,
        type: String,
        catalogId: String,
        genre: String?,
    ): Catalog? {
        val addon = addons.addons(profile).first().firstOrNull { it.manifest.id == addonId } ?: return null
        val entry =
            addon.manifest.catalogs.firstOrNull { it.type == type && it.id == catalogId }
                ?: ManifestCatalog(type = type, id = catalogId, name = catalogId)
        return addon.catalog(entry).copy(genres = emptyList(), defaultGenre = genre)
    }

    private fun catalogs(
        profile: ProfileId,
        select: Manifest.() -> List<ManifestCatalog>,
    ): Flow<List<Catalog>> =
        addons
            .addons(profile)
            .map { list -> list.flatMap { addon -> addon.manifest.select().map { addon.catalog(it) } }.distinctBy { it.key } }
            .distinctUntilChanged()

    /** The page of [catalog] after [skip] titles: what is stored, then what the add-on says now. It ends with that. */
    fun page(
        catalog: Catalog,
        genre: String?,
        skip: Int,
    ): Flow<Cached<List<MetaPreview>>> {
        val extra =
            buildMap {
                val selectedGenre = genre ?: catalog.defaultGenre
                if (selectedGenre != null) put("genre", selectedGenre)
                if (skip > 0) put("skip", skip.toString())
            }
        return cache
            .observe(StremioQueries.catalog(catalog.manifestUrl, catalog.type, catalog.id, extra), Importance.Opened)
            .transformWhile {
                emit(it)
                !it.settled
            }
    }

    /** What [catalog] answers to [text]. */
    fun matches(
        catalog: Catalog,
        text: String,
    ): Flow<Cached<List<MetaPreview>>> =
        cache.observe(
            StremioQueries.catalog(catalog.manifestUrl, catalog.type, catalog.id, mapOf("search" to text)),
            Importance.Opened,
        )

    /** The first page of [catalog]: what is stored at once, then what the add-on says now. */
    fun titles(
        catalog: Catalog,
        importance: Importance,
    ): Flow<Cached<List<MetaPreview>>> = cache.observe(firstPage(catalog), importance)

    private fun firstPage(catalog: Catalog) =
        StremioQueries.catalog(
            catalog.manifestUrl,
            catalog.type,
            catalog.id,
            catalog.defaultGenre?.let { mapOf("genre" to it) }.orEmpty(),
        )

    /** The first page of every catalog of [profile] that is on the device. No add-on is asked. */
    suspend fun storedTitles(profile: ProfileId): List<MetaPreview> = catalogs(profile).first().flatMap { storedTitles(it).orEmpty() }

    /** The first page of [catalog] if it is on the device. No add-on is asked. */
    suspend fun storedTitles(catalog: Catalog): List<MetaPreview>? = cache.stored(firstPage(catalog))

    /** What the add-ons of [profile] can be asked for titles like one of [type] that goes by [ids]. Nobody is asked. */
    fun similarRequests(
        profile: ProfileId,
        type: String,
        ids: List<String>,
    ): Flow<List<SimilarRequest>> =
        addons
            .addons(profile)
            .map { list -> similarRequests(type, ids, list.map { it.url to it.manifest }) }
            .distinctUntilChanged()

    /**
     * The titles of the first of [requests] that has any, one request after another. The title itself, which goes by
     * [ids], is not one of them.
     */
    suspend fun similar(
        requests: List<SimilarRequest>,
        ids: List<String>,
    ): List<MetaPreview> {
        for (request in requests) {
            val query =
                StremioQueries.catalog(
                    request.manifestUrl,
                    request.type,
                    request.catalogId,
                    mapOf(request.extra to request.titleId),
                )
            val answer = cache.observe(query, Importance.Opened).first { it.settled }
            val titles =
                (answer as? Cached.Found)
                    ?.value
                    .orEmpty()
                    .filter { it.id !in ids && !it.isCollection && baseType(it.type) != "person" }
                    .distinctBy { it.type to it.id }
            if (titles.isNotEmpty()) return titles
        }
        return emptyList()
    }

    /** Asks the add-on of [catalog] again at once, for everything of it on the screen. */
    suspend fun retry(catalog: Catalog) = cache.retry(catalog.manifestUrl)

    private fun InstalledAddon.catalog(entry: ManifestCatalog): Catalog {
        val genre = entry.extra.orEmpty().find { it.name == "genre" }
        return Catalog(
            addon = id,
            addonName = manifest.name,
            manifestUrl = url,
            type = entry.type,
            id = entry.id,
            name = entry.name.ifBlank { manifest.name },
            genres = genre?.options.orEmpty().filter { it.isNotBlank() && it != "None" }.distinct(),
            hasPages = entry.extra.orEmpty().any { it.name == "skip" },
            defaultGenre = if (entry.isCollection && genre?.options?.contains("None") == true) "None" else null,
        )
    }
}
