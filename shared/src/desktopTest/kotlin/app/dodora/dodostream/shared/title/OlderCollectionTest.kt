package app.dodora.dodostream.shared.title

import app.dodora.dodostream.core.model.CollectionBlock
import app.dodora.dodostream.core.model.MetaDetail
import app.dodora.dodostream.core.model.MetaVideo
import app.dodora.dodostream.core.model.olderCollectionBlock
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class OlderCollectionTest {
    private data class Case(
        val name: String,
        val detail: MetaDetail,
        val fromCollectionCatalog: Boolean,
        val expected: Boolean,
    )

    @Test
    fun `the older form needs a movie no block a collection catalog and videos of other titles`() {
        val cases =
            listOf(
                Case("all conditions", detail(), true, true),
                Case("another title type", detail(type = "series"), true, false),
                Case("an ordinary catalog", detail(), false, false),
                Case("no videos", detail(videos = null), true, false),
                Case("empty videos", detail(videos = emptyList()), true, false),
                Case("a video ID without a title", detail(videos = listOf(MetaVideo(id = " "))), true, false),
                Case("the title itself as video", detail(videos = listOf(MetaVideo(id = "saga"))), true, false),
            )

        cases.forEach { case ->
            val shown =
                ShownTitle(
                    type = case.detail.type,
                    id = case.detail.id,
                    name = case.detail.name,
                    fromCollectionCatalog = case.fromCollectionCatalog,
                )
            assertEquals(case.expected, shown.filledWith(case.detail).isCollection, case.name)
            assertEquals(case.expected, case.detail.olderCollectionBlock(case.fromCollectionCatalog) != null, case.name)
        }
    }

    @Test
    fun `videos become movie items with their own title IDs`() {
        val block = detail().olderCollectionBlock(true)

        assertEquals(listOf("film-one", "film-two"), block?.items?.map { it.id })
        assertEquals(listOf("movie", "movie"), block?.items?.map { it.type })
        assertEquals(listOf("First film", "Second film"), block?.items?.map { it.name })
    }

    @Test
    fun `unusable video IDs are left out without hiding the other items`() {
        val videos = defaultVideos + listOf(MetaVideo(id = " "), MetaVideo(id = "saga"))

        val block = detail(videos = videos).olderCollectionBlock(true)

        assertEquals(listOf("film-one", "film-two"), block?.items?.map { it.id })
    }

    @Test
    fun `an explicit block is not replaced by the older form`() {
        assertNull(detail().copy(collection = CollectionBlock()).olderCollectionBlock(true))
    }

    private fun detail(
        type: String = "movie",
        videos: List<MetaVideo>? = defaultVideos,
    ) = MetaDetail(id = "saga", type = type, name = "Invented saga", videos = videos)

    private companion object {
        val defaultVideos =
            listOf(
                MetaVideo(id = "film-one", title = "First film"),
                MetaVideo(id = "film-two", title = "Second film"),
            )
    }
}
