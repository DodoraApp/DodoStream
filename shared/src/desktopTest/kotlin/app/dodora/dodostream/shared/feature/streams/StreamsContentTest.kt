package app.dodora.dodostream.shared.feature.streams

import app.dodora.dodostream.core.data.cache.Cached
import app.dodora.dodostream.core.data.streams.AddonStreams
import app.dodora.dodostream.core.model.AddonId
import app.dodora.dodostream.core.model.Stream
import app.dodora.dodostream.core.model.streams.StreamFilter
import kotlin.test.Test
import kotlin.test.assertEquals

class StreamsContentTest {
    @Test
    fun `a stream that never shows offers no filter`() {
        val direct = Stream(url = "https://media.example/a.mkv", name = "1080p")
        val hidden = Stream(infoHash = "abc", name = "2160p")
        val other = Stream(url = "https://media.example/b.mkv", name = "720p")

        assertEquals(emptyList(), choicesOf(direct, hidden).resolutions)
        assertEquals(listOf(1080, 720), choicesOf(direct, hidden, other).resolutions)
    }

    private fun choicesOf(vararg streams: Stream) =
        streamsState(
            sections = listOf(AddonStreams(AddonId(1), "Cinema", Cached.Found(streams.toList()))),
            filter = StreamFilter(),
            lastUsed = null,
            nowMillis = 0,
        ).choices
}
