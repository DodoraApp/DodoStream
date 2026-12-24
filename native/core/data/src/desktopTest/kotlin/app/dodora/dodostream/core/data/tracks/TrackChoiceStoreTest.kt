package app.dodora.dodostream.core.data.tracks

import app.dodora.dodostream.core.data.db.UserStore
import app.dodora.dodostream.core.data.library.LibraryTest
import app.dodora.dodostream.core.model.TitleId
import app.dodora.dodostream.core.model.tracks.PictureFit
import app.dodora.dodostream.core.model.tracks.RememberedTracks
import app.dodora.dodostream.core.model.tracks.SubtitleChoice
import app.dodora.dodostream.core.model.tracks.TrackLanguage
import kotlin.test.Test
import kotlin.test.assertEquals

class TrackChoiceStoreTest : LibraryTest() {
    private val series = TitleId(1)
    private val brazilian = TrackLanguage("pt-BR")

    private fun test(block: suspend UserStore.(TrackChoiceStore) -> Unit) =
        withStore { store ->
            store.addProfile()
            store.addTitle(1, "series")
            store.addTitle(2, "movie")
            store.block(TrackChoiceStore(store))
        }

    @Test
    fun `every choice stays by itself and with its title`() =
        test { choices ->
            assertEquals(RememberedTracks(), choices.remembered(series))
            choices.rememberDelay(series, -750)
            assertEquals(RememberedTracks(subtitleDelayMs = -750), choices.remembered(series))
            choices.rememberAudio(series, brazilian)
            choices.rememberSubtitles(series, SubtitleChoice.Off)
            assertEquals(RememberedTracks(brazilian, SubtitleChoice.Off, -750), choices.remembered(series))
            assertEquals(RememberedTracks(), choices.remembered(TitleId(2)))
        }

    @Test
    fun `every kind of subtitles comes back`() =
        test { choices ->
            listOf(SubtitleChoice.Off, SubtitleChoice.Language(brazilian), SubtitleChoice.Language(brazilian, isForced = true)).forEach {
                choices.rememberSubtitles(series, it)
                assertEquals(it, choices.remembered(series).subtitles)
            }
            assertEquals(listOf("pt-BR forced"), rows("SELECT subtitle_language FROM series_choice"))
        }

    @Test
    fun `the picture fit comes back, and showing all of it leaves nothing`() =
        test { choices ->
            choices.rememberPicture(series, PictureFit.Fill)
            assertEquals(PictureFit.Fill, choices.remembered(series).picture)
            choices.rememberPicture(series, PictureFit.Whole)
            assertEquals(RememberedTracks(), choices.remembered(series))
            assertEquals(listOf("0"), rows("SELECT count(picture_fit) FROM series_choice"))
        }

    @Test
    fun `what else is in the row stays`() =
        test { choices ->
            sql("INSERT INTO series_choice(title_id,picture_fit,filter_resolution,filter_max_bytes) VALUES(1,'fill',1080,5000)")
            choices.rememberAudio(series, brazilian)
            choices.rememberSubtitles(series, SubtitleChoice.Off)
            choices.rememberDelay(series, 500)
            assertEquals(
                listOf("fill 1080 5000 pt-BR none 500"),
                rows(
                    "SELECT picture_fit||' '||filter_resolution||' '||filter_max_bytes||' '||audio_language||' '||" +
                        "subtitle_language||' '||subtitle_delay_ms FROM series_choice",
                ),
            )
        }

    @Test
    fun `a title that is gone leaves nothing behind`() =
        test { choices ->
            choices.rememberDelay(TitleId(99), 500)
            assertEquals(RememberedTracks(), choices.remembered(TitleId(99)))
        }
}
