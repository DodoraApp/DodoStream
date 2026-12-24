package app.dodora.dodostream.core.data.library

import app.dodora.dodostream.core.model.TitleId
import app.dodora.dodostream.core.model.library.IdSource
import app.dodora.dodostream.core.model.library.LibraryTitle
import app.dodora.dodostream.core.model.library.TitleFields
import app.dodora.dodostream.core.model.library.TitleKind
import app.dodora.dodostream.core.model.library.TitleSource
import kotlinx.coroutines.flow.first
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull

class TitleStoreTest : TitleTest() {
    private fun refreshPlan(title: TitleId) =
        rows("SELECT (refresh_at-$now)||' '||coalesce(tried_at-$now,'never')||' '||failures FROM title WHERE id=${title.value}").single()

    private fun aliases(title: TitleId) =
        rows("SELECT source||' '||value FROM title_alias WHERE title_id=${title.value} ORDER BY source,value")

    @Test
    fun `a title is found by every ID an answer names`() =
        test {
            val title = hint(series("tt9", IdSource.Tmdb to "5", IdSource.Tvdb to "6"))
            assertEquals(listOf("addon tt9", "imdb tt9", "tmdb 5", "tvdb 6"), aliases(title))

            assertEquals(title, hint(series("tt9")))
            assertEquals(title, hint(series("tmdb:5")))
            assertEquals(title, hint(series("own:1", IdSource.Tvdb to "6")))
            // Known by its own ID from now on.
            assertEquals(title, hint(series("own:1")))
        }

    @Test
    fun `names alone never connect two titles`() =
        test {
            val fields = TitleFields(name = "Harbour Lights", year = 2020)
            assertNotEquals(hint(series("tt1", fields = fields)), hint(series("tt2", fields = fields)))
        }

    @Test
    fun `a movie and a series with the same TMDB number stay two titles`() =
        test {
            val movie = hint(movie("tmdb:1"))
            val series = hint(series("tmdb:1"))
            assertNotEquals(movie, series)
            assertEquals(movie, hint(movie("tmdb:1")))
            assertEquals(series, hint(series("tmdb:1")))
        }

    @Test
    fun `each profile has its own titles`() =
        test {
            val hers = hint(series("tt1"))
            val his = hint(series("tt1", fields = TitleFields(name = "Hafenlichter")), profile = ben)
            assertNotEquals(hers, his)
            assertEquals("tt1", titles.title(hers).first()?.fields?.name)
        }

    @Test
    fun `the first add-on names the title and the second fills the poster`() =
        test {
            val title =
                loaded(
                    series("tt1", fields = TitleFields(name = "Hafenlichter")),
                    series("tt1", fields = TitleFields(name = "Harbour Lights", poster = "poster", ended = false), addon = 2),
                )
            assertEquals(
                LibraryTitle(
                    title,
                    ada,
                    TitleKind.Series,
                    "series",
                    "tt1",
                    TitleFields(name = "Hafenlichter", poster = "poster", ended = false),
                ),
                titles.title(title).first(),
            )
            assertEquals(listOf("hafenlichter"), rows("SELECT search_name FROM title"))
        }

    @Test
    fun `a card only fills gaps`() =
        test {
            val title = hint(series("tt1", fields = TitleFields(name = "Harbour Lights")))
            hint(series("tt1", fields = TitleFields(name = "Other", poster = "poster")))
            assertEquals(TitleFields(name = "Harbour Lights", poster = "poster"), titles.title(title).first()?.fields)
            assertEquals("${-now} never 0", refreshPlan(title))
        }

    @Test
    fun `an incomplete answer erases nothing`() =
        test {
            val videos = listOf(video(1, 1, "Low Tide"), video(1, 2, "Fog"))
            val title = loaded(series("tt1", videos = videos, fields = TitleFields(name = "Harbour Lights", logo = "logo")))
            val before = titles.title(title).first()

            titles.refresh(title, TitleSource.Loaded(emptyList(), everyAddonAnswered = false))
            // Only the second add-on answered, and it has another list.
            val other = series("tt1", videos = listOf(video(1, 1, "Ebbe")), fields = TitleFields(name = "Hafenlichter"), addon = 2)
            titles.refresh(title, TitleSource.Loaded(listOf(other), everyAddonAnswered = false))
            // Everyone answered, but without any content.
            titles.refresh(title, TitleSource.Loaded(listOf(series("tt1", fields = TitleFields())), everyAddonAnswered = true))

            assertEquals(before, titles.title(title).first())
            assertEquals(listOf("Low Tide", "Fog"), rows("SELECT name FROM episode ORDER BY ordinal"))
        }

    @Test
    fun `the add-on of the stored list updates it while another one fails`() =
        test {
            val title = loaded(series("tt1", videos = listOf(video(1, 1)), addon = 2))
            val answer = series("tt1", videos = listOf(video(1, 1), video(1, 2)), addon = 2)
            titles.refresh(title, TitleSource.Loaded(listOf(answer), everyAddonAnswered = false))
            assertEquals(listOf("s1e1", "s1e2"), episodeKeys(title))
        }

