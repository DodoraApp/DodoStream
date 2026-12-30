package app.dodora.dodostream.core.data.trakt

import app.dodora.dodostream.core.data.cache.ResponseCache
import app.dodora.dodostream.core.data.db.UserStore
import app.dodora.dodostream.core.data.library.LibraryTest
import app.dodora.dodostream.core.data.network.createDodoHttpClient
import app.dodora.dodostream.core.data.platform.AppChannel
import app.dodora.dodostream.core.data.platform.PlatformEnvironment
import app.dodora.dodostream.core.data.request.RequestLayer
import app.dodora.dodostream.core.data.testing.AddonReply
import app.dodora.dodostream.core.data.testing.ScriptedAddon
import app.dodora.dodostream.core.data.testing.ScriptedAddons
import app.dodora.dodostream.core.model.TitleId
import app.dodora.dodostream.core.model.rules.RatingSource
import app.dodora.dodostream.core.model.rules.SourceRating
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.days

@OptIn(ExperimentalCoroutinesApi::class)
class TraktTitleStoreTest : LibraryTest() {
    private val replies = mutableMapOf<String, AddonReply>()
    private val trakt =
        ScriptedAddon(
            "trakt",
            buildJsonObject { put("id", "trakt") },
            reply = { call -> replies[call.path] ?: AddonReply.Status(404) },
            host = "api.trakt.tv",
        )
    private val network = ScriptedAddons(listOf(trakt))
    private val asked get() = network.requests.map { it.substringAfter("api.trakt.tv") }

    private fun json(
        path: String,
        body: String,
    ) {
        replies[path] = AddonReply.Json(body)
    }

    private fun test(block: suspend TestScope.(TraktTitleStore) -> Unit) = runTest { block(start()) }

    /** The app with whatever is on the disk. */
    private fun TestScope.start(clientId: String? = "app"): TraktTitleStore {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val requests = RequestLayer(createDodoHttpClient(network.engine(dispatcher)), flowOf(true), { now }, dispatcher)
        val cache = ResponseCache(watchedDrivers, requests, flowOf(true), { now }, dispatcher)
        val environment =
            PlatformEnvironment(appVersion = "1.2.3", commit = "0dd0c0de", channel = AppChannel.Release, traktClientId = clientId)
        return TraktTitleStore(UserStore(watchedDrivers, dispatcher), cache, environment)
    }

    @Test
    fun `the ratings keep their scales, and what is missing, zero or of another source is left out`() {
        json(
            "/movies/tt1/ratings",
            """{"trakt":{"rating":8.2},"imdb":{"rating":7.1,"link":null},"tmdb":{"rating":7},"metascore":{"rating":79},
            "rotten_tomatoes":{"rating":0},"letterboxd":{"rating":3.7}}""",
        )
        test { store ->
            assertEquals(
                listOf(SourceRating(RatingSource.Imdb, 7.1), SourceRating(RatingSource.Trakt, 82.0)),
                store.ratings("tt1", isMovie = true),
            )
        }
    }

    @Test
    fun `a request says which app asks, and nothing about the user`() {
        json("/shows/tt1", """{"network":"Harbor One","status":"canceled"}""")
        test { store ->
            assertEquals(TraktFacts("Harbor One", SeriesStatus.Cancelled), store.facts("tt1"))
            assertEquals(listOf("/shows/tt1?extended=full"), asked)
            val headers = network.headers.single()
            assertEquals("app", headers["trakt-api-key"])
            assertEquals("2", headers["trakt-api-version"])
            assertEquals("DodoStream/1.2.3", headers["User-Agent"])
            assertNull(headers["Authorization"])
        }
    }

    @Test
    fun `ratings are asked for again after a day, the rest after a week`() {
        json("/shows/tt1", """{"network":"Harbor One"}""")
        json("/shows/tt1/ratings", """{"trakt":{"rating":8}}""")
        test { store ->
            store.facts("tt1")
            store.ratings("tt1", isMovie = false)
            start().facts("tt1")
            start().ratings("tt1", isMovie = false)
            assertEquals(2, asked.size)
            now += 2.days.inWholeMilliseconds
            start().facts("tt1")
            start().ratings("tt1", isMovie = false)
            testScheduler.advanceUntilIdle()
            assertEquals(3, asked.size)
            now += 6.days.inWholeMilliseconds
            start().facts("tt1")
            testScheduler.advanceUntilIdle()
            assertEquals(2, asked.count { "ratings" !in it })
        }
    }

