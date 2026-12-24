package app.dodora.dodostream.core.model.rules

import app.dodora.dodostream.core.model.MetaDetail
import app.dodora.dodostream.core.model.MetaVideo
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MetaMergeTest {
    @Test
    fun nobodyKnowsTheTitle() = assertNull(mergeMeta(emptyList()))

    @Test
    fun theFirstAddonThatSaysSomethingWins() {
        val merged =
            mergeMeta(
                listOf(
                    MetaDetail(id = "a", name = "First", description = " ", genres = emptyList()),
                    MetaDetail(id = "a", name = "Second", description = "Text", genres = listOf("Drama")),
                    MetaDetail(id = "a", name = "Third", description = "Other", logo = "logo"),
                ),
            )
        assertEquals(MetaDetail(id = "a", name = "First", description = "Text", genres = listOf("Drama"), logo = "logo"), merged)
    }

    @Test
    fun theShapeStaysWithItsPoster() {
        val withPoster = MetaDetail(poster = "one")
        val landscape = MetaDetail(poster = "two", posterShape = "landscape")
        assertNull(mergeMeta(listOf(withPoster, landscape))?.posterShape)
        assertEquals("landscape", mergeMeta(listOf(MetaDetail(posterShape = "square"), landscape))?.posterShape)
    }

    @Test
    fun episodesComeFromOneAddon() {
        val short = MetaDetail(videos = listOf(MetaVideo(id = "a:1:1")))
        val long = MetaDetail(videos = listOf(MetaVideo(id = "a:1:1"), MetaVideo(id = "a:1:2")))
        assertEquals(short.videos, mergeMeta(listOf(MetaDetail(videos = emptyList()), short, long))?.videos)
    }
}
