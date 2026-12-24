package app.dodora.dodostream.core.data.library

import app.dodora.dodostream.core.model.TitleId
import app.dodora.dodostream.core.model.library.EpisodePlace
import app.dodora.dodostream.core.model.library.EpisodeRef
import app.dodora.dodostream.core.model.library.IdSource
import app.dodora.dodostream.core.model.library.ListedVideo
import app.dodora.dodostream.core.model.library.NOT_RELEASED_YET
import kotlin.test.Test
import kotlin.test.assertEquals

/** The test cases of `native/docs/redesign/anime.md`. */
class TitleAnimeTest : TitleTest() {
    private fun imdb(
        season: Int,
        number: Int,
        show: String = SHOW,
    ) = listOf(EpisodeRef(IdSource.Imdb, EpisodePlace(show, season, number)))

    /** A broadcast block at Kitsu that starts at episode 1 and names its place in the show. */
    private fun block(
        id: Int,
        season: Int,
        first: Int,
        size: Int,
        show: String = SHOW,
    ) = series(
        "kitsu:$id",
        IdSource.Imdb to show,
        videos = (1..size).map { ListedVideo("kitsu:$id:$it", 1, it, refs = imdb(season, first + it - 1, show)) },
    )

    private fun show(vararg seasons: Int) =
        series(
            SHOW,
            videos = seasons.flatMapIndexed { index, size -> (1..size).map { ListedVideo("$SHOW:${index + 1}:$it", index + 1, it) } },
        )

    private suspend fun watchedElsewhere(title: TitleId) = user.read { journalQueriesQueries.watchedElsewhere(title.value).executeAsList() }

    @Test
    fun `one show at IMDb and four blocks at Kitsu`() =
        test {
            val blocks =
                listOf(block(1, 1, 1, 25), block(2, 2, 1, 12), block(3, 3, 1, 12), block(41982, 3, 13, 10)).map { hint(it) }
            val show = hint(show(25, 12, 22, 30))
            assertEquals(5, (blocks + show).toSet().size)
            // The other way round and from a third source, too.
            hint(series(SHOW, IdSource.Kitsu to "1", IdSource.Mal to "2"))
            hint(series("own:1", IdSource.Kitsu to "2", IdSource.Tvdb to "7"))
            assertEquals(5, db.count("title"))
            assertEquals(listOf("${show.value}"), rows("SELECT title_id FROM title_alias WHERE source='imdb'"))

            play(blocks[3], "s1e1", at = 1)
            assertEquals(listOf("s3e13"), watchedElsewhere(show))
            blocks.forEach { assertEquals(emptyList(), watchedElsewhere(it)) }

            play(show, "s1e2", at = 2)
            assertEquals(listOf("s1e2"), watchedElsewhere(blocks[0]))
            assertEquals(emptyList(), watchedElsewhere(blocks[3]))
        }

    @Test
    fun `another profile and removed viewings do not count`() =
        test {
            val block = hint(block(41982, 3, 13, 10))
            val show = hint(show(25, 12, 22))
            play(hint(block(41982, 3, 13, 10), profile = ben), "s1e1", at = 1)
            play(block, "s1e2", at = 1, removedAt = 2)
            assertEquals(emptyList(), watchedElsewhere(show))
        }

    @Test
    fun `an anime movie from Kitsu and Cinemeta is one title`() =
        test {
            val cinemeta = hint(movie("tt5311514"))
            val kitsu = hint(movie("kitsu:11614"))
            play(kitsu, "", at = 1)
            assertEquals(cinemeta, hint(movie("kitsu:11614", IdSource.Imdb to "tt5311514")))
            assertEquals(1, db.count("title"))
            assertEquals(listOf(" 1 exact"), plays(cinemeta))
        }

    @Test
    fun `two anime movies that name the same show stay two`() =
        test {
            hint(movie("kitsu:1", IdSource.Imdb to SHOW))
            hint(movie("kitsu:2", IdSource.Imdb to SHOW))
            hint(show(25))
            assertEquals(3, db.count("title"))
        }

    @Test
    fun `anime databases that cut differently do not merge blocks`() =
        test {
            // MAL has one entry where Kitsu has two.
            hint(series("kitsu:1", IdSource.Mal to "5"))
            hint(series("kitsu:2", IdSource.Mal to "5"))
            assertEquals(2, db.count("title"))
            // Two names of the same block are one title.
            assertEquals(hint(series("kitsu:1")), hint(series("mal:5")))
        }

    @Test
    fun `two seasons become one long season and back`() =
        test {
            val two = (1..28).map { video(1, it, day = it) } + (1..10).map { video(2, it, day = 100 + it) }
            val one = (1..28).map { video(1, it, day = it) } + (1..10).map { video(1, 28 + it, day = 100 + it) }
            val title = loaded(series(SHOW, videos = two))
            play(title, "s1e28", at = 1)
            val play = play(title, "s2e1", at = 2)
            position(title, "s2e2", at = 3)
            db.run("INSERT INTO download(title_id,episode_key,state,created_at) VALUES(${title.value},'s2e3','queued',1)")
            for (key in listOf("s2e1", "s2e2")) {
                db.run(
                    "INSERT INTO stream_choice(title_id,episode_key,addon_id,stream_key,valid_until,chosen_at) VALUES(${title.value},'$key',1,'k',9,1)",
                )
            }
            val viewing = "SELECT played_at||origin||session_id||created_at FROM play WHERE id=$play"
            val before = rows(viewing)

            loaded(series(SHOW, videos = one))
            assertEquals(38, episodeKeys(title).size)
            assertEquals(listOf("s1e28 1 28", "s1e29 1 29"), rows("SELECT episode_key||' '||season||' '||number FROM play ORDER BY id"))
            assertEquals(listOf("s1e30"), rows("SELECT episode_key FROM position"))
            assertEquals(listOf("s1e31"), rows("SELECT episode_key FROM download"))
            assertEquals(listOf("s1e29", "s1e30"), rows("SELECT episode_key FROM stream_choice ORDER BY 1"))
            assertEquals(before, rows(viewing))

            loaded(series(SHOW, videos = two))
            assertEquals(listOf("s1e28 1 28", "s2e1 2 1"), rows("SELECT episode_key||' '||season||' '||number FROM play ORDER BY id"))
        }

