package app.dodora.dodostream

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import androidx.media3.datasource.DataSource
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.upstream.Loader
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.FfmpegMediaSourceFactory

/** What FFmpeg does instead of Media3. Written by the engine; [decodesPicture] is read by the thread that plays. */
class FfmpegChoice {
    @Volatile
    var decodesPicture = false

    /** Only the file is read by FFmpeg then. Its picture and sound go to the same decoders as always. */
    var readsFile = false
}

/** Opens a file with the readers of Media3 or, if [choice] says so, with those of FFmpeg over the same connection. */
@OptIn(UnstableApi::class)
internal class ReadingMediaSources(
    private val usual: MediaSource.Factory,
    dataSources: DataSource.Factory,
    private val choice: FfmpegChoice,
) : MediaSource.Factory by usual {
    private val ffmpeg = FfmpegMediaSourceFactory(dataSources)

    override fun createMediaSource(mediaItem: MediaItem): MediaSource =
        if (choice.readsFile) ffmpeg.createMediaSource(mediaItem) else usual.createMediaSource(mediaItem)
}

/** FFmpeg reads files and not playlists, whose parts Media3 has to put together. */
@OptIn(UnstableApi::class)
internal val MediaItem.isFile: Boolean
    get() = localConfiguration?.let { Util.inferContentTypeForUriAndMimeType(it.uri, it.mimeType) } == C.CONTENT_TYPE_OTHER

/** The server delivers, but Media3 does not know this kind of file or gives up on a damaged place. */
@OptIn(UnstableApi::class)
internal val PlaybackException.isUnreadableFile: Boolean
    get() =
        errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED ||
            errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED ||
            hasBrokenReader

/** Damage can also make a reader stumble. Media3 reports that like a problem with the connection. */
internal val PlaybackException.hasBrokenReader: Boolean
    @OptIn(UnstableApi::class)
    get() = generateSequence(cause) { it.cause }.any { it is Loader.UnexpectedLoaderException && it.cause !is OutOfMemoryError }
