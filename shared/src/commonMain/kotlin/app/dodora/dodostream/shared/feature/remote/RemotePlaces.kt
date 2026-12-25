package app.dodora.dodostream.shared.feature.remote

import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.shared.feature.addons.AddonPlace
import app.dodora.dodostream.shared.feature.addons.icon
import app.dodora.dodostream.shared.feature.addons.label
import app.dodora.dodostream.shared.feature.addons.note
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Puzzle
import org.jetbrains.compose.resources.getString

internal suspend fun AddonPlace.toRemote(): RemotePlace {
    val installed = addon
    return RemotePlace(
        label = getString(need.label),
        note = installed?.manifest?.name ?: getString(need.note),
        icon = (if (installed != null) Lucide.Puzzle else need.icon).svgPath(),
        isFilled = installed != null,
        logo = installed?.manifest?.logo?.takeIf { it.isPublicBeside(installed.url) },
    )
}

/** Some add-ons deliver their logo from their own address, which may hold a key. */
internal fun String.isPublicBeside(url: String): Boolean =
    url
        .substringAfter("://")
        .substringAfter('/')
        .removeSuffix("manifest.json")
        .split('/', '?', '&', '=')
        .none { it.isNotEmpty() && it in this }
