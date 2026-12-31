package app.dodora.dodostream.shared.feature.catalog

import androidx.compose.runtime.Immutable
import app.dodora.dodostream.core.model.catalog.ReadPage
import app.dodora.dodostream.core.model.catalog.nextSkip
import app.dodora.dodostream.shared.title.ShownTitle

/** The pages of one catalog, or of one genre in it, that were read so far. */
@Immutable
internal data class CatalogContent(
    private val pages: List<List<ShownTitle>> = emptyList(),
    val isLoading: Boolean = true,
    val hasFailed: Boolean = false,
) {
    /** Each title once, where it came first. */
    val titles: List<ShownTitle> = pages.flatten().distinctBy { it.key }

    /** Where the next page starts, or null at the end. */
    val next: Int? by lazy {
        val known = mutableSetOf<String>()
        nextSkip(pages.map { page -> ReadPage(size = page.size, new = page.count { known.add(it.key) }) })
    }

    val pageCount: Int get() = pages.size

    fun withPage(
        index: Int,
        titles: List<ShownTitle>,
    ) = copy(pages = pages.take(index) + listOf(titles) + pages.drop(index + 1))
}

/** What the page shows. [selected] is the place of the genre in [genres], or null for all. */
@Immutable
internal data class CatalogState(
    val genres: List<String> = emptyList(),
    val selected: Int? = null,
    val content: CatalogContent = CatalogContent(),
    /** The catalog may have more than one page. */
    val hasPages: Boolean = false,
)
