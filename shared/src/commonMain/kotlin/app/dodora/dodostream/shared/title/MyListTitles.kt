package app.dodora.dodostream.shared.title

import app.dodora.dodostream.core.data.library.ListRepository
import app.dodora.dodostream.core.data.library.TitleRepository
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.library.TitleSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** My List of [profile] as a card needs it: whether a title is in it, and a switch. */
internal class MyListTitles(
    private val profile: ProfileId,
    private val lists: ListRepository,
    private val titles: TitleRepository,
) {
    /** The keys of all titles in it. */
    val keys: Flow<Set<String>> = lists.myList(profile).map { list -> list.mapTo(mutableSetOf()) { it.title.toShownTitle().key } }

    suspend fun toggle(title: ShownTitle) {
        val entry = lists.myList(profile).first().find { it.title.toShownTitle().key == title.key }
        if (entry != null) {
            val _ = lists.remove(entry.title.id)
        } else {
            lists.add(titles.ensure(profile, TitleSource.Hint(title.toAnswer())))
        }
    }
}
