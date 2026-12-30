package app.dodora.dodostream.core.model

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * The address of the manifest in [text] as people paste it, or null when it is no address. An address without a scheme
 * gets https, or http in the home network, where hardly any server has a certificate. The page of an add-on and its page
 * for settings lead to the manifest, too.
 */
fun manifestAddress(text: String): String? {
    val trimmed = text.trim().substringBefore('#')
    val address =
        when {
            trimmed.startsWith("stremio://", ignoreCase = true) -> withScheme(trimmed.substring("stremio://".length))
            "://" in trimmed -> trimmed
            else -> withScheme(trimmed)
        }
    if (!webAddress.matches(address)) return null
    val page = address.substringBefore('?')
    if (page.endsWith(MANIFEST)) return address
    val query = address.removePrefix(page)
    return page.removeSuffix("/").removeSuffix("/configure") + MANIFEST + query
}

/** Whether [link] is the "Install" of the website of an add-on. Links to a title or a search have the same scheme. */
fun isInstallLink(link: String): Boolean =
    link.startsWith("stremio://", ignoreCase = true) &&
        manifestAddress(link) != null &&
        link.substringBefore('#').substringBefore('?').endsWith(MANIFEST)

private fun withScheme(address: String) =
    (if (isInHomeNetwork("http://$address") || isThisDevice(hostOf(address))) "http://" else "https://") + address

/** Whether the server at [url] stands in the network of the user, going by its address alone. */
fun isInHomeNetwork(url: String): Boolean {
    val host = hostOf(url.substringAfter("://"))
    if (isThisDevice(host)) return false
    if (host.startsWith("[")) return localIpv6.containsMatchIn(host)
    val numbers = host.split('.').map { it.toIntOrNull() }
    if (numbers.size != 4 || null in numbers) return host.endsWith(".local") || (host.isNotEmpty() && '.' !in host)
    val (first, second) = numbers.map { it ?: 0 }
    return first == 10 || (first == 172 && second in 16..31) || (first == 192 && second == 168) || (first == 169 && second == 254)
}

private fun hostOf(address: String): String {
    val server = address.substringBefore('/').substringBefore('?').substringAfterLast('@').lowercase()
    return if (server.startsWith("[")) server.substringBefore(']') + "]" else server.substringBefore(':')
}

private fun isThisDevice(host: String) = host == "localhost" || host == "[::1]" || host.startsWith("127.")

// Unique local and link-local addresses.
private val localIpv6 = Regex("""^\[(f[cd]|fe[89ab])""")

/**
 * The page on which people set up the add-on with this manifest address. Add-ons built with the official SDK carry their
 * settings as JSON in the address, but have this page only without them.
 */
fun setupPage(manifestUrl: String): String = manifestUrl.substringBefore('?').removeSuffix(MANIFEST).replace(settings, "") + "/configure"

/** Only what the add-on says itself: a guess leads to pages that do not exist. */
val Manifest.isConfigurable: Boolean get() = behaviorHints?.configurable == true

/** Whether the add-on says it offers peer-to-peer streams (see `ManifestBehaviorHints.p2p`). */
val Manifest.offersP2p: Boolean get() = behaviorHints?.p2p == true

private val settings = Regex("""/(\{|%7B)[^/]*$""", RegexOption.IGNORE_CASE)

private const val MANIFEST = "/manifest.json"
private val webAddress = Regex("""https?://[^\s/?#]+([/?]\S*)?""", RegexOption.IGNORE_CASE)

/** Expands the manifest's short string and full object resource entries into one typed shape. */
fun Manifest.resourceEntries(): List<ManifestResource> =
    resources.mapNotNull { element ->
        when (element) {
            is JsonPrimitive -> {
                ManifestResource(name = element.contentOrNull.orEmpty())
            }

            is JsonObject -> {
                ManifestResource(
                    name = element["name"]?.stringValue().orEmpty(),
                    types = element["types"]?.stringList(),
                    idPrefixes = element["idPrefixes"]?.stringList(),
                )
            }

            else -> {
                null
            }
        }
    }

private fun JsonElement?.stringValue(): String? = (this as? JsonPrimitive)?.contentOrNull

private fun JsonElement.stringList(): List<String>? =
    when (this) {
        is JsonArray -> mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
        is JsonPrimitive -> listOfNotNull(contentOrNull)
        else -> null
    }

