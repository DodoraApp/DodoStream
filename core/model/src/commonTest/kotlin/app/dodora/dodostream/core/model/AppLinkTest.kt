package app.dodora.dodostream.core.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AppLinkTest {
    @Test
    fun `a link names a title, an episode or a search`() {
        val links =
            mapOf(
                "stremio:///detail/movie/tt123" to AppLink.Detail("movie", "tt123"),
                "STREMIO:///detail/series/salt/salt:2:4" to AppLink.Detail("series", "salt", "salt:2:4"),
                "stremio:///detail/series/kitsu%3A7/https%3A%2F%2Fa.test%2Fv%3F1" to
                    AppLink.Detail("series", "kitsu:7", "https://a.test/v?1"),
                "stremio:///detail/anime.series/yt_id%3Aa%2Fb" to AppLink.Detail("anime.series", "yt_id:a/b"),
                "stremio:///search?search=salt" to AppLink.Search("salt"),
                "stremio:///search?search=Salt%20%26%20Static" to AppLink.Search("Salt & Static"),
                "stremio:///search?search=K%C3%BCste+1" to AppLink.Search("Küste+1"),
            )
        for ((link, meant) in links) assertEquals(meant, appLink(link), link)
    }

    @Test
    fun `percent encoding is taken off once`() {
        assertEquals(AppLink.Detail("movie", "a%2Fb"), appLink("stremio:///detail/movie/a%252Fb"))
        assertEquals(AppLink.Search("%20"), appLink("stremio:///search?search=%2520"))
    }

    @Test
    fun `an install link stays one, whatever its length`() {
        for (link in listOf(
            "stremio://addon.test/manifest.json",
            "STREMIO://addon.test/manifest.json?key=1",
            "stremio://addon.test/${"c".repeat(5_000)}/manifest.json",
        )) {
            assertEquals(AppLink.Install(link), appLink(link), link)
        }
    }

    @Test
    fun `parts up to their limits are taken`() {
        val type = "t".repeat(64)
        val id = "i".repeat(512)
        assertEquals(AppLink.Detail(type, id, id), appLink("stremio:///detail/$type/$id/$id"))
        assertEquals(AppLink.Search("s".repeat(200)), appLink("stremio:///search?search=" + "s".repeat(200)))
    }

    @Test
    fun `anything else is no link`() {
        val links =
            listOf(
                "",
                "stremio://",
                "stremio:///",
                "stremio:///manifest.json",
                "stremio://addon.test/detail/movie/tt1",
                "stremio://addon.test/search?search=salt",
                "https:///detail/movie/tt1",
                "stremio:/detail/movie/tt1",
                "stremio:///Detail/movie/tt1",
                "stremio:///detail",
                "stremio:///detail/movie",
                "stremio:///detail/movie/",
                "stremio:///detail//tt1",
                "stremio:///detail/movie/tt1/",
                "stremio:///detail/movie/tt1/v/more",
                "stremio:///detail/movie/tt1?autoPlay=true",
                "stremio:///detail/movie/tt1#more",
                "stremio:///detail/movie%2Fx/tt1",
                "stremio:///detail/../tt1",
                "stremio:///detail/movie/%2E%2E",
                "stremio:///detail/movie/%20",
                "stremio:///detail/movie/tt 1",
                "stremio:///detail/movie/tt\n1",
                "stremio:///detail/movie/tt%0A1",
                "stremio:///detail/movie/tt%001",
                "stremio:///detail/movie/tt%C2%851",
                "stremio:///detail/movie/tt%",
                "stremio:///detail/movie/tt%4",
                "stremio:///detail/movie/tt%zz",
                "stremio:///detail/movie/tt%+1",
                "stremio:///detail/movie/tt%FF",
                "stremio:///detail/${"t".repeat(65)}/tt1",
                "stremio:///detail/movie/${"i".repeat(513)}",
                "stremio:///detail/series/salt/${"v".repeat(513)}",
                "stremio:///detail/movie/" + "%41".repeat(1_000),
                "stremio:///search",
                "stremio:///search?",
                "stremio:///search?search=",
                "stremio:///search?search=%20",
                "stremio:///search?query=salt",
                "stremio:///search?search=salt&more=1",
                "stremio:///search?search=salt#more",
                "stremio:///search/?search=salt",
                "stremio:///search?search=a%09b",
                "stremio:///search?search=" + "s".repeat(201),
                "stremio:///discover/movie",
            )
        for (link in links) assertNull(appLink(link), link)
    }
}
