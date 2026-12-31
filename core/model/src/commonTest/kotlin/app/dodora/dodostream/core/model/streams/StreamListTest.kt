package app.dodora.dodostream.core.model.streams

import app.dodora.dodostream.core.model.AddonId
import app.dodora.dodostream.core.model.DodoJson
import app.dodora.dodostream.core.model.ProxyHeaders
import app.dodora.dodostream.core.model.Stream
import app.dodora.dodostream.core.model.StreamBehaviorHints
import app.dodora.dodostream.core.model.attempts.AttemptCommand
import app.dodora.dodostream.core.model.attempts.AttemptEvent
import app.dodora.dodostream.core.model.attempts.StreamAttempts
import app.dodora.dodostream.core.model.attempts.StreamFailure
import app.dodora.dodostream.core.model.attempts.StreamLink
import app.dodora.dodostream.core.model.attempts.StreamSection
import app.dodora.dodostream.core.model.attempts.StreamStart
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

private const val NOW = 1_800_000_000_000L

class StreamListTest {
    private val addon = AddonId(1)
    private val other = AddonId(2)
    private val bySize = listOf(StreamSort.AsSent, StreamSort.Largest, StreamSort.Smallest)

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
        val filtered = listStreams(addon, streams, StreamFilter(resolution = 1080), NOW)
        assertEquals(listOf("720p", "1080p b", "1080p a", "unknown"), filtered.map { it.stream.name })
        assertEquals(listOf(false, true, true, true), filtered.map { it.option.passesFilters })
        assertEquals(StreamFilter.Fit.NotSpecified, filtered.last().fit)
    }

    @Test
    fun `a filter for an add-on hides the others and a size limit includes itself`() {
        assertEquals(StreamFilter.Fit.Hidden, StreamFilter(addon = other).fit(addon, StreamFacts(), NOW))
        val limit = StreamFilter(maxBytes = 10)
        assertEquals(StreamFilter.Fit.Matches, limit.fit(addon, StreamFacts(bytes = 10), NOW))
        assertEquals(StreamFilter.Fit.Hidden, limit.fit(addon, StreamFacts(bytes = 11), NOW))
        // One known answer is enough to hide it.
        assertEquals(StreamFilter.Fit.Hidden, limit.copy(resolution = 720).fit(addon, StreamFacts(resolution = 1080), NOW))
    }

    @Test
    fun `only filters that separate something are offered, and those in use`() {
        val one = mapOf(addon to listOf(StreamFacts(1080, 3 * GIGABYTE)), other to emptyList())
        assertTrue(filterChoices(one, StreamFilter(), NOW).isEmpty)
        val two = mapOf(addon to listOf(StreamFacts(720, GIGABYTE), StreamFacts(2160, 12 * GIGABYTE)), other to listOf(StreamFacts()))
        assertEquals(
            StreamFilterChoices(listOf(addon, other), listOf(2160, 720), listOf(2, 5, 10).map { it * GIGABYTE }, sorts = bySize),
            filterChoices(two, StreamFilter(), NOW),
        )
        val used = StreamFilter(resolution = 480, maxBytes = 2 * GIGABYTE)
        assertEquals(StreamFilterChoices(emptyList(), listOf(1080, 480), listOf(2 * GIGABYTE)), filterChoices(one, used, NOW))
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

    private fun hinted(
        name: String,
        hints: String,
        url: String = "https://a.test/$name",
    ) = DodoJson.decodeFromString<Stream>("""{"name":"$name","url":"$url","behaviorHints":$hints}""")

    @Test
    fun `the fields of extended add-ons are read, and a wrong one is left out on its own`() {
        val published = Instant.parse("2026-12-01T10:00:00Z").toEpochMilliseconds()
        val cases =
            listOf(
                "{}" to StreamFacts(),
                """{"cached":true,"service":"Kelp","indexer":"Tide Archive","publishDate":"2026-12-01T10:00:00Z","duration":3600}""" to
                    StreamFacts(
                        cached = true,
                        service = "Kelp",
                        source = "Tide Archive",
                        publishedMillis = published,
                        durationSeconds = 3600.0,
                    ),
                """{"cached":false,"service":"Harbour Cloud","publishDate":"2026-12-01","duration":"90"}""" to
                    StreamFacts(
                        cached = false,
                        service = "Harbour Cloud",
                        publishedMillis = Instant.parse("2026-12-01T00:00:00Z").toEpochMilliseconds(),
                        durationSeconds = 90.0,
                    ),
                """{"cached":"yes","service":7,"indexer":["x"],"publishDate":"last week","duration":"long","folderName":{}}""" to
                    StreamFacts(),
                """{"cached":null,"service":" ","indexer":"","publishDate":12,"duration":0}""" to StreamFacts(),
                """{"duration":-5,"cached":true}""" to StreamFacts(cached = true),
            )
        for ((hints, expected) in cases) assertEquals(expected, hinted("a", hints).facts(), hints)
    }

    @Test
    fun `the folder names the resolution only if nothing else does`() {
        assertEquals(720, hinted("a", """{"folderName":"Show 720p"}""").facts().resolution)
        assertEquals(1080, hinted("a", """{"folderName":"Show 720p","filename":"e.1080p.mkv"}""").facts().resolution)
        assertEquals(StreamFacts(), hinted("a", """{"folderName":"Show 3 GB"}""").facts())
    }

    @Test
    fun `the data rate needs size and duration`() {
        assertEquals(8_000_000L, StreamFacts(bytes = 100_000_000, durationSeconds = 100.0).bitsPerSecond)
        assertNull(StreamFacts(bytes = 100).bitsPerSecond)
        assertNull(StreamFacts(durationSeconds = 100.0).bitsPerSecond)
    }

    @Test
    fun `each filter hides what differs and keeps what does not say`() {
        val (matches, unsaid, hidden) = StreamFilter.Fit.entries
        val day = 86_400_000L
        val rate = 10_000_000L
        val cases =
            listOf(
                Triple(StreamFilter(readyOnly = true), StreamFacts(cached = true), matches),
                Triple(StreamFilter(readyOnly = true), StreamFacts(cached = false), hidden),
                Triple(StreamFilter(readyOnly = true), StreamFacts(), unsaid),
                Triple(StreamFilter(service = "Harbour"), StreamFacts(service = "harbour"), matches),
                Triple(StreamFilter(service = "Harbour"), StreamFacts(service = "Kelp"), hidden),
                Triple(StreamFilter(service = "Harbour"), StreamFacts(), unsaid),
                Triple(StreamFilter(source = "Tide"), StreamFacts(source = "TIDE"), matches),
                Triple(StreamFilter(source = "Tide"), StreamFacts(source = "Other"), hidden),
                Triple(StreamFilter(source = "Tide"), StreamFacts(), unsaid),
                Triple(StreamFilter(maxAgeDays = 7), StreamFacts(publishedMillis = NOW - 7 * day), matches),
                Triple(StreamFilter(maxAgeDays = 7), StreamFacts(publishedMillis = NOW - 7 * day - 1), hidden),
                Triple(StreamFilter(maxAgeDays = 7), StreamFacts(publishedMillis = NOW + 30 * day), matches),
                Triple(StreamFilter(maxAgeDays = 7), StreamFacts(), unsaid),
                Triple(StreamFilter(maxBitsPerSecond = rate), StreamFacts(bytes = rate, durationSeconds = 8.0), matches),
                Triple(StreamFilter(maxBitsPerSecond = rate), StreamFacts(bytes = rate, durationSeconds = 7.0), hidden),
                Triple(StreamFilter(maxBitsPerSecond = rate), StreamFacts(bytes = rate), unsaid),
                // One known answer is enough to hide it.
                Triple(StreamFilter(service = "Harbour", readyOnly = true), StreamFacts(cached = false), hidden),
            )
        for ((filter, facts, expected) in cases) assertEquals(expected, filter.fit(addon, facts, NOW), "$filter $facts")
    }

    @Test
    fun `the new filters are offered only if they separate, or are in use`() {
        val day = 86_400_000L

        fun choices(
            vararg facts: StreamFacts,
            filter: StreamFilter = StreamFilter(),
        ) = filterChoices(mapOf(addon to facts.toList()), filter, NOW)

        val same =
            StreamFacts(cached = true, service = "Harbour", source = "Tide", publishedMillis = NOW, bytes = 100, durationSeconds = 10.0)
        assertEquals(StreamFilterChoices(), choices(same, same.copy(service = "harbour", source = "TIDE"), StreamFacts()))
        assertEquals(StreamFilterChoices(), choices(StreamFacts(cached = false), StreamFacts(cached = false)))
        assertEquals(StreamFilterChoices(readyOnly = true), choices(StreamFacts(cached = false), StreamFacts()))
        assertEquals(
            StreamFilterChoices(services = listOf("Harbour", "Kelp"), sources = listOf("Tide", "Reef")),
            choices(
                StreamFacts(service = "Harbour", source = "Tide"),
                StreamFacts(service = "harbour", source = "Reef"),
                StreamFacts(service = "Kelp"),
            ),
        )
        assertEquals(
            StreamFilterChoices(maxAgeDays = listOf(30, 365), sorts = listOf(StreamSort.AsSent, StreamSort.Newest)),
            choices(StreamFacts(publishedMillis = NOW - 20 * day), StreamFacts(publishedMillis = NOW - 800 * day)),
        )
        // 8 and 80 Mbit/s.
        assertEquals(
            listOf(10_000_000L, 25_000_000L, 50_000_000L),
            choices(
                StreamFacts(bytes = 100_000_000, durationSeconds = 100.0),
                StreamFacts(bytes = 1_000_000_000, durationSeconds = 100.0),
            ).maxBitsPerSecond,
        )
        val used =
            StreamFilter(readyOnly = true, service = "Harbour", source = "Gone", maxAgeDays = 7, maxBitsPerSecond = 25_000_000)
        assertEquals(
            StreamFilterChoices(
                readyOnly = true,
                services = listOf("harbour"),
                sources = listOf("Gone"),
                maxAgeDays = listOf(7),
                maxBitsPerSecond = listOf(25_000_000),
            ),
            choices(StreamFacts(service = "harbour"), filter = used),
        )
    }

    @Test
    fun `an order is offered only if it can move something, or is in use`() {
        val (asSent, largest, smallest, newest) = StreamSort.entries
        val cases =
            listOf(
                Triple(listOf(StreamFacts(), StreamFacts()), asSent, emptyList()),
                Triple(
                    listOf(StreamFacts(bytes = 1, publishedMillis = 1), StreamFacts(bytes = 1, publishedMillis = 1)),
                    asSent,
                    emptyList(),
                ),
                Triple(listOf(StreamFacts(bytes = 1), StreamFacts()), asSent, emptyList()),
                Triple(listOf(StreamFacts(bytes = 1), StreamFacts(bytes = 2)), asSent, listOf(asSent, largest, smallest)),
                Triple(listOf(StreamFacts(publishedMillis = 1), StreamFacts(publishedMillis = 2)), asSent, listOf(asSent, newest)),
                Triple(
                    listOf(StreamFacts(bytes = 1, publishedMillis = 1), StreamFacts(bytes = 2, publishedMillis = 2)),
                    asSent,
                    listOf(asSent, largest, smallest, newest),
                ),
                Triple(listOf(StreamFacts()), smallest, listOf(asSent, smallest)),
                Triple(listOf(StreamFacts(bytes = 1), StreamFacts(bytes = 2)), newest, listOf(asSent, largest, smallest, newest)),
            )
        for ((facts, used, expected) in cases) {
            val choices = filterChoices(mapOf(addon to facts), StreamFilter(sort = used), NOW)
            assertEquals(expected, choices.sorts, "$facts $used")
        }
    }

    @Test
    fun `there is nothing to offer only if no chip is left`() {
        assertTrue(StreamFilterChoices().isEmpty)
        val chips =
            listOf(
                StreamFilterChoices(addons = listOf(addon)),
                StreamFilterChoices(resolutions = listOf(720)),
                StreamFilterChoices(maxBytes = listOf(1)),
                StreamFilterChoices(readyOnly = true),
                StreamFilterChoices(services = listOf("Harbour")),
                StreamFilterChoices(sources = listOf("Tide")),
                StreamFilterChoices(maxAgeDays = listOf(7)),
                StreamFilterChoices(maxBitsPerSecond = listOf(1)),
                StreamFilterChoices(sorts = listOf(StreamSort.AsSent, StreamSort.Newest)),
            )
        for (choices in chips) assertFalse(choices.isEmpty, "$choices")
    }

    private val sized =
        listOf(
            hinted("mid", """{"videoSize":20,"publishDate":"2026-01-02"}"""),
            hinted("unknown", "{}"),
            hinted("big", """{"videoSize":30,"publishDate":"2026-01-01"}"""),
            hinted("small", """{"videoSize":10,"publishDate":"2026-01-03"}"""),
            hinted("big too", """{"videoSize":30,"publishDate":"2026-01-01"}"""),
        )

    private fun names(listed: List<ListedStream>) = listed.map { it.stream.name }

    @Test
    fun `the order sorts within the add-on, unknown last and equal ones as sent`() {
        val cases =
            listOf(
                StreamSort.AsSent to listOf("mid", "unknown", "big", "small", "big too"),
                StreamSort.Largest to listOf("big", "big too", "mid", "small", "unknown"),
                StreamSort.Smallest to listOf("small", "mid", "big", "big too", "unknown"),
                StreamSort.Newest to listOf("small", "mid", "big", "big too", "unknown"),
            )
        for ((sort, expected) in cases) {
            assertEquals(expected, names(listStreams(addon, sized, StreamFilter(sort = sort), NOW)), "$sort")
        }
        // The key of a stream does not depend on the order.
        val keys = { sort: StreamSort -> listStreams(addon, sized, StreamFilter(sort = sort), NOW).map { it.key }.toSet() }
        assertEquals(keys(StreamSort.AsSent), keys(StreamSort.Largest))
    }

    @Test
    fun `with a filter the order holds within what matches and within what is not specified`() {
        val streams = sized + hinted("unsized", """{"cached":false}""")
        val filter = StreamFilter(maxAgeDays = 365, readyOnly = false, sort = StreamSort.Smallest)
        val now = Instant.parse("2027-01-01T12:00:00Z").toEpochMilliseconds()
        val listed = listStreams(addon, streams, filter, now)
        val shown = listed.filter { it.fit != StreamFilter.Fit.Hidden }
        assertEquals(listOf("small", "mid", "unknown", "unsized"), names(shown))
    }

    @Test
    fun `nothing of a peer-to-peer stream is filtered by the new fields, and none becomes playable`() {
        val torrent =
            DodoJson.decodeFromString<Stream>(
                """{"infoHash":"AB","behaviorHints":{"cached":false,"service":"Kelp","indexer":"Tide"}}""",
            )
        val listed = listStreams(addon, listOf(torrent), StreamFilter(readyOnly = true, service = "Harbour"), NOW).single()
        assertTrue(listed.fit != StreamFilter.Fit.Hidden)
        assertNull(listed.option.link)
        assertNull(listStreams(addon, listOf(torrent.copy(behaviorHints = StreamBehaviorHints(cached = true)))).single().option.link)
        assertEquals(StreamFacts(), listed.facts)
    }

    /** What is opened one after the other, if every stream is refused. */
    private fun attempts(
        start: StreamStart,
        listed: List<ListedStream>,
    ): List<String?> {
        val attempts = StreamAttempts(start, listOf(StreamSection(addon, listed.map { it.option })), positionMs = null)
        var open = attempts.begin(0).filterIsInstance<AttemptCommand.Open>().singleOrNull()
        return buildList {
            while (true) {
                val next = open ?: break
                add(listed.find { it.key == next.stream }?.stream?.name)
                open =
                    attempts
                        .on(AttemptEvent.Failed(next.attempt, StreamFailure.Refused), 1)
                        .filterIsInstance<AttemptCommand.Open>()
                        .singleOrNull()
            }
        }
    }

    @Test
    fun `the first stream and the next attempts follow the list as shown`() {
        val listed = listStreams(addon, sized, StreamFilter(sort = StreamSort.Largest), NOW)
        assertEquals(listOf("big", "big too", "mid", "small", "unknown"), attempts(StreamStart.First, listed))
        val limited = listStreams(addon, sized, StreamFilter(maxBytes = 20, sort = StreamSort.Smallest), NOW)
        assertEquals(listOf("small", "mid", "unknown"), attempts(StreamStart.First, limited))
    }

    @Test
    fun `the remembered stream and the binge group come before filter and order`() {
        val streams = sized + hinted("grouped", """{"videoSize":99,"bingeGroup":"g"}""")
        val listed = listStreams(addon, streams, StreamFilter(maxBytes = 20, sort = StreamSort.Largest), NOW)
        assertEquals(listOf("grouped", "mid", "small", "unknown"), attempts(StreamStart.NextEpisode("g"), listed))
        val remembered = listed.single { it.stream.name == "big" }.option
        assertEquals("big", attempts(StreamStart.Continue(remembered), listed).first())
    }

    @Test
    fun `without the new fields and without a choice everything is as before`() {
        val streams = listOf(stream("1080p", size = 3), stream("unknown"), stream("720p", size = 9 * GIGABYTE))
        val listed = listStreams(addon, streams)
        assertEquals(listOf("1080p", "unknown", "720p"), names(listed))
        assertEquals(
            StreamFilterChoices(resolutions = listOf(1080, 720), maxBytes = listOf(2, 5).map { it * GIGABYTE }, sorts = bySize),
            filterChoices(mapOf(addon to listed.map { it.facts }), StreamFilter(), NOW),
        )
    }
}
