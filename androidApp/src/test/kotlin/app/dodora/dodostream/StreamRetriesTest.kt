package app.dodora.dodostream

import android.app.Application
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.source.LoadEventInfo
import androidx.media3.exoplayer.source.MediaLoadData
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy.LoadErrorInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException

@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class StreamRetriesTest {
    private val address = DataSpec(Uri.parse("https://example.com/video.mp4"))

    private fun delay(
        status: Int,
        trackType: Int = C.TRACK_TYPE_UNKNOWN,
    ): Long {
        val refused = HttpDataSource.InvalidResponseCodeException(status, null, null, emptyMap(), address, ByteArray(0))
        val data = MediaLoadData(C.DATA_TYPE_MEDIA, trackType, null, C.SELECTION_REASON_UNKNOWN, null, 0, 0)
        return StreamRetries().getRetryDelayMsFor(
            LoadErrorInfo(LoadEventInfo.Builder(1, address, 0).build(), data, IOException(refused), 1),
        )
    }

    @Test
    fun `a file that is refused is not asked for again`() {
        for (status in listOf(401, 403, 404, 410)) assertEquals(C.TIME_UNSET, delay(status))
    }

    @Test
    fun `what may pass and late segments are`() {
        for (status in listOf(429, 503)) assertNotEquals(C.TIME_UNSET, delay(status))
        assertNotEquals(C.TIME_UNSET, delay(404, C.TRACK_TYPE_DEFAULT))
    }
}