/**
 * Whether the manifest offers [resource] for [type] and [id]. A resource with its own types or ID prefixes is not bound to
 * those of the whole manifest.
 */
fun Manifest.supportsResource(
    resource: String,
    type: String,
    id: String,
): Boolean =
    resourceEntries().any { entry ->
        val prefixes = entry.idPrefixes ?: idPrefixes
        entry.name == resource &&
            type in (entry.types ?: types) &&
            (prefixes.isNullOrEmpty() || prefixes.any { id.startsWith(it) })
    }

/** What a type says, also a dotted one: `shop.series` is a series. Requests keep the type as it is. */
fun baseType(type: String): String = type.lowercase().substringAfterLast('.')

/** What an add-on brings, in the words of the app. */
enum class AddonOffer { Movies, Series, LiveTv, Search, Details, Streams, Subtitles }

fun Manifest.offers(): List<AddonOffer> {
    val resources = resourceEntries().map { it.name }
    val shown = catalogs.map { baseType(it.type) }
    return listOfNotNull(
        AddonOffer.Movies.takeIf { "movie" in shown || "film" in shown },
        AddonOffer.Series.takeIf { shown.any { type -> type == "series" || type == "anime" } },
        AddonOffer.LiveTv.takeIf { shown.any { type -> type == "tv" || type == "channel" } },
        AddonOffer.Search.takeIf { searchableCatalogs().isNotEmpty() },
        AddonOffer.Details.takeIf { "meta" in resources },
        AddonOffer.Streams.takeIf { "stream" in resources },
        AddonOffer.Subtitles.takeIf { "subtitles" in resources },
    )
}

/** What the app needs from add-ons: something that knows titles and something that plays them. */
enum class AddonNeed(
    val isOptional: Boolean = false,
) {
    Titles,
    Streams,
    Subtitles(isOptional = true),
}

fun Manifest.meets(need: AddonNeed): Boolean =
    offers().any { offer ->
        when (offer) {
            AddonOffer.Movies, AddonOffer.Series, AddonOffer.LiveTv -> need == AddonNeed.Titles

            AddonOffer.Streams -> need == AddonNeed.Streams

            AddonOffer.Subtitles -> need == AddonNeed.Subtitles

            // They add to titles that are there, and bring none.
            AddonOffer.Search, AddonOffer.Details -> false
        }
    }

/** Whether this catalog marks a collection, whatever case the add-on uses. */
val ManifestCatalog.isCollection: Boolean get() = isCollectionType(type)

/** Whether the catalog declares any required extra. */
fun ManifestCatalog.requiresExtra(): Boolean = extra.orEmpty().any { it.isRequired }

fun Manifest.eligibleCatalogs(): List<ManifestCatalog> =
    catalogs.filter { catalog ->
        val required = catalog.extra.orEmpty().filter { it.isRequired }
        val collectionWithGenre = catalog.isCollection && required.all { it.name == "genre" }
        (!catalog.requiresExtra() || collectionWithGenre) && catalog.type.isNotBlank() && catalog.id.isNotBlank()
    }

/** Catalogs that can be searched with nothing but a text. */
fun Manifest.searchableCatalogs(): List<ManifestCatalog> =
    catalogs.filter { catalog ->
        val extra = catalog.extra.orEmpty()
        extra.any { it.name == "search" } &&
            extra.none { it.isRequired && it.name != "search" } &&
            catalog.type.isNotBlank() &&
            // People are no titles.
            !catalog.type.equals("person", ignoreCase = true) &&
            catalog.id.isNotBlank()
    }

/** Season 0 (Specials) last, then season and episode ascending. */
fun sortVideosBySeason(videos: List<MetaVideo>?): List<MetaVideo> {
    if (videos.isNullOrEmpty()) return emptyList()
    return videos.sortedWith(
        Comparator { a, b ->
            val seasonA = a.season ?: 0
            val seasonB = b.season ?: 0
            if (seasonA == 0 && seasonB != 0) return@Comparator 1
            if (seasonB == 0 && seasonA != 0) return@Comparator -1
            if (seasonA != seasonB) return@Comparator seasonA - seasonB
            (a.episode ?: 0) - (b.episode ?: 0)
        },
    )
}
