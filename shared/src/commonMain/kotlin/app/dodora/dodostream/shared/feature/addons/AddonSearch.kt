package app.dodora.dodostream.shared.feature.addons

import app.dodora.dodostream.core.data.addons.FoundAddon
import app.dodora.dodostream.core.data.request.RequestError
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.setup_addon_failed
import app.dodora.dodostream.core.designsystem.resources.setup_addon_home_network
import app.dodora.dodostream.core.designsystem.resources.setup_addon_needs_setup
import app.dodora.dodostream.core.designsystem.resources.setup_addon_offline
import app.dodora.dodostream.core.model.setupPage
import org.jetbrains.compose.resources.StringResource

/** What came of an address that somebody typed, on this device or on a phone. */
internal sealed interface AddonSearch {
    class Found(
        val addon: FoundAddon,
    ) : AddonSearch

    /** Nothing to install, and [text] says why. An add-on that needs it is set up at [setupPage]. */
    class Problem(
        val text: StringResource,
        val setupPage: String? = null,
    ) : AddonSearch
}

/** Looks for a usable add-on at [address] with [find], which throws a [RequestError] when there is none. */
internal suspend fun searchAddon(
    address: String,
    find: suspend (address: String) -> FoundAddon,
): AddonSearch =
    try {
        val addon = find(address)
        if (addon.needsSetup) {
            AddonSearch.Problem(Res.string.setup_addon_needs_setup, setupPage(addon.url))
        } else {
            AddonSearch.Found(addon)
        }
    } catch (failure: RequestError) {
        AddonSearch.Problem(
            when (failure.reason) {
                RequestError.Reason.Offline -> Res.string.setup_addon_offline
                RequestError.Reason.HomeNetworkForbidden -> Res.string.setup_addon_home_network
                else -> Res.string.setup_addon_failed
            },
        )
    }
