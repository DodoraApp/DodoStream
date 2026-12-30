package app.dodora.dodostream.shared.feature.search

import androidx.compose.runtime.Immutable
import app.dodora.dodostream.core.data.cache.Cached
import app.dodora.dodostream.core.data.catalog.Catalog
import app.dodora.dodostream.core.model.MetaPreview
import app.dodora.dodostream.core.model.isCollectionType
import app.dodora.dodostream.core.model.library.TitleKind
import app.dodora.dodostream.core.model.library.titleKindOf
import app.dodora.dodostream.shared.title.ShownTitle
import app.dodora.dodostream.shared.title.filledWith
import app.dodora.dodostream.shared.title.toShownTitle

/** Movies, series, channels or collections that were found. [titles] is empty while the first answer is on its way. */
@Immutable
internal data class ResultGroup(
    /** Null marks the separate collections group. */
    val kind: TitleKind?,
    val titles: List<ShownTitle>,
) {
    val key: String get() = kind?.key ?: "collection"

    /** The first picture decides the landscape fallback: what arrives later must not change the shape of the row. */
    val isLandscape: Boolean
        get() = titles.firstOrNull { it.posterUrl != null }?.posterShape.equals("landscape", ignoreCase = true)
}

/**
 * What the add-ons have found for [text] so far. A title stands where it first appeared: later answers only fill its gaps
 * or go to the end, so nothing moves under the focus of the user.
 */
@Immutable
internal data class SearchResults(
    val text: String,
    /** The catalogs that have not answered, or null until it is known which ones to ask. */
    val waiting: List<Catalog>? = null,
    /** The catalogs that failed. They stay here while they are asked again, so that the notice does not flicker. */
    val failed: List<Catalog> = emptyList(),
    /** No add-on in use has a search. */
    val hasNobodyToAsk: Boolean = false,
    /** At least one add-on said something, even if it was nothing. */
    val hasAnswer: Boolean = false,
    private val titles: Map<Pair<TitleKind, String>, ShownTitle> = emptyMap(),
) {
    val isDone: Boolean get() = waiting?.isEmpty() == true

    /** The add-ons that did not answer, each once. */
    val silentAddons: List<String> get() = failed.map { it.addonName }.distinct()

    /** Always in the same order. A group that may still get something keeps its place. */
    val groups: List<ResultGroup> =
        buildList {
            TitleKind.entries.forEach { kind ->
                val found = titles.filterKeys { it.first == kind }.values.filterNot { it.isCollection }
                val mayCome =
                    waiting.orEmpty().any {
                        titleKindOf(it.type) == kind && !isCollectionType(it.type)
                    }
                ResultGroup(kind, found).takeIf { found.isNotEmpty() || mayCome }?.let(::add)
            }
            val collections = titles.values.filter { it.isCollection }
            val mayCome = waiting.orEmpty().any { isCollectionType(it.type) }
            ResultGroup(null, collections).takeIf { collections.isNotEmpty() || mayCome }?.let(::add)
        }

    fun with(
        catalog: Catalog,
        answer: Cached<List<MetaPreview>>,
    ): SearchResults {
        val all = LinkedHashMap(titles)
        (answer as? Cached.Found)?.value.orEmpty().map { it.toShownTitle(catalog.looksLikeCollection) }.forEach { title ->
            val key = title.kind to title.id
            all[key] = all[key]?.completedBy(title) ?: title
        }
        return copy(
            waiting = if (answer.settled) waiting?.minus(catalog) else waiting,
            failed = if (answer.settled) failed - catalog + listOfNotNull(catalog.takeIf { answer is Cached.Failed }) else failed,
            hasAnswer = hasAnswer || (answer.settled && answer !is Cached.Failed),
            titles = all,
        )
    }

    private fun ShownTitle.completedBy(other: ShownTitle): ShownTitle {
        val filled = filledWith(other).copy(animatedPosterUrl = animatedPosterUrl ?: other.animatedPosterUrl)
        return if (posterUrl != null) filled else filled.copy(posterUrl = other.posterUrl, posterShape = other.posterShape)
    }
}