    @Test
    fun `similar titles need an IMDb ID and a name, and pictures get their address`() {
        json(
            "/movies/tt1/related",
            """[{"title":"Low Water","year":2020,"ids":{"imdb":"tt2"},"images":{"poster":["pictures.test/a.webp"]}},
            {"title":"No ID","ids":{"imdb":null}},{"title":null,"ids":{"imdb":"tt3"}},
            {"title":"Low Water","year":2020,"ids":{"imdb":"tt2"}},
            {"title":"High Water","year":null,"ids":{"imdb":"tt4"},"images":{"poster":[]}}]""",
        )
        test { store ->
            assertEquals(
                listOf(
                    TraktTitle("tt2", "Low Water", 2020, "https://pictures.test/a.webp"),
                    TraktTitle("tt4", "High Water", null, null),
                ),
                store.similar("tt1", isMovie = true),
            )
        }
    }

    @Test
    fun `a film series is the smallest official list that is one, in the order of release`() {
        json(
            "/movies/tt1/lists/official/popular",
            """[{"name":"Best of All Time","item_count":2,"ids":{"trakt":1,"slug":"best-of-all-time"}},
            {"name":"The Big Collection","item_count":30,"ids":{"trakt":2,"slug":"the-big-collection"}},
            {"name":"Not Counted Collection","item_count":0,"ids":{"trakt":4,"slug":"not-counted-collection"}},
            {"name":"Tide Collection","item_count":3,"ids":{"trakt":3,"slug":"tide-collection"}}]""",
        )
        json(
            "/lists/3/items/movie",
            """[{"movie":{"title":"Third","ids":{"imdb":"tt3"}}},
            {"movie":{"title":"Second","released":"2021-05-01","ids":{"imdb":"tt2"}}},
            {"movie":{"title":"First","released":"2019-05-01","ids":{"imdb":"tt1"}}}]""",
        )
        test { store ->
            val series = store.filmSeries("tt1")
            assertEquals("Tide Collection", series?.name)
            assertEquals(listOf("First", "Second", "Third"), series?.films?.map { it.name })
            assertEquals(2, asked.size)
        }
    }

    @Test
    fun `charts and awards are no film series`() {
        json(
            "/movies/tt1/lists/official/popular",
            """[{"name":"Top 250","item_count":250,"ids":{"trakt":1,"slug":"top-250"}}]""",
        )
        test { store ->
            assertNull(store.filmSeries("tt1"))
            assertEquals(1, asked.size)
        }
    }

    @Test
    fun `nothing known is remembered, and errors and nonsense lead to nothing`() {
        replies["/movies/tt2/ratings"] = AddonReply.Status(429, retryAfterSeconds = 60)
        replies["/movies/tt3/related"] = AddonReply.Status(204)
        json("/movies/tt4/related", """{"error":"none"}""")
        json("/shows/tt5", "[]")
        test { store ->
            assertEquals(emptyList(), store.ratings("tt1", isMovie = true))
            assertEquals(emptyList(), store.similar("tt3", isMovie = true))
            assertEquals(emptyList(), store.similar("tt4", isMovie = true))
            assertNull(store.facts("tt5"))
            val before = asked.size
            assertEquals(emptyList(), start().ratings("tt1", isMovie = true))
            assertEquals(emptyList(), start().similar("tt3", isMovie = true))
            assertEquals(before, asked.size)
            assertEquals(emptyList(), store.ratings("tt2", isMovie = true))
        }
    }

    @Test
    fun `the IMDb ID comes from the title itself or the library, without a request`() =
        test { store ->
            val library = UserStore(watchedDrivers, StandardTestDispatcher(testScheduler))
            library.addProfile()
            library.addTitle(1, "movie")
            library.sql("INSERT INTO title_alias(profile_id,kind,source,value,title_id) VALUES(1,'movie','imdb','tt77',1)")
            assertEquals("tt9", store.imdbId(TitleId(1), "tt9"))
            assertEquals("tt77", store.imdbId(TitleId(1), "tmdb:5"))
            assertNull(store.imdbId(TitleId(2), "tmdb:6"))
            assertEquals(emptyList(), asked)
        }

    @Test
    fun `a build without an ID at Trakt does not offer it`() = test { assertFalse(start(clientId = null).isOffered) }
}
