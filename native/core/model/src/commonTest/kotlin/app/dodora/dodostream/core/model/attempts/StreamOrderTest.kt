package app.dodora.dodostream.core.model.attempts

import app.dodora.dodostream.core.model.AddonId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class StreamOrderTest {
    @Test
    fun `the same binge group comes first and the rest follows the failed stream in list order`() {
        val list = listOf(section(1, "a", "b:g", "c"), section(2, "d", "e:g", "f"))
        val cases =
            mapOf(
                // group, failed stream
                (null to null) to "a b c d e f",
                ("g" to null) to "b e a c d f",
                ("g" to "b") to "e c d f",
                (null to "c") to "d e f",
                ("g" to "e") to "b f",
                (null to "f") to "",
                // The failed stream is no longer in the list.
                (null to "x") to "a b c d e f",
            )
        assertEquals(cases, cases.mapValues { (case, _) -> all(list, case.first, case.second) })
    }

    @Test
    fun `streams for other apps and filtered ones are left out but a binge group ignores the filters`() {
        val list =
            listOf(
                StreamSection(
                    ONE,
                    listOf(
                        stream("web", link = null),
                        stream("webG", group = "g", link = null),
                        stream("hidden").copy(passesFilters = false),
                        stream("hiddenG", group = "g").copy(passesFilters = false),
                        stream("plain"),
                    ),
                ),
            )
        assertEquals("hiddenG plain", all(list, "g", null))
        assertEquals("plain", all(list, null, null))
    }

    @Test
    fun `an add-on that has not answered is waited for only if it comes earlier`() {
        val loading = StreamSection(TWO, null)
        val first = section(1, "a", "b:g")
        val last = section(3, "c", "d:h")
        val list = listOf(first, loading, last)

        fun next(
            group: String?,
            failed: String?,
            mayWait: Boolean,
        ) = when (val next = order(list, group, failed).next(mayWait)) {
            is NextStream.Found -> next.stream.key.value
            NextStream.Wait -> "wait"
            NextStream.None -> "none"
        }
        assertEquals("a", next(null, null, mayWait = true))
        assertEquals("b", next("g", null, mayWait = true))
        assertEquals("wait", next("h", null, mayWait = true))
        assertEquals("d", next("h", null, mayWait = false))
        assertEquals("wait", next(null, "b", mayWait = true))
        assertEquals("c", next(null, "b", mayWait = false))
        // Nothing before the failed stream is needed any more, except for a group.
        assertEquals("none", next(null, "d", mayWait = true))
        assertEquals("wait", next("z", "d", mayWait = false))
    }

    @Test
    fun `the same stream is found by its key and else by its file`() {
        val file = StreamFile("Film.mkv", 100)
        val wanted = stream("old").copy(file = file)

        fun found(vararg streams: StreamOption) = streams.toList().sameStreamAs(wanted)?.key?.value
        assertEquals("old", found(stream("new").copy(file = file), stream("old")))
        assertEquals("new", found(stream("x"), stream("new").copy(file = file)))
        assertEquals("new", found(stream("new").copy(file = file.copy(size = null))))
        assertNull(found(stream("new").copy(file = file.copy(size = 101)), stream("x")))
        assertNull(found(stream("new", addon = TWO).copy(file = file)))
    }

    @Test
    fun `the stored streams decide how a video starts`() {
        val own = RememberedStream(stream("own", group = "g"), validUntil = 100)
        val other = RememberedStream(stream("other", group = "h"), validUntil = 100)
        val cases =
            mapOf(
                chooseStart(own, other, startsFirstStream = true, nowMillis = 99) to StreamStart.Continue(own.stream),
                chooseStart(own, null, startsFirstStream = false, nowMillis = 100) to StreamStart.Continue(own.stream.copy(link = null)),
                chooseStart(null, other, startsFirstStream = false, nowMillis = 100) to StreamStart.NextEpisode("h"),
                chooseStart(null, null, startsFirstStream = true, nowMillis = 0) to StreamStart.First,
            )
        cases.forEach { (actual, expected) -> assertEquals(expected, actual) }
        assertNull(chooseStart(null, null, startsFirstStream = false, nowMillis = 0))
    }

    @Test
    fun `addresses and headers do not appear in text`() {
        val text = stream("a").copy(link = StreamLink("https://secret", mapOf("Authorization" to "secret"))).toString()
        assertEquals(false, "secret" in text)
    }

    private fun order(
        list: List<StreamSection>,
        group: String?,
        failed: String?,
    ): StreamOrder {
        val key = failed?.let { name -> list.flatMap { it.streams.orEmpty() }.find { it.key.value == name }?.key ?: StreamKey(ONE, name) }
        return StreamOrder(list, group, key, setOfNotNull(key))
    }

    /** Lets every stream fail and notes the order. */
    private fun all(
        list: List<StreamSection>,
        group: String?,
        failed: String?,
    ): String {
        var order = order(list, group, failed)
        val names = mutableListOf<String>()
        while (true) {
            val next = order.next(mayWait = true) as? NextStream.Found ?: break
            names += next.stream.key.value
            order = order.copy(tried = order.tried + next.stream.key)
        }
        return names.joinToString(" ")
    }
}

internal val ONE = AddonId(1)
internal val TWO = AddonId(2)

internal fun stream(
    name: String,
    group: String? = null,
    addon: AddonId = ONE,
    link: String? = name,
) = StreamOption(StreamKey(addon, name), link?.let { StreamLink(it) }, group)

/** "a:g" is stream a with the group g. */
internal fun section(
    addon: Long,
    vararg streams: String,
) = StreamSection(
    AddonId(addon),
    streams.map { stream(it.substringBefore(':'), it.substringAfter(':', "").ifEmpty { null }, AddonId(addon)) },
)