    @Test
    fun `the next look depends on the answer`() =
        test {
            val running = loaded(series("tt1", fields = TitleFields(name = "A", ended = false)))
            assertEquals("$DAY 0 0", refreshPlan(running))
            assertEquals("${7 * DAY} 0 0", refreshPlan(loaded(series("tt2", fields = TitleFields(name = "B", ended = true)))))
            assertEquals("${7 * DAY} 0 0", refreshPlan(loaded(movie("tt3"))))

            val failed = TitleSource.Loaded(emptyList(), everyAddonAnswered = false)
            titles.refresh(running, failed)
            assertEquals("$HOUR 0 1", refreshPlan(running))
            titles.refresh(running, failed)
            assertEquals("$DAY 0 2", refreshPlan(running))
            titles.refresh(running, TitleSource.Loaded(emptyList(), everyAddonAnswered = true))
            assertEquals("$DAY 0 0", refreshPlan(running))
        }

    @Test
    fun `half watched titles are loaded first, then My List`() =
        test {
            val plain = hint(series("tt1"))
            val listed = hint(series("tt2"))
            val started = hint(series("tt3"))
            loaded(series("tt4"))
            hint(series("tt5"), profile = ben)
            db.run("INSERT INTO user_list(id,profile_id,kind) VALUES(1,1,'my_list')")
            db.run("INSERT INTO user_list_item VALUES(1,1,${listed.value},1)")
            position(started, "s1e1", at = 1)

            assertEquals(listOf(started, listed, plain), titles.due(ada, limit = 20))
            assertEquals(listOf(started), titles.due(ada, limit = 1))
        }

    @Test
    fun `missing data comes before outdated data, the latest in History first`() =
        test {
            val outdated = loaded(series("tt1"))
            val old = hint(series("tt2"))
            val recent = hint(series("tt3"))
            position(outdated, "s1e1", at = 1)
            play(old, "s1e1", at = 1)
            play(recent, "s1e1", at = 2)
            db.run("UPDATE title SET refresh_at=1 WHERE id=${outdated.value}")

            assertEquals(listOf(recent, old, outdated), titles.due(ada, limit = 20))
        }

    @Test
    fun `a new list keeps the names of episodes in use`() =
        test {
            val title = loaded(series("tt1", videos = listOf(video(1, 1, "Low Tide"), video(1, 2, "Fog"), video(1, 3, "Gale"))))
            play(title, "s1e1", at = 1)
            play(title, "s1e3", at = 2, removedAt = 3)
            loaded(series("tt1", videos = listOf(video(1, 1), video(1, 4, "Calm"))))

            // The second episode is gone, the third one is not listed any more, and the first one keeps its name.
            assertEquals(
                listOf("s1e1 0 Low Tide", "s1e4 1 Calm", "s1e3 - Gale"),
                rows("SELECT episode_key||' '||coalesce(ordinal,'-')||' '||name FROM episode ORDER BY ordinal IS NULL,ordinal"),
            )
        }

    @Test
    fun `clean-up removes only what nobody needs`() =
        test {
            now -= 2 * DAY
            val unused = hint(series("tt1"))
            val played = hint(series("tt2"))
            val started = hint(series("tt3"))
            val removed = hint(series("tt4"))
            val linked = hint(series("tt5"))
            val listed = hint(series("tt6"))
            val visited = hint(series("tv:1", kind = TitleKind.Channel))
            val downloaded = hint(series("tt7"))
            now += 2 * DAY
            val fresh = hint(series("tt8"))

            connect("trakt")
            play(played, "s1e1", at = 1)
            play(removed, "s1e1", at = 1, removedAt = now - 91 * DAY)
            play(played, "s1e2", at = 1, removedAt = now - 89 * DAY)
            val known = play(linked, "s1e1", at = 1, removedAt = now - 91 * DAY)
            db.run("INSERT INTO remote_item VALUES(1,'trakt','play','7',${linked.value},$known,1)")
            position(started, "s1e1", at = 1)
            db.run("INSERT INTO user_list(id,profile_id,kind) VALUES(1,1,'my_list')")
            db.run("INSERT INTO user_list_item VALUES(1,1,${listed.value},1)")
            db.run("INSERT INTO channel_visit VALUES(${visited.value},1)")
            db.run("INSERT INTO download(title_id,episode_key,state,created_at) VALUES(${downloaded.value},'s1e1','queued',1)")
            for ((key, validUntil) in listOf("s1e1" to now, "s1e2" to now + 1)) {
                db.run(
                    "INSERT INTO stream_choice(title_id,episode_key,addon_id,stream_key,url,headers,valid_until,chosen_at) " +
                        "VALUES(${played.value},'$key',1,'k','url','h',$validUntil,1)",
                )
            }
            db.run("DELETE FROM profile_addon WHERE addon_id=2")

            titles.cleanUp()

            assertEquals(
                listOf(played, started, linked, listed, visited, downloaded, fresh).map { it.value.toString() },
                rows("SELECT id FROM title ORDER BY id"),
            )
            assertNull(titles.title(unused).first())
            assertEquals(3, db.count("play"))
            assertEquals(listOf("s1e1 -", "s1e2 url"), rows("SELECT episode_key||' '||coalesce(url,'-') FROM stream_choice ORDER BY 1"))
            assertEquals(listOf("1"), rows("SELECT id FROM addon"))
        }

    @Test
    fun `an answer for a title that is gone is dropped`() =
        test {
            assertNull(titles.refresh(TitleId(99), TitleSource.Loaded(listOf(series("tt1")), everyAddonAnswered = true)))
            assertEquals(0, db.count("title"))
        }
}
