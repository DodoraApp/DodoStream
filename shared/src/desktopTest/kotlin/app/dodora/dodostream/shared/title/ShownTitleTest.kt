package app.dodora.dodostream.shared.title

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import app.dodora.dodostream.core.designsystem.component.DodoStageTitle
import app.dodora.dodostream.core.model.CollectionBlock
import app.dodora.dodostream.core.model.MetaDetail
import app.dodora.dodostream.core.model.MetaPreview
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ShownTitleTest {
    @Test
    fun `a preview maps a block or collection type to a collection`() {
        assertTrue(MetaPreview(type = "movie", collection = CollectionBlock()).toShownTitle().isCollection)
        assertTrue(MetaPreview(type = "ColLeCtIoN").toShownTitle().isCollection)
        assertFalse(MetaPreview(type = "movie").toShownTitle().isCollection)
    }

    @Test
    fun `details can reveal a collection without losing what the card knew`() {
        val shown = ShownTitle(type = "movie", id = "one", name = "Invented")
        val filled = shown.filledWith(MetaDetail(id = "one", type = "movie", collection = CollectionBlock()))
        assertTrue(filled.isCollection)
        assertEquals("Invented", filled.name)
        assertTrue(shown.copy(isCollection = true).filledWith(MetaDetail()).isCollection)
        assertFalse(filled.isDownloadable)
    }

    @Test
    fun `the library answer keeps the add-on type`() {
        val answer = ShownTitle(type = "collection", id = "one", name = "Invented", isCollection = true).toAnswer()
        assertEquals("collection", answer.type)
        assertEquals("one", answer.contentId)
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun `the hero shows the wide picture of a collection and does not call it a movie`() =
        runComposeUiTest {
            val collection =
                ShownTitle(
                    type = "movie",
                    id = "one",
                    name = "Invented",
                    posterUrl = "wide",
                    posterShape = "landscape",
                    isCollection = true,
                )
            var shown = emptyList<DodoStageTitle>()
            setContent {
                shown =
                    listOf(
                        collection.toStageTitle(),
                        collection.copy(posterShape = null).toStageTitle(),
                        collection.copy(isCollection = false).toStageTitle(),
                    )
            }
            waitForIdle()
            assertEquals(listOf("wide", null, null), shown.map { it.backdropUrl })
            assertEquals(listOf(0, 0, 1), shown.map { it.facts.size })
        }
}
