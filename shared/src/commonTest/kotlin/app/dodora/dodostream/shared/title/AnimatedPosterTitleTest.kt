package app.dodora.dodostream.shared.title

import app.dodora.dodostream.core.model.MetaPreview
import app.dodora.dodostream.core.model.TitleId
import app.dodora.dodostream.core.model.library.JournalTitle
import app.dodora.dodostream.core.model.library.TitleKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AnimatedPosterTitleTest {
    private val found =
        MetaPreview(id = "tt1", type = "movie", name = "Title", animatedPoster = "https://main.test/1.webp").toShownTitle()

    @Test
    fun `a title of an add-on carries its animated poster`() = assertEquals("https://main.test/1.webp", found.animatedPosterUrl)

    @Test
    fun `a card of the library never takes it, also when the catalogs complete the card`() {
        val kept = JournalTitle(TitleId(1), TitleKind.Movie, "movie", "tt1", name = "Title").toShownTitle()

        assertNull(kept.animatedPosterUrl)
        assertNull(kept.filledWith(found).animatedPosterUrl)
    }
}
