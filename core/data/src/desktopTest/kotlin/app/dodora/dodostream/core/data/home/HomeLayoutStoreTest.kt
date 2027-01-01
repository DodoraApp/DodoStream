package app.dodora.dodostream.core.data.home

import app.dodora.dodostream.core.data.db.UserStore
import app.dodora.dodostream.core.data.library.LibraryTest
import app.dodora.dodostream.core.model.AddonId
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.rules.HomeLayout
import app.dodora.dodostream.core.model.rules.HomeRowChange
import app.dodora.dodostream.core.model.rules.HomeRowId
import kotlinx.coroutines.flow.first
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What is kept of an arranged Home, for whom, and for how long. */
class HomeLayoutStoreTest : LibraryTest() {
    private val ada = ProfileId(1)
    private val ben = ProfileId(2)
    private val watching = HomeRowId("continue")
    private val popular = HomeRowId("1-movie-top", AddonId(1))
    private val new = HomeRowId("1-movie-new", AddonId(1))
    private val rows = listOf(watching, popular, new)

    private fun withLayouts(block: suspend (UserStore, HomeLayoutStore) -> Unit) =
        withStore { store ->
            repeat(2) { store.addProfile() }
            store.sql("INSERT INTO addon(id,url,manifest,manifest_at,installed_at) VALUES(1,'https://a.test','{}',1,1)")
            block(store, HomeLayoutStore(store))
        }

    private suspend fun HomeLayoutStore.changes(profile: ProfileId = ada) = layout(profile).first().changes

    @Test
    fun `only changed rows are stored, for one profile`() =
        withLayouts { store, layouts ->
            assertEquals(HomeLayout(), layouts.layout(ada).first())
            layouts.move(ada, rows, listOf(new, watching, popular).map { it.key }, new.key)
            layouts.rename(ada, popular, "  Films ")
            layouts.show(ada, listOf(watching), isShown = false)
            assertEquals(
                mapOf(
                    new.key to HomeRowChange(place = 0),
                    popular.key to HomeRowChange(name = "Films"),
                    watching.key to HomeRowChange(isShown = false),
                ),
                layouts.changes(),
            )
            assertEquals(emptyMap(), layouts.changes(ben))

            layouts.move(ada, rows, rows.map { it.key }, new.key)
            layouts.rename(ada, popular, " ")
            layouts.show(ada, listOf(watching), isShown = null)
            assertEquals(listOf("0"), store.rows("SELECT count(*) FROM home_row"))
        }

    @Test
    fun `hiding and resetting can be undone`() =
        withLayouts { _, layouts ->
            layouts.show(ada, listOf(popular), isShown = true)
            layouts.rename(ada, popular, "Films")
            layouts.move(ada, rows, listOf(popular, watching, new).map { it.key }, popular.key)
            val before = layouts.changes()
            val hidden = layouts.show(ada, listOf(popular, new), isShown = false)
            assertEquals(listOf(false, false), listOf(popular, new).map { layouts.changes()[it.key]?.isShown })
            hidden.undo()
            assertEquals(before, layouts.changes())

            val reset = layouts.reset(ada)
            assertEquals(emptyMap(), layouts.changes())
            reset.undo()
            assertEquals(before, layouts.changes())
        }

    @Test
    fun `a reset of Home leaves the home screen of the TV alone`() =
        withLayouts { _, layouts ->
            val undo = layouts.showOnLauncher(ada, popular, isShown = true)
            assertEquals(false, layouts.layout(ada).first().isArranged)
            layouts.rename(ada, popular, "Films")
            assertTrue(layouts.layout(ada).first().isArranged)
            layouts.reset(ada)
            assertEquals(mapOf(popular.key to HomeRowChange(isOnLauncher = true)), layouts.changes())
            undo.undo()
            assertEquals(emptyMap(), layouts.changes())
        }

    @Test
    fun `an add-on nobody uses keeps its changes, one that is gone for good takes them along`() =
        withLayouts { store, layouts ->
            layouts.rename(ada, popular, "Films")
            store.sql("INSERT INTO profile_addon VALUES(1,1,0,1)", "DELETE FROM profile_addon")
            assertEquals("Films", layouts.layout(ada).first().name(popular.key))
            val undo = layouts.reset(ada)
            store.sql("DELETE FROM addon")
            undo.undo()
            layouts.rename(ada, popular, "Films")
            assertEquals(emptyMap(), layouts.changes(), "a press that came too late")
        }

    @Test
    fun `a deleted profile takes its Home along`() =
        withLayouts { store, layouts ->
            layouts.show(ada, listOf(watching), isShown = false)
            store.write { profilesQueries.deleteProfile(1) }
            assertTrue(store.rows("SELECT row_key FROM home_row").isEmpty())
            layouts.show(ada, listOf(watching), isShown = false)
        }
}
