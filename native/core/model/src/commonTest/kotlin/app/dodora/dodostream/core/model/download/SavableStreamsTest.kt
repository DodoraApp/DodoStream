package app.dodora.dodostream.core.model.download

import app.dodora.dodostream.core.model.AddonId
import app.dodora.dodostream.core.model.attempts.StreamKey
import app.dodora.dodostream.core.model.attempts.StreamLink
import app.dodora.dodostream.core.model.attempts.StreamOption
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SavableStreamsTest {
    @Test
    fun `an address tells a playlist in spite of what follows it`() {
        val playlists = listOf("https://a.test/live.m3u8", "https://a.test/x/MASTER.M3U8?token=1#t", "https://a.test/x.mpd")
        val files = listOf("https://a.test/film.mkv", "https://a.test/get?file=list.m3u8", "https://a.test/m3u8/film")
        assertEquals(playlists.map { true } + files.map { false }, (playlists + files).map { StreamLink(it).isPlaylist })
    }

    @Test
    fun `the first bytes count more than a wrong type`() {
        val film = byteArrayOf(0x1A, 0x45, 0xDF.toByte(), 0xA3.toByte())
        assertNull(noFile("text/plain", film))
        assertNull(noFile(null, film))
        assertNull(noFile("application/octet-stream", film))
        assertEquals(NoFile.Playlist, noFile("video/mp4", "\uFEFF#EXTM3U\n".encodeToByteArray()))
        assertEquals(NoFile.Playlist, noFile("application/vnd.apple.mpegurl", ByteArray(0)))
        assertEquals(NoFile.Playlist, noFile("text/xml", "<?xml version=\"1.0\"?><MPD>".encodeToByteArray()))
        assertEquals(NoFile.Page, noFile("application/json", "{\"error\":1}".encodeToByteArray()))
        assertEquals(NoFile.Page, noFile(null, "<!doctype HTML>".encodeToByteArray()))
    }

    @Test
    fun `the chosen stream is found by its key and otherwise by its group`() {
        fun option(
            addon: Long,
            key: String,
            group: String?,
            url: String = "https://a.test/$key",
        ) = StreamOption(StreamKey(AddonId(addon), key), StreamLink(url), group)

        val list = listOf(option(1, "a", "x"), option(2, "b", "x"), option(2, "c", "y"), option(2, "d", "z", "https://a.test/d.m3u8"))
        assertEquals("c", list.chosenBefore(StreamKey(AddonId(2), "c"), "x")?.key?.value)
        assertEquals("b", list.chosenBefore(StreamKey(AddonId(2), "gone"), "x")?.key?.value)
        assertEquals("a", list.chosenBefore(null, "x")?.key?.value)
        assertNull(list.chosenBefore(StreamKey(AddonId(2), "gone"), "z"))
        assertNull(list.chosenBefore(StreamKey(AddonId(2), "gone"), null))
    }
}
