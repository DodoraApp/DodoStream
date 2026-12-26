package app.dodora.dodostream.core.model.streams

import app.dodora.dodostream.core.model.AddonId
import app.dodora.dodostream.core.model.ProxyHeaders
import app.dodora.dodostream.core.model.Stream
import app.dodora.dodostream.core.model.StreamBehaviorHints
import app.dodora.dodostream.core.model.attempts.StreamLink
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StreamListTest {
    private val addon = AddonId(1)
    private val other = AddonId(2)

    private fun stream(
        name: String,
        url: String? = "https://a.test/$name",
        size: Long? = null,
        filename: String? = null,
    ) = Stream(name = name, url = url, behaviorHints = StreamBehaviorHints(videoSize = size, filename = filename))

    @Test
    fun `resolution and size are read from what add-ons write`() {
        val cases =
            listOf(
                "Provider\n4K HDR" to StreamFacts(2160),
                "UHD 💾 61,4 GB" to StreamFacts(2160, (61.4 * GIGABYTE).toLong()),
                "[1080p] 2.5 GiB" to StreamFacts(1080, (2.5 * GIGABYTE).toLong()),
                "Show.S01E02.720p 700MB" to StreamFacts(720, 700L * 1024 * 1024),
                "1080i sport" to StreamFacts(1080),
                "FHD 25 MB/s" to StreamFacts(1080),
                "HD" to StreamFacts(),
                "Area 4kids, 10800 votes, year 2160" to StreamFacts(),
                "0 GB" to StreamFacts(),
            )
        for ((text, expected) in cases) assertEquals(expected, Stream(name = text).facts(), text)
    }

    @Test
    fun `the name counts before the file and the size of the add-on before the text`() {
        val facts = stream("720p 9 GB", size = 5, filename = "Pack.2160p.mkv").facts()
        assertEquals(StreamFacts(720, 5), facts)
        assertEquals(2160, stream("Direct", filename = "Movie.2160p.mkv").facts().resolution)
    }

    @Test
    fun `the order stays, and only what is not specified goes behind`() {
        val streams = listOf(stream("unknown"), stream("720p"), stream("1080p b"), stream("1080p a"))
        assertEquals(listOf("unknown", "720p", "1080p b", "1080p a"), listStreams(addon, streams).map { it.stream.name })
        val filtered = listStreams(addon, streams, StreamFilter(resolution = 1080))
        assertEquals(listOf("720p", "1080p b", "1080p a", "unknown"), filtered.map { it.stream.name })
        assertEquals(listOf(false, true, true, true), filtered.map { it.option.passesFilters })
        assertEquals(StreamFilter.Fit.NotSpecified, filtered.last().fit)
    }

    @Test
    fun `a filter for an add-on hides the others and a size limit includes itself`() {
        assertEquals(StreamFilter.Fit.Hidden, StreamFilter(addon = other).fit(addon, StreamFacts()))
        val limit = StreamFilter(maxBytes = 10)
        assertEquals(StreamFilter.Fit.Matches, limit.fit(addon, StreamFacts(bytes = 10)))
        assertEquals(StreamFilter.Fit.Hidden, limit.fit(addon, StreamFacts(bytes = 11)))
        // One known answer is enough to hide it.
        assertEquals(StreamFilter.Fit.Hidden, limit.copy(resolution = 720).fit(addon, StreamFacts(resolution = 1080)))
    }

    @Test
    fun `only filters that separate something are offered, and those in use`() {
        val one = mapOf(addon to listOf(StreamFacts(1080, 3 * GIGABYTE)), other to emptyList())
        assertTrue(filterChoices(one, StreamFilter()).isEmpty)
        val two = mapOf(addon to listOf(StreamFacts(720, GIGABYTE), StreamFacts(2160, 12 * GIGABYTE)), other to listOf(StreamFacts()))
        assertEquals(
            StreamFilterChoices(listOf(addon, other), listOf(2160, 720), listOf(2, 5, 10).map { it * GIGABYTE }),
            filterChoices(two, StreamFilter()),
        )
        val used = StreamFilter(resolution = 480, maxBytes = 2 * GIGABYTE)
        assertEquals(StreamFilterChoices(emptyList(), listOf(1080, 480), listOf(2 * GIGABYTE)), filterChoices(one, used))
    }

    @Test
    fun `a key never holds an address and tells equal entries apart`() {
        val streams =
            listOf(stream("a", "https://secret.test/key"), stream("b", "https://secret.test/key"), stream("c", "https://secret.test/2"))
        val keys = listStreams(addon, streams).map { it.key.value }
        assertEquals(3, keys.toSet().size)
        assertTrue(keys.none { "secret" in it })
        assertEquals("${keys[0]}#2", keys[1])
        assertNotEquals(keys[0], keys[2])
        assertEquals("url:af63bd4c8601b7df", listStreams(addon, listOf(Stream(externalUrl = "\u0000"))).single().key.value)
    }

    @Test
    fun `only addresses on the web are played here`() {
        val hints = StreamBehaviorHints(proxyHeaders = ProxyHeaders(request = mapOf("Referer" to "x")))
        val direct = listStreams(addon, listOf(Stream(url = "https://a.test/1", behaviorHints = hints))).single()
        assertEquals(StreamLink("https://a.test/1", mapOf("Referer" to "x")), direct.option.link)
        assertNull(direct.externalAddress)
        val elsewhere =
            listStreams(
                addon,
                listOf(Stream(ytId = "abc"), Stream(externalUrl = "app://x"), Stream(infoHash = "AB"), Stream(url = "magnet:?x")),
            )
        assertTrue(elsewhere.all { it.option.link == null })
        assertEquals(listOf("https://www.youtube.com/watch?v=abc", "app://x", null, null), elsewhere.map { it.externalAddress })
        assertFalse(StreamFilter().isActive)
    }

    @Test
    fun `torrents, magnet links and torrent files are refused everywhere`() {
        val cases =
            listOf(
                Stream(infoHash = "AB"),
                Stream(infoHash = "AB", externalUrl = "https://site.test/page"),
                Stream(url = "magnet:?xt=urn:btih:AB"),
                Stream(url = "MAGNET:?xt=urn:btih:AB"),
                Stream(url = "https://a.test/file.torrent"),
                Stream(url = "https://a.test/file.torrent?token=1"),
                Stream(externalUrl = "magnet:?xt=urn:btih:AB"),
                Stream(externalUrl = "https://a.test/file.torrent"),
            )
        val listed = listStreams(addon, cases)
        assertTrue(listed.all { it.stream.isPeerToPeer })
        assertTrue(listed.all { it.option.link == null })
        assertTrue(listed.all { it.externalAddress == null })
    }

    @Test
    fun `a magnet link or torrent file is told apart from everything else`() {
        assertTrue(isPeerToPeerAddress("magnet:?xt=urn:btih:AB"))
        assertTrue(isPeerToPeerAddress("  magnet:?x  "))
        assertTrue(isPeerToPeerAddress("https://a.test/file.TORRENT?x#y"))
        assertFalse(isPeerToPeerAddress("https://a.test/file.mkv"))
        assertFalse(isPeerToPeerAddress("https://a.test/file.torrent.mkv"))
        assertFalse(isPeerToPeerAddress(""))
        assertFalse(isPeerToPeerAddress(null))
    }
}
