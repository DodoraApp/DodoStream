package app.dodora.dodostream.core.data.streams

import app.dodora.dodostream.core.data.addons.AddonStore
import app.dodora.dodostream.core.data.cache.Cached
import app.dodora.dodostream.core.data.cache.ResponseCache
import app.dodora.dodostream.core.data.db.UserStore
import app.dodora.dodostream.core.data.library.LibraryTest
import app.dodora.dodostream.core.data.network.createDodoHttpClient
import app.dodora.dodostream.core.data.playback.PlaybackEvent
import app.dodora.dodostream.core.data.playback.PlaybackRecorder
import app.dodora.dodostream.core.data.playback.PlaybackReporter
import app.dodora.dodostream.core.data.playback.PlayedItem
import app.dodora.dodostream.core.data.request.RequestLayer
import app.dodora.dodostream.core.data.stremio.StremioClient
import app.dodora.dodostream.core.data.testing.LineUps
import app.dodora.dodostream.core.model.AddonId
import app.dodora.dodostream.core.model.EpisodeKey
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.Stream
import app.dodora.dodostream.core.model.TitleId
import app.dodora.dodostream.core.model.library.PlaybackKind
import app.dodora.dodostream.core.model.streams.StreamFilter
import app.dodora.dodostream.core.model.streams.StreamSort
import app.dodora.dodostream.core.model.streams.listStreams
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class StreamStoreTest : LibraryTest() {
    private val scripted = LineUps.rough()
    private val video = VideoRequest(ProfileId(1), "movie", LineUps.movieId(1))
    private val movie = TitleId(1)
    private val series = TitleId(2)

    private class Stores(
        val db: UserStore,
        val addons: AddonStore,
        val streams: StreamStore,
    )

    private fun test(
        vararg addresses: String,
        block: suspend Stores.() -> Unit,
    ) = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val db = UserStore(watchedDrivers, dispatcher)
        db.addProfile()
        db.addTitle(1, "movie")
        db.addTitle(2, "series")
        val requests = RequestLayer(createDodoHttpClient(scripted.engine(dispatcher)), flowOf(true), { now }, dispatcher)
        val cache = ResponseCache(watchedDrivers, requests, flowOf(true), { now }, dispatcher)
        val addons = AddonStore(db, StremioClient(requests), requests) { now }
        addresses.forEach { val _ = addons.install(ProfileId(1), addons.find(it)) }
        Stores(db, addons, StreamStore(addons, cache, db)).block()
        cache.close()
        db.close()
    }

    private suspend fun Stores.play(
        title: TitleId,
        episode: EpisodeKey,
        at: Int = 0,
    ) {
        val section = streams.streams(video).first { list -> list.all { it.answer.settled } }.first()
        val listed = listStreams(section.addon, assertIs<Cached.Found<List<Stream>>>(section.answer).value)[at]
        val played = streams.played(video, listed, now)
        PlaybackRecorder(db, PlaybackReporter.None, "session", { now }, { error("not saved") })
            .onEvent(PlaybackEvent.FirstPicture(PlayedItem(title, episode, played), PlaybackKind.OnDemand(1_000), 0))
    }

    @Test
    fun `every add-on has its place from the start and a slow one does not hold up the others`() =
        test("slow.test", "streams.test") {
            val before = scripted.requests.size
            val seen = mutableListOf<List<AddonStreams>>()
            streams.streams(video).onEach { seen += it }.first { list -> list.all { it.answer.settled } }
            assertTrue(seen.all { list -> list.map { it.name } == listOf("slow", "streams") })
            assertTrue(seen.any { list -> list.map { it.answer.settled } == listOf(false, true) })
            assertTrue(seen.last().all { it.answer is Cached.Found })
            assertEquals(2, scripted.requests.size - before)
        }

    @Test
    fun `an add-on that has no streams for the type is not asked`() =
        test("main.test") {
            assertEquals(emptyList(), streams.streams(video.copy(type = "podcast")).first())
        }

    @Test
    fun `asking again ignores a fresh answer`() =
        test("streams.test", "main.test") {
            val addon = streams.streams(video).first { list -> list.all { it.answer.settled } }.first().addon
            val before = scripted.requests.size
            assertEquals(2, assertNotNull(streams.renewed(video, addon)).size)
            assertEquals(1, scripted.requests.size - before)
            assertNull(streams.renewed(video, AddonId(99)))
        }

    @Test
    fun `what played is remembered for the video and for the series`() =
        test("streams.test") {
            assertEquals(RememberedStreams(), streams.remembered(series, EpisodeKey.of(1, 1)))
            play(series, EpisodeKey.of(1, 1))
            now += 1_000
            play(series, EpisodeKey.of(1, 2), at = 1)
            val again = streams.remembered(series, EpisodeKey.of(1, 1))
            val stream = assertNotNull(again.forVideo).stream
            assertEquals("https://streams.test/1080p/${video.videoId}.mp4", stream.link?.url)
            assertEquals(mapOf("Referer" to "https://streams.test/"), stream.link?.headers)
            assertEquals(now - 1_000 + 5 * 60_000, again.forVideo.validUntil)
            assertEquals("streams-720p", again.forSeries?.stream?.bingeGroup)
            val next = streams.remembered(series, EpisodeKey.of(1, 3))
            assertNull(next.forVideo)
            assertEquals("streams-720p", next.forSeries?.stream?.bingeGroup)
        }

    @Test
    fun `filters stay with the title`() =
        test("streams.test") {
            assertEquals(StreamFilter(), streams.filter(movie).first())
            val addon = addons.addons(ProfileId(1)).first().single().id
            val wanted = StreamFilter(addon, 1080, 5_000)
            streams.setFilter(movie, wanted)
            assertEquals(wanted, streams.filter(movie).first())
            assertEquals(StreamFilter(), streams.filter(series).first())
            streams.setFilter(movie, StreamFilter())
            assertEquals(StreamFilter(), streams.filter(movie).first())
        }

    @Test
    fun `the new filters and the order stay with the title, and what nobody knows counts as none`() =
        test("streams.test") {
            val wanted =
                StreamFilter(
                    readyOnly = true,
                    service = "Harbour",
                    source = "Tide Archive",
                    maxAgeDays = 30,
                    maxBitsPerSecond = 25_000_000,
                    sort = StreamSort.Newest,
                )
            for (sort in StreamSort.entries) {
                streams.setFilter(movie, wanted.copy(sort = sort))
                assertEquals(wanted.copy(sort = sort), streams.filter(movie).first())
            }
            assertEquals(StreamFilter(), streams.filter(series).first())
            streams.setFilter(movie, StreamFilter())
            assertEquals(StreamFilter(), streams.filter(movie).first())
            db.sql(
                "UPDATE series_choice SET stream_order='shuffled',filter_ready=7,filter_service='',filter_source='  '," +
                    "filter_max_age_days=0,filter_max_bits=-1",
            )
            assertEquals(StreamFilter(), streams.filter(movie).first())
        }
}
