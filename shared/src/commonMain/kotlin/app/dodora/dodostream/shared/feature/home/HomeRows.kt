package app.dodora.dodostream.shared.feature.home

import app.dodora.dodostream.core.data.cache.Cached
import app.dodora.dodostream.core.data.catalog.Catalog
import app.dodora.dodostream.core.model.MetaPreview
import app.dodora.dodostream.core.model.library.titleKindOf
import app.dodora.dodostream.core.model.rules.HomeLayout
import app.dodora.dodostream.core.model.rules.HomeRowId
import app.dodora.dodostream.core.model.rules.HomeRowKeys
import app.dodora.dodostream.shared.title.ShownTitle
import app.dodora.dodostream.shared.title.toShownTitle
import kotlin.random.Random

internal typealias CatalogAnswer = Cached<List<MetaPreview>>

private val CatalogAnswer?.isWithoutTitles
    get() = this is Cached.Failed || this is Cached.NothingFound || (this is Cached.Found && value.isEmpty())

internal val Catalog.rowId get() = HomeRowId(key, addon)

/** All rows there can be, in their automatic order. */
internal fun automaticRows(catalogs: List<Catalog>): List<HomeRowId> =
    listOf(HomeRowId(HomeRowKeys.CONTINUE), HomeRowId(HomeRowKeys.MY_LIST)) + catalogs.map { it.rowId }

/** The catalogs that show the same as an earlier one of the same type; [titles] gives what is known of each. */
internal fun repeatedCatalogs(
    catalogs: List<Catalog>,
    layout: HomeLayout,
    titles: (Catalog) -> List<MetaPreview>?,
): Set<String> =
    layout.repeated(
        catalogs.map { catalog ->
            catalog.key to titles(catalog)?.ifEmpty { null }?.let { list -> catalog.type to list.mapTo(mutableSetOf()) { it.id } }
        },
    )

/**
 * What has to be hidden with [row], so that no other row with the same titles, left out until now, comes up in its place.
 * [repeated] says which rows a layout leaves out.
 */
internal fun rowsToHide(
    row: HomeRowId,
    catalogs: List<Catalog>,
    layout: HomeLayout,
    repeated: (HomeLayout) -> Set<String>,
): List<HomeRowId> {
    val leftOut = repeated(layout)
    var hidden = setOf(row.key)
    do {
        val next = hidden.fold(layout) { result, key -> result.showing(key, false) }
        val risen = leftOut - repeated(next) - hidden
        hidden = hidden + risen
    } while (risen.isNotEmpty())
    return listOf(row) + catalogs.filter { it.key in hidden && it.key != row.key }.map { it.rowId }
}

/**
 * The catalogs that have titles or may still get some, in the order of [layout]. One that shows the same as an earlier one is
 * left out.
 */
internal fun visibleCatalogs(
    catalogs: List<Catalog>,
    answers: Map<String, CatalogAnswer>,
    layout: HomeLayout = HomeLayout(),
): List<Catalog> {
    val present = presentCatalogs(catalogs, answers, layout).filterNot { layout.isHidden(it.key) }.associateBy { it.key }
    return layout.sorted(automaticRows(catalogs).map { it.key }).mapNotNull { present[it] }
}

/** The same with those that are hidden by hand. */
private fun presentCatalogs(
    catalogs: List<Catalog>,
    answers: Map<String, CatalogAnswer>,
    layout: HomeLayout,
): List<Catalog> {
    val repeated = repeatedCatalogs(catalogs, layout) { (answers[it.key] as? Cached.Found)?.value }
    return catalogs.filter { !answers[it.key].isWithoutTitles && it.key !in repeated }
}

