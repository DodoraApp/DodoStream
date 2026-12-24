package app.dodora.dodostream

import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import androidx.media3.exoplayer.DecoderReuseEvaluation
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.upstream.DefaultAllocator
import app.dodora.dodostream.shared.feature.player.PlaybackStatistics
import java.util.Locale

/** Collects what the player tells about itself while it plays one stream. */
@OptIn(UnstableApi::class)
class PlaybackMeter(
    private val allocator: DefaultAllocator,
    private val bufferLimitBytes: Int,
    private val display: VideoDisplay,
) : AnalyticsListener {
    private var video: Format? = null
    private var videoDecoder: String? = null
    private var audio: Format? = null
    private var audioDecoder: String? = null
    private var isPassedOn = false
    private var droppedFrames = 0
    private var stalls = 0
    private var hasPlayed = false
    private var isSeeking = false
    private var lastBytes = 0L
    private var lastLook = 0L
    private var frames: FrameWatch? = null

    /** For a new stream. */
    fun restart() {
        video = null
        videoDecoder = null
        audio = null
        audioDecoder = null
        isPassedOn = false
        droppedFrames = 0
        stalls = 0
        hasPlayed = false
        isSeeking = false
        frames?.stop()
        frames = display.watchFrames()
    }

    fun stop() {
        frames?.stop()
        frames = null
    }

    fun read(
        player: Player,
        receivedBytes: Long,
    ): PlaybackStatistics {
        val now = SystemClock.elapsedRealtime()
        val passed = now - lastLook
        // The first look has nothing to compare with.
        val speed = if (lastLook == 0L || passed <= 0) 0 else (receivedBytes - lastBytes) * 8_000 / passed
        lastLook = now
        lastBytes = receivedBytes
        val memory = Runtime.getRuntime()
        return PlaybackStatistics(
            video = video?.describePicture(),
            videoDecoder = videoDecoder,
            audio = audio?.describeSound(),
            audioDecoder = if (isPassedOn) null else audioDecoder,
            bufferedMs = player.totalBufferedDuration,
            bufferedBytes = allocator.totalBytesAllocated.toLong(),
            bufferLimitBytes = bufferLimitBytes.toLong(),
            bitsPerSecond = speed,
            droppedFrames = droppedFrames,
            stalls = stalls,
            screen = display.description,
            slowFrames = frames?.slowFrames ?: 0,
            slowestFrameMs = frames?.slowestMillis ?: 0,
            usedMemoryBytes = memory.totalMemory() - memory.freeMemory(),
            memoryLimitBytes = memory.maxMemory(),
        )
    }

    override fun onVideoInputFormatChanged(
        eventTime: AnalyticsListener.EventTime,
        format: Format,
        decoderReuseEvaluation: DecoderReuseEvaluation?,
    ) {
        video = format
    }

    override fun onVideoDecoderInitialized(
        eventTime: AnalyticsListener.EventTime,
        decoderName: String,
        initializedTimestampMs: Long,
        initializationDurationMs: Long,
    ) {
        videoDecoder = decoderName
    }

    override fun onAudioInputFormatChanged(
        eventTime: AnalyticsListener.EventTime,
        format: Format,
        decoderReuseEvaluation: DecoderReuseEvaluation?,
    ) {
        audio = format
    }

    override fun onAudioDecoderInitialized(
        eventTime: AnalyticsListener.EventTime,
        decoderName: String,
        initializedTimestampMs: Long,
        initializationDurationMs: Long,
    ) {
        audioDecoder = decoderName
    }

    override fun onAudioTrackInitialized(
        eventTime: AnalyticsListener.EventTime,
        audioTrackConfig: AudioSink.AudioTrackConfig,
    ) {
        isPassedOn = !Util.isEncodingLinearPcm(audioTrackConfig.encoding)
    }

    override fun onDroppedVideoFrames(
        eventTime: AnalyticsListener.EventTime,
        droppedFrames: Int,
        elapsedMs: Long,
    ) {
        this.droppedFrames += droppedFrames
    }

    override fun onPositionDiscontinuity(
        eventTime: AnalyticsListener.EventTime,
        oldPosition: Player.PositionInfo,
        newPosition: Player.PositionInfo,
        reason: Int,
    ) {
        if (reason == Player.DISCONTINUITY_REASON_SEEK) isSeeking = true
    }

    /** Only when nobody asked for another place. */
    override fun onPlaybackStateChanged(
        eventTime: AnalyticsListener.EventTime,
        state: Int,
    ) {
        if (state == Player.STATE_BUFFERING && hasPlayed && !isSeeking) stalls++
        if (state == Player.STATE_READY) {
            hasPlayed = true
            isSeeking = false
        }
    }
}

@OptIn(UnstableApi::class)
internal fun Format.describePicture(): String {
    val range =
        when (colorInfo?.colorTransfer) {
            C.COLOR_TRANSFER_ST2084 -> "HDR10"
            C.COLOR_TRANSFER_HLG -> "HLG"
            else -> null
        }
    return listOfNotNull(
        codecs?.substringBefore(',')?.let { "${codecName()} ($it)" } ?: codecName(),
        if (width > 0 && height > 0) "$width×$height" else null,
        if (frameRate > 0) "${frameRate.shortRate()} fps" else null,
        range,
        bitrateText(),
    ).joinToString(" · ")
}

@OptIn(UnstableApi::class)
internal fun Format.describeSound(): String =
    listOfNotNull(
        codecName(),
        when (channelCount) {
            Format.NO_VALUE -> null
            6 -> "5.1"
            8 -> "7.1"
            else -> "$channelCount.0"
        },
        if (sampleRate > 0) "${(sampleRate / 1_000f).shortRate()} kHz" else null,
        bitrateText(),
    ).joinToString(" · ")

@OptIn(UnstableApi::class)
private fun Format.bitrateText() = if (bitrate > 0) "${(bitrate / 1_000_000f).shortRate()} Mbit/s" else null

@OptIn(UnstableApi::class)
private fun Format.codecName(): String =
    when (sampleMimeType) {
        MimeTypes.VIDEO_H264 -> "H.264"
        MimeTypes.VIDEO_H265 -> "HEVC"
        MimeTypes.VIDEO_DOLBY_VISION -> "Dolby Vision"
        MimeTypes.VIDEO_AV1 -> "AV1"
        MimeTypes.VIDEO_VP9 -> "VP9"
        MimeTypes.AUDIO_AAC -> "AAC"
        MimeTypes.AUDIO_AC3 -> "AC-3"
        MimeTypes.AUDIO_E_AC3 -> "E-AC-3"
        MimeTypes.AUDIO_E_AC3_JOC -> "E-AC-3 Atmos"
        MimeTypes.AUDIO_TRUEHD -> "TrueHD"
        MimeTypes.AUDIO_DTS -> "DTS"
        MimeTypes.AUDIO_DTS_HD -> "DTS-HD"
        else -> sampleMimeType?.substringAfter('/').orEmpty()
    }

/** 23.976, 59.94, but 24 and 60. */
internal fun Float.shortRate(): String = "%.3f".format(Locale.ROOT, this).trimEnd('0').trimEnd('.')
