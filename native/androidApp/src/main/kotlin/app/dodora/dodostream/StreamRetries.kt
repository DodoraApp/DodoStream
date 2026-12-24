package app.dodora.dodostream

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy.LoadErrorInfo

/**
 * Asks once for a file that the server refuses, because the next stream is the better use of that time. A segment of a
 * channel may be late, so those keep the patience of Media3.
 */
@OptIn(UnstableApi::class)
internal class StreamRetries : DefaultLoadErrorHandlingPolicy() {
    override fun getRetryDelayMsFor(loadErrorInfo: LoadErrorInfo): Long {
        val status =
            generateSequence<Throwable>(loadErrorInfo.exception) { it.cause }
                .filterIsInstance<HttpDataSource.InvalidResponseCodeException>()
                .firstOrNull()
                ?.responseCode
        val isSegment =
            loadErrorInfo.mediaLoadData.dataType == C.DATA_TYPE_MEDIA && loadErrorInfo.mediaLoadData.trackType != C.TRACK_TYPE_UNKNOWN
        val isRefused = status in 400..499 && status !in TEMPORARY
        return if (isRefused && !isSegment) C.TIME_UNSET else super.getRetryDelayMsFor(loadErrorInfo)
    }

    private companion object {
        /** Too slow, and too many requests. */
        val TEMPORARY = setOf(408, 429)
    }
}
