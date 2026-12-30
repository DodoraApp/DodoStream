package app.dodora.dodostream.core.data.addons

import app.dodora.dodostream.core.model.AppLink
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AddonLinksTest {
    private val link = "stremio://addon.test/manifest.json"

    @Test
    fun `a manifest link waits until it is taken, and any other link is ignored`() {
        val links = AddonLinks()
        assertNull(links.waiting.value)

        links.open("stremio://addon.test/tt123")
        links.open("stremio://addon.test/configure")
        links.open("https://addon.test/manifest.json")
        assertNull(links.waiting.value)

        links.open(link)
        assertEquals(AppLink.Install(link), links.waiting.value)

        links.open("stremio://other.test/tt123")
        assertEquals(AppLink.Install(link), links.waiting.value)
        links.close()
        assertNull(links.waiting.value)
    }

    @Test
    fun `a new manifest link takes the place of the old one`() {
        val links = AddonLinks()
        links.open(link)
        links.open("STREMIO://other.test/manifest.json?key=1")
        assertEquals(AppLink.Install("STREMIO://other.test/manifest.json?key=1"), links.waiting.value)
    }

    @Test
    fun `the newest link waits, whether it installs or opens a page`() {
        val links = AddonLinks()
        links.open(link)
        links.open("stremio:///search?search=salt")
        assertEquals(AppLink.Search("salt"), links.waiting.value)

        links.open("stremio:///detail/movie/tt1")
        assertEquals(AppLink.Detail("movie", "tt1"), links.waiting.value)

        links.open("stremio:///detail/movie")
        assertEquals(AppLink.Detail("movie", "tt1"), links.waiting.value)

        links.open(link)
        assertEquals(AppLink.Install(link), links.waiting.value)
    }
}
