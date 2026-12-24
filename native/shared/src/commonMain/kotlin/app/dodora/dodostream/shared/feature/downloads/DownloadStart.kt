package app.dodora.dodostream.shared.feature.downloads

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import app.dodora.dodostream.core.data.download.DownloadTarget
import app.dodora.dodostream.core.data.download.Downloads
import app.dodora.dodostream.core.data.platform.PlatformUi
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.download_started
import app.dodora.dodostream.core.model.EpisodeKey
import app.dodora.dodostream.core.model.attempts.StreamOption
import app.dodora.dodostream.shared.message.AppMessage
import app.dodora.dodostream.shared.message.AppMessages
import app.dodora.dodostream.shared.navigation.DownloadRoute
import org.koin.compose.koinInject

/** Starts what a [DownloadRoute] asked for with the stream somebody chose there. */
@Composable
internal fun rememberDownloadStart(): suspend (DownloadRoute, StreamOption) -> Unit {
    val downloads = koinInject<Downloads>()
    val messages = koinInject<AppMessages>()
    val platformUi = koinInject<PlatformUi>()
    return remember(downloads, messages, platformUi) {
        { route, stream ->
            val target = route.target
            val first = DownloadTarget(target.library, target.episode)
            if (route.others.isEmpty()) {
                downloads.add(first, stream)
            } else {
                downloads.addSeason(first, stream, route.others.map { DownloadTarget(target.library, EpisodeKey.stored(it)) })
            }
            messages.show(AppMessage(Res.string.download_started, target.title.name))
            // Afterwards, because the download does not depend on the answer.
            platformUi.askForNotifications()
        }
    }
}
