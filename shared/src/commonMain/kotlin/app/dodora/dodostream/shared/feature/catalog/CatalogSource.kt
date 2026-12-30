package app.dodora.dodostream.shared.feature.catalog

import app.dodora.dodostream.shared.title.ShownTitle
import kotlinx.serialization.Serializable

/** Where the titles of a catalog page come from. It never holds an address, which may contain a personal key. */
@Serializable
internal sealed interface CatalogSource {
    /** A catalog of an installed add-on, by its stable key. */
    @Serializable
    data class Installed(
        val key: String,
    ) : CatalogSource

    /** The source of a collection part, by the ID in the add-on's manifest. */
    @Serializable
    data class Part(
        val addonId: String,
        val type: String,
        val catalogId: String,
        val genre: String?,
    ) : CatalogSource

    /** Titles that came inside the collection. No add-on is asked. */
    @Serializable
    data class Fixed(
        val titles: List<ShownTitle>,
    ) : CatalogSource
}
