package app.dodora.dodostream.shared.feature.addons

import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.dodora.dodostream.core.data.addons.AddonStore
import app.dodora.dodostream.core.data.addons.InstalledAddon
import app.dodora.dodostream.core.designsystem.component.DodoAddonPlace
import app.dodora.dodostream.core.designsystem.component.DodoAddonPlaces
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.addons_offer_streams
import app.dodora.dodostream.core.designsystem.resources.addons_offer_subtitles
import app.dodora.dodostream.core.designsystem.resources.addons_place_needed
import app.dodora.dodostream.core.designsystem.resources.addons_place_optional
import app.dodora.dodostream.core.designsystem.resources.addons_place_titles
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.model.AddonNeed
import app.dodora.dodostream.core.model.AddonOffer
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.meets
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/** The first add-on that meets a need, or null when there is none yet. */
internal class AddonPlace(
    val need: AddonNeed,
    val addon: InstalledAddon?,
)

/** What is there and what is missing among the add-ons that somebody uses. Empty as soon as they can start. */
internal fun addonPlaces(used: List<InstalledAddon>): List<AddonPlace> {
    val places = AddonNeed.entries.map { need -> AddonPlace(need, used.firstOrNull { it.manifest.meets(need) }) }
    return if (places.any { it.addon == null && !it.need.isOptional }) places else emptyList()
}

internal val AddonNeed.label
    get() =
        when (this) {
            AddonNeed.Titles -> Res.string.addons_place_titles
            AddonNeed.Streams -> Res.string.addons_offer_streams
            AddonNeed.Subtitles -> Res.string.addons_offer_subtitles
        }

/** Below an empty place. */
internal val AddonNeed.note get() = if (isOptional) Res.string.addons_place_optional else Res.string.addons_place_needed

internal val AddonNeed.icon
    get() =
        when (this) {
            AddonNeed.Titles -> AddonOffer.Movies.icon
            AddonNeed.Streams -> AddonOffer.Streams.icon
            AddonNeed.Subtitles -> AddonOffer.Subtitles.icon
        }

/** The places of [profile]. Nothing while no profile is watching or once it can start. */
@Composable
internal fun AddonPlaces(
    profile: ProfileId?,
    modifier: Modifier = Modifier,
) {
    if (profile == null) return
    val store = koinInject<AddonStore>()
    val installed by store.installed.collectAsStateWithLifecycle(null)
    val places = remember(installed, profile) { installed?.let { all -> addonPlaces(all.filter { profile in it.users }) }.orEmpty() }
    PlaceLine(places, modifier)
}

/** In the setup there is no profile yet, and every place is open from the start. */
@Composable
internal fun SetupAddonPlaces(modifier: Modifier = Modifier) {
    PlaceLine(addonPlaces(emptyList()), modifier)
}

@Composable
private fun PlaceLine(
    places: List<AddonPlace>,
    modifier: Modifier = Modifier,
) {
    if (places.isEmpty()) return
    DodoAddonPlaces(
        places =
            places.map { place ->
                DodoAddonPlace(
                    label = stringResource(place.need.label),
                    note = place.addon?.manifest?.name ?: stringResource(place.need.note),
                    icon = place.need.icon,
                    isFilled = place.addon != null,
                    logo = place.addon?.manifest?.logo,
                )
            },
        modifier = modifier.widthIn(max = DodoDimens.profiles.formWidth).testTag("addon-places"),
    )
}
