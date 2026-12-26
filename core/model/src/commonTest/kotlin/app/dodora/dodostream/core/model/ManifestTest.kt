package app.dodora.dodostream.core.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ManifestTest {
    private fun manifest(resources: String) =
        DodoJson.decodeFromString(
            Manifest.serializer(),
            """{"id":"a","name":"A","version":"1.0.0","types":["movie"],"idPrefixes":["tt"],"resources":[$resources]}""",
        )

    @Test
    fun `a short entry follows the manifest`() {
        val manifest = manifest("\"meta\"")
        assertTrue(manifest.supportsResource("meta", "movie", "tt1"))
        assertFalse(manifest.supportsResource("meta", "series", "tt1"))
        assertFalse(manifest.supportsResource("meta", "movie", "kitsu:1"))
        assertFalse(manifest.supportsResource("stream", "movie", "tt1"))
    }

    @Test
    fun `an entry with its own types and prefixes counts instead of the manifest`() {
        val manifest = manifest("""{"name":"meta","types":["series"],"idPrefixes":["kitsu:"]}""")
        assertTrue(manifest.supportsResource("meta", "series", "kitsu:1"))
        assertFalse(manifest.supportsResource("meta", "movie", "kitsu:1"))
        assertFalse(manifest.supportsResource("meta", "series", "tt1"))
    }

    @Test
    fun `an address is taken as people paste it`() {
        val manifest = "https://addon.test/manifest.json"
        for (text in listOf(
            manifest,
            " addon.test ",
            "stremio://addon.test/manifest.json",
            "addon.test/",
            "https://addon.test/configure",
            "$manifest#x",
        )) {
            assertEquals(manifest, manifestAddress(text), text)
        }
        assertEquals("https://addon.test/key=1/manifest.json", manifestAddress("https://addon.test/key=1/configure"))
        assertEquals("https://addon.test/manifest.json?key=a/b", manifestAddress("https://addon.test/manifest.json?key=a/b"))
        assertEquals("http://192.168.1.5:7000/manifest.json", manifestAddress("http://192.168.1.5:7000/manifest.json"))
        for (text in listOf("", "  ", "two words", "https://", "ftp://addon.test/manifest.json")) assertNull(manifestAddress(text), text)
    }

    @Test
    fun `an address in the home network needs no scheme`() {
        for (host in listOf("192.168.1.5:7000", "10.0.0.2", "172.20.1.1", "nas:8080", "nas.local", "[fd00::1]:80")) {
            assertTrue(isInHomeNetwork("http://$host/manifest.json"), host)
            assertEquals("http://$host/manifest.json", manifestAddress(host), host)
            assertEquals("http://$host/manifest.json", manifestAddress("stremio://$host/manifest.json"), host)
        }
        for (host in listOf("addon.test", "172.32.0.1", "8.8.8.8", "192.168.1.5.example.com", "[2001:db8::1]")) {
            assertFalse(isInHomeNetwork("https://$host/manifest.json"), host)
            assertEquals("https://$host/manifest.json", manifestAddress(host), host)
        }
        assertFalse(isInHomeNetwork("http://127.0.0.1:7000/manifest.json"))
        assertEquals("http://localhost:7000/manifest.json", manifestAddress("localhost:7000"))
    }

    @Test
    fun `an add-on is configurable if it says so, on the page beside its manifest`() {
        assertFalse(Manifest().isConfigurable)
        assertTrue(Manifest(behaviorHints = ManifestBehaviorHints(configurable = true)).isConfigurable)
        assertEquals("https://addon.test/configure", setupPage("https://addon.test/manifest.json"))
        assertEquals("https://addon.test/key=1/configure", setupPage("https://addon.test/key=1/manifest.json"))
        for (settings in listOf("%7B%22language%22%3A%22de%22%7D", """{"language":"de"}""")) {
            assertEquals("https://addon.test/configure", setupPage("https://addon.test/$settings/manifest.json"))
        }
    }

    @Test
    fun `an add-on offers peer-to-peer streams if it says so in its hints`() {
        assertFalse(Manifest().offersP2p)
        assertFalse(Manifest(behaviorHints = ManifestBehaviorHints(p2p = false)).offersP2p)
        assertTrue(Manifest(behaviorHints = ManifestBehaviorHints(p2p = true)).offersP2p)
        val decoded =
            DodoJson.decodeFromString(
                Manifest.serializer(),
                """{"id":"a","behaviorHints":{"configurable":true,"p2p":true}}""",
            )
        assertTrue(decoded.offersP2p)
    }

    @Test
    fun `titles, streams and subtitles are met by what the manifest offers`() {
        val titles = manifest("\"catalog\"").copy(catalogs = listOf(ManifestCatalog(type = "movie", id = "top")))
        assertTrue(titles.meets(AddonNeed.Titles))
        assertFalse(titles.meets(AddonNeed.Streams))
        assertFalse(titles.meets(AddonNeed.Subtitles))
        assertTrue(manifest("\"stream\"").meets(AddonNeed.Streams))
        assertFalse(manifest("\"stream\"").meets(AddonNeed.Titles))
        assertTrue(manifest("\"subtitles\"").meets(AddonNeed.Subtitles))
        assertTrue(Manifest(catalogs = listOf(ManifestCatalog(type = "tv", id = "live"))).meets(AddonNeed.Titles))
        assertFalse(Manifest().meets(AddonNeed.Titles))
        assertFalse(Manifest().meets(AddonNeed.Streams))
        assertFalse(Manifest().meets(AddonNeed.Subtitles))
    }

    @Test
    fun `only a link whose path ends in a manifest is an install link`() {
        for (link in listOf(
            "stremio://addon.test/manifest.json",
            "STREMIO://addon.test/manifest.json",
            "stremio://addon.test/manifest.json?key=1",
            "stremio://addon.test/configured/manifest.json#and-more",
        )) {
            assertTrue(isInstallLink(link), link)
        }
        for (link in listOf(
            "stremio://addon.test/configure",
            "stremio://addon.test/configured",
            "stremio://addon.test/tt123",
            "stremio://addon.test/search?query=/manifest.json",
            "stremio://addon.test/manifest.json/",
            "https://addon.test/manifest.json",
            "stremio://",
            "stremio:///manifest.json",
        )) {
            assertFalse(isInstallLink(link), link)
        }
    }

    @Test
    fun `an add-on names everything it can do`() {
        val searchable = ManifestCatalog("movie", "top", extra = listOf(ManifestExtra("search")))
        assertEquals(
            listOf(AddonOffer.Movies, AddonOffer.Search, AddonOffer.Details, AddonOffer.Streams),
            manifest("\"catalog\",\"meta\",\"stream\"").copy(catalogs = listOf(searchable)).offers(),
        )
        // This one cannot be searched with a text alone.
        val filtered = searchable.copy(extra = listOf(ManifestExtra("search"), ManifestExtra("genre", isRequired = true)))
        assertEquals(listOf(AddonOffer.Movies), manifest("\"catalog\"").copy(catalogs = listOf(filtered)).offers())
        assertEquals(listOf(AddonOffer.Subtitles), manifest("\"subtitles\"").offers())
    }
}
