package app.dodora.dodostream

import androidx.annotation.OptIn
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.HttpDataSource
import app.dodora.dodostream.core.model.attempts.StreamFailure

/** What an error of Media3 means for the next attempt. Null if the player goes on by itself. */
@OptIn(UnstableApi::class)
internal fun PlaybackException.toStreamFailure(): StreamFailure? = if (hasBrokenReader) StreamFailure.Unreadable else failureOfCode()

@OptIn(UnstableApi::class)
private fun PlaybackException.failureOfCode(): StreamFailure? =
    when (errorCode) {
        PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW -> {
            null
        }

        PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS -> {
            val status =
                generateSequence<Throwable>(
                    this,
                ) { it.cause }.filterIsInstance<HttpDataSource.InvalidResponseCodeException>().firstOrNull()
            if (status?.responseCode in GONE) StreamFailure.NotFound else StreamFailure.Refused
        }

        PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND -> {
            StreamFailure.NotFound
        }

        PlaybackException.ERROR_CODE_IO_NO_PERMISSION,
        PlaybackException.ERROR_CODE_IO_CLEARTEXT_NOT_PERMITTED,
        -> {
            StreamFailure.Refused
        }

        // A web page instead of a video.
        PlaybackException.ERROR_CODE_IO_INVALID_HTTP_CONTENT_TYPE,
        PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE,
        -> {
            StreamFailure.Unreadable
        }

        in IO_ERRORS -> {
            StreamFailure.Unreachable
        }

        in DECODER_ERRORS -> {
            StreamFailure.Decoder
        }

        else -> {
            StreamFailure.Unreadable
        }
    }

private val GONE = setOf(404, 410)

// Media3 numbers its errors by kind: 2xxx for loading, 4xxx for decoding, 5xxx for sound.
private val IO_ERRORS = 2000..2999
private val DECODER_ERRORS = 4000..5999
