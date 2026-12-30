package app.dodora.dodostream.shared.title

import app.dodora.dodostream.core.designsystem.component.MediaCardSize
import app.dodora.dodostream.core.model.MetaPreview
import kotlin.test.Test
import kotlin.test.assertEquals

class CardPictureTest {
    private fun title(landscape: String?) =
        MetaPreview(id = "a", type = "movie", name = "A", poster = "poster", landscapePoster = landscape).toShownTitle()

    @Test
    fun `a landscape card takes the landscape picture, then the poster`() {
        assertEquals("wide", title("wide").picture(MediaCardSize.Landscape))
        assertEquals("poster", title(" ").picture(MediaCardSize.Landscape))
        assertEquals("poster", title("wide").picture(MediaCardSize.Poster))
        assertEquals("poster", title("wide").picture(MediaCardSize.Square))
    }

    @Test
    fun `sending one does not make a row landscape`() = assertEquals(false, listOf(title("wide")).isLandscapeRow())
}
