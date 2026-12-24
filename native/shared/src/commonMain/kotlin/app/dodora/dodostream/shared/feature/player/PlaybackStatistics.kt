package app.dodora.dodostream.shared.feature.player

/** What helps to find out why a video does not play well. Null where nothing is known. */
data class PlaybackStatistics(
    /** Codec, size, frame rate and range of the picture, as short as possible. */
    val video: String? = null,
    val videoDecoder: String? = null,
    val audio: String? = null,
    /** Null as well when the sound goes to the receiver as it is. */
    val audioDecoder: String? = null,
    val bufferedMs: Long = 0,
    val bufferedBytes: Long = 0,
    /** The most the buffer may take. */
    val bufferLimitBytes: Long = 0,
    /** Received since the last look. */
    val bitsPerSecond: Long = 0,
    val droppedFrames: Int = 0,
    val stalls: Int = 0,
    /** Size and refresh rate of the screen. */
    val screen: String? = null,
    /** How often the interface needed much too long for a frame, and the longest it took. */
    val slowFrames: Int = 0,
    val slowestFrameMs: Long = 0,
    val usedMemoryBytes: Long = 0,
    val memoryLimitBytes: Long = 0,
)
