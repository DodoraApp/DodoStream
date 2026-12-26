package app.dodora.dodostream.core.data.library

import app.dodora.dodostream.core.data.db.UserStore
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.TitleId
import kotlinx.coroutines.flow.first
import kotlin.test.Test
import kotlin.test.assertEquals

class ListStoreTest : LibraryTest() {
    private val ada = ProfileId(1)
    private val outbox = "SELECT title_id||' '||wanted||' '||state FROM outbox ORDER BY title_id"

    private fun withLists(block: suspend (UserStore, ListStore) -> Unit) =
        withStore { store ->
            store.addProfile()
            listOf("series", "movie", "channel").forEachIndexed { index, kind -> store.addTitle(index + 1L, kind) }
            block(store, ListStore(store) { now })
        }

    private suspend fun ListStore.ids() = myList(ada).first().map { it.title.id.value }

    @Test
    fun `titles are listed by the time they were added and undo restores that place`() =
        withLists { store, lists ->
            (1L..3L).forEach {
                now++
                lists.add(TitleId(it))
            }
            lists.add(TitleId(1))
            assertEquals(listOf(3L, 2L, 1L), lists.ids())

            now++
            val undo = lists.remove(TitleId(2))
            assertEquals(false, lists.isInMyList(TitleId(2)).first())
            undo.undo()
            undo.undo()
            assertEquals(listOf(3L, 2L, 1L), lists.ids())
            assertEquals(true, lists.isInMyList(TitleId(2)).first())
            lists.remove(TitleId(99)).undo()

            store.addPlay(2, "", at = 1)
            assertEquals(listOf(false, true, false), lists.myList(ada).first().map { it.isStarted })
            assertEquals(emptyList(), store.rows(outbox), "nothing is reported without a service")
        }

    @Test
    fun `several titles leave together and undo brings each back to its place`() =
        withLists { _, lists ->
            (1L..3L).forEach {
                now++
                lists.add(TitleId(it))
            }
            val undo = lists.remove(listOf(TitleId(1), TitleId(3), TitleId(99)))
            assertEquals(listOf(2L), lists.ids())
            // Added again by hand in the meantime.
            now++
            lists.add(TitleId(1))
            undo.undo()
            assertEquals(listOf(1L, 3L, 2L), lists.ids())
        }

    @Test
    fun `a title is caught up when every released episode was watched and finished when no more will come`() =
        withLists { store, lists ->
            store.addEpisodes(1, "s1e1", "s1e2", "s1e3", "s0e1", releasedAt = mapOf("s1e3" to now + 10))
            listOf(1L, 2L).forEach { lists.add(TitleId(it)) }

            suspend fun caughtUp() = lists.caughtUp(ada).first().mapKeys { it.key.value }
            assertEquals(emptyMap(), caughtUp())
            store.addPlay(1, "s1e1", at = 1)
            store.addPlay(2, "", at = 1)
            assertEquals(mapOf(2L to true), caughtUp())
            // Neither the special nor the episode that is not out yet counts.
            store.addPlay(1, "s1e2", at = 2)
            assertEquals(mapOf(1L to false, 2L to true), caughtUp())
            store.sql("UPDATE title SET ended=1 WHERE id=1")
            assertEquals(mapOf(1L to true, 2L to true), caughtUp())
            now += 10
            assertEquals(mapOf(2L to true), caughtUp())
        }

    @Test
    fun `services hear of titles but never of channels`() =
        withLists { store, lists ->
            store.connect("trakt")
            listOf(1L, 3L).forEach { lists.add(TitleId(it)) }
            assertEquals(listOf("1 present waiting"), store.rows(outbox))
            // Not sent yet: both intentions cancel out.
            lists.remove(TitleId(1))
            assertEquals(emptyList(), store.rows(outbox))
        }

    @Test
    fun `a title the service knows is removed there and stays there after undo`() =
        withLists { store, lists ->
            store.connect("trakt")
            lists.add(TitleId(1))
            store.sql("DELETE FROM outbox", "INSERT INTO remote_item VALUES(1,'trakt','my_list','1',1,NULL,1)")
            val undo = lists.remove(TitleId(1))
            assertEquals(listOf("1 absent waiting"), store.rows(outbox))
            undo.undo()
            assertEquals(emptyList(), store.rows(outbox))
        }

    @Test
    fun `an unclear addition is looked up instead of forgotten`() =
        withLists { store, lists ->
            store.connect("trakt")
            lists.add(TitleId(1))
            store.sql("UPDATE outbox SET state='unclear'")
            lists.remove(TitleId(1))
            assertEquals(listOf("1 absent unclear"), store.rows(outbox))
        }
}
