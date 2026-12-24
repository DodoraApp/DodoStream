package app.dodora.dodostream.core.data.library

import app.cash.sqldelight.Query
import app.dodora.dodostream.core.model.TitleId
import app.dodora.dodostream.core.model.library.IdSource
import app.dodora.dodostream.core.model.library.TitleFields
import app.dodora.dodostream.core.model.library.TitleSource
import kotlinx.coroutines.flow.first
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TitleMergeTest : TitleTest() {
    /** Every table that belongs to a title, read from the database, so that a new one cannot be forgotten. */
    private fun titleTables() =
        rows("SELECT name FROM sqlite_master WHERE type='table' AND name<>'title' ORDER BY name")
            .filter { table -> rows("SELECT name FROM pragma_table_info('$table')").contains("title_id") }

    /** An answer that names both IDs. */
    private suspend fun connectTitles(): TitleId = hint(series("tmdb:9", IdSource.Imdb to "tt9"))

    private fun choice(
        title: TitleId,
        at: Long,
        key: String = "s1e1",
    ) = db.run(
        "INSERT INTO stream_choice(title_id,episode_key,addon_id,stream_key,valid_until,chosen_at) VALUES(${title.value},'$key',1,'at $at',9,$at)",
    )

    private fun fillEveryTable(title: TitleId) {
        val id = title.value
        val play = play(title, "s1e1", at = id * DAY)
        position(title, "s1e2", at = id * DAY)
        choice(title, at = id)
        db.run("INSERT INTO episode(title_id,episode_key,video_id,season,number,ordinal) VALUES($id,'s1e1','x',1,1,0)")
        db.run("INSERT INTO episode_ref VALUES($id,'s1e1','tvdb',NULL,NULL,NULL,'e')")
        db.run("INSERT INTO series_choice(title_id,audio_language) VALUES($id,'l$id')")
        db.run("INSERT INTO cw_hidden VALUES($id,${9 * DAY})")
        db.run("INSERT INTO channel_visit VALUES($id,$id)")
        db.run("INSERT INTO user_list_item VALUES(1,1,$id,$id)")
        db.run(
            "INSERT INTO outbox(profile_id,service,area,title_id,play_id,wanted,created_at) VALUES(1,'trakt','play',$id,$play,'present',1)",
        )
        db.run("INSERT INTO remote_item VALUES(1,'simkl','play','$id',$id,$play,1)")
        db.run("INSERT INTO download(title_id,episode_key,state,created_at) VALUES($id,'s1e2','queued',1)")
    }

    private suspend fun twoTitles(): Pair<TitleId, TitleId> {
        connect("trakt")
        connect("simkl")
        db.run("INSERT INTO user_list(id,profile_id,kind) VALUES(1,1,'my_list')")
        return hint(series("tt9")) to hint(series("tmdb:9"))
    }

    @Test
    fun `every table follows the title that stays`() =
        test {
            val (survivor, loser) = twoTitles()
            val tables = titleTables()
            assertEquals(12, tables.size - 1, "a new table with title_id needs a rule in TitleMerge: $tables")
            fillEveryTable(loser)
            val before = tables.associateWith { db.count(it) }
            assertEquals(emptySet(), before.filterValues { it == 0 }.keys)

            assertEquals(survivor, connectTitles())

            assertEquals(
                emptyMap(),
                tables.associateWith { rows("SELECT 1 FROM $it WHERE title_id<>${survivor.value}").size }.filterValues {
                    it >
                        0
                },
            )
            assertEquals(before, tables.associateWith { db.count(it) })
            assertNull(titles.title(loser).first())
            assertEquals(emptyList(), rows("SELECT \"table\" FROM pragma_foreign_key_check"))
        }

    @Test
    fun `rows on both sides become one`() =
        test {
            val (survivor, loser) = twoTitles()
            fillEveryTable(survivor)
            fillEveryTable(loser)
            connectTitles()

            // Two viewings a day apart stay two, with their link and their intention.
            assertEquals(
                mapOf("play" to 2, "outbox" to 2, "remote_item" to 2),
                listOf("play", "outbox", "remote_item").associateWith { db.count(it) },
            )
            val single = titleTables() - setOf("play", "outbox", "remote_item", "title_alias")
            assertEquals(single.associateWith { 1 }, single.associateWith { db.count(it) })
            assertEquals(listOf("${loser.value * DAY}"), rows("SELECT updated_at FROM position"))
            assertEquals(listOf("at ${loser.value}"), rows("SELECT stream_key FROM stream_choice"))
            assertEquals(listOf("l${loser.value}"), rows("SELECT audio_language FROM series_choice"))
            assertEquals(listOf("${loser.value}"), rows("SELECT visited_at FROM channel_visit"))
            assertEquals(listOf("${survivor.value}"), rows("SELECT added_at FROM user_list_item"))
        }

    @Test
    fun `the newer row stays on the side that survives too`() =
        test {
            val (survivor, loser) = twoTitles()
            position(survivor, "s1e1", at = 20)
            position(loser, "s1e1", at = 10)
            choice(survivor, at = 20)
            choice(loser, at = 10)
            db.run("INSERT INTO series_choice(title_id,audio_language) VALUES(${survivor.value},'de'),(${loser.value},'en')")
            db.run("INSERT INTO user_list_item VALUES(1,1,${survivor.value},20),(1,1,${loser.value},10)")
            connectTitles()

            assertEquals(listOf("20"), rows("SELECT updated_at FROM position"))
            assertEquals(listOf("at 20"), rows("SELECT stream_key FROM stream_choice"))
            assertEquals(listOf("de"), rows("SELECT audio_language FROM series_choice"))
            assertEquals(listOf("10"), rows("SELECT added_at FROM user_list_item"))
        }

    @Test
    fun `viewings two hours apart become one and a day apart stay two`() =
        test {
            val (survivor, loser) = twoTitles()
            play(survivor, "s1e1", at = 10 * HOUR)
            play(loser, "s1e1", at = 12 * HOUR)
            play(loser, "s1e1", at = 36 * HOUR)
            play(survivor, "s1e2", at = 0, kind = "unknown")
            play(loser, "s1e2", at = 5 * HOUR)
            connectTitles()
            assertEquals(listOf("s1e2 ${5 * HOUR} exact", "s1e1 ${10 * HOUR} exact", "s1e1 ${36 * HOUR} exact"), plays(survivor))
        }

    @Test
    fun `links and intentions of a collapsed viewing move to the one that stays`() =
        test {
            val (survivor, loser) = twoTitles()
            val unknown = play(survivor, "s1e1", at = 0, kind = "unknown")
            val exact = play(loser, "s1e1", at = HOUR)

            fun intention(
                title: TitleId,
                play: Long,
                service: String,
            ) = db.run(
                "INSERT INTO outbox(profile_id,service,area,title_id,play_id,wanted,created_at) VALUES(1,'$service','play',${title.value},$play,'present',1)",
            )
            // Trakt knows the first one, so the second is not sent there again. Simkl knows neither.
            db.run("INSERT INTO remote_item VALUES(1,'trakt','play','7',${survivor.value},$unknown,1)")
            intention(loser, exact, "trakt")
            intention(survivor, unknown, "simkl")
            intention(loser, exact, "simkl")
            connectTitles()

            assertEquals(listOf("$exact"), rows("SELECT id FROM play"))
            assertEquals(listOf("${survivor.value} $exact"), rows("SELECT title_id||' '||play_id FROM remote_item"))
            assertEquals(listOf("simkl ${survivor.value} $exact"), rows("SELECT service||' '||title_id||' '||play_id FROM outbox"))
        }

    @Test
    fun `a movie watched to the end is not half watched any more`() =
        test {
            val survivor = hint(movie("tt9"))
            val loser = hint(movie("tmdb:9"))
            position(survivor, "", at = 10)
            play(loser, "", at = 20)
            hint(movie("tmdb:9", IdSource.Imdb to "tt9"))
            assertEquals(0, db.count("position"))
            assertEquals(1, db.count("play"))
        }

    @Test
    fun `a title played after it was hidden is visible`() =
        test {
            val (survivor, loser) = twoTitles()
            db.run("INSERT INTO cw_hidden VALUES(${survivor.value},10)")
            play(loser, "s1e1", at = 20)
            connectTitles()
            assertEquals(0, db.count("cw_hidden"))
        }

    @Test
    fun `an intention against the united list is dropped`() =
        test {
            val (survivor, loser) = twoTitles()
            db.run("INSERT INTO user_list_item VALUES(1,1,${survivor.value},20)")
            db.run(
                "INSERT INTO outbox(profile_id,service,area,title_id,wanted,created_at) VALUES" +
                    "(1,'trakt','my_list',${survivor.value},'present',1),(1,'trakt','my_list',${loser.value},'absent',2)," +
                    "(1,'simkl','my_list',${loser.value},'absent',2)",
            )
            connectTitles()
            assertEquals(listOf("trakt present"), rows("SELECT service||' '||wanted FROM outbox"))
        }

    @Test
    fun `a finished download wins`() =
        test {
            val (survivor, loser) = twoTitles()
            db.run(
                "INSERT INTO download(title_id,episode_key,file_name,state,bytes_done,created_at) VALUES" +
                    "(${survivor.value},'s1e1','a','running',900,1),(${loser.value},'s1e1','b','done',500,1)," +
                    "(${survivor.value},'s1e2','c','done',1,1),(${loser.value},'s1e2','d','running',900,1)," +
                    "(${survivor.value},'s1e3','e','paused',1,1),(${loser.value},'s1e3','f','paused',2,1)",
            )
            connectTitles()
            assertEquals(
                listOf("b", "c", "f"),
                rows("SELECT file_name FROM download WHERE title_id=${survivor.value} ORDER BY episode_key"),
            )
        }

    @Test
    fun `gaps are filled and the ID for requests stays`() =
        test {
            val survivor = hint(series("tt9", fields = TitleFields(name = "Harbour Lights")))
            hint(series("tmdb:9", fields = TitleFields(name = "Hafenlichter", poster = "poster")))
            connectTitles()
            val title = titles.title(survivor).first()
            assertEquals(TitleFields(name = "Harbour Lights", poster = "poster"), title?.fields)
            assertEquals("tt9", title?.contentId)
        }

    @Test
    fun `the list of the survivor stays and names in History do not get lost`() =
        test {
            val survivor = hint(series("tt9", videos = listOf(video(1, 1, "Low Tide"))))
            val loser =
                hint(
                    series("tmdb:9", videos = listOf(video(1, 1, "Ebbe"), video(0, 1, "Making of", refs = tvdb("5")), video(0, 2, "Rest"))),
                )
            play(loser, "s0e1", at = 1)
            connectTitles()
            assertEquals(
                listOf("s1e1 0 Low Tide", "s0e1 - Making of"),
                rows(
                    "SELECT episode_key||' '||coalesce(ordinal,'-')||' '||name FROM episode WHERE title_id=${survivor.value} ORDER BY ordinal IS NULL",
                ),
            )
            assertEquals(listOf("s0e1"), rows("SELECT episode_key FROM episode_ref WHERE external_id='5'"))
        }

    @Test
    fun `two lists with other numbers are matched by the episode`() =
        test {
            val survivor = hint(series("tt9", videos = listOf(video(1, 1, refs = tvdb("a")), video(1, 2, refs = tvdb("b")))))
            val loser = hint(series("tmdb:9", videos = listOf(video(1, 1, refs = tvdb("a")), video(2, 1, refs = tvdb("b")))))
            play(loser, "s2e1", at = 5)
            connectTitles()
            assertEquals(listOf("s1e2 5 exact"), plays(survivor))
            assertEquals(listOf("s1e1", "s1e2"), rows("SELECT episode_key FROM episode ORDER BY 1"))
        }

    @Test
    fun `two lists that do not fit keep two titles`() =
        test {
            val first = hint(series("tt9", videos = listOf(video(1, 1, refs = tvdb("a")), video(1, 2, refs = tvdb("b")))))
            val second = hint(series("tmdb:9", videos = listOf(video(2, 1, refs = tvdb("b")), video(2, 2, refs = tvdb("c")))))
            play(second, "s2e1", at = 5)
            play(second, "s2e2", at = 6)
            assertEquals(second, connectTitles())
            assertEquals(second, hint(series("tmdb:9")))
            assertEquals(first, hint(series("tt9")))
            assertEquals(listOf("s2e1 5 exact", "s2e2 6 exact"), plays(second))
        }

    @Test
    fun `sources that contradict each other never merge`() =
        test {
            val first = hint(series("tt9", IdSource.Tmdb to "9"))
            // Another add-on claims the same TMDB number for another IMDb title.
            val second = hint(series("tt10", IdSource.Tmdb to "9"))
            assertTrue(first != second)
            assertEquals(first, hint(series("tmdb:9")))
            // An own ID that names both changes nothing.
            hint(series("own:1", IdSource.Imdb to "tt10", IdSource.Tmdb to "9"))
            assertEquals(2, db.count("title"))
        }

    @Test
    fun `a chain of three titles becomes one`() =
        test {
            val first = hint(series("tt9"))
            hint(series("tmdb:9"))
            hint(series("own:1"))
            assertEquals(first, hint(series("own:1", IdSource.Tmdb to "9", IdSource.Imdb to "tt9")))
            assertEquals(1, db.count("title"))
        }

    @Test
    fun `observers of every table hear of a merge`() =
        test {
            val (_, loser) = twoTitles()
            fillEveryTable(loser)
            val tables = (titleTables() + "title").toSet()
            val heard = mutableSetOf<String>()
            val listeners = tables.associateWith { table -> Query.Listener { heard += table } }
            listeners.forEach { (table, listener) -> db.addListener(table, listener = listener) }
            connectTitles()
            listeners.forEach { (table, listener) -> db.removeListener(table, listener = listener) }
            assertEquals(tables, heard)
        }

    @Test
    fun `a refresh returns the title that holds the data`() =
        test {
            val (survivor, loser) = twoTitles()
            val answer = series("tmdb:9", IdSource.Imdb to "tt9")
            assertEquals(survivor, titles.refresh(loser, TitleSource.Loaded(listOf(answer), everyAddonAnswered = true)))
        }
}
