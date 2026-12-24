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
import app.dodora.dodostream.core.model.eligibleCatalogs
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
) {
    /** Unique among the installed add-ons, and free of the address. */
    val key: String get() = "${addon.value}-$type-$id"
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
                if (genre != null) put("genre", genre)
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
    ): Flow<Cached<List<MetaPreview>>> = cache.observe(StremioQueries.catalog(catalog.manifestUrl, catalog.type, catalog.id), importance)

    /** The first page of every catalog of [profile] that is on the device. No add-on is asked. */
    suspend fun storedTitles(profile: ProfileId): List<MetaPreview> = catalogs(profile).first().flatMap { storedTitles(it).orEmpty() }

    /** The first page of [catalog] if it is on the device. No add-on is asked. */
    suspend fun storedTitles(catalog: Catalog): List<MetaPreview>? =
        cache.stored(StremioQueries.catalog(catalog.manifestUrl, catalog.type, catalog.id))

    /** Asks the add-on of [catalog] again at once, for everything of it on the screen. */
    suspend fun retry(catalog: Catalog) = cache.retry(catalog.manifestUrl)

    private fun InstalledAddon.catalog(entry: ManifestCatalog) =
        Catalog(
            addon = id,
            addonName = manifest.name,
            manifestUrl = url,
            type = entry.type,
            id = entry.id,
            name = entry.name.ifBlank { manifest.name },
            genres =
                entry.extra
                    .orEmpty()
                    .find { it.name == "genre" }
                    ?.options
                    .orEmpty()
                    .filter { it.isNotBlank() }
                    .distinct(),
            hasPages = entry.extra.orEmpty().any { it.name == "skip" },
        )
}