internal fun homeRows(
    catalogs: List<Catalog>,
    answers: Map<String, CatalogAnswer>,
    layout: HomeLayout = HomeLayout(),
): List<HomeRow> {
    // Hiding or renaming a row must not change what another one is called.
    val names = rowNames(presentCatalogs(catalogs, answers, layout))
    return visibleCatalogs(catalogs, answers, layout).map { catalog ->
        // An add-on that lists a title twice must not break the row.
        val titles =
            (answers[catalog.key] as? Cached.Found)
                ?.value
                ?.map { it.toShownTitle(catalog.looksLikeCollection) }
                ?.distinctBy { it.key }
        val hasMore = catalog.genres.isNotEmpty() || (catalog.hasPages && titles.orEmpty().size >= SHORTEST_PAGE)
        // Nobody walks past a hundred cards to get to "Show all" at the end.
        HomeRow(catalog.key, names.getValue(catalog.key), if (hasMore) titles?.take(CARDS_BEFORE_ALL) else titles, hasMore)
    }
}

/** The rows of the page that have something to show, in the order of [layout]. */
internal fun homeSections(
    catalogs: List<Catalog>,
    rows: List<HomeRow>,
    watching: List<HomeResumeCard>,
    myList: List<HomeListCard>,
    layout: HomeLayout,
    hasRemoved: Boolean = false,
): List<HomeSection> {
    val byKey = rows.associateBy { it.key }
    val present =
        listOf(
            HomeSection.Continue(watching, layout.name(HomeRowKeys.CONTINUE), hasRemoved).takeIf { watching.isNotEmpty() },
            HomeSection.MyList(myList, layout.name(HomeRowKeys.MY_LIST)).takeIf { myList.isNotEmpty() },
        ) + catalogs.map { catalog -> byKey[catalog.key]?.let { HomeSection.Titles(it, catalog.rowId, layout.name(catalog.key)) } }
    val sections = present.filterNotNull().filterNot { layout.isHidden(it.id.key) }.associateBy { it.id.key }
    return layout.sorted(automaticRows(catalogs).map { it.key }).mapNotNull { sections[it] }
}

/** Rows of one name say whether they hold movies or series; if that is not enough, where they come from. */
internal fun rowNames(catalogs: List<Catalog>): Map<String, HomeRowName> =
    catalogs
        .groupBy { it.name.trim().lowercase() }
        .values
        .flatMap { same ->
            val kinds = same.groupBy { titleKindOf(it.type) }
            same.map { catalog ->
                val kind = titleKindOf(catalog.type)
                catalog.key to
                    HomeRowName(
                        name = catalog.name.trim(),
                        kind = kind.takeIf { kinds.size > 1 },
                        addon = catalog.addonName.takeIf { kinds.getValue(kind).map { it.addon }.distinct().size > 1 },
                    )
            }
        }.toMap()

/**
 * The titles of the hero, picked by [random] from the front of the first [rows], one row after the other so that none
 * dominates, and those with a wide picture first. What was [shown] stays in its place as long as its row has it: the hero
 * never changes under the eyes of the user.
 */
internal fun chooseHeroes(
    shown: List<ShownTitle>,
    rows: List<HomeRow>,
    random: Random,
): List<ShownTitle> {
    val sources = rows.filter { row -> row.titles.orEmpty().any { !it.isCollection } }.take(HERO_ROWS)
    val available = sources.flatMap { it.titles.orEmpty() }.filterNot { it.isCollection }.associateBy { it.key }
    val stay = shown.mapNotNull { available[it.key] }
    if (stay.size >= HEROES) return stay
    val offers =
        sources.shuffled(random).map { row ->
            row.titles
                .orEmpty()
                .filterNot { it.isCollection }
                .take(CARDS_BEFORE_ALL)
                .shuffled(random)
                .sortedBy { it.backdropUrl == null }
        }
    val inTurn = (0..<CARDS_BEFORE_ALL).flatMap { place -> offers.mapNotNull { it.getOrNull(place) } }
    return (stay + inTurn).distinctBy { it.key }.take(HEROES)
}

internal const val HERO_ROWS = 5
private const val HEROES = 8
private const val SHORTEST_PAGE = 10
private const val CARDS_BEFORE_ALL = 20
