package app.dodora.dodostream

import android.app.Application
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.ByteArrayDataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.exoplayer.upstream.Loader
import androidx.media3.test.utils.ExoPlayerTestRunner
import androidx.media3.test.utils.FakeMediaSource
import androidx.media3.test.utils.FakeMediaSourceFactory
import androidx.media3.test.utils.FakePlayer
import androidx.media3.test.utils.FakeRenderer
import androidx.media3.test.utils.FakeTimeline
import androidx.media3.test.utils.TestExoPlayerBuilder
import androidx.media3.test.utils.robolectric.RobolectricUtil
import androidx.media3.test.utils.robolectric.TestPlayerRunHelper
import app.dodora.dodostream.core.model.attempts.StreamFailure
import app.dodora.dodostream.shared.feature.player.PlaybackRequest
import app.dodora.dodostream.shared.feature.player.PlayerState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.util.concurrent.TimeUnit

@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class Media3PlayerEngineTest {
    private fun engine(player: Player) =
        Media3PlayerEngine(
            player = player,
            connection = PlayerConnection(OkHttpClient()),
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined),
        )

    private fun request(positionMs: Long? = null) =
        PlaybackRequest(id = 7, url = "https://example.com/video.mp4", title = "The Meridian Archive", positionMs = positionMs)

    @Test
    fun `a stream opens at the wanted place, plays and is closed without the player`() {
        val player =
            TestExoPlayerBuilder(RuntimeEnvironment.getApplication())
                .setMediaSourceFactory(FakeMediaSourceFactory())
                .build()
        val engine = engine(player)

        engine.open(request(positionMs = 5_000))
        ShadowLooper.idleMainLooper()
        assertEquals(
            "https://example.com/video.mp4",
            player.currentMediaItem
                ?.localConfiguration
                ?.uri
                ?.toString(),
        )
        assertEquals("The Meridian Archive", player.currentMediaItem?.mediaMetadata?.title)
        assertEquals(5_000L, player.currentPosition)
        assertEquals(7, engine.state.value.id)
        assertTrue(engine.state.value.wantsToPlay)

        engine.pause()
        ShadowLooper.idleMainLooper()
        assertFalse(engine.state.value.wantsToPlay)
        engine.seekTo(6_000)
        assertEquals(6_000L, engine.clock.value.positionMs)

        engine.close()
        ShadowLooper.idleMainLooper()
        assertEquals(PlayerState(), engine.state.value)
        assertEquals(0, player.mediaItemCount)
        engine.release()
    }

    @Test
    fun `a film waits for the screen, and nobody sees it paused`() {
        val player =
            TestExoPlayerBuilder(RuntimeEnvironment.getApplication())
                .setMediaSourceFactory(FakeMediaSourceFactory())
                .build()
        val engine = engine(player)
        engine.open(request().copy(matchesFrameRate = true))
        assertFalse(player.playWhenReady)
        assertTrue(engine.state.value.wantsToPlay)
        assertFalse(engine.state.value.hasPicture)
        TestPlayerRunHelper.advance(player).untilState(Player.STATE_READY)
        ShadowLooper.idleMainLooper()
        assertTrue(player.playWhenReady)

        engine.open(request().copy(matchesFrameRate = true))
        engine.pause()
        assertFalse(engine.state.value.wantsToPlay)
        TestPlayerRunHelper.advance(player).untilState(Player.STATE_READY)
        ShadowLooper.idleMainLooper()
        assertFalse(player.playWhenReady)
        engine.release()
    }

    @Test
    fun `a film without a decoder for its picture fails instead of playing its sound`() {
        val sound = FakeRenderer(C.TRACK_TYPE_AUDIO)
        val player =
            TestExoPlayerBuilder(RuntimeEnvironment.getApplication())
                .setRenderers(sound)
                .setMediaSourceFactory(
                    object : MediaSource.Factory by FakeMediaSourceFactory() {
                        override fun createMediaSource(mediaItem: MediaItem) =
                            FakeMediaSource(FakeTimeline(), ExoPlayerTestRunner.VIDEO_FORMAT, ExoPlayerTestRunner.AUDIO_FORMAT)
                    },
                ).build()
        val engine = engine(player)
        engine.open(request())
        TestPlayerRunHelper.advance(player).ignoringNonFatalErrors().untilState(Player.STATE_IDLE)
        ShadowLooper.idleMainLooper()
        assertEquals(StreamFailure.Decoder, engine.state.value.failure)
        engine.release()
    }

    private fun live(
        windowMs: Long,
        moves: Boolean = true,
    ) = TestExoPlayerBuilder(RuntimeEnvironment.getApplication())
        .setMediaSourceFactory(
            object : MediaSource.Factory by FakeMediaSourceFactory() {
                override fun createMediaSource(mediaItem: MediaItem) =
                    FakeMediaSource(
                        FakeTimeline(
                            FakeTimeline.TimelineWindowDefinition
                                .Builder()
                                .setSeekable(true)
                                .setDynamic(moves)
                                .setLive(true)
                                .setDurationUs(windowMs * 1_000)
                                .setDefaultPositionUs(windowMs * 1_000 - 6_000_000)
                                .build(),
                        ),
                        ExoPlayerTestRunner.VIDEO_FORMAT,
                        ExoPlayerTestRunner.AUDIO_FORMAT,
                    )
            },
        ).build()

    @Test
    fun `a live stream begins at its edge, falls behind while it is paused and returns`() {
        val player = live(windowMs = 600_000)
        val engine = engine(player)
        engine.open(request())
        TestPlayerRunHelper.advance(player).untilState(Player.STATE_READY)
        engine.pause()
        ShadowLooper.idleMainLooper()
        assertTrue(engine.state.value.isLive)
        assertEquals(null, engine.clock.value.durationMs)
        assertEquals(0L, engine.clock.value.behindMs)

        ShadowLooper.idleMainLooper(30, TimeUnit.SECONDS)
        engine.pause()
        assertEquals(30_000.0, engine.clock.value.behindMs.toDouble(), 1_000.0)
        engine.seekToLive()
        TestPlayerRunHelper.advance(player).untilState(Player.STATE_READY)
        ShadowLooper.idleMainLooper()
        assertEquals(0.0, engine.clock.value.behindMs.toDouble(), 1_000.0)
        engine.release()
    }

    @Test
    fun `a live stream that keeps only a few seconds cannot be sought`() {
        val player = live(windowMs = 12_000)
        val engine = engine(player)
        engine.open(request())
        TestPlayerRunHelper.advance(player).untilState(Player.STATE_READY)
        ShadowLooper.idleMainLooper()
        assertTrue(engine.state.value.isLive)
        assertEquals(null, engine.clock.value.liveEdgeMs)
        engine.release()
    }

    @Test
    fun `a file of unknown length is not live`() {
        val player = live(windowMs = 600_000, moves = false)
        val engine = engine(player)
        engine.open(request())
        TestPlayerRunHelper.advance(player).untilState(Player.STATE_READY)
        ShadowLooper.idleMainLooper()
        assertTrue(player.isCurrentMediaItemLive)
        assertFalse(engine.state.value.isLive)
        assertEquals(null, engine.clock.value.liveEdgeMs)
        engine.release()
    }

    @Test
    fun `an error belongs to its stream and says what went wrong`() {
        val player = FakePlayer()
        val engine = engine(player)
        engine.open(request())
        player.setPlayerError(PlaybackException("source error", null, PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED))
        ShadowLooper.idleMainLooper()
        assertEquals(7, engine.state.value.id)
        assertEquals(StreamFailure.Unreachable, engine.state.value.failure)
        engine.release()
    }

    /** The first [times] attempts get a file that is no video. */
    private fun damaged(
        times: Int,
        opened: MutableList<Boolean>,
        ffmpeg: FfmpegChoice,
    ) = TestExoPlayerBuilder(RuntimeEnvironment.getApplication())
        .setMediaSourceFactory(
            object : MediaSource.Factory by FakeMediaSourceFactory() {
                private val damaged =
                    ProgressiveMediaSource.Factory({ ByteArrayDataSource(ByteArray(50_000) { 7 }) }, VideoExtractorsFactory { false })

                override fun createMediaSource(mediaItem: MediaItem): MediaSource {
                    opened += ffmpeg.readsFile
                    return if (opened.size <= times) {
                        damaged.createMediaSource(mediaItem)
                    } else {
                        FakeMediaSource(FakeTimeline(), ExoPlayerTestRunner.VIDEO_FORMAT, ExoPlayerTestRunner.AUDIO_FORMAT)
                    }
                }
            },
        ).build()

    private fun engine(
        player: Player,
        ffmpeg: FfmpegChoice,
    ) = Media3PlayerEngine(
        player = player,
        connection = PlayerConnection(OkHttpClient()),
        ffmpeg = ffmpeg,
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined),
    )

    @Test
    fun `a file that Media3 cannot read is read by FFmpeg from the same place`() {
        val opened = mutableListOf<Boolean>()
        val ffmpeg = FfmpegChoice()
        val player = damaged(times = 1, opened, ffmpeg)
        val engine = engine(player, ffmpeg)
        engine.open(request(positionMs = 5_000))
        RobolectricUtil.runMainLooperUntil { player.playbackState == Player.STATE_READY }
        ShadowLooper.idleMainLooper()
        assertEquals(listOf(false, true), opened)
        assertEquals(null, engine.state.value.failure)
        assertTrue(engine.clock.value.positionMs >= 5_000)

        // The next stream starts with Media3 again.
        engine.open(request())
        assertEquals(listOf(false, true, false), opened)
        engine.release()
    }

    @Test
    fun `a file that nobody can read fails after two attempts`() {
        val opened = mutableListOf<Boolean>()
        val ffmpeg = FfmpegChoice()
        val player = damaged(times = 9, opened, ffmpeg)
        val engine = engine(player, ffmpeg)
        engine.open(request())
        RobolectricUtil.runMainLooperUntil { engine.state.value.failure != null }
        assertEquals(listOf(false, true), opened)
        assertEquals(StreamFailure.Unreadable, engine.state.value.failure)
        engine.release()
    }

    @Test
    fun `playlists and lost connections stay with Media3`() {
        fun isFile(url: String) = MediaItem.fromUri(url).isFile
        assertTrue(isFile("https://example.com/video.m2ts"))
        assertFalse(isFile("https://example.com/channel.m3u8"))

        fun error(
            code: Int,
            cause: Throwable? = null,
        ) = PlaybackException("error", cause, code)
        assertFalse(error(PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED).isUnreadableFile)
        assertFalse(error(PlaybackException.ERROR_CODE_DECODING_FAILED).isUnreadableFile)
        val stumbled = error(PlaybackException.ERROR_CODE_IO_UNSPECIFIED, Loader.UnexpectedLoaderException(IllegalStateException()))
        assertTrue(stumbled.isUnreadableFile)
        assertEquals(StreamFailure.Unreadable, stumbled.toStreamFailure())
    }

    @Test
    fun `errors are sorted by what the next attempt can do about them`() {
        fun failure(
            code: Int,
            cause: Throwable? = null,
        ) = PlaybackException("error", cause, code).toStreamFailure()

        fun status(status: Int) =
            HttpDataSource.InvalidResponseCodeException(status, null, null, emptyMap(), DataSpec(Uri.EMPTY), ByteArray(0))
        assertEquals(StreamFailure.NotFound, failure(PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS, status(404)))
        assertEquals(StreamFailure.Refused, failure(PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS, status(403)))
        assertEquals(StreamFailure.Unreachable, failure(PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT))
        assertEquals(StreamFailure.Unreadable, failure(PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED))
        assertEquals(StreamFailure.Decoder, failure(PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES))
        assertEquals(null, failure(PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW))
    }
}
