package app.dodora.dodostream.core.model.catalog

/** One page of a catalog as it arrived: its [size], and how many of its titles were [new]. */
data class ReadPage(
    val size: Int,
    val new: Int,
)

/**
 * How many titles to skip for the page after [read], or null at the end. No add-on says how long its pages are: the first
 * one tells. A few titles are often missing from a full page, so its size is rounded up to the next ten; add-ons count
 * whole pages.
 */
fun nextSkip(read: List<ReadPage>): Int? {
    val first = read.firstOrNull() ?: return 0
    if (first.size < SMALLEST_PAGE) return null
    val rounded = (first.size + 9) / 10 * 10
    val pageSize = if (rounded - first.size <= MISSING) rounded else first.size
    val last = read.last()
    // An add-on that ignores the number sends the first page for ever.
    return if (last.new == 0 || last.size * 2 < pageSize) null else read.size * pageSize
}

private const val SMALLEST_PAGE = 10
private const val MISSING = 3
