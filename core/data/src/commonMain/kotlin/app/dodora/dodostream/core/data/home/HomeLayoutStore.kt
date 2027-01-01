package app.dodora.dodostream.core.data.home

import app.dodora.dodostream.core.data.db.UserStore
import app.dodora.dodostream.core.data.db.user.HomeRows
import app.dodora.dodostream.core.data.db.user.UserDatabase
import app.dodora.dodostream.core.data.library.Undo
import app.dodora.dodostream.core.model.AddonId
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.rules.HomeLayout
import app.dodora.dodostream.core.model.rules.HomeRowChange
import app.dodora.dodostream.core.model.rules.HomeRowId
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/**
 * How each profile arranged its Home. Only changed rows are stored. Those of an add-on that is switched off or removed
 * stay, so the row is as it was when the add-on comes back.
 */
class HomeLayoutStore(
    private val store: UserStore,
) {
    fun layout(profile: ProfileId): Flow<HomeLayout> =
        store.observe { homeQueriesQueries.homeRows(profile.value) }.map { it.toLayout() }.distinctUntilChanged()

    /** [moved] was taken out of its place, which led to [order]. [automatic] are the same rows without any change. */
    suspend fun move(
        profile: ProfileId,
        automatic: List<HomeRowId>,
        order: List<String>,
        moved: String,
    ) = write {
        val places = layoutOf(profile).placesAfterMove(automatic.map { it.key }, order, moved)
        change(profile, automatic) { row -> copy(place = places[row.key]) }
    }

    /** Without a [name] the row gets back the one it came with. */
    suspend fun rename(
        profile: ProfileId,
        row: HomeRowId,
        name: String?,
    ) = write { change(profile, listOf(row)) { copy(name = name?.trim()?.ifEmpty { null }) } }

    /** Shows or hides [rows], or leaves it to the automatic rules with null. */
    suspend fun show(
        profile: ProfileId,
        rows: List<HomeRowId>,
        isShown: Boolean?,
    ): Undo =
        write {
            val before = layoutOf(profile).changes
            change(profile, rows) { copy(isShown = isShown) }
            Undo { write { change(profile, rows) { row -> copy(isShown = before[row.key]?.isShown) } } }
        }

    /** Puts [row] on the home screen of the TV or takes it off, or leaves it to the automatic rules with null. */
    suspend fun showOnLauncher(
        profile: ProfileId,
        row: HomeRowId,
        isShown: Boolean?,
    ): Undo =
        write {
            val before = layoutOf(profile).changes[row.key]?.isOnLauncher
            change(profile, listOf(row)) { copy(isOnLauncher = isShown) }
            Undo { write { change(profile, listOf(row)) { copy(isOnLauncher = before) } } }
        }

    /** Everything on Home is automatic again: order, names and what is hidden. The home screen of the TV stays as it is. */
    suspend fun reset(profile: ProfileId): Undo =
        write {
            val before = layoutOf(profile).changes
            val rows =
                homeQueriesQueries.homeRows(profile.value).executeAsList().map { HomeRowId(it.row_key, it.addon_id?.let(::AddonId)) }
            change(profile, rows) { HomeRowChange(isOnLauncher = isOnLauncher) }
            Undo { write { change(profile, rows) { row -> before.getValue(row.key).copy(isOnLauncher = isOnLauncher) } } }
        }

    /** Leaving the page right after a press must not undo it. */
    private suspend fun <T> write(block: UserDatabase.() -> T): T = withContext(NonCancellable) { store.write(block) }

    private fun UserDatabase.layoutOf(profile: ProfileId) = homeQueriesQueries.homeRows(profile.value).executeAsList().toLayout()

    private fun UserDatabase.change(
        profile: ProfileId,
        rows: List<HomeRowId>,
        change: HomeRowChange.(HomeRowId) -> HomeRowChange,
    ) {
        val known = layoutOf(profile).changes
        rows.forEach { row ->
            val before = known[row.key] ?: HomeRowChange()
            val after = before.change(row)
            if (after == before) return@forEach
            homeQueriesQueries.insertHomeRow(key = row.key, addon = row.addon?.value, profile = profile.value)
            homeQueriesQueries.changeHomeRow(
                place = after.place?.toLong(),
                name = after.name,
                visibility = after.isShown?.let { if (it) SHOWN else HIDDEN },
                launcher = after.isOnLauncher?.let { if (it) 1 else 0 },
                profile = profile.value,
                key = row.key,
            )
        }
        homeQueriesQueries.deleteUnchangedHomeRows(profile.value)
    }

    private companion object {
        const val SHOWN = "shown"
        const val HIDDEN = "hidden"

        fun List<HomeRows>.toLayout() =
            HomeLayout(
                associate { row ->
                    row.row_key to
                        HomeRowChange(
                            place = row.sort_order?.toInt(),
                            name = row.name,
                            isShown = row.visibility?.let { it == SHOWN },
                            isOnLauncher = row.launcher?.let { it == 1L },
                        )
                },
            )
    }
}
