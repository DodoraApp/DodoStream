package app.dodora.dodostream.core.model.rules

import app.dodora.dodostream.core.model.AddonId

/** The rows of Home that do not come from an add-on, by the key they are stored under. */
object HomeRowKeys {
    /** The hero is always at the top, so it can only be hidden. */
    const val HERO = "hero"
    const val CONTINUE = "continue"
    const val MY_LIST = "my-list"
}

/** One row of Home, whatever it is called and wherever it is. [addon] is the one it comes from. */
data class HomeRowId(
    val key: String,
    val addon: AddonId? = null,
)

/** What somebody changed about one row. What is null stays automatic. */
data class HomeRowChange(
    /** The place among all rows that exist, hidden ones included, counted from 0. */
    val place: Int? = null,
    val name: String? = null,
    /** True also shows a row that repeats another one. */
    val isShown: Boolean? = null,
    /** Whether it is also a row on the home screen of the TV. This does not change Home itself. */
    val isOnLauncher: Boolean? = null,
)

/**
 * What a profile changed about Home. A row that was moved keeps its place, counted from the top; all others fill the
 * places between in their automatic order. So they still follow the add-ons, and a new row finds its place by itself.
 * Changes to rows that are not there at the moment wait for them.
 */
data class HomeLayout(
    val changes: Map<String, HomeRowChange> = emptyMap(),
) {
    /** Whether Home itself is not automatic any more. */
    val isArranged: Boolean get() = changes.values.any { it.copy(isOnLauncher = null) != HomeRowChange() }

    fun isHidden(key: String): Boolean = changes[key]?.isShown == false

    fun name(key: String): String? = changes[key]?.name

    /** The same with only the visibility of [key] changed. */
    fun showing(
        key: String,
        isShown: Boolean?,
    ): HomeLayout = HomeLayout(changes + (key to (changes[key] ?: HomeRowChange()).copy(isShown = isShown)))

    /** The rows that exist, given in their [automatic] order, in the order of this profile. */
    fun sorted(automatic: List<String>): List<String> {
        val moved = automatic.filter { changes[it]?.place != null }.sortedBy { changes[it]?.place }.toMutableList()
        if (moved.isEmpty()) return automatic
        val others = (automatic - moved.toSet()).toMutableList()
        return List(automatic.size) { place ->
            val isTaken = moved.isNotEmpty() && checkNotNull(changes[moved.first()]?.place) <= place
            if (isTaken || others.isEmpty()) moved.removeAt(0) else others.removeAt(0)
        }
    }

    /** The place of every row after [moved] was taken out of its place, which led to [order]. */
    fun placesAfterMove(
        automatic: List<String>,
        order: List<String>,
        moved: String,
    ): Map<String, Int?> =
        automatic.associateWith { key ->
            val isPlaced = key == moved || changes[key]?.place != null
            // Back where everything began, nobody has moved anything.
            order.indexOf(key).takeIf { isPlaced && order != automatic }
        }

    /**
     * The rows that show the same as an earlier one and are left out until somebody shows them. [contents] says what the
     * rows hold, in their automatic order, so that moving a row never makes another one come or go. Null is not known yet.
     */
    fun repeated(contents: List<Pair<String, Any?>>): Set<String> {
        val seen = mutableSetOf<Any>()
        return contents
            .filter { (key, content) -> !isHidden(key) && content != null && !seen.add(content) && changes[key]?.isShown != true }
            .mapTo(mutableSetOf()) { it.first }
    }
}

/**
 * All rows in their new order after [key] moved by [step], -1 or 1, among the [shown] ones; it passes those in between that
 * cannot be seen. Null at the end of the page.
 */
fun List<String>.withMoved(
    key: String,
    step: Int,
    shown: List<String>,
): List<String>? {
    val from = shown.indexOf(key)
    val neighbour = if (from < 0) null else shown.getOrNull(from + step)
    if (neighbour == null) return null
    val rest = (this - key).toMutableList()
    rest.add(rest.indexOf(neighbour) + if (step > 0) 1 else 0, key)
    return rest
}
