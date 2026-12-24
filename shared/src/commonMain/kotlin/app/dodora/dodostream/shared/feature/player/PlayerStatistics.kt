package app.dodora.dodostream.shared.feature.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import app.dodora.dodostream.core.designsystem.component.DodoStatistics
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.statistics_audio
import app.dodora.dodostream.core.designsystem.resources.statistics_buffer
import app.dodora.dodostream.core.designsystem.resources.statistics_dropped
import app.dodora.dodostream.core.designsystem.resources.statistics_interface
import app.dodora.dodostream.core.designsystem.resources.statistics_interface_value
import app.dodora.dodostream.core.designsystem.resources.statistics_memory
import app.dodora.dodostream.core.designsystem.resources.statistics_screen
import app.dodora.dodostream.core.designsystem.resources.statistics_stalls
import app.dodora.dodostream.core.designsystem.resources.statistics_video
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

/** Numbers for a complaint. Nobody measures while they are not shown. */
@Composable
internal fun PlayerStatistics(
    engine: PlayerEngine,
    modifier: Modifier = Modifier,
) {
    val now by produceState(engine.statistics(), engine) {
        while (true) {
            delay(EVERY_MILLIS)
            value = engine.statistics()
        }
    }
    val rows =
        listOf(
            stringResource(Res.string.statistics_video) to listOfNotNull(now.video, now.videoDecoder).joinToString("\n"),
            stringResource(Res.string.statistics_audio) to listOfNotNull(now.audio, now.audioDecoder).joinToString("\n"),
            stringResource(Res.string.statistics_buffer) to
                "${tenths(now.bufferedMs, 1_000)} s · ${megabytes(now.bufferedBytes)} / ${megabytes(now.bufferLimitBytes)} MB · " +
                "${tenths(now.bitsPerSecond, 1_000_000)} Mbit/s",
            stringResource(Res.string.statistics_dropped) to "${now.droppedFrames}",
            stringResource(Res.string.statistics_stalls) to "${now.stalls}",
            stringResource(Res.string.statistics_screen) to now.screen.orEmpty(),
            stringResource(Res.string.statistics_interface) to
                stringResource(Res.string.statistics_interface_value, now.slowFrames, now.slowestFrameMs),
            stringResource(Res.string.statistics_memory) to
                "${megabytes(now.usedMemoryBytes)} / ${megabytes(now.memoryLimitBytes)} MB",
        )
    DodoStatistics(rows.filter { (_, value) -> value.isNotEmpty() }, modifier.testTag("player-statistics-values"))
}

private fun megabytes(bytes: Long) = bytes / 1_000_000

private fun tenths(
    value: Long,
    unit: Long,
): String = (value * 10 / unit).let { "${it / 10}.${it % 10}" }

private const val EVERY_MILLIS = 1_000L
