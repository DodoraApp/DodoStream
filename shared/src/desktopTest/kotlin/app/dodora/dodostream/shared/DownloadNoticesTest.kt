package app.dodora.dodostream.shared

import app.dodora.dodostream.core.model.EpisodeKey
import app.dodora.dodostream.core.model.TitleId
import app.dodora.dodostream.core.model.download.Download
import app.dodora.dodostream.core.model.download.DownloadFailure
import app.dodora.dodostream.core.model.download.DownloadId
import app.dodora.dodostream.core.model.download.DownloadState
import app.dodora.dodostream.core.model.library.JournalEpisode
import app.dodora.dodostream.core.model.library.JournalTitle
import app.dodora.dodostream.core.model.library.TitleKind
import app.dodora.dodostream.shared.feature.downloads.DownloadNotice
import app.dodora.dodostream.shared.feature.downloads.DownloadNotices
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DownloadNoticesTest {
    private val notices = DownloadNotices()

    private fun download(
        number: Int,
        state: DownloadState,
        failure: DownloadFailure? = null,
        done: Long = 0,
    ) = Download(
        id = DownloadId(number.toLong()),
        title = JournalTitle(TitleId(1), TitleKind.Series, "series", "salt", name = "Salt & Static"),
        episode = JournalEpisode.of(EpisodeKey.of(2, number)),
        state = state,
        failure = failure,
        bytesDone = done,
        bytesTotal = 100,
    )

    private fun DownloadNotice?.words() = this?.let { "$title | $text" }

    @Test
    fun `one download is named with its episode`() =
        runTest {
            val running = notices.underWay(listOf(download(4, DownloadState.Running, done = 45)))
            assertEquals("Salt & Static | S2 E4 · Downloading · 45%", running.words())
            assertEquals(0.45f, running?.progress)
            assertEquals("Salt & Static | S2 E4 · Downloaded", notices.ended(listOf(download(4, DownloadState.Done))).words())
        }

    @Test
    fun `of several the finished ones still count`() =
        runTest {
            val old = download(9, DownloadState.Done)
            val _ = notices.underWay(listOf(old, download(1, DownloadState.Running), download(2, DownloadState.Queued)))
            val later = notices.underWay(listOf(old, download(1, DownloadState.Done), download(2, DownloadState.Running, done = 50)))
            assertEquals("Downloads | 1 left", later.words())
            assertEquals(0.75f, later?.progress)
            assertEquals(
                "Downloads | 2 downloaded",
                notices.ended(listOf(old, download(1, DownloadState.Done), download(2, DownloadState.Done))).words(),
            )
        }

    @Test
    fun `what needs the user goes first and what the user did is not told`() =
        runTest {
            val _ = notices.underWay(listOf(download(1, DownloadState.Queued), download(2, DownloadState.Queued)))
            val full = download(2, DownloadState.Failed, DownloadFailure.Storage)
            assertEquals(
                "Salt & Static | S2 E2 · Not enough space",
                notices.ended(listOf(download(1, DownloadState.Done), full)).words(),
            )
            assertNull(notices.ended(listOf(download(1, DownloadState.Paused))))
        }
}