    @Test
    fun `episodes that swap places keep their viewings`() =
        test {
            val title = loaded(series(SHOW, videos = listOf(video(1, 1, refs = tvdb("a")), video(1, 2, refs = tvdb("b")))))
            position(title, "s1e1", at = 1, millis = 1)
            position(title, "s1e2", at = 1, millis = 2)
            loaded(series(SHOW, videos = listOf(video(1, 1, refs = tvdb("b")), video(1, 2, refs = tvdb("a")))))
            assertEquals(listOf("s1e1 2", "s1e2 1"), rows("SELECT episode_key||' '||position_ms FROM position ORDER BY 1"))
        }

    @Test
    fun `a source that renumbers without a clear match changes nothing`() =
        test {
            val old = listOf(video(2, 1, "One", refs = tvdb("a")), video(2, 2, "Two"))
            val title = loaded(series(SHOW, videos = old))
            play(title, "s2e1", at = 1)
            play(title, "s2e2", at = 2)
            loaded(series(SHOW, videos = listOf(video(1, 25, "One", refs = tvdb("a")), video(1, 26, "Second"))))
            assertEquals(listOf("s2e1", "s2e2"), episodeKeys(title))
            assertEquals(listOf("s2e1 1 exact", "s2e2 2 exact"), plays(title))
        }

    @Test
    fun `a remembered stream of an unknown episode is forgotten`() =
        test {
            val title = loaded(series(SHOW, videos = listOf(video(2, 1, refs = tvdb("a")), video(2, 2))))
            play(title, "s2e1", at = 1)
            db.run(
                "INSERT INTO stream_choice(title_id,episode_key,addon_id,stream_key,valid_until,chosen_at) VALUES(${title.value},'s2e2',1,'k',9,1)",
            )
            loaded(series(SHOW, videos = listOf(video(1, 1), video(2, 2, refs = tvdb("a")))))
            assertEquals(listOf("s2e2"), rows("SELECT episode_key FROM play"))
            assertEquals(0, db.count("stream_choice"))
        }

    @Test
    fun `more than a thousand episodes with placeholders at the end`() =
        test {
            val videos =
                (1..1200).map { video(1, it, "Name of number $it", day = it) } +
                    (1201..1421).map { video(1, it, "Episode $it", day = 1300) }
            val title = loaded(series("kitsu:12", videos = videos))
            assertEquals(1421, episodeKeys(title).size)
            assertEquals(listOf("1200"), rows("SELECT count(*) FROM episode WHERE released_at<=${2000 * DAY}"))
            assertEquals(listOf("221"), rows("SELECT count(*) FROM episode WHERE released_at=$NOT_RELEASED_YET"))

            // The next one gets its name and date.
            loaded(
                series(
                    "kitsu:12",
                    videos =
                        videos.map {
                            if (it.number ==
                                1201
                            ) {
                                it.copy(name = "Landfall", releasedAt = 1250 * DAY)
                            } else {
                                it
                            }
                        },
                ),
            )
            assertEquals(listOf("1201"), rows("SELECT count(*) FROM episode WHERE released_at<=${2000 * DAY}"))
        }

    @Test
    fun `two sources that contradict each other about the show`() =
        test {
            val block = loaded(block(43078, 1, 1, 13, show = "tt14986406"), block(43078, 17, 1, 13, show = "tt0434665").copy(addon = null))
            assertEquals(1, db.count("title"))
            // The references come with the list of one source and are never mixed.
            assertEquals(listOf("tt14986406"), rows("SELECT DISTINCT series FROM episode_ref WHERE title_id=${block.value}"))
            assertEquals(emptyList(), rows("SELECT value FROM title_alias WHERE source='imdb'"))
        }

    @Test
    fun `an add-on that answers with the whole show does not change the block`() =
        test {
            val block = loaded(block(41982, 3, 13, 10))
            loaded(block(41982, 3, 13, 10), show(25, 12, 22))
            assertEquals(10, episodeKeys(block).size)
            assertEquals(1, db.count("title"))
        }

    @Test
    fun `a special inside the season at one source and outside at the other`() =
        test {
            val inside = listOf(video(4, 28, day = 1), video(4, 29, "The Final Chapters", refs = tvdb("z")))
            val outside = listOf(video(0, 36, "The Final Chapters", refs = tvdb("z")), video(4, 28, day = 1))
            val title = loaded(series(SHOW, videos = inside))
            play(title, "s4e29", at = 1)
            loaded(series(SHOW, videos = outside))
            assertEquals(listOf("s4e28", "s0e36"), episodeKeys(title))
            assertEquals(listOf("s0e36 1 exact"), plays(title))
            loaded(series(SHOW, videos = inside))
            assertEquals(listOf("s4e29 1 exact"), plays(title))
        }

    private companion object {
        const val SHOW = "tt2560140"
    }
}
