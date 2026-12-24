package app.dodora.dodostream.shared.feature.addons

import androidx.compose.runtime.Composable
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.addons_offer_live
import app.dodora.dodostream.core.designsystem.resources.addons_offer_movies
import app.dodora.dodostream.core.designsystem.resources.addons_offer_series
import app.dodora.dodostream.core.designsystem.resources.addons_offer_streams
import app.dodora.dodostream.core.designsystem.resources.addons_offer_subtitles
import app.dodora.dodostream.core.designsystem.resources.addons_silent_days
import app.dodora.dodostream.core.designsystem.resources.addons_silent_hours
import app.dodora.dodostream.core.designsystem.resources.addons_silent_minutes
import app.dodora.dodostream.core.model.AddonOffer
import app.dodora.dodostream.core.model.Manifest
import app.dodora.dodostream.core.model.offers
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration

/** What the add-on brings, such as "Movies, Series, Subtitles". */
@Composable
internal fun Manifest.offerText(): String = offers().map { stringResource(it.label) }.joinToString()

private val AddonOffer.label
    get() =
        when (this) {
            AddonOffer.Movies -> Res.string.addons_offer_movies
            AddonOffer.Series -> Res.string.addons_offer_series
            AddonOffer.LiveTv -> Res.string.addons_offer_live
            AddonOffer.Streams -> Res.string.addons_offer_streams
            AddonOffer.Subtitles -> Res.string.addons_offer_subtitles
        }

/** For how long an add-on has not answered, in its largest whole unit. */
@Composable
internal fun Duration.silenceText(): String =
    when {
        inWholeDays > 0 -> stringResource(Res.string.addons_silent_days, inWholeDays)
        inWholeHours > 0 -> stringResource(Res.string.addons_silent_hours, inWholeHours)
        else -> stringResource(Res.string.addons_silent_minutes, inWholeMinutes.coerceAtLeast(1))
    }
