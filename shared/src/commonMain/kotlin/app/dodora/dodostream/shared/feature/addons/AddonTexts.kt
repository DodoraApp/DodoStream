package app.dodora.dodostream.shared.feature.addons

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import app.dodora.dodostream.core.data.addons.InstalledAddon
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.addons_configure
import app.dodora.dodostream.core.designsystem.resources.addons_move
import app.dodora.dodostream.core.designsystem.resources.addons_off
import app.dodora.dodostream.core.designsystem.resources.addons_offer_details
import app.dodora.dodostream.core.designsystem.resources.addons_offer_live
import app.dodora.dodostream.core.designsystem.resources.addons_offer_movies
import app.dodora.dodostream.core.designsystem.resources.addons_offer_search
import app.dodora.dodostream.core.designsystem.resources.addons_offer_series
import app.dodora.dodostream.core.designsystem.resources.addons_offer_streams
import app.dodora.dodostream.core.designsystem.resources.addons_offer_subtitles
import app.dodora.dodostream.core.designsystem.resources.addons_p2p
import app.dodora.dodostream.core.designsystem.resources.addons_silent_days
import app.dodora.dodostream.core.designsystem.resources.addons_silent_hours
import app.dodora.dodostream.core.designsystem.resources.addons_silent_minutes
import app.dodora.dodostream.core.designsystem.resources.addons_uninstall
import app.dodora.dodostream.core.designsystem.resources.common_try_again
import app.dodora.dodostream.core.model.AddonOffer
import app.dodora.dodostream.core.model.Manifest
import app.dodora.dodostream.core.model.isConfigurable
import app.dodora.dodostream.core.model.offers
import app.dodora.dodostream.core.model.offersP2p
import com.composables.icons.lucide.ArrowUpDown
import com.composables.icons.lucide.Captions
import com.composables.icons.lucide.Clapperboard
import com.composables.icons.lucide.Info
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Play
import com.composables.icons.lucide.Radio
import com.composables.icons.lucide.RefreshCw
import com.composables.icons.lucide.Search
import com.composables.icons.lucide.Settings2
import com.composables.icons.lucide.Trash2
import com.composables.icons.lucide.Tv
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration

// What the app says about an add-on, and what can be done with it. The page on the phone shows the same.

/** The line below the name of an add-on. */
internal class AddonStatus(
    private val words: List<StringResource>,
    private val number: Long? = null,
    val isProblem: Boolean = false,
) {
    @Composable
    fun text(): String? = words.map { if (number == null) stringResource(it) else stringResource(it, number) }.joined()

    /** The same outside of the interface. */
    suspend fun read(): String? = words.map { if (number == null) getString(it) else getString(it, number) }.joined()

    private fun List<String>.joined() = joinToString().ifEmpty { null }
}

/** What matters most about an add-on that has not answered for [silence]. Nobody misses one that nobody uses. */
internal fun InstalledAddon.status(silence: Duration?): AddonStatus =
    when {
        users.isEmpty() -> AddonStatus(listOf(Res.string.addons_off))
        silence != null -> silence.silenceStatus()
        else -> manifest.status()
    }

/** What the add-on brings, or the warning that it offers peer-to-peer streams, which the app refuses. */
internal fun Manifest.status() = if (offersP2p) AddonStatus(listOf(Res.string.addons_p2p), isProblem = true) else offerStatus()

/** What the add-on brings, such as "Movies, Series, Subtitles". */
internal fun Manifest.offerStatus() = AddonStatus(offers().map { it.label })

internal val AddonOffer.label
    get() =
        when (this) {
            AddonOffer.Movies -> Res.string.addons_offer_movies
            AddonOffer.Series -> Res.string.addons_offer_series
            AddonOffer.LiveTv -> Res.string.addons_offer_live
            AddonOffer.Search -> Res.string.addons_offer_search
            AddonOffer.Details -> Res.string.addons_offer_details
            AddonOffer.Streams -> Res.string.addons_offer_streams
            AddonOffer.Subtitles -> Res.string.addons_offer_subtitles
        }

internal val AddonOffer.icon: ImageVector
    get() =
        when (this) {
            AddonOffer.Movies -> Lucide.Clapperboard
            AddonOffer.Series -> Lucide.Tv
            AddonOffer.LiveTv -> Lucide.Radio
            AddonOffer.Search -> Lucide.Search
            AddonOffer.Details -> Lucide.Info
            AddonOffer.Streams -> Lucide.Play
            AddonOffer.Subtitles -> Lucide.Captions
        }

/** For how long an add-on has not answered, in its largest whole unit. */
internal fun Duration.silenceStatus(): AddonStatus =
    when {
        inWholeDays > 0 -> AddonStatus(listOf(Res.string.addons_silent_days), inWholeDays, isProblem = true)
        inWholeHours > 0 -> AddonStatus(listOf(Res.string.addons_silent_hours), inWholeHours, isProblem = true)
        else -> AddonStatus(listOf(Res.string.addons_silent_minutes), inWholeMinutes.coerceAtLeast(1), isProblem = true)
    }

internal enum class AddonAction { Retry, Move, Configure, Remove }

/** What can be done with this add-on, in the order of the buttons. */
internal fun InstalledAddon.actions(canMove: Boolean): List<AddonAction> =
    AddonAction.entries.filter {
        when (it) {
            AddonAction.Retry -> failingSince != null
            AddonAction.Move -> canMove
            AddonAction.Configure -> manifest.isConfigurable
            AddonAction.Remove -> true
        }
    }

internal val AddonAction.icon: ImageVector
    get() =
        when (this) {
            AddonAction.Retry -> Lucide.RefreshCw
            AddonAction.Move -> Lucide.ArrowUpDown
            AddonAction.Configure -> Lucide.Settings2
            AddonAction.Remove -> Lucide.Trash2
        }

/** Uninstalling takes it from everybody. */
internal val AddonAction.title: StringResource
    get() =
        when (this) {
            AddonAction.Retry -> Res.string.common_try_again
            AddonAction.Move -> Res.string.addons_move
            AddonAction.Configure -> Res.string.addons_configure
            AddonAction.Remove -> Res.string.addons_uninstall
        }
